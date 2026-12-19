package com.client.mystore.update;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Installs a verified APK using Android's official {@link PackageInstaller} API.
 *
 * <p>Never bypasses Android's system installation confirmation, and never clears
 * {@code update_required} on installer launch or session commit.</p>
 */
public class ApkInstallationManager {

    public enum LaunchStatus {
        SESSION_COMMITTED,
        NEEDS_UNKNOWN_SOURCES_PERMISSION,
        INSTALL_LAUNCH_FAILED
    }

    public static final class LaunchResult {
        private final LaunchStatus status;
        private final String detail;

        public LaunchResult(@NonNull LaunchStatus status, String detail) {
            this.status = status;
            this.detail = detail != null ? detail : "";
        }

        @NonNull
        public LaunchStatus getStatus() {
            return status;
        }

        @NonNull
        public String getDetail() {
            return detail;
        }
    }

    private static final int INSTALL_REQUEST_CODE = 7401;
    private static final int BUFFER_SIZE = 16 * 1024;

    private final Context appContext;

    public ApkInstallationManager(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
    }

    public boolean canRequestPackageInstalls() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return appContext.getPackageManager().canRequestPackageInstalls();
        }
        return true;
    }

    @NonNull
    public Intent createUnknownSourcesSettingsIntent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + appContext.getPackageName())
            );
        }
        return new Intent(Settings.ACTION_SECURITY_SETTINGS);
    }

    /**
     * Streams the verified APK into a {@link PackageInstaller.Session} and commits it so Android
     * presents the official system installation confirmation screen via {@link UpdateInstallResultReceiver}.
     *
     * <p>Must be called off the main thread.</p>
     */
    @NonNull
    public LaunchResult commitVerifiedApkInstall(@NonNull File verifiedApkFile) {
        if (!canRequestPackageInstalls()) {
            return new LaunchResult(
                    LaunchStatus.NEEDS_UNKNOWN_SOURCES_PERMISSION,
                    "Unknown app sources install permission not granted"
            );
        }

        if (!verifiedApkFile.exists() || !verifiedApkFile.isFile() || verifiedApkFile.length() <= 0L) {
            return new LaunchResult(LaunchStatus.INSTALL_LAUNCH_FAILED, "Verified APK file missing");
        }

        PackageInstaller packageInstaller = appContext.getPackageManager().getPackageInstaller();
        PackageInstaller.Session session = null;
        int sessionId = -1;

        try {
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL
            );
            params.setAppPackageName(appContext.getPackageName());
            params.setSize(verifiedApkFile.length());

            sessionId = packageInstaller.createSession(params);
            session = packageInstaller.openSession(sessionId);

            try (InputStream in = new FileInputStream(verifiedApkFile);
                 OutputStream out = session.openWrite("mystore_update.apk", 0, verifiedApkFile.length())) {
                byte[] buffer = new byte[BUFFER_SIZE];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                session.fsync(out);
            }

            Intent callbackIntent = new Intent(appContext, UpdateInstallResultReceiver.class);
            callbackIntent.setAction(UpdateInstallResultReceiver.ACTION_INSTALL_RESULT);

            int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                pendingFlags |= PendingIntent.FLAG_MUTABLE;
            }
            PendingIntent statusPendingIntent = PendingIntent.getBroadcast(
                    appContext,
                    INSTALL_REQUEST_CODE,
                    callbackIntent,
                    pendingFlags
            );

            session.commit(statusPendingIntent.getIntentSender());
            session.close();
            session = null;

            Log.i(UpdateConfig.LOG_TAG, "PackageInstaller session committed | sessionId=" + sessionId);
            return new LaunchResult(LaunchStatus.SESSION_COMMITTED, "Install session committed");
        } catch (IOException | SecurityException | IllegalStateException e) {
            Log.w(UpdateConfig.LOG_TAG, "PackageInstaller session failed | reason=" + e.getClass().getSimpleName());
            if (session != null) {
                try {
                    session.abandon();
                } catch (Exception ignored) {
                }
                try {
                    session.close();
                } catch (Exception ignored) {
                }
            } else if (sessionId != -1) {
                try {
                    packageInstaller.abandonSession(sessionId);
                } catch (Exception ignored) {
                }
            }
            return new LaunchResult(LaunchStatus.INSTALL_LAUNCH_FAILED, e.getMessage());
        }
    }
}
