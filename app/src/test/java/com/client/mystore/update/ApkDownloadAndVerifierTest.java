package com.client.mystore.update;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Deterministic JVM tests for {@link ApkDownloadManager} and {@link ApkVerifier} covering:
 * offline click, full download with progress, interrupted download + retry, insufficient storage,
 * untrusted redirects, SHA-256 mismatch, invalid APK, package name mismatch, versionCode too low,
 * signing certificate mismatch, and valid signing match / key rotation.
 */
public class ApkDownloadAndVerifierTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private ServerSocket serverSocket;
    private ExecutorService serverExecutor;
    private ExecutorService downloadExecutor;
    private volatile boolean running;

    private String baseUrl;
    private byte[] apkPayload;
    private String apkPayloadSha256;
    private volatile boolean truncateResponse = false;
    private volatile String redirectTarget = null;
    private final AtomicInteger downloadRequests = new AtomicInteger();
    private final AtomicBoolean online = new AtomicBoolean(true);
    private final AtomicLong availableSpaceBytes = new AtomicLong(500L * 1024L * 1024L);

    private File updatesDir;
    private UpdateConfig testConfig;
    private ApkDownloadManager downloadManager;

    @Before
    public void setUp() throws Exception {
        apkPayload = new byte[64 * 1024];
        for (int i = 0; i < apkPayload.length; i++) {
            apkPayload[i] = (byte) (i * 31 + 7);
        }
        apkPayloadSha256 = ApkVerifier.computeBytesSha256(apkPayload);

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

        updatesDir = tempFolder.newFolder("updates");
        downloadExecutor = Executors.newSingleThreadExecutor();
        testConfig = UpdateConfig.forTest("", baseUrl + "/versions.json", 5_000, 5_000, true);
        downloadManager = new ApkDownloadManager(
                testConfig,
                updatesDir,
                online::get,
                dir -> availableSpaceBytes.get(),
                downloadExecutor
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
        if (downloadExecutor != null) {
            downloadExecutor.shutdownNow();
        }
    }

    @Test
    public void test8_pressUpdateWithoutInternetReturnsNoInternet() {
        online.set(false);
        ApkDownloadManager.DownloadResult result =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);

        assertFalse(result.isSuccess());
        assertEquals(ApkDownloadManager.Status.NO_INTERNET, result.getStatus());
        assertEquals(0, downloadRequests.get());
    }

    @Test
    public void test9_downloadSucceedsWithRealProgressAndValidChecksum() throws Exception {
        List<Integer> percents = new ArrayList<>();
        ApkDownloadManager.DownloadResult result = downloadManager.downloadApkSync(
                baseUrl + "/MyStore.apk",
                15L,
                (downloaded, total, percent) -> percents.add(percent)
        );

        assertTrue(result.isSuccess());
        assertNotNull(result.getApkFile());
        assertTrue(result.getApkFile().exists());
        assertEquals(apkPayload.length, result.getApkFile().length());
        assertEquals(apkPayloadSha256, ApkVerifier.computeFileSha256(result.getApkFile()));
        assertFalse(percents.isEmpty());
        assertEquals(Integer.valueOf(100), percents.get(percents.size() - 1));
    }

    @Test
    public void test10_downloadInterruptedCleansUpAndRetrySucceeds() {
        truncateResponse = true;
        ApkDownloadManager.DownloadResult interrupted =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);

        assertFalse(interrupted.isSuccess());
        assertEquals(ApkDownloadManager.Status.DOWNLOAD_INTERRUPTED, interrupted.getStatus());
        File[] leftovers = updatesDir.listFiles();
        assertTrue(leftovers == null || leftovers.length == 0);

        // Retry after connection stabilizes
        truncateResponse = false;
        ApkDownloadManager.DownloadResult retry =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);
        assertTrue(retry.isSuccess());
        assertNotNull(retry.getApkFile());
        assertEquals(apkPayload.length, retry.getApkFile().length());
    }

    @Test
    public void download_insufficientStorageIsRejected() {
        availableSpaceBytes.set(1024L); // way below 25 MB margin
        ApkDownloadManager.DownloadResult result =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);

        assertFalse(result.isSuccess());
        assertEquals(ApkDownloadManager.Status.INSUFFICIENT_STORAGE, result.getStatus());
    }

    @Test
    public void download_untrustedExternalRedirectIsBlocked() {
        redirectTarget = "https://malicious.example.com/fake.apk";
        ApkDownloadManager.DownloadResult result =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);

        assertFalse(result.isSuccess());
        assertEquals(ApkDownloadManager.Status.INVALID_URL, result.getStatus());
    }

    @Test
    public void test11_sha256MismatchIsRejected() {
        ApkDownloadManager.DownloadResult dl =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);
        assertTrue(dl.isSuccess());

        ApkVerifier verifier = new ApkVerifier(fakeInspector(
                "com.client.mystore", 1L, "cert-a",
                "com.client.mystore", 15L, "cert-a"
        ));

        String wrongSha = "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff";
        ApkVerifier.VerificationResult res = verifier.verify(dl.getApkFile(), wrongSha, 15L);

        assertFalse(res.isValid());
        assertEquals(ApkVerifier.Status.CHECKSUM_MISMATCH, res.getStatus());
    }

    @Test
    public void test12_packageNameMismatchIsRejected() {
        ApkDownloadManager.DownloadResult dl =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);
        assertTrue(dl.isSuccess());

        ApkVerifier verifier = new ApkVerifier(fakeInspector(
                "com.client.mystore", 1L, "cert-a",
                "com.attacker.otherapp", 15L, "cert-a"
        ));

        ApkVerifier.VerificationResult res = verifier.verify(dl.getApkFile(), apkPayloadSha256, 15L);

        assertFalse(res.isValid());
        assertEquals(ApkVerifier.Status.PACKAGE_NAME_MISMATCH, res.getStatus());
    }

    @Test
    public void test13_signingCertificateMismatchIsRejected() {
        ApkDownloadManager.DownloadResult dl =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);
        assertTrue(dl.isSuccess());

        ApkVerifier verifier = new ApkVerifier(fakeInspector(
                "com.client.mystore", 1L, "cert-installed-legit",
                "com.client.mystore", 15L, "cert-attacker-forged"
        ));

        ApkVerifier.VerificationResult res = verifier.verify(dl.getApkFile(), apkPayloadSha256, 15L);

        assertFalse(res.isValid());
        assertEquals(ApkVerifier.Status.SIGNATURE_MISMATCH, res.getStatus());
    }

    @Test
    public void verifier_rejectsVersionCodeLowerThanRequiredAndCorruptApk() {
        ApkDownloadManager.DownloadResult dl =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);
        assertTrue(dl.isSuccess());

        ApkVerifier lowVersionVerifier = new ApkVerifier(fakeInspector(
                "com.client.mystore", 1L, "cert-a",
                "com.client.mystore", 14L, "cert-a"
        ));
        assertEquals(ApkVerifier.Status.VERSION_CODE_TOO_LOW,
                lowVersionVerifier.verify(dl.getApkFile(), apkPayloadSha256, 15L).getStatus());

        ApkVerifier corruptVerifier = new ApkVerifier(new ApkVerifier.ApkInspector() {
            @Override
            public ApkVerifier.ApkMetadata inspectInstalledApp() {
                return new ApkVerifier.ApkMetadata("com.client.mystore", 1L,
                        Collections.singleton("cert-a"), Collections.singleton("cert-a"));
            }

            @Override
            public ApkVerifier.ApkMetadata inspectApkFile(File apkFile) {
                return null;
            }
        });
        assertEquals(ApkVerifier.Status.INVALID_APK,
                corruptVerifier.verify(dl.getApkFile(), apkPayloadSha256, 15L).getStatus());
    }

    @Test
    public void verifier_acceptsValidApkAndCompatibleKeyRotationLineage() {
        ApkDownloadManager.DownloadResult dl =
                downloadManager.downloadApkSync(baseUrl + "/MyStore.apk", 15L, null);
        assertTrue(dl.isSuccess());

        // Exact signer match
        ApkVerifier exactVerifier = new ApkVerifier(fakeInspector(
                "com.client.mystore", 1L, "cert-a",
                "com.client.mystore", 15L, "cert-a"
        ));
        assertTrue(exactVerifier.verify(dl.getApkFile(), apkPayloadSha256, 15L).isValid());

        // v3 key rotation lineage: installed cert-a appears in downloaded APK's signing history
        ApkVerifier rotatedVerifier = new ApkVerifier(new ApkVerifier.ApkInspector() {
            @Override
            public ApkVerifier.ApkMetadata inspectInstalledApp() {
                return new ApkVerifier.ApkMetadata("com.client.mystore", 1L,
                        Collections.singleton("cert-a"), Collections.singleton("cert-a"));
            }

            @Override
            public ApkVerifier.ApkMetadata inspectApkFile(File apkFile) {
                return new ApkVerifier.ApkMetadata("com.client.mystore", 15L,
                        Collections.singleton("cert-b"),
                        new HashSet<>(Arrays.asList("cert-a", "cert-b")));
            }
        });
        assertTrue(rotatedVerifier.verify(dl.getApkFile(), apkPayloadSha256, 15L).isValid());
    }

    private static ApkVerifier.ApkInspector fakeInspector(
            String installedPkg, long installedCode, String installedCert,
            String downloadedPkg, long downloadedCode, String downloadedCert
    ) {
        return new ApkVerifier.ApkInspector() {
            @Override
            public ApkVerifier.ApkMetadata inspectInstalledApp() {
                return new ApkVerifier.ApkMetadata(
                        installedPkg,
                        installedCode,
                        Collections.singleton(installedCert),
                        Collections.singleton(installedCert)
                );
            }

            @Override
            public ApkVerifier.ApkMetadata inspectApkFile(File apkFile) {
                return new ApkVerifier.ApkMetadata(
                        downloadedPkg,
                        downloadedCode,
                        Collections.singleton(downloadedCert),
                        Collections.singleton(downloadedCert)
                );
            }
        };
    }

    private void handleHttp(Socket client) {
        try (Socket s = client;
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = s.getOutputStream()) {

            String requestLine = reader.readLine();
            if (requestLine == null || requestLine.isEmpty()) return;
            String headerLine;
            while ((headerLine = reader.readLine()) != null && !headerLine.isEmpty()) {
                // drain
            }

            downloadRequests.incrementAndGet();

            if (redirectTarget != null) {
                String resp = "HTTP/1.1 302 Found\r\n"
                        + "Location: " + redirectTarget + "\r\n"
                        + "Content-Length: 0\r\n"
                        + "Connection: close\r\n\r\n";
                out.write(resp.getBytes(StandardCharsets.US_ASCII));
                out.flush();
                return;
            }

            String headers = "HTTP/1.1 200 OK\r\n"
                    + "Content-Type: application/vnd.android.package-archive\r\n"
                    + "Content-Length: " + apkPayload.length + "\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(headers.getBytes(StandardCharsets.US_ASCII));
            if (truncateResponse) {
                out.write(apkPayload, 0, apkPayload.length / 3);
                out.flush();
                return;
            }
            out.write(apkPayload);
            out.flush();
        } catch (IOException ignored) {
        }
    }
}
