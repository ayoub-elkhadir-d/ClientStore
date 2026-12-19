package com.client.mystore.update;

import androidx.annotation.NonNull;

import com.client.mystore.auth.AppAuthManager;
import com.client.mystore.auth.AuthCheckResult;
import com.client.mystore.auth.AuthConfig;
import com.client.mystore.auth.AuthSessionStore;
import com.client.mystore.auth.AuthTestFactory;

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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
import static org.junit.Assert.assertTrue;

/**
 * End-to-end deterministic JVM tests for {@link AppLaunchCoordinator}, {@link UpdateManager},
 * {@link UpdatePreferences}, and {@link GitHubUpdateRepository} integrated with {@link AppAuthManager}.
 *
 * <p>Covers launch ordering (Google Auth -> GitHub Auth -> GitHub Update -> App Access),
 * versionCode comparisons, persistent SharedPreferences survival across process/phone restart,
 * offline mandatory update enforcement, highest-version invariant, post-upgrade clearing & temp cleanup,
 * GitHub 503 resilience, unauthorized blocking before update check, and background return enforcement.</p>
 */
public class UpdateFlowAndLaunchCoordinatorEndToEndTest {

    private static final long BASE_TIME_SEC = 1_800_000_000L;
    private static final String VALID_SHA256 =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    private ServerSocket serverSocket;
    private ExecutorService serverExecutor;
    private volatile boolean running;

    private KeyPair rsaKeyPair;
    private String jwksJson;
    private String baseUrl;

    private volatile int allowedUsersHttpStatus = 200;
    private volatile String allowedUsersBody;
    private volatile int versionsHttpStatus = 200;
    private volatile String versionsBody;

    private final List<String> requestOrder = Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger versionsRequests = new AtomicInteger();
    private final AtomicInteger allowedUsersRequests = new AtomicInteger();
    private final AtomicInteger tempCleanupCalls = new AtomicInteger();

    private final AtomicLong clockMs = new AtomicLong(BASE_TIME_SEC * 1000L);
    private final AtomicBoolean online = new AtomicBoolean(true);
    private final AtomicLong installedVersionCode = new AtomicLong(1L);
    private final AtomicReference<String> installedVersionName = new AtomicReference<>("1.0");

    private AuthSessionStore.SessionStorage sessionStorage;
    private InMemoryUpdateStorage updateStorage;
    private ExecutorService authExecutor;
    private ExecutorService updateExecutor;

    private AtomicReference<AuthCheckResult> backgroundAuthBlock;
    private AtomicReference<UpdateCheckResult> backgroundUpdateBlock;
    private AtomicReference<CountDownLatch> backgroundBlockLatch;

    private AppAuthManager authManager;
    private UpdateManager updateManager;
    private AppLaunchCoordinator coordinator;

    @Before
    public void setUp() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        rsaKeyPair = kpg.generateKeyPair();
        jwksJson = AuthTestFactory.buildJwksJson("kid-1", (RSAPublicKey) rsaKeyPair.getPublic());

        allowedUsersBody = "{\"users\":["
                + "{\"email\":\"authorized@gmail.com\",\"allowed\":true},"
                + "{\"email\":\"revoked@gmail.com\",\"allowed\":false}"
                + "]}";

        serverSocket = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        baseUrl = "http://127.0.0.1:" + serverSocket.getLocalPort();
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

        versionsBody = buildVersionsJson(1L, "1.0", baseUrl + "/releases/MyStore-1.0.apk", "Initial");

        sessionStorage = AuthTestFactory.createInMemorySessionStorage();
        updateStorage = new InMemoryUpdateStorage();
        authExecutor = Executors.newSingleThreadExecutor();
        updateExecutor = Executors.newSingleThreadExecutor();
        backgroundAuthBlock = new AtomicReference<>();
        backgroundUpdateBlock = new AtomicReference<>();
        backgroundBlockLatch = new AtomicReference<>(new CountDownLatch(1));

        rebuildProcessComponents();
    }

    private void rebuildProcessComponents() {
        AuthConfig authConfig = new AuthConfig(
                baseUrl + "/allowed-users.txt",
                baseUrl + "/certs",
                5_000,
                5_000
        );
        UpdateConfig updateConfig = UpdateConfig.forTest(
                baseUrl + "/versions.json",
                baseUrl + "/versions-raw.json",
                5_000,
                5_000,
                true
        );

        authManager = AuthTestFactory.createAuthManager(
                authConfig,
                clockMs::get,
                online::get,
                sessionStorage,
                authExecutor,
                res -> {
                    backgroundAuthBlock.set(res);
                    backgroundBlockLatch.get().countDown();
                }
        );

        updateManager = new UpdateManager(
                updateConfig,
                new UpdatePreferences(updateStorage),
                new GitHubUpdateRepository(updateConfig, online::get),
                new UpdateManager.InstalledAppInfoProvider() {
                    @Override
                    public long getInstalledVersionCode() {
                        return installedVersionCode.get();
                    }

                    @NonNull
                    @Override
                    public String getInstalledVersionName() {
                        return installedVersionName.get();
                    }

                    @NonNull
                    @Override
                    public String getPackageName() {
                        return "com.client.mystore";
                    }
                },
                tempCleanupCalls::incrementAndGet,
                updateExecutor,
                Runnable::run
        );

        coordinator = new AppLaunchCoordinator(
                authManager,
                updateManager,
                new AppLaunchCoordinator.NavigationBlocker() {
                    @Override
                    public void blockToAuth(@NonNull AuthCheckResult result) {
                        backgroundAuthBlock.set(result);
                        backgroundBlockLatch.get().countDown();
                    }

                    @Override
                    public void blockToMandatoryUpdate(@NonNull UpdateCheckResult result) {
                        backgroundUpdateBlock.set(result);
                        backgroundBlockLatch.get().countDown();
                    }
                }
        );
    }

    @After
    public void tearDown() throws IOException {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }
        if (serverExecutor != null) serverExecutor.shutdownNow();
        if (authExecutor != null) authExecutor.shutdownNow();
        if (updateExecutor != null) updateExecutor.shutdownNow();
    }

    @Test
    public void test1_currentVersionEqualsLatestVersionCodeAllowsNormalAccess() throws Exception {
        installedVersionCode.set(15L);
        installedVersionName.set("1.5.0");
        versionsBody = buildVersionsJson(15L, "1.5.0", baseUrl + "/releases/MyStore-1.5.apk", "Up to date");

        AppLaunchCoordinator.LaunchOutcome outcome = signInAndCheckSync("authorized@gmail.com", "n1");

        assertEquals(AppLaunchCoordinator.OutcomeType.PROCEED_TO_APP, outcome.getType());
        assertTrue(coordinator.isLaunchGatePassed());
        assertFalse(updateManager.isMandatoryUpdatePending());
        assertFalse(updateStorage.load().isUpdateRequiredFlag());
    }

    @Test
    public void test2_3_4_5_6_19_newerVersionDetectedPersistedSurvivesRestartOfflineAndReboot() throws Exception {
        installedVersionCode.set(1L);
        installedVersionName.set("1.0");
        versionsBody = buildVersionsJson(15L, "1.5.0", baseUrl + "/releases/MyStore-1.5.apk", "Security & speed");
        requestOrder.clear();

        // Test 2, 3, 19: Authorized user + newer version on GitHub -> strict ordering Auth -> Update -> persisted!
        AppLaunchCoordinator.LaunchOutcome firstLaunch = signInAndCheckSync("authorized@gmail.com", "n2");

        assertEquals(AppLaunchCoordinator.OutcomeType.UPDATE_REQUIRED, firstLaunch.getType());
        assertFalse(coordinator.isLaunchGatePassed());
        assertNotNull(firstLaunch.getUpdateResult());
        assertEquals(15L, firstLaunch.getUpdateResult().getRequiredVersionCode());

        // Verify strict ordering: allowed-users.txt BEFORE versions.json
        int authIdx = requestOrder.indexOf("/allowed-users.txt");
        int updIdx = requestOrder.indexOf("/versions.json");
        assertTrue("Expected /allowed-users.txt before /versions.json, order=" + requestOrder,
                authIdx >= 0 && updIdx > authIdx);

        // Verify persistence in SharedPreferences
        UpdatePreferences.StoredUpdateState persisted = updateStorage.load();
        assertTrue(persisted.isUpdateRequiredFlag());
        assertEquals(15L, persisted.getRequiredVersionCode());
        assertEquals("1.5.0", persisted.getRequiredVersionName());
        assertEquals(baseUrl + "/releases/MyStore-1.5.apk", persisted.getRequiredApkUrl());
        assertEquals(VALID_SHA256, persisted.getRequiredApkSha256());

        // Test 4: Close & reopen app (fresh process instances sharing persistent storage)
        rebuildProcessComponents();
        AppLaunchCoordinator.LaunchOutcome reopenedOnline = evaluateLaunchSync();
        assertEquals(AppLaunchCoordinator.OutcomeType.UPDATE_REQUIRED, reopenedOnline.getType());
        assertFalse(coordinator.isLaunchGatePassed());

        // Test 5 & 6: Disable internet & simulate phone reboot -> MUST remain blocked, never clear state!
        online.set(false);
        rebuildProcessComponents();
        int versionsCallsBeforeOffline = versionsRequests.get();

        AppLaunchCoordinator.LaunchOutcome offlineAfterReboot = evaluateLaunchSync();
        assertEquals(AppLaunchCoordinator.OutcomeType.UPDATE_REQUIRED, offlineAfterReboot.getType());
        assertNotNull(offlineAfterReboot.getUpdateResult());
        assertTrue(offlineAfterReboot.getUpdateResult().isOffline());
        assertEquals(15L, offlineAfterReboot.getUpdateResult().getRequiredVersionCode());
        assertFalse(coordinator.isLaunchGatePassed());
        assertTrue(updateStorage.load().isUpdateRequiredFlag());
        assertEquals(versionsCallsBeforeOffline, versionsRequests.get());
    }

    @Test
    public void test_highestRequiredVersionNeverDecreasesOnOlderRemoteResponse() throws Exception {
        installedVersionCode.set(1L);
        versionsBody = buildVersionsJson(15L, "1.5.0", baseUrl + "/releases/MyStore-1.5.apk", "v15");
        assertEquals(AppLaunchCoordinator.OutcomeType.UPDATE_REQUIRED,
                signInAndCheckSync("authorized@gmail.com", "n-hi").getType());
        assertEquals(15L, updateStorage.load().getRequiredVersionCode());

        // Remote later responds with older version 10 (or even 1) -> highest required version 15 MUST remain!
        versionsBody = buildVersionsJson(10L, "1.0.10", baseUrl + "/releases/MyStore-1.0.10.apk", "rollback");
        rebuildProcessComponents();
        AppLaunchCoordinator.LaunchOutcome nextLaunch = evaluateLaunchSync();

        assertEquals(AppLaunchCoordinator.OutcomeType.UPDATE_REQUIRED, nextLaunch.getType());
        assertEquals(15L, updateStorage.load().getRequiredVersionCode());
        assertEquals("1.5.0", updateStorage.load().getRequiredVersionName());
    }

    @Test
    public void test14_15_16_stateStaysBlockedUntilNewVersionActuallyLaunchesThenClearsAndCleansTemp() throws Exception {
        installedVersionCode.set(1L);
        versionsBody = buildVersionsJson(15L, "1.5.0", baseUrl + "/releases/MyStore-1.5.apk", "v15");
        assertEquals(AppLaunchCoordinator.OutcomeType.UPDATE_REQUIRED,
                signInAndCheckSync("authorized@gmail.com", "n-upg").getType());
        assertEquals(0, tempCleanupCalls.get());

        // Test 14: User cancels installation -> installed version is still 1 -> relaunch stays blocked!
        rebuildProcessComponents();
        assertEquals(AppLaunchCoordinator.OutcomeType.UPDATE_REQUIRED, evaluateLaunchSync().getType());
        assertTrue(updateStorage.load().isUpdateRequiredFlag());
        assertEquals(0, tempCleanupCalls.get());

        // Test 15 & 16: New APK version 15 actually installs and launches -> state cleared + temp APKs cleaned!
        installedVersionCode.set(15L);
        installedVersionName.set("1.5.0");
        rebuildProcessComponents();
        AppLaunchCoordinator.LaunchOutcome upgradedLaunch = evaluateLaunchSync();

        assertEquals(AppLaunchCoordinator.OutcomeType.PROCEED_TO_APP, upgradedLaunch.getType());
        assertTrue(coordinator.isLaunchGatePassed());
        assertFalse(updateStorage.load().isUpdateRequiredFlag());
        assertEquals(0L, updateStorage.load().getRequiredVersionCode());
        assertEquals(1, tempCleanupCalls.get());
    }

    @Test
    public void test17_githubTemporarilyUnavailable_doesNotClearPendingAndAllowsWhenNonePending() throws Exception {
        // Case A: No pending update + GitHub versions.json returns 503 -> authorized user still enters app
        installedVersionCode.set(1L);
        versionsHttpStatus = 503;
        AppLaunchCoordinator.LaunchOutcome noPendingOutage = signInAndCheckSync("authorized@gmail.com", "n-503a");
        assertEquals(AppLaunchCoordinator.OutcomeType.PROCEED_TO_APP, noPendingOutage.getType());

        // Case B: Update detected while GitHub is healthy, then GitHub returns 503 -> MUST stay blocked!
        versionsHttpStatus = 200;
        versionsBody = buildVersionsJson(15L, "1.5.0", baseUrl + "/releases/MyStore-1.5.apk", "v15");
        rebuildProcessComponents();
        assertEquals(AppLaunchCoordinator.OutcomeType.UPDATE_REQUIRED, evaluateLaunchSync().getType());

        versionsHttpStatus = 503;
        rebuildProcessComponents();
        AppLaunchCoordinator.LaunchOutcome pendingOutage = evaluateLaunchSync();
        assertEquals(AppLaunchCoordinator.OutcomeType.UPDATE_REQUIRED, pendingOutage.getType());
        assertTrue(updateStorage.load().isUpdateRequiredFlag());
        assertEquals(15L, updateStorage.load().getRequiredVersionCode());
    }

    @Test
    public void test18_unauthorizedUserIsBlockedBeforeUpdateCheckExecutes() throws Exception {
        installedVersionCode.set(1L);
        versionsBody = buildVersionsJson(15L, "1.5.0", baseUrl + "/releases/MyStore-1.5.apk", "v15");
        versionsRequests.set(0);

        AppLaunchCoordinator.LaunchOutcome outcome = signInAndCheckSync("revoked@gmail.com", "n-unauth");

        assertEquals(AppLaunchCoordinator.OutcomeType.AUTH_BLOCKED, outcome.getType());
        assertNotNull(outcome.getAuthResult());
        assertEquals(AuthCheckResult.Status.UNAUTHORIZED, outcome.getAuthResult().getStatus());
        assertFalse(coordinator.isLaunchGatePassed());
        // Must NOT call versions.json when account authorization failed!
        assertEquals(0, versionsRequests.get());
        assertFalse(updateStorage.load().isUpdateRequiredFlag());
    }

    @Test
    public void offlineAuthorizedUserWithoutPendingUpdateProceedsSilently() throws Exception {
        installedVersionCode.set(15L);
        versionsBody = buildVersionsJson(15L, "1.5.0", baseUrl + "/releases/MyStore-1.5.apk", "v15");
        assertEquals(AppLaunchCoordinator.OutcomeType.PROCEED_TO_APP,
                signInAndCheckSync("authorized@gmail.com", "n-off").getType());

        // Go offline and restart app -> no pending update, previously authorized -> PROCEED_TO_APP (0 calls)
        online.set(false);
        int authBefore = allowedUsersRequests.get();
        int verBefore = versionsRequests.get();
        rebuildProcessComponents();

        AppLaunchCoordinator.LaunchOutcome offlineLaunch = evaluateLaunchSync();
        assertEquals(AppLaunchCoordinator.OutcomeType.PROCEED_TO_APP, offlineLaunch.getType());
        assertTrue(coordinator.isLaunchGatePassed());
        assertEquals(authBefore, allowedUsersRequests.get());
        assertEquals(verBefore, versionsRequests.get());
    }

    @Test
    public void backgroundReturn_enforcesNewMandatoryUpdateImmediately() throws Exception {
        installedVersionCode.set(1L);
        versionsBody = buildVersionsJson(1L, "1.0", baseUrl + "/releases/MyStore-1.0.apk", "v1");
        assertEquals(AppLaunchCoordinator.OutcomeType.PROCEED_TO_APP,
                signInAndCheckSync("authorized@gmail.com", "n-bg").getType());

        // Admin publishes v15 while user is in background
        versionsBody = buildVersionsJson(15L, "1.5.0", baseUrl + "/releases/MyStore-1.5.apk", "Urgent fix");
        backgroundBlockLatch.set(new CountDownLatch(1));

        coordinator.performBackgroundReturnVerification();
        assertTrue(backgroundBlockLatch.get().await(5, TimeUnit.SECONDS));

        assertNotNull(backgroundUpdateBlock.get());
        assertTrue(backgroundUpdateBlock.get().isUpdateRequired());
        assertEquals(15L, backgroundUpdateBlock.get().getRequiredVersionCode());
        assertFalse(coordinator.isLaunchGatePassed());
    }

    private AppLaunchCoordinator.LaunchOutcome signInAndCheckSync(String email, String nonce) throws Exception {
        String idToken = AuthTestFactory.signJwt(
                rsaKeyPair.getPrivate(),
                "kid-1",
                email,
                nonce,
                BASE_TIME_SEC - 10,
                BASE_TIME_SEC + 3600
        );
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<AppLaunchCoordinator.LaunchOutcome> ref = new AtomicReference<>();
        coordinator.verifyNewGoogleIdTokenAndCheckUpdate(idToken, nonce, outcome -> {
            ref.set(outcome);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        return ref.get();
    }

    private AppLaunchCoordinator.LaunchOutcome evaluateLaunchSync() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<AppLaunchCoordinator.LaunchOutcome> ref = new AtomicReference<>();
        coordinator.evaluateLaunch(outcome -> {
            ref.set(outcome);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        return ref.get();
    }

    private static String buildVersionsJson(long versionCode, String versionName, String apkUrl, String notes) {
        return "{\n"
                + "  \"latestVersionCode\": " + versionCode + ",\n"
                + "  \"latestVersionName\": \"" + versionName + "\",\n"
                + "  \"apkUrl\": \"" + apkUrl + "\",\n"
                + "  \"releaseNotes\": \"" + notes + "\",\n"
                + "  \"sha256\": \"" + VALID_SHA256 + "\"\n"
                + "}";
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
                // drain
            }

            requestOrder.add(path);

            int status;
            String body;
            if ("/certs".equals(path)) {
                status = 200;
                body = jwksJson;
            } else if ("/allowed-users.txt".equals(path)) {
                allowedUsersRequests.incrementAndGet();
                status = allowedUsersHttpStatus;
                body = allowedUsersBody;
            } else if ("/versions.json".equals(path) || "/versions-raw.json".equals(path)) {
                versionsRequests.incrementAndGet();
                status = versionsHttpStatus;
                body = versionsBody;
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

    private static final class InMemoryUpdateStorage implements UpdatePreferences.Storage {
        private volatile UpdatePreferences.StoredUpdateState state =
                new UpdatePreferences.StoredUpdateState(false, 0L, "", "", "", "");

        @NonNull
        @Override
        public UpdatePreferences.StoredUpdateState load() {
            return state;
        }

        @Override
        public void save(@NonNull UpdatePreferences.StoredUpdateState newState) {
            this.state = newState;
        }

        @Override
        public void clear() {
            this.state = new UpdatePreferences.StoredUpdateState(false, 0L, "", "", "", "");
        }
    }
}
