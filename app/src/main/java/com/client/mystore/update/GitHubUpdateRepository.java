package com.client.mystore.update;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.auth.SimpleJsonParser;
import com.client.mystore.utils.NetworkUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Read-only HTTP repository for fetching {@code versions.json} from the public GitHub repository
 * without embedding any GitHub credentials in the APK.
 */
public class GitHubUpdateRepository {

    private static final int MAX_METADATA_BYTES = 256 * 1024;
    private static final String USER_AGENT = "MyStore-Android";

    public interface ConnectivityChecker {
        boolean isConnected();
    }

    public enum FetchStatus {
        SUCCESS,
        NO_INTERNET,
        GITHUB_UNAVAILABLE,
        NETWORK_ERROR,
        INVALID_METADATA
    }

    public static final class FetchResult {
        private final FetchStatus status;
        private final UpdateMetadata metadata;
        private final String detail;

        public FetchResult(@NonNull FetchStatus status, @Nullable UpdateMetadata metadata, String detail) {
            this.status = status;
            this.metadata = metadata;
            this.detail = detail != null ? detail : "";
        }

        @NonNull
        public FetchStatus getStatus() {
            return status;
        }

        @Nullable
        public UpdateMetadata getMetadata() {
            return metadata;
        }

        @NonNull
        public String getDetail() {
            return detail;
        }

        public boolean isSuccess() {
            return status == FetchStatus.SUCCESS && metadata != null;
        }
    }

    private final UpdateConfig config;
    private final ConnectivityChecker connectivityChecker;

    public GitHubUpdateRepository(@NonNull Context context) {
        this(UpdateConfig.getDefault(), () -> NetworkUtils.isNetworkAvailable(context.getApplicationContext()));
    }

    public GitHubUpdateRepository(@NonNull UpdateConfig config, @NonNull ConnectivityChecker connectivityChecker) {
        this.config = config;
        this.connectivityChecker = connectivityChecker;
    }

    public boolean isConnected() {
        return connectivityChecker.isConnected();
    }

    @NonNull
    public UpdateConfig getConfig() {
        return config;
    }

    /**
     * Fetches and validates {@code versions.json} from GitHub. Must be called off the main thread.
     */
    @NonNull
    public FetchResult fetchLatestMetadata() {
        if (!connectivityChecker.isConnected()) {
            return new FetchResult(FetchStatus.NO_INTERNET, null, "No active internet connection");
        }

        try {
            HttpResponse response;
            String apiUrl = config.getVersionsApiUrl();
            if (apiUrl != null && !apiUrl.isEmpty()) {
                response = fetchUrl(apiUrl, true);
                logSafeInfo("GitHub versions.json fetch | source=GITHUB_API | httpStatus=" + response.statusCode);
                if (response.statusCode == HttpURLConnection.HTTP_FORBIDDEN || response.statusCode == 429) {
                    response = fetchUrl(config.getVersionsRawUrl(), false);
                    logSafeInfo("GitHub versions.json fetch | source=GITHUB_RAW_FALLBACK | httpStatus=" + response.statusCode);
                }
            } else {
                response = fetchUrl(config.getVersionsRawUrl(), false);
                logSafeInfo("GitHub versions.json fetch | source=GITHUB_RAW | httpStatus=" + response.statusCode);
            }

            if (response.statusCode != HttpURLConnection.HTTP_OK) {
                return new FetchResult(
                        FetchStatus.GITHUB_UNAVAILABLE,
                        null,
                        "GitHub versions.json unavailable (HTTP " + response.statusCode + ")"
                );
            }

            return parseMetadataJson(response.body, config);
        } catch (IOException e) {
            logSafeWarn("GitHub versions.json network failure | reason=" + e.getClass().getSimpleName());
            return new FetchResult(FetchStatus.NETWORK_ERROR, null, "Network error fetching versions.json");
        }
    }

    @NonNull
    public static FetchResult parseMetadataJson(String rawJson, @NonNull UpdateConfig config) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return new FetchResult(FetchStatus.INVALID_METADATA, null, "Empty versions.json payload");
        }
        String cleaned = rawJson.startsWith("\uFEFF") ? rawJson.substring(1).trim() : rawJson.trim();
        try {
            Object parsed = new SimpleJsonParser(cleaned).parse();
            if (!(parsed instanceof Map)) {
                return new FetchResult(FetchStatus.INVALID_METADATA, null, "versions.json root is not a JSON object");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> obj = (Map<String, Object>) parsed;

            long latestVersionCode = extractLong(obj.get("latestVersionCode"));
            String latestVersionName = extractString(obj.get("latestVersionName"));
            String apkUrl = extractString(obj.get("apkUrl"));
            String releaseNotes = extractString(obj.get("releaseNotes"));
            String sha256 = extractString(obj.get("sha256"));

            UpdateMetadata metadata = new UpdateMetadata(
                    latestVersionCode,
                    latestVersionName,
                    apkUrl,
                    releaseNotes,
                    sha256
            );

            if (latestVersionCode <= 0L) {
                return new FetchResult(FetchStatus.INVALID_METADATA, null, "Invalid latestVersionCode");
            }
            if (latestVersionName.isEmpty()) {
                return new FetchResult(FetchStatus.INVALID_METADATA, null, "Missing latestVersionName");
            }
            if (!config.isAllowedApkUrl(apkUrl)) {
                return new FetchResult(FetchStatus.INVALID_METADATA, null, "Disallowed or invalid apkUrl");
            }
            if (!UpdateMetadata.isValidSha256(metadata.getSha256())) {
                return new FetchResult(FetchStatus.INVALID_METADATA, null, "Invalid SHA-256 checksum format");
            }

            return new FetchResult(FetchStatus.SUCCESS, metadata, "Parsed valid update metadata");
        } catch (IllegalArgumentException e) {
            return new FetchResult(FetchStatus.INVALID_METADATA, null, "Malformed versions.json JSON");
        }
    }

    private static long extractLong(@Nullable Object raw) {
        if (raw instanceof Number) {
            double d = ((Number) raw).doubleValue();
            if (d == Math.floor(d) && !Double.isInfinite(d) && d > 0) {
                return ((Number) raw).longValue();
            }
            return -1L;
        }
        if (raw instanceof String) {
            try {
                return Long.parseLong(((String) raw).trim());
            } catch (NumberFormatException ignored) {
                return -1L;
            }
        }
        return -1L;
    }

    @NonNull
    private static String extractString(@Nullable Object raw) {
        return raw instanceof String ? ((String) raw).trim() : "";
    }

    private HttpResponse fetchUrl(String baseUrl, boolean isGitHubApi) throws IOException {
        HttpURLConnection connection = null;
        try {
            String requestUrl = appendCacheBuster(baseUrl);
            URL url = new URL(requestUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(config.getConnectTimeoutMs());
            connection.setReadTimeout(config.getReadTimeoutMs());
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            if (isGitHubApi) {
                connection.setRequestProperty("Accept", "application/vnd.github.v3.raw");
                connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            } else {
                connection.setRequestProperty("Accept", "application/json, text/plain");
            }
            connection.setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate");
            connection.setRequestProperty("Pragma", "no-cache");

            int statusCode = connection.getResponseCode();
            if (statusCode != HttpURLConnection.HTTP_OK) {
                InputStream err = connection.getErrorStream();
                if (err != null) {
                    try {
                        err.close();
                    } catch (IOException ignored) {
                    }
                }
                return new HttpResponse(statusCode, "");
            }

            try (InputStream is = connection.getInputStream()) {
                return new HttpResponse(statusCode, readStreamBounded(is));
            }
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String appendCacheBuster(String baseUrl) {
        String sep = baseUrl.contains("?") ? "&" : "?";
        return baseUrl + sep + "_=" + System.currentTimeMillis();
    }

    private static String readStreamBounded(InputStream is) throws IOException {
        if (is == null) return "";
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int total = 0;
        int read;
        while ((read = is.read(buffer)) != -1) {
            total += read;
            if (total > MAX_METADATA_BYTES) {
                throw new IOException("versions.json exceeds maximum size limit");
            }
            baos.write(buffer, 0, read);
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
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

    private static final class HttpResponse {
        final int statusCode;
        final String body;

        HttpResponse(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }
}
