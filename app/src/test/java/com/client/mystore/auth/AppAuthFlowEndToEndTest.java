package com.client.mystore.auth;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * End-to-end deterministic JVM tests verifying Google Gmail ID token validation,
 * GitHub email authorization, returning users, revocation, expired sessions, offline behavior,
 * sign-out, account switching, and single-flight deduplication.
 */
public class AppAuthFlowEndToEndTest {

    private static final String CLIENT_ID = GoogleIdTokenVerifierTest.TEST_CLIENT_ID;
    private static final long BASE_TIME_SEC = 1_800_000_000L;

    private ServerSocket serverSocket;
    private ExecutorService serverExecutor;
    private volatile boolean running;

    private KeyPair rsaKeyPair;
    private KeyPair attackerKeyPair;
    private volatile String jwksJson;
    private volatile int githubHttpStatus = 200;
    private volatile String githubAllowedUsersBody = "";
    private volatile long githubDelayMs = 0L;

    private final AtomicInteger githubRequests = new AtomicInteger();
    private final AtomicLong clockMs = new AtomicLong(BASE_TIME_SEC * 1000L);
    private final AtomicBoolean online = new AtomicBoolean(true);

    private InMemorySessionStorage sessionStorage;
    private ExecutorService authExecutor;
    private AtomicReference<AuthCheckResult> blockedResult;
    private AtomicReference<CountDownLatch> blockLatch;
    private AppAuthManager authManager;

    @Before
    public void setUp() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        rsaKeyPair = kpg.generateKeyPair();
        attackerKeyPair = kpg.generateKeyPair();
        jwksJson = GoogleIdTokenVerifierTest.buildJwksJson("kid-1", (RSAPublicKey) rsaKeyPair.getPublic());

        githubAllowedUsersBody = "{\n"
                + "  \"users\": [\n"
                + "    {\"email\": \"user1@gmail.com\", \"allowed\": true},\n"
                + "    {\"email\": \"user2@gmail.com\", \"allowed\": false},\n"
                + "    {\"email\": \"admin2@gmail.com\", \"allowed\": true}\n"
                + "  ]\n"
                + "}";

        serverSocket = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        String baseUrl = "http://127.0.0.1:" + serverSocket.getLocalPort();
        running = true;
        serverExecutor = Executors.newCachedThreadPool();
        serverExecutor.execute(() -> {
            while (running && !serverSocket.isClosed()) {
                try {
                    Socket s = serverSocket.accept();
                    serverExecutor.execute(() -> handleHttp(s));
                } catch (IOException ignored) {
                    if (!running) break;
                }
            }
        });

        AuthConfig config = new AuthConfig(
                baseUrl + "/allowed-users.txt",
                baseUrl + "/certs",
                5_000,
                5_000
        );

        sessionStorage = new InMemorySessionStorage();
        authExecutor = Executors.newSingleThreadExecutor();
        blockedResult = new AtomicReference<>();
        blockLatch = new AtomicReference<>(new CountDownLatch(1));

        authManager = new AppAuthManager(
                new GoogleIdTokenVerifier(config, clockMs::get),
                new GitHubAuthRepository(config, online::get),
                new AuthSessionStore(sessionStorage),
                () -> CLIENT_ID,
                authExecutor,
                Runnable::run,
                res -> {
                    blockedResult.set(res);
                    blockLatch.get().countDown();
                }
        );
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
        if (authExecutor != null) {
            authExecutor.shutdownNow();
        }
    }

    @Test
    public void test1And2_firstTimeGoogleLoginWithAuthorizedGmail() throws Exception {
        // First launch: no stored session -> SIGN_IN_REQUIRED
        assertFalse(authManager.hasStoredSession());
        AuthCheckResult initial = verifyStoredSync();
        assertEquals(AuthCheckResult.Status.SIGN_IN_REQUIRED, initial.getStatus());
        assertFalse(authManager.isSessionAuthorized());

        // Interactive Google login with authorized email
        String idToken = createValidToken("user1@gmail.com", "nonce-1");
        AuthCheckResult loginResult = verifyNewTokenSync(idToken, "nonce-1");

        assertTrue(loginResult.isAuthorized());
        assertEquals(AuthCheckResult.Status.AUTHORIZED, loginResult.getStatus());
        assertEquals("user1@gmail.com", loginResult.getEmail());
        assertTrue(authManager.isSessionAuthorized());
        assertTrue(authManager.hasStoredSession());
    }

    @Test
    public void test3_unauthorizedGmailAccount() throws Exception {
        String idToken = createValidToken("user2@gmail.com", "nonce-2");
        AuthCheckResult result = verifyNewTokenSync(idToken, "nonce-2");

        assertFalse(result.isAuthorized());
        assertEquals(AuthCheckResult.Status.UNAUTHORIZED, result.getStatus());
        assertEquals("user2@gmail.com", result.getEmail());
        assertFalse(authManager.isSessionAuthorized());
    }

    @Test
    public void test4_emailMissingFromGitHub() throws Exception {
        String idToken = createValidToken("unregistered@gmail.com", "nonce-3");
        AuthCheckResult result = verifyNewTokenSync(idToken, "nonce-3");

        assertFalse(result.isAuthorized());
        assertEquals(AuthCheckResult.Status.NOT_APPROVED, result.getStatus());
        assertEquals("unregistered@gmail.com", result.getEmail());
        assertFalse(authManager.isSessionAuthorized());
    }

    @Test
    public void test5_accountRevokedAfterPreviousAuthorization() throws Exception {
        String idToken = createValidToken("user1@gmail.com", "nonce-4");
        assertTrue(verifyNewTokenSync(idToken, "nonce-4").isAuthorized());
        assertTrue(authManager.isSessionAuthorized());

        // Admin revokes user1@gmail.com on GitHub
        githubAllowedUsersBody = "{\"users\":[{\"email\":\"user1@gmail.com\",\"allowed\":false}]}";

        // Returning from background immediately detects revocation and blocks access
        blockLatch.set(new CountDownLatch(1));
        authManager.performBackgroundReturnVerification();
        assertTrue(blockLatch.get().await(5, TimeUnit.SECONDS));

        assertFalse(authManager.isSessionAuthorized());
        assertNotNull(blockedResult.get());
        assertEquals(AuthCheckResult.Status.UNAUTHORIZED, blockedResult.get().getStatus());

        // Going offline after revocation MUST NOT regain access
        online.set(false);
        int reqBeforeOffline = githubRequests.get();
        AuthCheckResult offlineAfterRevoke = verifyStoredSync();
        assertFalse(offlineAfterRevoke.isAuthorized());
        assertEquals(AuthCheckResult.Status.NO_INTERNET, offlineAfterRevoke.getStatus());
        assertFalse(authManager.isSessionAuthorized());
        assertEquals(reqBeforeOffline, githubRequests.get());
    }

    @Test
    public void test6_offlineLaunchAfterPriorAuthorizationAllowsSilentlyWithoutGitHubCall() throws Exception {
        // Authorize once while online
        String idToken = createValidToken("user1@gmail.com", "nonce-5");
        assertTrue(verifyNewTokenSync(idToken, "nonce-5").isAuthorized());

        // Simulate app restart while offline
        authManager.resetInMemoryAuthorization();
        online.set(false);
        int reqBefore = githubRequests.get();

        AuthCheckResult offlineResult = verifyStoredSync();
        assertTrue(offlineResult.isAuthorized());
        assertEquals(AuthCheckResult.Status.AUTHORIZED, offlineResult.getStatus());
        assertEquals("user1@gmail.com", offlineResult.getEmail());
        assertTrue(authManager.isSessionAuthorized());
        assertTrue(authManager.hasStoredSession());
        // Must NOT repeatedly call GitHub while offline
        assertEquals(reqBefore, githubRequests.get());
    }

    @Test
    public void test7_githubUnavailable_firstTimeBlocked_previouslyAuthorizedPreserved() throws Exception {
        // Part A: First-time login while GitHub returns 503 -> denied with GITHUB_UNAVAILABLE (not UNAUTHORIZED)
        githubHttpStatus = 503;
        String idToken = createValidToken("user1@gmail.com", "nonce-6");

        AuthCheckResult firstResult = verifyNewTokenSync(idToken, "nonce-6");
        assertFalse(firstResult.isAuthorized());
        assertEquals(AuthCheckResult.Status.GITHUB_UNAVAILABLE, firstResult.getStatus());
        assertFalse(authManager.isSessionAuthorized());

        // Part B: User authorizes when GitHub recovers, then relaunches during a later GitHub 503 outage
        githubHttpStatus = 200;
        assertTrue(verifyNewTokenSync(createValidToken("user1@gmail.com", "nonce-6b"), "nonce-6b").isAuthorized());

        authManager.resetInMemoryAuthorization();
        githubHttpStatus = 503;
        AuthCheckResult outageResult = verifyStoredSync();
        assertTrue(outageResult.isAuthorized());
        assertEquals(AuthCheckResult.Status.AUTHORIZED, outageResult.getStatus());
        assertTrue(authManager.isSessionAuthorized());
        assertTrue(authManager.hasStoredSession());
    }

    @Test
    public void test8_invalidGoogleAuthenticationIsRejectedAndNeverStored() throws Exception {
        String forgedToken = GoogleIdTokenVerifierTest.signJwt(
                attackerKeyPair.getPrivate(),
                "kid-1",
                "https://accounts.google.com",
                CLIENT_ID,
                "user1@gmail.com",
                true,
                "fake-sub",
                "nonce-7",
                BASE_TIME_SEC - 10,
                BASE_TIME_SEC + 3600
        );

        AuthCheckResult result = verifyNewTokenSync(forgedToken, "nonce-7");
        assertFalse(result.isAuthorized());
        assertEquals(AuthCheckResult.Status.INVALID_GOOGLE_TOKEN, result.getStatus());
        assertFalse(authManager.hasStoredSession());
        assertEquals(0, githubRequests.get());
    }

    @Test
    public void test9_returningUserWithValidSessionPassesSilently() throws Exception {
        String idToken = createValidToken("user1@gmail.com", "nonce-8");
        assertTrue(verifyNewTokenSync(idToken, "nonce-8").isAuthorized());

        // Simulate fresh app launch (in-memory flag cleared, encrypted session persisted)
        authManager.resetInMemoryAuthorization();
        assertTrue(authManager.hasStoredSession());

        AuthCheckResult relaunchResult = verifyStoredSync();
        assertTrue(relaunchResult.isAuthorized());
        assertEquals("user1@gmail.com", relaunchResult.getEmail());
        assertEquals(2, githubRequests.get());
        assertNull(blockedResult.get());
    }

    @Test
    public void test10_expiredIdTokenOnReturningUserStillVerifiesOnlineAndDetectsRevocation() throws Exception {
        String idToken = createValidToken("user1@gmail.com", "nonce-9");
        assertTrue(verifyNewTokenSync(idToken, "nonce-9").isAuthorized());

        // Advance clock by 2 hours past 1-hour ID token expiry
        clockMs.set((BASE_TIME_SEC + 7200) * 1000L);
        authManager.resetInMemoryAuthorization();

        // Still allowed on GitHub -> succeeds silently without forcing hourly re-login
        AuthCheckResult stillAllowed = verifyStoredSync();
        assertTrue(stillAllowed.isAuthorized());
        assertEquals(AuthCheckResult.Status.AUTHORIZED, stillAllowed.getStatus());
        assertTrue(authManager.isSessionAuthorized());

        // Admin revokes account -> fresh online check immediately blocks access
        githubAllowedUsersBody = "{\"users\":[{\"email\":\"user1@gmail.com\",\"allowed\":false}]}";
        authManager.resetInMemoryAuthorization();

        AuthCheckResult revoked = verifyStoredSync();
        assertFalse(revoked.isAuthorized());
        assertEquals(AuthCheckResult.Status.UNAUTHORIZED, revoked.getStatus());
        assertFalse(authManager.isSessionAuthorized());
    }

    @Test
    public void test11_manualRetryRequiresInternetAndRechecksGitHubFresh() throws Exception {
        // Initial sign-in with revoked/unauthorized account
        AuthCheckResult initial = verifyNewTokenSync(createValidToken("user2@gmail.com", "n-retry"), "n-retry");
        assertEquals(AuthCheckResult.Status.UNAUTHORIZED, initial.getStatus());

        // Manual retry while offline -> NO_INTERNET, 0 GitHub requests
        online.set(false);
        int reqBefore = githubRequests.get();
        AuthCheckResult offlineRetry = verifyManualRetrySync();
        assertFalse(offlineRetry.isAuthorized());
        assertEquals(AuthCheckResult.Status.NO_INTERNET, offlineRetry.getStatus());
        assertEquals(reqBefore, githubRequests.get());

        // Internet returns & admin approves user2@gmail.com -> manual retry grants access
        online.set(true);
        githubAllowedUsersBody = "{\"users\":[{\"email\":\"user2@gmail.com\",\"allowed\":true}]}";
        AuthCheckResult onlineRetry = verifyManualRetrySync();
        assertTrue(onlineRetry.isAuthorized());
        assertEquals(AuthCheckResult.Status.AUTHORIZED, onlineRetry.getStatus());
        assertTrue(authManager.isSessionAuthorized());
        assertEquals(reqBefore + 1, githubRequests.get());
    }

    @Test
    public void test12_signOutAndSignInWithAnotherGmailAccount() throws Exception {
        // Sign in as user1@gmail.com
        assertTrue(verifyNewTokenSync(createValidToken("user1@gmail.com", "n1"), "n1").isAuthorized());
        assertEquals("user1@gmail.com", authManager.getSignedInEmail());

        // Sign out
        authManager.signOutForTest();
        assertFalse(authManager.isSessionAuthorized());
        assertFalse(authManager.hasStoredSession());
        assertEquals("", authManager.getSignedInEmail());
        assertEquals(AuthCheckResult.Status.SIGN_IN_REQUIRED, verifyStoredSync().getStatus());

        // Sign in with another authorized Gmail account
        AuthCheckResult secondLogin = verifyNewTokenSync(createValidToken("admin2@gmail.com", "n2"), "n2");
        assertTrue(secondLogin.isAuthorized());
        assertEquals("admin2@gmail.com", authManager.getSignedInEmail());
    }

    @Test
    public void singleFlight_coalescesConcurrentStoredSessionChecks() throws Exception {
        assertTrue(verifyNewTokenSync(createValidToken("user1@gmail.com", "n-sf"), "n-sf").isAuthorized());
        githubRequests.set(0);
        githubDelayMs = 150L;

        CountDownLatch latch = new CountDownLatch(3);
        AtomicInteger authorized = new AtomicInteger();

        for (int i = 0; i < 3; i++) {
            authManager.verifyStoredSession(res -> {
                if (res.isAuthorized()) authorized.incrementAndGet();
                latch.countDown();
            });
        }

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertEquals(3, authorized.get());
        assertEquals(1, githubRequests.get());
    }

    private String createValidToken(String email, String nonce) throws Exception {
        return GoogleIdTokenVerifierTest.signJwt(
                rsaKeyPair.getPrivate(),
                "kid-1",
                "https://accounts.google.com",
                CLIENT_ID,
                email,
                true,
                "sub-" + email,
                nonce,
                BASE_TIME_SEC - 10,
                BASE_TIME_SEC + 3600
        );
    }

    private AuthCheckResult verifyNewTokenSync(String token, String nonce) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<AuthCheckResult> ref = new AtomicReference<>();
        authManager.verifyNewGoogleIdToken(token, nonce, res -> {
            ref.set(res);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        return ref.get();
    }

    private AuthCheckResult verifyStoredSync() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<AuthCheckResult> ref = new AtomicReference<>();
        authManager.verifyStoredSession(res -> {
            ref.set(res);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        return ref.get();
    }

    private AuthCheckResult verifyManualRetrySync() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<AuthCheckResult> ref = new AtomicReference<>();
        authManager.verifyStoredSessionForManualRetry(res -> {
            ref.set(res);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        return ref.get();
    }

    private void handleHttp(Socket client) {
        try (Socket s = client;
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = s.getOutputStream()) {

            String requestLine = reader.readLine();
            if (requestLine == null || requestLine.isEmpty()) return;
            String[] parts = requestLine.split(" ");
            String rawTarget = parts.length > 1 ? parts[1] : "/";
            int qIdx = rawTarget.indexOf('?');
            String path = qIdx >= 0 ? rawTarget.substring(0, qIdx) : rawTarget;

            String headerLine;
            while ((headerLine = reader.readLine()) != null && !headerLine.isEmpty()) {
                // drain headers
            }

            int status;
            String body;
            if ("/certs".equals(path)) {
                status = 200;
                body = jwksJson;
            } else if ("/allowed-users.txt".equals(path)) {
                githubRequests.incrementAndGet();
                if (githubDelayMs > 0) {
                    try {
                        Thread.sleep(githubDelayMs);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
                status = githubHttpStatus;
                body = githubAllowedUsersBody;
            } else {
                status = 404;
                body = "Not Found";
            }

            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            String headers = "HTTP/1.1 " + status + " OK\r\n"
                    + "Content-Type: application/json; charset=utf-8\r\n"
                    + "Content-Length: " + bytes.length + "\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(headers.getBytes(StandardCharsets.US_ASCII));
            out.write(bytes);
            out.flush();
        } catch (IOException ignored) {
        }
    }

    private static final class InMemorySessionStorage implements AuthSessionStore.SessionStorage {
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
    }
}
