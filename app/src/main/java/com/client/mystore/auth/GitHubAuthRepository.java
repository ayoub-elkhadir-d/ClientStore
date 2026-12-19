package com.client.mystore.auth;

import android.content.Context;
import android.util.Log;

import com.client.mystore.utils.NetworkUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Read-only HTTP repository for fetching {@code allowed-users.txt} from the public GitHub
 * repository without requiring or bundling any GitHub tokens in the APK.
 *
 * <p>Prefers the GitHub Contents API ({@code Accept: application/vnd.github.v3.raw}) so changes to
 * {@code allowed-users.txt} take effect immediately without waiting for
 * {@code raw.githubusercontent.com}'s 5-minute Fastly CDN cache. Falls back to the raw URL only
 * when the GitHub API responds with HTTP 403/429 rate-limit errors.</p>
 */
public class GitHubAuthRepository {

    private static final int MAX_RESPONSE_BYTES = 2 * 1024 * 1024;
    private static final String USER_AGENT = "MyStore-Android";

    public interface ConnectivityChecker {
        boolean isConnected();
    }

    private final AuthConfig config;
    private final ConnectivityChecker connectivityChecker;

    public GitHubAuthRepository(Context context) {
        this(AuthConfig.getDefault(), () -> NetworkUtils.isNetworkAvailable(context.getApplicationContext()));
    }

    public GitHubAuthRepository(AuthConfig config, ConnectivityChecker connectivityChecker) {
        this.config = config != null ? config : AuthConfig.getDefault();
        this.connectivityChecker = connectivityChecker != null ? connectivityChecker : () -> true;
    }

    public boolean isConnected() {
        return connectivityChecker.isConnected();
    }

    /**
     * Fetches the latest {@code allowed-users.txt} from GitHub and checks whether the verified
     * Google email is allowed. Must be called on a background thread.
     */
    public AuthCheckResult checkEmailAuthorization(String verifiedEmail) {
        if (verifiedEmail == null || verifiedEmail.trim().isEmpty()) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.INVALID_GOOGLE_TOKEN,
                    "",
                    "Verified email missing"
            );
        }

        String normalizedEmail = verifiedEmail.trim().toLowerCase(Locale.US);

        if (!connectivityChecker.isConnected()) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.NO_INTERNET,
                    normalizedEmail,
                    "No active internet connection"
            );
        }

        try {
            FetchResponse response;
            String apiUrl = config.getAllowedUsersApiUrl();
            if (apiUrl != null && !apiUrl.isEmpty()) {
                response = fetchUrl(apiUrl, true);
                logSafeInfo("GitHub allowlist fetch | source=GITHUB_API | httpStatus=" + response.statusCode);
                if (response.statusCode == HttpURLConnection.HTTP_FORBIDDEN || response.statusCode == 429) {
                    // Fallback to raw CDN only if unauthenticated GitHub API rate limit is reached
                    response = fetchUrl(config.getAllowedUsersRawUrl(), false);
                    logSafeInfo("GitHub allowlist fetch | source=GITHUB_RAW_FALLBACK | httpStatus=" + response.statusCode);
                }
            } else {
                response = fetchUrl(config.getAllowedUsersRawUrl(), false);
                logSafeInfo("GitHub allowlist fetch | source=GITHUB_RAW | httpStatus=" + response.statusCode);
            }

            if (response.statusCode != HttpURLConnection.HTTP_OK) {
                return new AuthCheckResult(
                        AuthCheckResult.Status.GITHUB_UNAVAILABLE,
                        normalizedEmail,
                        "GitHub allowlist unavailable (HTTP " + response.statusCode + ")"
                );
            }

            return GitHubEmailAllowlistParser.evaluateEmailAuthorization(response.body, normalizedEmail);
        } catch (IOException e) {
            logSafeWarn("GitHub allowlist fetch failed | reason=" + e.getClass().getSimpleName());
            return new AuthCheckResult(
                    AuthCheckResult.Status.NETWORK_ERROR,
                    normalizedEmail,
                    "Network failure while contacting GitHub"
            );
        }
    }

    private FetchResponse fetchUrl(String baseUrl, boolean isGitHubApi) throws IOException {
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
                return new FetchResponse(statusCode, "");
            }

            try (InputStream is = connection.getInputStream()) {
                return new FetchResponse(statusCode, readStreamBounded(is));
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
            if (total > MAX_RESPONSE_BYTES) {
                throw new IOException("Allowlist exceeds safety size limit");
            }
            baos.write(buffer, 0, read);
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void logSafeInfo(String message) {
        try {
            Log.i(GoogleCredentialHelper.LOG_TAG, message);
        } catch (RuntimeException ignored) {
        }
    }

    private static void logSafeWarn(String message) {
        try {
            Log.w(GoogleCredentialHelper.LOG_TAG, message);
        } catch (RuntimeException ignored) {
        }
    }

    private static final class FetchResponse {
        final int statusCode;
        final String body;

        FetchResponse(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }
}
