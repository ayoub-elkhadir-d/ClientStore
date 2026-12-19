package com.client.mystore.auth;

import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.concurrent.ExecutorService;
import java.util.function.LongSupplier;

/**
 * Test-only factory exposing package-private auth constructors to cross-package JVM tests
 * without widening production API visibility.
 */
public final class AuthTestFactory {

    public static final String TEST_CLIENT_ID = GoogleIdTokenVerifierTest.TEST_CLIENT_ID;

    private AuthTestFactory() {
    }

    public static String buildJwksJson(String kid, RSAPublicKey publicKey) throws Exception {
        return GoogleIdTokenVerifierTest.buildJwksJson(kid, publicKey);
    }

    public static String signJwt(
            PrivateKey privateKey,
            String kid,
            String email,
            String nonce,
            long iat,
            long exp
    ) throws Exception {
        return GoogleIdTokenVerifierTest.signJwt(
                privateKey,
                kid,
                "https://accounts.google.com",
                TEST_CLIENT_ID,
                email,
                true,
                "sub-" + email,
                nonce,
                iat,
                exp
        );
    }

    public static AuthSessionStore.SessionStorage createInMemorySessionStorage() {
        return new AuthSessionStore.SessionStorage() {
            private volatile VerifiedGoogleAccount stored;

            @Override
            public void save(VerifiedGoogleAccount account) {
                this.stored = account;
            }

            @Override
            public VerifiedGoogleAccount load() {
                return stored;
            }

            @Override
            public void clear() {
                this.stored = null;
            }
        };
    }

    public static AppAuthManager createAuthManager(
            AuthConfig config,
            LongSupplier clockMsSupplier,
            GitHubAuthRepository.ConnectivityChecker connectivityChecker,
            AuthSessionStore.SessionStorage sessionStorage,
            ExecutorService executor,
            java.util.function.Consumer<AuthCheckResult> accessBlocker
    ) {
        return new AppAuthManager(
                new GoogleIdTokenVerifier(config, clockMsSupplier::getAsLong),
                new GitHubAuthRepository(config, connectivityChecker),
                new AuthSessionStore(sessionStorage),
                () -> TEST_CLIENT_ID,
                executor,
                Runnable::run,
                accessBlocker::accept
        );
    }
}
