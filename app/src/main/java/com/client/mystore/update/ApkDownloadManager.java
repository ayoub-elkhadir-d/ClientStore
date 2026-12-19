package com.client.mystore.update;

import android.content.Context;
import android.os.StatFs;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.utils.NetworkUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Downloads update APKs from validated GitHub Releases URLs into application-private storage
 * with real progress updates, strict HTTPS redirect validation, storage checks, and safe retry.
 */
public class ApkDownloadManager {

    public static final String UPDATES_DIR_NAME = "updates";
    private static final int MAX_REDIRECTS = 5;
    private static final int BUFFER_SIZE = 16 * 1024;
    private static final long MIN_FREE_SPACE_MARGIN_BYTES = 25L * 1024L * 1024L;
    private static final long MIN_FREE_SPACE_UNKNOWN_SIZE_BYTES = 50L * 1024L * 1024L;
    private static final long MAX_APK_SIZE_BYTES = 500L * 1024L * 1024L;
    private static final String USER_AGENT = "MyStore-Android";

    public enum Status {
        SUCCESS,
        NO_INTERNET,
        INVALID_URL,
        INSUFFICIENT_STORAGE,
        DOWNLOAD_INTERRUPTED,
        HTTP_ERROR,
        CANCELLED
    }

    public static final class DownloadResult {
        private final Status status;
        private final File apkFile;
        private final String detail;
        private final int httpCode;

        public DownloadResult(@NonNull Status status, @Nullable File apkFile, String detail, int httpCode) {
            this.status = status;
            this.apkFile = apkFile;
            this.detail = detail != null ? detail : "";
            this.httpCode = httpCode;
        }

        @NonNull
        public Status getStatus() {
            return status;
        }

        public boolean isSuccess() {
            return status == Status.SUCCESS && apkFile != null && apkFile.exists();
        }

        @Nullable
        public File getApkFile() {
            return apkFile;
        }

        @NonNull
        public String getDetail() {
            return detail;
        }

        public int getHttpCode() {
            return httpCode;
        }
    }

    public interface ProgressListener {
        void onProgress(long bytesDownloaded, long totalBytes, int percent);
    }

    public interface DownloadCallback {
        void onComplete(@NonNull DownloadResult result);
    }

    public interface AvailableSpaceProvider {
        long getAvailableBytes(@NonNull File dir);
    }

    private final UpdateConfig config;
    private final File updatesDir;
    private final GitHubUpdateRepository.ConnectivityChecker connectivityChecker;
    private final AvailableSpaceProvider spaceProvider;
    private final ExecutorService executor;
    private final AtomicBoolean downloadActive = new AtomicBoolean(false);
    private final AtomicBoolean cancelRequested = new AtomicBoolean(false);

    public ApkDownloadManager(@NonNull Context context) {
        this(
                UpdateConfig.getDefault(),
                getUpdatesDirectory(context.getApplicationContext()),
                () -> NetworkUtils.isNetworkAvailable(context.getApplicationContext()),
                ApkDownloadManager::queryAvailableBytes,
                Executors.newSingleThreadExecutor(r -> {
                    Thread t = new Thread(r, "MyStore-ApkDownload");
                    t.setDaemon(true);
                    return t;
                })
        );
    }

    ApkDownloadManager(
            @NonNull UpdateConfig config,
            @NonNull File updatesDir,
            @NonNull GitHubUpdateRepository.ConnectivityChecker connectivityChecker,
            @NonNull AvailableSpaceProvider spaceProvider,
            @NonNull ExecutorService executor
    ) {
        this.config = config;
        this.updatesDir = updatesDir;
        this.connectivityChecker = connectivityChecker;
        this.spaceProvider = spaceProvider;
        this.executor = executor;
    }

    @NonNull
    public static File getUpdatesDirectory(@NonNull Context context) {
        return new File(context.getApplicationContext().getFilesDir(), UPDATES_DIR_NAME);
    }

    /**
     * Deletes all temporary and downloaded APK files inside the app-private {@code updates/} directory.
     */
    public static void cleanupUpdateDirectory(@NonNull Context context) {
        deleteDirectoryContents(getUpdatesDirectory(context));
    }

    public static void deleteDirectoryContents(@Nullable File dir) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) {
            return;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child != null && child.isFile()) {
                //noinspection ResultOfMethodCallIgnored
                child.delete();
            }
        }
    }

    public boolean isDownloadInProgress() {
        return downloadActive.get();
    }

    public void cancelCurrentDownload() {
        cancelRequested.set(true);
    }

    public void downloadApkAsync(
            @NonNull String apkUrl,
            long targetVersionCode,
            @Nullable ProgressListener progressListener,
            @NonNull DownloadCallback callback
    ) {
        if (!downloadActive.compareAndSet(false, true)) {
            return;
        }
        cancelRequested.set(false);
        executor.execute(() -> {
            DownloadResult result;
            try {
                result = downloadApkSync(apkUrl, targetVersionCode, progressListener);
            } finally {
                downloadActive.set(false);
            }
            callback.onComplete(result);
        });
    }

    /**
     * Synchronously downloads the APK to app-private storage. Must be called off the main thread.
     */
    @NonNull
    public DownloadResult downloadApkSync(
            @NonNull String apkUrl,
            long targetVersionCode,
            @Nullable ProgressListener progressListener
    ) {
        if (!connectivityChecker.isConnected()) {
            return new DownloadResult(Status.NO_INTERNET, null, "No active internet connection", 0);
        }

        if (!config.isAllowedApkUrl(apkUrl)) {
            return new DownloadResult(Status.INVALID_URL, null, "APK URL is not an allowed GitHub Releases URL", 0);
        }

        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            return new DownloadResult(Status.INSUFFICIENT_STORAGE, null, "Cannot create private updates directory", 0);
        }

        // Clean stale temporary/previous update files before starting a fresh download
        deleteDirectoryContents(updatesDir);

        File partFile = new File(updatesDir, "update_" + targetVersionCode + ".apk.part");
        File finalFile = new File(updatesDir, "mystore_update_" + targetVersionCode + ".apk");

        HttpURLConnection connection = null;
        try {
            connection = openValidatedConnection(apkUrl);
            int statusCode = connection.getResponseCode();
            if (statusCode != HttpURLConnection.HTTP_OK) {
                return new DownloadResult(
                        Status.HTTP_ERROR,
                        null,
                        "GitHub Releases returned HTTP " + statusCode,
                        statusCode
                );
            }

            long contentLength = connection.getContentLengthLong();
            if (contentLength > MAX_APK_SIZE_BYTES) {
                return new DownloadResult(Status.HTTP_ERROR, null, "APK exceeds safety size limit", statusCode);
            }

            long availableBytes = spaceProvider.getAvailableBytes(updatesDir);
            long requiredBytes = contentLength > 0
                    ? contentLength + MIN_FREE_SPACE_MARGIN_BYTES
                    : MIN_FREE_SPACE_UNKNOWN_SIZE_BYTES;
            if (availableBytes >= 0 && availableBytes < requiredBytes) {
                return new DownloadResult(Status.INSUFFICIENT_STORAGE, null, "Insufficient storage space", 0);
            }

            long totalRead = 0L;
            int lastPercent = -1;
            long lastNotifyMs = 0L;

            try (InputStream is = connection.getInputStream();
                 FileOutputStream fos = new FileOutputStream(partFile)) {

                byte[] buffer = new byte[BUFFER_SIZE];
                int read;
                while ((read = is.read(buffer)) != -1) {
                    if (cancelRequested.get()) {
                        safeDelete(partFile);
                        return new DownloadResult(Status.CANCELLED, null, "Download cancelled", 0);
                    }
                    totalRead += read;
                    if (totalRead > MAX_APK_SIZE_BYTES) {
                        safeDelete(partFile);
                        return new DownloadResult(Status.DOWNLOAD_INTERRUPTED, null, "Download exceeded safety limit", 0);
                    }
                    fos.write(buffer, 0, read);

                    if (progressListener != null) {
                        int percent = contentLength > 0
                                ? (int) Math.min(100L, (totalRead * 100L) / contentLength)
                                : -1;
                        long now = System.currentTimeMillis();
                        if (percent != lastPercent || (now - lastNotifyMs) >= 120L) {
                            lastPercent = percent;
                            lastNotifyMs = now;
                            progressListener.onProgress(totalRead, contentLength, percent);
                        }
                    }
                }
                fos.getFD().sync();
            }

            if (totalRead <= 0L || (contentLength > 0L && totalRead != contentLength)) {
                safeDelete(partFile);
                return new DownloadResult(
                        Status.DOWNLOAD_INTERRUPTED,
                        null,
                        "Incomplete download: received " + totalRead + " of " + contentLength + " bytes",
                        0
                );
            }

            if (finalFile.exists()) {
                safeDelete(finalFile);
            }
            if (!partFile.renameTo(finalFile)) {
                safeDelete(partFile);
                return new DownloadResult(Status.INSUFFICIENT_STORAGE, null, "Failed to finalize APK file", 0);
            }

            if (progressListener != null) {
                progressListener.onProgress(totalRead, totalRead, 100);
            }

            logSafeInfo("APK downloaded successfully | bytes=" + totalRead);
            return new DownloadResult(Status.SUCCESS, finalFile, "Download complete", statusCode);
        } catch (SecurityException e) {
            safeDelete(partFile);
            return new DownloadResult(Status.INVALID_URL, null, e.getMessage(), 0);
        } catch (IOException e) {
            safeDelete(partFile);
            logSafeWarn("APK download interrupted | reason=" + e.getClass().getSimpleName());
            return new DownloadResult(Status.DOWNLOAD_INTERRUPTED, null, "Download interrupted: " + e.getMessage(), 0);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private HttpURLConnection openValidatedConnection(@NonNull String initialUrl) throws IOException {
        String currentUrl = initialUrl;
        for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
            URL url = new URL(currentUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(config.getConnectTimeoutMs());
            conn.setReadTimeout(config.getDownloadReadTimeoutMs());
            conn.setUseCaches(false);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream");

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307
                    || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.trim().isEmpty()) {
                    throw new IOException("Redirect missing Location header");
                }
                URL resolved = new URL(url, location.trim());
                String nextUrl = resolved.toString();
                if (!config.isAllowedRedirectUrl(nextUrl)) {
                    throw new SecurityException("Blocked redirect to untrusted host");
                }
                currentUrl = nextUrl;
                continue;
            }

            return conn;
        }
        throw new IOException("Too many redirects while downloading APK");
    }

    private static long queryAvailableBytes(@NonNull File dir) {
        try {
            File target = dir.exists() ? dir : dir.getParentFile();
            if (target == null) {
                return -1L;
            }
            StatFs stat = new StatFs(target.getAbsolutePath());
            return stat.getAvailableBytes();
        } catch (Exception e) {
            return -1L;
        }
    }

    private static void safeDelete(@Nullable File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private static void logSafeInfo(String message) {
        try {
            Log.i(UpdateConfig.LOG_TAG, message);
        } catch (RuntimeException ignored) {
        }
    }

    private static void logSafeWarn(String message) {
        try {
            Log.w(UpdateConfig.LOG_TAG, message);
        } catch (RuntimeException ignored) {
        }
    }
}
