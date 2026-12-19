package com.client.mystore.auth;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class GoogleIdTokenVerifierTest {

    static final String TEST_CLIENT_ID = "1234567890-testclient.apps.googleusercontent.com";

    private ServerSocket serverSocket;
    private ExecutorService serverExecutor;
    private volatile boolean running;
    private volatile String jwksJson;
    private volatile String serverDateHeader = null;
    private KeyPair keyPair1;
    private KeyPair keyPair2;
    private AuthConfig config;

    @Before
    public void setUp() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        keyPair1 = kpg.generateKeyPair();
        keyPair2 = kpg.generateKeyPair();
        jwksJson = buildJwksJson("kid-1", (RSAPublicKey) keyPair1.getPublic());

        serverSocket = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        String baseUrl = "http://127.0.0.1:" + serverSocket.getLocalPort();
        running = true;
        serverExecutor = Executors.newCachedThreadPool();
        serverExecutor.execute(() -> {
            while (running && !serverSocket.isClosed()) {
                try {
                    Socket s = serverSocket.accept();
                    serverExecutor.execute(() -> serveJwks(s));
                } catch (IOException ignored) {
                    if (!running) break;
                }
            }
        });

        config = new AuthConfig(baseUrl + "/allowed-users.txt", baseUrl + "/certs", 5_000, 5_000);
    }

    @After
    public void tearDown() throws IOException {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }
        if (serverExecutor != null) {
            serverExecutor.shutdownNow();
        }
    }

    @Test
    public void validRs256Token_isVerifiedAndExtractsEmail() throws Exception {
        long nowSec = 1_800_000_000L;
        String token = signJwt(
                keyPair1.getPrivate(),
                "kid-1",
                "https://accounts.google.com",
                TEST_CLIENT_ID,
                "user1@gmail.com",
                true,
                "sub-12345",
                "nonce-abc",
                nowSec - 10,
                nowSec + 3600
        );

        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(config, () -> nowSec * 1000L);
        GoogleIdTokenVerifier.VerificationOutcome outcome = verifier.verify(token, TEST_CLIENT_ID, "nonce-abc");

        assertTrue(outcome.isValid());
        assertEquals(GoogleIdTokenVerifier.OutcomeStatus.VALID, outcome.getStatus());
        assertNotNull(outcome.getAccount());
        assertEquals("user1@gmail.com", outcome.getAccount().getEmail());
        assertEquals("sub-12345", outcome.getAccount().getSubject());
        assertTrue(outcome.getAccount().isEmailVerified());
    }

    @Test
    public void expiredToken_returnsExpiredStatus() throws Exception {
        long nowSec = 1_800_000_000L;
        String token = signJwt(
                keyPair1.getPrivate(),
                "kid-1",
                "https://accounts.google.com",
                TEST_CLIENT_ID,
                "user1@gmail.com",
                true,
                "sub-12345",
                null,
                nowSec - 7200,
                nowSec - 3600
        );

        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(config, () -> nowSec * 1000L);
        GoogleIdTokenVerifier.VerificationOutcome outcome = verifier.verify(token, TEST_CLIENT_ID, null);

        assertFalse(outcome.isValid());
        assertEquals(GoogleIdTokenVerifier.OutcomeStatus.EXPIRED, outcome.getStatus());
    }

    @Test
    public void tamperedPayloadOrWrongSignature_returnsInvalidToken() throws Exception {
        long nowSec = 1_800_000_000L;
        String token = signJwt(
                keyPair2.getPrivate(), // signed with wrong private key!
                "kid-1",
                "https://accounts.google.com",
                TEST_CLIENT_ID,
                "attacker@gmail.com",
                true,
                "sub-999",
                null,
                nowSec - 10,
                nowSec + 3600
        );

        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(config, () -> nowSec * 1000L);
        GoogleIdTokenVerifier.VerificationOutcome outcome = verifier.verify(token, TEST_CLIENT_ID, null);

        assertFalse(outcome.isValid());
        assertEquals(GoogleIdTokenVerifier.OutcomeStatus.INVALID_TOKEN, outcome.getStatus());
        assertFalse(outcome.getSanitizedReason().contains(token));
    }

    @Test
    public void wrongAudienceOrIssuerOrNonceOrUnverifiedEmail_isRejected() throws Exception {
        long nowSec = 1_800_000_000L;
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(config, () -> nowSec * 1000L);

        // Wrong audience
        String wrongAud = signJwt(keyPair1.getPrivate(), "kid-1", "https://accounts.google.com",
                "wrong-client.apps.googleusercontent.com", "user1@gmail.com", true, "sub-1", null, nowSec, nowSec + 3600);
        assertEquals(GoogleIdTokenVerifier.OutcomeStatus.INVALID_TOKEN,
                verifier.verify(wrongAud, TEST_CLIENT_ID, null).getStatus());

        // Wrong issuer
        String wrongIss = signJwt(keyPair1.getPrivate(), "kid-1", "https://evil.example.com",
                TEST_CLIENT_ID, "user1@gmail.com", true, "sub-1", null, nowSec, nowSec + 3600);
        assertEquals(GoogleIdTokenVerifier.OutcomeStatus.INVALID_TOKEN,
                verifier.verify(wrongIss, TEST_CLIENT_ID, null).getStatus());

        // Nonce mismatch
        String wrongNonce = signJwt(keyPair1.getPrivate(), "kid-1", "https://accounts.google.com",
                TEST_CLIENT_ID, "user1@gmail.com", true, "sub-1", "nonce-1", nowSec, nowSec + 3600);
        assertEquals(GoogleIdTokenVerifier.OutcomeStatus.INVALID_TOKEN,
                verifier.verify(wrongNonce, TEST_CLIENT_ID, "nonce-2").getStatus());

        // Unverified email
        String unverified = signJwt(keyPair1.getPrivate(), "kid-1", "https://accounts.google.com",
                TEST_CLIENT_ID, "user1@gmail.com", false, "sub-1", null, nowSec, nowSec + 3600);
        assertEquals(GoogleIdTokenVerifier.OutcomeStatus.INVALID_TOKEN,
                verifier.verify(unverified, TEST_CLIENT_ID, null).getStatus());
    }

    @Test
    public void keyRotation_refreshesJwksAutomatically() throws Exception {
        long nowSec = 1_800_000_000L;
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(config, () -> nowSec * 1000L);

        String token1 = signJwt(keyPair1.getPrivate(), "kid-1", "https://accounts.google.com",
                TEST_CLIENT_ID, "user1@gmail.com", true, "sub-1", null, nowSec, nowSec + 3600);
        assertTrue(verifier.verify(token1, TEST_CLIENT_ID, null).isValid());

        // Rotate JWKS to kid-2
        jwksJson = buildJwksJson("kid-2", (RSAPublicKey) keyPair2.getPublic());
        String token2 = signJwt(keyPair2.getPrivate(), "kid-2", "https://accounts.google.com",
                TEST_CLIENT_ID, "user1@gmail.com", true, "sub-1", null, nowSec, nowSec + 3600);
        assertTrue(verifier.verify(token2, TEST_CLIENT_ID, null).isValid());
    }

    @Test
    public void driftedDeviceClock_succeedsUsingGoogleHttpDateHeader() throws Exception {
        // Real server time: Wed, 09 Dec 2026 21:30:00 GMT (1796851800)
        long serverNowSec = 1_796_851_800L;
        serverDateHeader = "Wed, 09 Dec 2026 21:30:00 GMT";

        // Device clock is 4 hours behind server time
        long driftedDeviceClockSec = serverNowSec - (4L * 3600L);

        String token = signJwt(
                keyPair1.getPrivate(),
                "kid-1",
                "https://accounts.google.com",
                TEST_CLIENT_ID,
                "user1@gmail.com",
                true,
                "sub-12345",
                "nonce-clock",
                serverNowSec - 5,
                serverNowSec + 3600
        );

        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(config, () -> driftedDeviceClockSec * 1000L);
        GoogleIdTokenVerifier.VerificationOutcome outcome = verifier.verify(token, TEST_CLIENT_ID, "nonce-clock");

        assertTrue(outcome.isValid());
        assertEquals(GoogleIdTokenVerifier.OutcomeStatus.VALID, outcome.getStatus());
        assertEquals("user1@gmail.com", outcome.getAccount().getEmail());
    }

    static String buildJwksJson(String kid, RSAPublicKey pub) {
        String n = base64UrlUnsigned(pub.getModulus());
        String e = base64UrlUnsigned(pub.getPublicExponent());
        return "{\"keys\":[{\"kty\":\"RSA\",\"alg\":\"RS256\",\"use\":\"sig\",\"kid\":\""
                + kid + "\",\"n\":\"" + n + "\",\"e\":\"" + e + "\"}]}";
    }

    static String signJwt(
            PrivateKey privateKey,
            String kid,
            String iss,
            String aud,
            String email,
            boolean emailVerified,
            String sub,
            String nonce,
            long iat,
            long exp
    ) throws Exception {
        String header = "{\"alg\":\"RS256\",\"typ\":\"JWT\",\"kid\":\"" + kid + "\"}";
        StringBuilder payload = new StringBuilder();
        payload.append("{");
        payload.append("\"iss\":\"").append(iss).append("\",");
        payload.append("\"aud\":\"").append(aud).append("\",");
        payload.append("\"sub\":\"").append(sub).append("\",");
        payload.append("\"email\":\"").append(email).append("\",");
        payload.append("\"email_verified\":").append(emailVerified).append(",");
        payload.append("\"name\":\"Test User\",");
        if (nonce != null) {
            payload.append("\"nonce\":\"").append(nonce).append("\",");
        }
        payload.append("\"iat\":").append(iat).append(",");
        payload.append("\"exp\":").append(exp);
        payload.append("}");

        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String signingInput = enc.encodeToString(header.getBytes(StandardCharsets.UTF_8))
                + "."
                + enc.encodeToString(payload.toString().getBytes(StandardCharsets.UTF_8));

        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(privateKey);
        sig.update(signingInput.getBytes(StandardCharsets.US_ASCII));
        String sigPart = enc.encodeToString(sig.sign());

        return signingInput + "." + sigPart;
    }

    private static String base64UrlUnsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] stripped = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, stripped, 0, stripped.length);
            bytes = stripped;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void serveJwks(Socket client) {
        try (Socket s = client;
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = s.getOutputStream()) {
            String line = reader.readLine();
            if (line == null) return;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                // drain headers
            }
            byte[] body = jwksJson.getBytes(StandardCharsets.UTF_8);
            String dateLine = serverDateHeader != null ? "Date: " + serverDateHeader + "\r\n" : "";
            String resp = "HTTP/1.1 200 OK\r\n" + dateLine + "Content-Type: application/json\r\nContent-Length: "
                    + body.length + "\r\nConnection: close\r\n\r\n";
            out.write(resp.getBytes(StandardCharsets.US_ASCII));
            out.write(body);
            out.flush();
        } catch (IOException ignored) {
        }
    }
}
