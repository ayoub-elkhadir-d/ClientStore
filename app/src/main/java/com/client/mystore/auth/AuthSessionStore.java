package com.client.mystore.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import androidx.annotation.Nullable;

import org.json.JSONObject;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Securely persists the authenticated Google account session (email, subject, display name,
 * ID token, token timestamps, and last confirmed authorization state for offline continuity)
 * encrypted at rest with an Android Keystore AES-256-GCM key.
 *
 * <p>Security invariants:
 * <ul>
 *     <li>Never stores passwords.</li>
 *     <li>Online GitHub verification always runs when internet is available; the persisted
 *     {@code previouslyAuthorized} flag is strictly cleared on explicit rejection/revocation and
 *     is only used for offline continuity or temporary GitHub outages.</li>
 *     <li>Completely separate from {@link com.client.mystore.utils.GoogleDriveManager} and
 *     application data (SQLite database, backups, preferences).</li>
 * </ul>
 * </p>
 */
public class AuthSessionStore {

    /**
     * Storage abstraction to allow deterministic JVM unit testing without Android Keystore.
     */
    public interface SessionStorage {
        void save(@Nullable VerifiedGoogleAccount account);

        @Nullable
        VerifiedGoogleAccount load();

        void clear();
    }

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "mystore_google_auth_session_aes_key";
    private static final String PREFS_NAME = "mystore_google_auth_session_prefs";
    private static final String KEY_ENCRYPTED_SESSION = "encrypted_session_blob";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_BITS = 128;

    private final SessionStorage delegate;

    public AuthSessionStore(Context context) {
        this.delegate = new KeystoreBackedStorage(context.getApplicationContext());
    }

    AuthSessionStore(SessionStorage delegate) {
        this.delegate = delegate;
    }

    public void saveSession(@Nullable VerifiedGoogleAccount account) {
        delegate.save(account);
    }

    @Nullable
    public VerifiedGoogleAccount loadSession() {
        return delegate.load();
    }

    public boolean hasStoredSession() {
        VerifiedGoogleAccount account = loadSession();
        return account != null && !account.getEmail().isEmpty() && !account.getIdToken().isEmpty();
    }

    public void clearSession() {
        delegate.clear();
    }

    private static final class KeystoreBackedStorage implements SessionStorage {

        private final SharedPreferences prefs;

        KeystoreBackedStorage(Context appContext) {
            this.prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        }

        @Override
        public synchronized void save(@Nullable VerifiedGoogleAccount account) {
            if (account == null) {
                clear();
                return;
            }
            try {
                JSONObject json = new JSONObject();
                json.put("email", account.getEmail());
                json.put("sub", account.getSubject());
                json.put("name", account.getDisplayName());
                json.put("idToken", account.getIdToken());
                json.put("iat", account.getIssuedAtEpochSec());
                json.put("exp", account.getExpiresAtEpochSec());
                json.put("emailVerified", account.isEmailVerified());
                json.put("previouslyAuthorized", account.isPreviouslyAuthorized());
                json.put("lastAuthorizedAt", account.getLastAuthorizedAtEpochSec());

                byte[] plainBytes = json.toString().getBytes(StandardCharsets.UTF_8);
                String encrypted = encrypt(plainBytes);
                if (encrypted != null) {
                    prefs.edit().putString(KEY_ENCRYPTED_SESSION, encrypted).apply();
                }
            } catch (Exception ignored) {
                // Fail closed: do not persist plaintext credentials if encryption fails
            }
        }

        @Override
        @Nullable
        public synchronized VerifiedGoogleAccount load() {
            String blob = prefs.getString(KEY_ENCRYPTED_SESSION, null);
            if (blob == null || blob.trim().isEmpty()) {
                return null;
            }
            try {
                byte[] plainBytes = decrypt(blob);
                if (plainBytes == null) {
                    clear();
                    return null;
                }
                JSONObject json = new JSONObject(new String(plainBytes, StandardCharsets.UTF_8));
                String email = json.optString("email", "");
                String sub = json.optString("sub", "");
                String name = json.optString("name", "");
                String idToken = json.optString("idToken", "");
                long iat = json.optLong("iat", 0L);
                long exp = json.optLong("exp", 0L);
                boolean emailVerified = json.optBoolean("emailVerified", false);
                boolean previouslyAuthorized = json.optBoolean("previouslyAuthorized", false);
                long lastAuthorizedAt = json.optLong("lastAuthorizedAt", 0L);

                if (email.isEmpty() || idToken.isEmpty() || !emailVerified) {
                    return null;
                }
                return new VerifiedGoogleAccount(
                        email,
                        sub,
                        name,
                        idToken,
                        iat,
                        exp,
                        true,
                        previouslyAuthorized,
                        lastAuthorizedAt
                );
            } catch (Exception e) {
                // Corrupted or unreadable session blob -> clear and require re-authentication
                clear();
                return null;
            }
        }

        @Override
        public synchronized void clear() {
            prefs.edit().remove(KEY_ENCRYPTED_SESSION).apply();
        }

        private SecretKey getOrCreateKey() throws Exception {
            KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
            ks.load(null);
            if (ks.containsAlias(KEY_ALIAS)) {
                KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
                if (entry instanceof KeyStore.SecretKeyEntry) {
                    return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
                }
            }
            KeyGenerator keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
            KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
            )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build();
            keyGenerator.init(spec);
            return keyGenerator.generateKey();
        }

        @Nullable
        private String encrypt(byte[] plaintext) throws Exception {
            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] ciphertext = cipher.doFinal(plaintext);

            ByteBuffer buffer = ByteBuffer.allocate(4 + iv.length + ciphertext.length);
            buffer.putInt(iv.length);
            buffer.put(iv);
            buffer.put(ciphertext);
            return Base64.encodeToString(buffer.array(), Base64.NO_WRAP);
        }

        @Nullable
        private byte[] decrypt(String encoded) throws Exception {
            byte[] combined = Base64.decode(encoded, Base64.NO_WRAP);
            if (combined.length < 4 + GCM_IV_LENGTH + 16) {
                return null;
            }
            ByteBuffer buffer = ByteBuffer.wrap(combined);
            int ivLength = buffer.getInt();
            if (ivLength < 12 || ivLength > 16 || buffer.remaining() <= ivLength) {
                return null;
            }
            byte[] iv = new byte[ivLength];
            buffer.get(iv);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);

            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return cipher.doFinal(ciphertext);
        }
    }
}
