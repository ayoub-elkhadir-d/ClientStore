package com.client.mystore.update;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Centralized configuration for GitHub-based mandatory application updates.
 *
 * <p>Security notes:
 * <ul>
 *     <li>Reads {@code versions.json} from the public repository {@code ayoubelkhadir/Admin-dashboard}
 *     without embedding any GitHub write tokens or credentials in the APK.</li>
 *     <li>Prefers the GitHub Contents API ({@code Accept: application/vnd.github.v3.raw}) to bypass
 *     {@code raw.githubusercontent.com}'s Fastly CDN cache delay, falling back to the raw URL only
 *     on HTTP 403/429 rate-limit responses.</li>
 *     <li>Restricts APK download URLs strictly to HTTPS GitHub Releases under the configured
 *     owner/repository and GitHub's official release asset CDN hosts during redirects.</li>
 * </ul>
 * </p>
 */
public final class UpdateConfig {

    public static final String LOG_TAG = "MyStoreUpdate";

    public static final String DEFAULT_GITHUB_OWNER = "ayoubelkhadir";
    public static final String DEFAULT_GITHUB_REPO = "Admin-dashboard";
    public static final String DEFAULT_GITHUB_BRANCH = "main";
    public static final String DEFAULT_VERSIONS_FILE = "versions.json";

    public static final String DEFAULT_API_BASE_URL = "https://api.github.com";
    public static final String DEFAULT_RAW_BASE_URL = "https://raw.githubusercontent.com";

    public static final int DEFAULT_CONNECT_TIMEOUT_MS = 10_000;
    public static final int DEFAULT_READ_TIMEOUT_MS = 15_000;
    public static final int DEFAULT_DOWNLOAD_READ_TIMEOUT_MS = 30_000;

    private static final Set<String> ALLOWED_RELEASE_REDIRECT_HOSTS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "github.com",
                    "objects.githubusercontent.com",
                    "release-assets.githubusercontent.com",
                    "github-releases.githubusercontent.com",
                    "uploads.github.com"
            ))
    );

    private final String githubOwner;
    private final String githubRepo;
    private final String versionsApiUrl;
    private final String versionsRawUrl;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final int downloadReadTimeoutMs;
    private final boolean allowLoopbackForTests;

    private static final UpdateConfig DEFAULT_INSTANCE = new UpdateConfig(
            DEFAULT_GITHUB_OWNER,
            DEFAULT_GITHUB_REPO,
            DEFAULT_API_BASE_URL + "/repos/" + DEFAULT_GITHUB_OWNER + "/" + DEFAULT_GITHUB_REPO
                    + "/contents/" + DEFAULT_VERSIONS_FILE + "?ref=" + DEFAULT_GITHUB_BRANCH,
            DEFAULT_RAW_BASE_URL + "/" + DEFAULT_GITHUB_OWNER + "/" + DEFAULT_GITHUB_REPO
                    + "/" + DEFAULT_GITHUB_BRANCH + "/" + DEFAULT_VERSIONS_FILE,
            DEFAULT_CONNECT_TIMEOUT_MS,
            DEFAULT_READ_TIMEOUT_MS,
            DEFAULT_DOWNLOAD_READ_TIMEOUT_MS,
            false
    );

    public UpdateConfig(
            String githubOwner,
            String githubRepo,
            String versionsApiUrl,
            String versionsRawUrl,
            int connectTimeoutMs,
            int readTimeoutMs,
            int downloadReadTimeoutMs
    ) {
        this(githubOwner, githubRepo, versionsApiUrl, versionsRawUrl,
                connectTimeoutMs, readTimeoutMs, downloadReadTimeoutMs, false);
    }

    private UpdateConfig(
            String githubOwner,
            String githubRepo,
            String versionsApiUrl,
            String versionsRawUrl,
            int connectTimeoutMs,
            int readTimeoutMs,
            int downloadReadTimeoutMs,
            boolean allowLoopbackForTests
    ) {
        this.githubOwner = githubOwner != null ? githubOwner.trim() : DEFAULT_GITHUB_OWNER;
        this.githubRepo = githubRepo != null ? githubRepo.trim() : DEFAULT_GITHUB_REPO;
        this.versionsApiUrl = versionsApiUrl != null ? versionsApiUrl.trim() : "";
        this.versionsRawUrl = versionsRawUrl != null ? versionsRawUrl.trim() : "";
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
        this.downloadReadTimeoutMs = downloadReadTimeoutMs;
        this.allowLoopbackForTests = allowLoopbackForTests;
    }

    /**
     * Package-private factory for deterministic JVM unit tests running against a local HTTP server.
     */
    static UpdateConfig forTest(
            String versionsApiUrl,
            String versionsRawUrl,
            int connectTimeoutMs,
            int readTimeoutMs,
            boolean allowLoopbackApkUrls
    ) {
        return new UpdateConfig(
                DEFAULT_GITHUB_OWNER,
                DEFAULT_GITHUB_REPO,
                versionsApiUrl,
                versionsRawUrl,
                connectTimeoutMs,
                readTimeoutMs,
                readTimeoutMs,
                allowLoopbackApkUrls
        );
    }

    public static UpdateConfig getDefault() {
        return DEFAULT_INSTANCE;
    }

    public String getGithubOwner() {
        return githubOwner;
    }

    public String getGithubRepo() {
        return githubRepo;
    }

    public String getVersionsApiUrl() {
        return versionsApiUrl;
    }

    public String getVersionsRawUrl() {
        return versionsRawUrl;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public int getDownloadReadTimeoutMs() {
        return downloadReadTimeoutMs;
    }

    /**
     * Validates that the initial APK URL points strictly to an HTTPS GitHub Release asset
     * under the configured owner and repository (never arbitrary external hosts).
     */
    public boolean isAllowedApkUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            return false;
        }
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.US) : "";
            String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.US) : "";
            String path = uri.getPath() != null ? uri.getPath() : "";

            if (allowLoopbackForTests
                    && ("http".equals(scheme) || "https".equals(scheme))
                    && ("127.0.0.1".equals(host) || "localhost".equals(host))
                    && path.toLowerCase(Locale.US).endsWith(".apk")) {
                return true;
            }

            if (!"https".equals(scheme)) {
                return false;
            }
            if (!"github.com".equals(host)) {
                return false;
            }
            String expectedPrefix = ("/" + githubOwner + "/" + githubRepo + "/releases/download/")
                    .toLowerCase(Locale.US);
            String lowerPath = path.toLowerCase(Locale.US);
            return lowerPath.startsWith(expectedPrefix)
                    && lowerPath.length() > expectedPrefix.length()
                    && lowerPath.endsWith(".apk")
                    && !lowerPath.contains("..");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Validates redirect hops when GitHub Releases redirects to its official CDN host.
     */
    public boolean isAllowedRedirectUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            return false;
        }
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.US) : "";
            String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.US) : "";

            if (allowLoopbackForTests
                    && ("http".equals(scheme) || "https".equals(scheme))
                    && ("127.0.0.1".equals(host) || "localhost".equals(host))) {
                return true;
            }

            return "https".equals(scheme) && ALLOWED_RELEASE_REDIRECT_HOSTS.contains(host);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
