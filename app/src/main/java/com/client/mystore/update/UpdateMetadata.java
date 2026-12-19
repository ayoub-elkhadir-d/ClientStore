package com.client.mystore.update;

import androidx.annotation.NonNull;

import java.util.Locale;

/**
 * Immutable representation of remote update metadata parsed from GitHub {@code versions.json}.
 */
public final class UpdateMetadata {

    private final long latestVersionCode;
    private final String latestVersionName;
    private final String apkUrl;
    private final String releaseNotes;
    private final String sha256;

    public UpdateMetadata(
            long latestVersionCode,
            String latestVersionName,
            String apkUrl,
            String releaseNotes,
            String sha256
    ) {
        this.latestVersionCode = latestVersionCode;
        this.latestVersionName = latestVersionName != null ? latestVersionName.trim() : "";
        this.apkUrl = apkUrl != null ? apkUrl.trim() : "";
        this.releaseNotes = releaseNotes != null ? releaseNotes.trim() : "";
        this.sha256 = normalizeSha256(sha256);
    }

    public long getLatestVersionCode() {
        return latestVersionCode;
    }

    @NonNull
    public String getLatestVersionName() {
        return latestVersionName;
    }

    @NonNull
    public String getApkUrl() {
        return apkUrl;
    }

    @NonNull
    public String getReleaseNotes() {
        return releaseNotes;
    }

    @NonNull
    public String getSha256() {
        return sha256;
    }

    public boolean isValid(@NonNull UpdateConfig config) {
        return latestVersionCode > 0
                && !latestVersionName.isEmpty()
                && config.isAllowedApkUrl(apkUrl)
                && isValidSha256(sha256);
    }

    @NonNull
    public static String normalizeSha256(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().replace(":", "").replace(" ", "").toLowerCase(Locale.US);
    }

    public static boolean isValidSha256(String hex) {
        if (hex == null || hex.length() != 64) {
            return false;
        }
        for (int i = 0; i < hex.length(); i++) {
            char c = hex.charAt(i);
            boolean valid = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f');
            if (!valid) {
                return false;
            }
        }
        return true;
    }
}
