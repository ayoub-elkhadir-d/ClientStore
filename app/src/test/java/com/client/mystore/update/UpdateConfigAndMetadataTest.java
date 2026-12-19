package com.client.mystore.update;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for {@link UpdateConfig}, {@link UpdateMetadata}, and {@link GitHubUpdateRepository}
 * metadata parsing and URL security validation.
 */
public class UpdateConfigAndMetadataTest {

    private static final String VALID_SHA256 =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test
    public void defaultConfig_acceptsOfficialGitHubReleasesApkUrl() {
        UpdateConfig config = UpdateConfig.getDefault();
        assertTrue(config.isAllowedApkUrl(
                "https://github.com/ayoubelkhadir/Admin-dashboard/releases/download/v1.5.0/MyStore.apk"));
    }

    @Test
    public void defaultConfig_rejectsArbitraryExternalAndInsecureUrls() {
        UpdateConfig config = UpdateConfig.getDefault();
        // HTTP downgrade
        assertFalse(config.isAllowedApkUrl(
                "http://github.com/ayoubelkhadir/Admin-dashboard/releases/download/v1.5.0/MyStore.apk"));
        // Arbitrary external host
        assertFalse(config.isAllowedApkUrl("https://evil.example.com/MyStore.apk"));
        // Different GitHub repo
        assertFalse(config.isAllowedApkUrl(
                "https://github.com/otheruser/otherrepo/releases/download/v1.5.0/MyStore.apk"));
        // Non-APK file
        assertFalse(config.isAllowedApkUrl(
                "https://github.com/ayoubelkhadir/Admin-dashboard/releases/download/v1.5.0/readme.txt"));
        // Path traversal
        assertFalse(config.isAllowedApkUrl(
                "https://github.com/ayoubelkhadir/Admin-dashboard/releases/download/../evil.apk"));
    }

    @Test
    public void defaultConfig_validatesRedirectHostsStrictly() {
        UpdateConfig config = UpdateConfig.getDefault();
        assertTrue(config.isAllowedRedirectUrl(
                "https://objects.githubusercontent.com/github-production-release-asset-2e65be/123/MyStore.apk"));
        assertTrue(config.isAllowedRedirectUrl(
                "https://release-assets.githubusercontent.com/github-production-release-asset/123/MyStore.apk"));
        assertFalse(config.isAllowedRedirectUrl("http://objects.githubusercontent.com/MyStore.apk"));
        assertFalse(config.isAllowedRedirectUrl("https://attacker.example.com/MyStore.apk"));
    }

    @Test
    public void parseMetadataJson_acceptsValidVersionsJson() {
        String json = "{\n"
                + "  \"latestVersionCode\": 15,\n"
                + "  \"latestVersionName\": \"1.5.0\",\n"
                + "  \"apkUrl\": \"https://github.com/ayoubelkhadir/Admin-dashboard/releases/download/v1.5.0/MyStore.apk\",\n"
                + "  \"releaseNotes\": \"Performance improvements and bug fixes\",\n"
                + "  \"sha256\": \"" + VALID_SHA256.toUpperCase() + "\"\n"
                + "}";

        GitHubUpdateRepository.FetchResult result =
                GitHubUpdateRepository.parseMetadataJson(json, UpdateConfig.getDefault());

        assertTrue(result.isSuccess());
        assertNotNull(result.getMetadata());
        assertEquals(15L, result.getMetadata().getLatestVersionCode());
        assertEquals("1.5.0", result.getMetadata().getLatestVersionName());
        assertEquals(VALID_SHA256, result.getMetadata().getSha256());
        assertEquals("Performance improvements and bug fixes", result.getMetadata().getReleaseNotes());
    }

    @Test
    public void parseMetadataJson_rejectsMalformedOrDisallowedUrlOrBadChecksum() {
        UpdateConfig config = UpdateConfig.getDefault();

        assertEquals(GitHubUpdateRepository.FetchStatus.INVALID_METADATA,
                GitHubUpdateRepository.parseMetadataJson("not json", config).getStatus());

        String badUrlJson = "{\"latestVersionCode\":15,\"latestVersionName\":\"1.5.0\","
                + "\"apkUrl\":\"https://evil.com/app.apk\",\"releaseNotes\":\"x\",\"sha256\":\"" + VALID_SHA256 + "\"}";
        assertEquals(GitHubUpdateRepository.FetchStatus.INVALID_METADATA,
                GitHubUpdateRepository.parseMetadataJson(badUrlJson, config).getStatus());

        String badShaJson = "{\"latestVersionCode\":15,\"latestVersionName\":\"1.5.0\","
                + "\"apkUrl\":\"https://github.com/ayoubelkhadir/Admin-dashboard/releases/download/v1.5.0/MyStore.apk\","
                + "\"releaseNotes\":\"x\",\"sha256\":\"SHORT_INVALID\"}";
        assertEquals(GitHubUpdateRepository.FetchStatus.INVALID_METADATA,
                GitHubUpdateRepository.parseMetadataJson(badShaJson, config).getStatus());
    }
}
