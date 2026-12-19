package com.client.mystore.auth;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cryptographically verifies Google OpenID Connect ID tokens (JWT RS256) using Google's official
 * JWKS public keys without ever logging or transmitting the raw ID token in query parameters.
 *
 * <p>Checks performed:
 * <ol>
 *     <li>Valid 3-segment JWT structure and {@code alg == "RS256"} with a valid {@code kid}.</li>
 *     <li>RSA-SHA256 signature verified against Google's JWK public key matching {@code kid}.</li>
 *     <li>{@code iss} equals {@code https://accounts.google.com} or {@code accounts.google.com}.</li>
 *     <li>{@code aud} exactly matches the configured OAuth 2.0 Web Client ID.</li>
 *     <li>{@code exp} is in the future (allowing small clock skew) and {@code iat} is sane.</li>
 *     <li>{@code nonce} matches expected nonce when provided during sign-in.</li>
 *     <li>{@code email_verified == true}, {@code email} is valid, and {@code sub} is present.</li>
 * </ol>
 * </p>
 */
public class GoogleIdTokenVerifier {

    private static final long CLOCK_SKEW_SECONDS = 300L; // 5 minutes standard OIDC tolerance
    private static final long JWKS_CACHE_TTL_MS = 60L * 60L * 1000L; // 1 hour
    private static final int MAX_JWKS_BYTES = 512 * 1024;
    private static final String USER_AGENT = "MyStore-Android";

    public enum OutcomeStatus {
        VALID,
        EXPIRED,
        INVALID_TOKEN,
        NETWORK_ERROR
    }

    public static final class VerificationOutcome {
        private final OutcomeStatus status;
        private final VerifiedGoogleAccount account;
        private final String sanitizedReason;

        VerificationOutcome(OutcomeStatus status, VerifiedGoogleAccount account, String sanitizedReason) {
            this.status = status;
            this.account = account;
            this.sanitizedReason = sanitizedReason != null ? sanitizedReason : "";
        }

        public OutcomeStatus getStatus() {
            return status;
        }

        public VerifiedGoogleAccount getAccount() {
            return account;
        }

        public String getSanitizedReason() {
            return sanitizedReason;
        }

        public boolean isValid() {
            return status == OutcomeStatus.VALID && account != null;
        }
    }

    public interface Clock {
        long currentTimeMillis();
    }

    private final AuthConfig config;
    private final Clock clock;

    private final Object jwksLock = new Object();
    private Map<String, PublicKey> cachedKeys = new HashMap<>();
    private long jwksFetchedAtMs = 0L;
    private long serverClockOffsetMs = 0L;
    private boolean hasServerClockOffset = false;

    public GoogleIdTokenVerifier(AuthConfig config) {
        this(config, System::currentTimeMillis);
    }

    GoogleIdTokenVerifier(AuthConfig config, Clock clock) {
        this.config = config != null ? config : AuthConfig.getDefault();
        this.clock = clock != null ? clock : System::currentTimeMillis;
    }

    /**
     * Verifies a Google ID token on a background thread.
     *
     * @param idToken          Raw JWT ID token from Credential Manager.
     * @param expectedClientId Expected OAuth 2.0 Web Client ID ({@code aud} claim).
     * @param expectedNonce    Optional nonce submitted with the sign-in request; verified if non-empty.
     */
    public VerificationOutcome verify(String idToken, String expectedClientId, String expectedNonce) {
        if (idToken == null || idToken.trim().isEmpty()) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "ID token is empty");
        }
        if (expectedClientId == null || expectedClientId.trim().isEmpty()) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Client ID is not configured");
        }

        String[] parts = idToken.trim().split("\\.", -1);
        if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty() || parts[2].isEmpty()) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Malformed JWT structure");
        }

        byte[] headerBytes = decodeBase64Url(parts[0]);
        byte[] payloadBytes = decodeBase64Url(parts[1]);
        byte[] signatureBytes = decodeBase64Url(parts[2]);
        if (headerBytes == null || payloadBytes == null || signatureBytes == null) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Invalid Base64URL encoding in JWT");
        }

        Map<String, Object> header;
        Map<String, Object> payload;
        try {
            Object parsedHeader = new SimpleJsonParser(new String(headerBytes, StandardCharsets.UTF_8)).parse();
            Object parsedPayload = new SimpleJsonParser(new String(payloadBytes, StandardCharsets.UTF_8)).parse();
            if (!(parsedHeader instanceof Map) || !(parsedPayload instanceof Map)) {
                return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "JWT header or payload is not a JSON object");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> h = (Map<String, Object>) parsedHeader;
            @SuppressWarnings("unchecked")
            Map<String, Object> p = (Map<String, Object>) parsedPayload;
            header = h;
            payload = p;
        } catch (IllegalArgumentException e) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Malformed JSON in JWT");
        }

        // 1. Validate JWT header algorithm and key ID
        String alg = asString(header.get("alg"));
        String kid = asString(header.get("kid"));
        if (!"RS256".equals(alg) || kid.isEmpty()) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Unsupported JWT algorithm or missing kid");
        }

        // 2. Validate structural & identity claims
        String iss = asString(payload.get("iss"));
        if (!"https://accounts.google.com".equals(iss) && !"accounts.google.com".equals(iss)) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Invalid Google token issuer");
        }

        String aud = asString(payload.get("aud"));
        if (!expectedClientId.trim().equals(aud)) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Google token audience mismatch");
        }

        Long exp = asLong(payload.get("exp"));
        Long iat = asLong(payload.get("iat"));
        if (exp == null) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Missing exp claim");
        }

        if (expectedNonce != null && !expectedNonce.isEmpty()) {
            String tokenNonce = asString(payload.get("nonce"));
            if (!expectedNonce.equals(tokenNonce)) {
                return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Google token nonce mismatch");
            }
        }

        String sub = asString(payload.get("sub"));
        String email = asString(payload.get("email")).toLowerCase(Locale.US);
        String name = asString(payload.get("name"));
        boolean emailVerified = asBoolean(payload.get("email_verified"));

        if (sub.isEmpty() || email.isEmpty() || !email.contains("@")) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Missing subject or email in token");
        }
        if (!emailVerified) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Google email address is not verified");
        }

        // 3. Cryptographically verify RS256 signature using Google's JWKS public key
        //    (also captures Google's TLS-authenticated HTTP Date header for accurate time checks
        //    even when a phone's local clock is drifted or manually misconfigured)
        PublicKey publicKey;
        try {
            publicKey = resolvePublicKey(kid, false);
        } catch (IOException e) {
            return new VerificationOutcome(OutcomeStatus.NETWORK_ERROR, null, "Unable to fetch Google verification keys");
        }

        if (publicKey == null) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Unknown Google signing key");
        }

        try {
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(publicKey);
            byte[] signedContent = (parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII);
            sig.update(signedContent);
            if (!sig.verify(signatureBytes)) {
                return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Invalid Google ID token signature");
            }
        } catch (Exception e) {
            return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Signature verification failed");
        }

        // 4. Validate iat and exp using Google's server time (when available) or device clock
        long nowSec = getEffectiveNowSeconds();
        if (iat != null && iat > nowSec + CLOCK_SKEW_SECONDS) {
            // Re-sync Google's server Date once in case device clock was changed after JWKS was cached
            try {
                resolvePublicKey(kid, true);
                nowSec = getEffectiveNowSeconds();
            } catch (IOException ignored) {
                // Keep previous nowSec
            }
            if (iat > nowSec + CLOCK_SKEW_SECONDS) {
                return new VerificationOutcome(OutcomeStatus.INVALID_TOKEN, null, "Token issued in the future");
            }
        }

        VerifiedGoogleAccount verifiedAccount = new VerifiedGoogleAccount(
                email,
                sub,
                name,
                idToken.trim(),
                iat != null ? iat : nowSec,
                exp,
                true
        );

        // 5. Check expiration after cryptographic verification so forged expired tokens are INVALID_TOKEN
        if (nowSec > exp + CLOCK_SKEW_SECONDS) {
            return new VerificationOutcome(OutcomeStatus.EXPIRED, verifiedAccount, "Google ID token has expired");
        }

        return new VerificationOutcome(OutcomeStatus.VALID, verifiedAccount, "Google ID token verified");
    }

    private long getEffectiveNowSeconds() {
        long localNowMs = clock.currentTimeMillis();
        synchronized (jwksLock) {
            if (hasServerClockOffset) {
                return (localNowMs + serverClockOffsetMs) / 1000L;
            }
        }
        return localNowMs / 1000L;
    }

    private PublicKey resolvePublicKey(String kid, boolean forceRefresh) throws IOException {
        if (!forceRefresh) {
            synchronized (jwksLock) {
                long now = clock.currentTimeMillis();
                if (!cachedKeys.isEmpty() && (now - jwksFetchedAtMs) < JWKS_CACHE_TTL_MS) {
                    PublicKey existing = cachedKeys.get(kid);
                    if (existing != null) {
                        return existing;
                    }
                }
            }
        }

        // Fetch fresh JWKS (initial load, cache expired, rotated kid, or clock re-sync)
        JwksFetchResult refreshed = fetchJwksKeys();
        long localNowMs = clock.currentTimeMillis();
        synchronized (jwksLock) {
            cachedKeys = refreshed.keys;
            jwksFetchedAtMs = localNowMs;
            if (refreshed.serverDateMs > 0L) {
                serverClockOffsetMs = refreshed.serverDateMs - localNowMs;
                hasServerClockOffset = true;
            }
            return cachedKeys.get(kid);
        }
    }

    private JwksFetchResult fetchJwksKeys() throws IOException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(config.getGoogleCertsUrl());
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(config.getConnectTimeoutMs());
            connection.setReadTimeout(config.getReadTimeoutMs());
            connection.setUseCaches(false);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            connection.setRequestProperty("Accept", "application/json");

            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("JWKS HTTP " + code);
            }

            long serverDateMs = connection.getDate();
            String json;
            try (InputStream is = connection.getInputStream()) {
                json = readStreamBounded(is);
            }

            return new JwksFetchResult(parseJwks(json), serverDateMs);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static final class JwksFetchResult {
        final Map<String, PublicKey> keys;
        final long serverDateMs;

        JwksFetchResult(Map<String, PublicKey> keys, long serverDateMs) {
            this.keys = keys;
            this.serverDateMs = serverDateMs;
        }
    }

    static Map<String, PublicKey> parseJwks(String json) throws IOException {
        Map<String, PublicKey> keysMap = new HashMap<>();
        try {
            Object parsed = new SimpleJsonParser(json).parse();
            if (!(parsed instanceof Map)) {
                throw new IOException("JWKS root is not an object");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> root = (Map<String, Object>) parsed;
            Object keysObj = root.get("keys");
            if (!(keysObj instanceof List)) {
                throw new IOException("JWKS keys array missing");
            }

            KeyFactory rsaFactory = KeyFactory.getInstance("RSA");
            for (Object item : (List<?>) keysObj) {
                if (!(item instanceof Map)) continue;
                @SuppressWarnings("unchecked")
                Map<String, Object> jwk = (Map<String, Object>) item;
                String kty = asString(jwk.get("kty"));
                String kid = asString(jwk.get("kid"));
                String nB64 = asString(jwk.get("n"));
                String eB64 = asString(jwk.get("e"));
                if (!"RSA".equals(kty) || kid.isEmpty() || nB64.isEmpty() || eB64.isEmpty()) {
                    continue;
                }
                byte[] nBytes = decodeBase64Url(nB64);
                byte[] eBytes = decodeBase64Url(eB64);
                if (nBytes == null || eBytes == null) continue;

                BigInteger modulus = new BigInteger(1, nBytes);
                BigInteger exponent = new BigInteger(1, eBytes);
                PublicKey pubKey = rsaFactory.generatePublic(new RSAPublicKeySpec(modulus, exponent));
                keysMap.put(kid, pubKey);
            }
            return keysMap;
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Failed to parse JWKS", e);
        }
    }

    /**
     * Pure-Java RFC 4648 Base64URL decoder compatible with Android API 24+ and JVM tests.
     */
    static byte[] decodeBase64Url(String input) {
        if (input == null) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int buffer = 0;
        int bitsCollected = 0;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '=') {
                break;
            }
            int val;
            if (c >= 'A' && c <= 'Z') {
                val = c - 'A';
            } else if (c >= 'a' && c <= 'z') {
                val = c - 'a' + 26;
            } else if (c >= '0' && c <= '9') {
                val = c - '0' + 52;
            } else if (c == '-' || c == '+') {
                val = 62;
            } else if (c == '_' || c == '/') {
                val = 63;
            } else {
                return null;
            }
            buffer = (buffer << 6) | val;
            bitsCollected += 6;
            if (bitsCollected >= 8) {
                bitsCollected -= 8;
                out.write((buffer >> bitsCollected) & 0xFF);
            }
        }
        return out.toByteArray();
    }

    private static String readStreamBounded(InputStream is) throws IOException {
        if (is == null) return "";
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int total = 0;
        int read;
        while ((read = is.read(buf)) != -1) {
            total += read;
            if (total > MAX_JWKS_BYTES) {
                throw new IOException("JWKS response too large");
            }
            baos.write(buf, 0, read);
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String asString(Object obj) {
        return obj instanceof String ? ((String) obj).trim() : "";
    }

    private static Long asLong(Object obj) {
        if (obj instanceof Number) {
            return ((Number) obj).longValue();
        }
        if (obj instanceof String) {
            try {
                return Long.parseLong(((String) obj).trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static boolean asBoolean(Object obj) {
        if (obj instanceof Boolean) {
            return (Boolean) obj;
        }
        if (obj instanceof String) {
            return "true".equalsIgnoreCase(((String) obj).trim());
        }
        return false;
    }
}
