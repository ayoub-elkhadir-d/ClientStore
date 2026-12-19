package com.client.mystore.auth;

import android.content.Context;

import com.client.mystore.R;

/**
 * Centralized configuration for Google Gmail authentication and GitHub-based email authorization.
 *
 * <p>Security notice:
 * <ul>
 *     <li>The GitHub repository ({@code ayoubelkhadir/Admin-dashboard}) is public, so
 *     {@code allowed-users.txt} is fetched read-only without any GitHub token in the APK.</li>
 *     <li>The GitHub Contents API endpoint is used first (with {@code Accept: application/vnd.github.v3.raw})
 *     to avoid {@code raw.githubusercontent.com}'s 5-minute Fastly CDN cache, with automatic
 *     fallback to the raw URL only if the GitHub API rate-limits (HTTP 403/429).</li>
 *     <li>No OAuth client secrets or GitHub write tokens are ever stored in this application.</li>
 *     <li>Honest limitation: a client-side app reading a public GitHub allowlist directly cannot
 *     defend against a tampered/repackaged APK or local binary patching. Strong enforcement
 *     requires a dedicated backend server controlling access to protected server resources.</li>
 * </ul>
 * </p>
 */
public final class AuthConfig {

    public static final String DEFAULT_GITHUB_OWNER = "ayoubelkhadir";
    public static final String DEFAULT_GITHUB_REPO = "Admin-dashboard";
    public static final String DEFAULT_GITHUB_BRANCH = "main";
    public static final String DEFAULT_ALLOWED_USERS_FILE = "allowed-users.txt";

    public static final String DEFAULT_API_BASE_URL = "https://api.github.com";
    public static final String DEFAULT_RAW_BASE_URL = "https://raw.githubusercontent.com";
    public static final String DEFAULT_GOOGLE_CERTS_URL = "https://www.googleapis.com/oauth2/v3/certs";

    public static final int DEFAULT_CONNECT_TIMEOUT_MS = 10_000;
    public static final int DEFAULT_READ_TIMEOUT_MS = 10_000;

    private static final String PLACEHOLDER_CLIENT_ID_PREFIX = "YOUR_WEB_CLIENT_ID";

    private final String allowedUsersApiUrl;
    private final String allowedUsersRawUrl;
    private final String googleCertsUrl;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;

    private static final AuthConfig DEFAULT_INSTANCE = new AuthConfig(
            DEFAULT_API_BASE_URL + "/repos/" + DEFAULT_GITHUB_OWNER + "/" + DEFAULT_GITHUB_REPO
                    + "/contents/" + DEFAULT_ALLOWED_USERS_FILE + "?ref=" + DEFAULT_GITHUB_BRANCH,
            DEFAULT_RAW_BASE_URL + "/" + DEFAULT_GITHUB_OWNER + "/" + DEFAULT_GITHUB_REPO
                    + "/" + DEFAULT_GITHUB_BRANCH + "/" + DEFAULT_ALLOWED_USERS_FILE,
            DEFAULT_GOOGLE_CERTS_URL,
            DEFAULT_CONNECT_TIMEOUT_MS,
            DEFAULT_READ_TIMEOUT_MS
    );

    public AuthConfig(
            String allowedUsersRawUrl,
            String googleCertsUrl,
            int connectTimeoutMs,
            int readTimeoutMs
    ) {
        this("", allowedUsersRawUrl, googleCertsUrl, connectTimeoutMs, readTimeoutMs);
    }

    public AuthConfig(
            String allowedUsersApiUrl,
            String allowedUsersRawUrl,
            String googleCertsUrl,
            int connectTimeoutMs,
            int readTimeoutMs
    ) {
        this.allowedUsersApiUrl = allowedUsersApiUrl != null ? allowedUsersApiUrl.trim() : "";
        this.allowedUsersRawUrl = allowedUsersRawUrl != null ? allowedUsersRawUrl.trim() : "";
        this.googleCertsUrl = googleCertsUrl;
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
    }

    public static AuthConfig getDefault() {
        return DEFAULT_INSTANCE;
    }

    public String getAllowedUsersApiUrl() {
        return allowedUsersApiUrl;
    }

    public String getAllowedUsersRawUrl() {
        return allowedUsersRawUrl;
    }

    public String getGoogleCertsUrl() {
        return googleCertsUrl;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    /**
     * Reads the Google OAuth 2.0 Web Client ID configured in {@code strings.xml}.
     * Note: A Web Client ID is a public identifier (never a client secret).
     */
    public static String getGoogleWebClientId(Context context) {
        if (context == null) {
            return "";
        }
        String raw = context.getString(R.string.google_web_client_id);
        return raw != null ? raw.trim() : "";
    }

    public static boolean isValidGoogleWebClientId(String clientId) {
        if (clientId == null) {
            return false;
        }
        String trimmed = clientId.trim();
        return !trimmed.isEmpty()
                && !trimmed.startsWith(PLACEHOLDER_CLIENT_ID_PREFIX)
                && trimmed.endsWith(".apps.googleusercontent.com");
    }
}
