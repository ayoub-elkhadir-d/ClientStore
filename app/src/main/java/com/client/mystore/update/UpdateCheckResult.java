package com.client.mystore.update;

import androidx.annotation.NonNull;

/**
 * Immutable outcome of evaluating whether a mandatory update is required for the installed app.
 */
public final class UpdateCheckResult {

    public enum Status {
        UP_TO_DATE,
        UPDATE_REQUIRED
    }

    private final Status status;
    private final long installedVersionCode;
    private final String installedVersionName;
    private final long requiredVersionCode;
    private final String requiredVersionName;
    private final String apkUrl;
    private final String sha256;
    private final String releaseNotes;
    private final boolean offline;
    private final String detail;

    private UpdateCheckResult(
            @NonNull Status status,
            long installedVersionCode,
            String installedVersionName,
            long requiredVersionCode,
            String requiredVersionName,
            String apkUrl,
            String sha256,
            String releaseNotes,
            boolean offline,
            String detail
    ) {
        this.status = status;
        this.installedVersionCode = installedVersionCode;
        this.installedVersionName = installedVersionName != null ? installedVersionName : "";
        this.requiredVersionCode = requiredVersionCode;
        this.requiredVersionName = requiredVersionName != null ? requiredVersionName : "";
        this.apkUrl = apkUrl != null ? apkUrl : "";
        this.sha256 = sha256 != null ? sha256 : "";
        this.releaseNotes = releaseNotes != null ? releaseNotes : "";
        this.offline = offline;
        this.detail = detail != null ? detail : "";
    }

    @NonNull
    public static UpdateCheckResult upToDate(
            long installedVersionCode,
            String installedVersionName,
            String detail
    ) {
        return new UpdateCheckResult(
                Status.UP_TO_DATE,
                installedVersionCode,
                installedVersionName,
                installedVersionCode,
                installedVersionName,
                "",
                "",
                "",
                false,
                detail
        );
    }

    @NonNull
    public static UpdateCheckResult updateRequired(
            long installedVersionCode,
            String installedVersionName,
            @NonNull UpdatePreferences.StoredUpdateState stored,
            boolean offline,
            String detail
    ) {
        return new UpdateCheckResult(
                Status.UPDATE_REQUIRED,
                installedVersionCode,
                installedVersionName,
                stored.getRequiredVersionCode(),
                stored.getRequiredVersionName(),
                stored.getRequiredApkUrl(),
                stored.getRequiredApkSha256(),
                stored.getRequiredReleaseNotes(),
                offline,
                detail
        );
    }

    @NonNull
    public Status getStatus() {
        return status;
    }

    public boolean isUpdateRequired() {
        return status == Status.UPDATE_REQUIRED;
    }

    public long getInstalledVersionCode() {
        return installedVersionCode;
    }

    @NonNull
    public String getInstalledVersionName() {
        return installedVersionName;
    }

    public long getRequiredVersionCode() {
        return requiredVersionCode;
    }

    @NonNull
    public String getRequiredVersionName() {
        return requiredVersionName;
    }

    @NonNull
    public String getApkUrl() {
        return apkUrl;
    }

    @NonNull
    public String getSha256() {
        return sha256;
    }

    @NonNull
    public String getReleaseNotes() {
        return releaseNotes;
    }

    public boolean isOffline() {
        return offline;
    }

    @NonNull
    public String getDetail() {
        return detail;
    }
}
