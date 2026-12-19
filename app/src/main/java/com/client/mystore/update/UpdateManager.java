package com.client.mystore.update;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.pm.PackageInfoCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Coordinates remote update checks against GitHub {@code versions.json}, persistent mandatory
 * update state, installed version reconciliation, and temporary APK cleanup.
 *
 * <p>Single-flight deduplication ensures concurrent update checks share one network request
 * without race conditions.</p>
 */
public class UpdateManager {

    public interface UpdateCallback {
        void onResult(@NonNull UpdateCheckResult result);
    }

    public interface CallbackDispatcher {
        void dispatch(@NonNull Runnable runnable);
    }

    public interface InstalledAppInfoProvider {
        long getInstalledVersionCode();

        @NonNull
        String getInstalledVersionName();

        @NonNull
        String getPackageName();
    }

    public interface TempApkCleaner {
        void cleanTempUpdateFiles();
    }

    private static volatile UpdateManager instance;

    private final UpdateConfig config;
    private final UpdatePreferences preferences;
    private final GitHubUpdateRepository repository;
    private final InstalledAppInfoProvider appInfoProvider;
    private final TempApkCleaner tempApkCleaner;
    private final ExecutorService executor;
    private final CallbackDispatcher callbackDispatcher;

    private final Object checkLock = new Object();
    private boolean checkInProgress = false;
    private final List<UpdateCallback> pendingCallbacks = new ArrayList<>();

    private UpdateManager(@NonNull Context context) {
        Context appCtx = context.getApplicationContext();
        this.config = UpdateConfig.getDefault();
        this.preferences = new UpdatePreferences(appCtx);
        this.repository = new GitHubUpdateRepository(appCtx);
        this.appInfoProvider = new AndroidInstalledAppInfoProvider(appCtx);
        this.tempApkCleaner = () -> ApkDownloadManager.cleanupUpdateDirectory(appCtx);
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "MyStore-UpdateCheck");
            t.setDaemon(true);
            return t;
        });
        Handler mainHandler = new Handler(Looper.getMainLooper());
        this.callbackDispatcher = mainHandler::post;
    }

    /**
     * Package-private constructor for deterministic JVM unit tests.
     */
    UpdateManager(
            @NonNull UpdateConfig config,
            @NonNull UpdatePreferences preferences,
            @NonNull GitHubUpdateRepository repository,
            @NonNull InstalledAppInfoProvider appInfoProvider,
            @NonNull TempApkCleaner tempApkCleaner,
            @NonNull ExecutorService executor,
            @NonNull CallbackDispatcher callbackDispatcher
    ) {
        this.config = config;
        this.preferences = preferences;
        this.repository = repository;
        this.appInfoProvider = appInfoProvider;
        this.tempApkCleaner = tempApkCleaner;
        this.executor = executor;
        this.callbackDispatcher = callbackDispatcher;
    }

    public static UpdateManager getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (UpdateManager.class) {
                if (instance == null) {
                    instance = new UpdateManager(context);
                }
            }
        }
        return instance;
    }

    @NonNull
    public UpdateConfig getConfig() {
        return config;
    }

    @NonNull
    public UpdatePreferences getPreferences() {
        return preferences;
    }

    public long getInstalledVersionCode() {
        return appInfoProvider.getInstalledVersionCode();
    }

    @NonNull
    public String getInstalledVersionName() {
        return appInfoProvider.getInstalledVersionName();
    }

    /**
     * Reconciles persisted update state against the actually installed application {@code versionCode}.
     *
     * <p>Clears {@code update_required} and removes temporary APK files ONLY when
     * {@code installedVersionCode >= requiredVersionCode}.</p>
     *
     * @return {@code true} if an outdated pending update was cleared after successful upgrade.
     */
    public boolean reconcileInstalledVersionOnLaunch() {
        long installedCode = appInfoProvider.getInstalledVersionCode();
        boolean cleared = preferences.clearIfSatisfiedByInstalledVersion(installedCode);
        if (cleared) {
            logSafeInfo("Installed versionCode=" + installedCode
                    + " satisfied mandatory update; clearing state and cleaning temporary APK files");
            try {
                tempApkCleaner.cleanTempUpdateFiles();
            } catch (Exception e) {
                logSafeWarn("Temporary APK cleanup warning: " + e.getClass().getSimpleName());
            }
        }
        return cleared;
    }

    /**
     * Checks synchronously whether a mandatory update is currently pending for the installed app.
     * Never trusts {@code update_required} alone without comparing {@code installedVersionCode}.
     */
    public boolean isMandatoryUpdatePending() {
        reconcileInstalledVersionOnLaunch();
        long installedCode = appInfoProvider.getInstalledVersionCode();
        return preferences.getPendingUpdate(installedCode) != null;
    }

    @Nullable
    public UpdatePreferences.StoredUpdateState getPendingUpdateState() {
        reconcileInstalledVersionOnLaunch();
        long installedCode = appInfoProvider.getInstalledVersionCode();
        return preferences.getPendingUpdate(installedCode);
    }

    /**
     * Asynchronous single-flight update check. Runs off the main thread and coalesces concurrent callers.
     */
    public void checkForUpdates(@Nullable UpdateCallback callback) {
        boolean shouldStart;
        synchronized (checkLock) {
            if (callback != null) {
                pendingCallbacks.add(callback);
            }
            if (checkInProgress) {
                shouldStart = false;
            } else {
                checkInProgress = true;
                shouldStart = true;
            }
        }

        if (!shouldStart) {
            return;
        }

        executor.execute(() -> {
            UpdateCheckResult result = checkForUpdatesSync();

            List<UpdateCallback> toNotify;
            synchronized (checkLock) {
                checkInProgress = false;
                toNotify = new ArrayList<>(pendingCallbacks);
                pendingCallbacks.clear();
            }

            callbackDispatcher.dispatch(() -> {
                for (UpdateCallback cb : toNotify) {
                    cb.onResult(result);
                }
            });
        });
    }

    /**
     * Performs the complete update check synchronously. Must be invoked on a background thread.
     */
    @NonNull
    public UpdateCheckResult checkForUpdatesSync() {
        reconcileInstalledVersionOnLaunch();

        long installedCode = appInfoProvider.getInstalledVersionCode();
        String installedName = appInfoProvider.getInstalledVersionName();

        // Offline path: preserve stored update state strictly; never allow offline bypass
        if (!repository.isConnected()) {
            UpdatePreferences.StoredUpdateState pending = preferences.getPendingUpdate(installedCode);
            if (pending != null) {
                logSafeInfo("Offline launch blocked by pending mandatory update | installed="
                        + installedCode + " | required=" + pending.getRequiredVersionCode());
                return UpdateCheckResult.updateRequired(
                        installedCode,
                        installedName,
                        pending,
                        true,
                        "Mandatory update pending while offline"
                );
            }
            return UpdateCheckResult.upToDate(
                    installedCode,
                    installedName,
                    "Offline with no pending mandatory update"
            );
        }

        // Online path: fetch latest versions.json from GitHub
        GitHubUpdateRepository.FetchResult fetchResult = repository.fetchLatestMetadata();
        if (fetchResult.isSuccess() && fetchResult.getMetadata() != null) {
            UpdateMetadata remote = fetchResult.getMetadata();
            if (remote.getLatestVersionCode() > installedCode) {
                // Persist synchronously BEFORE returning so UpdateActivity never launches without persisted state
                UpdatePreferences.StoredUpdateState saved = preferences.recordMandatoryUpdate(remote);
                logSafeInfo("Mandatory update detected and persisted | installed=" + installedCode
                        + " | required=" + saved.getRequiredVersionCode());
                return UpdateCheckResult.updateRequired(
                        installedCode,
                        installedName,
                        saved,
                        false,
                        "New mandatory version available"
                );
            }

            // Remote latestVersionCode <= installedCode; still check whether a HIGHER required version
            // was already persisted earlier (highest outstanding requiredVersionCode must not decrease).
            UpdatePreferences.StoredUpdateState existingPending = preferences.getPendingUpdate(installedCode);
            if (existingPending != null) {
                logSafeInfo("Preserving higher previously persisted mandatory version | installed="
                        + installedCode + " | required=" + existingPending.getRequiredVersionCode());
                return UpdateCheckResult.updateRequired(
                        installedCode,
                        installedName,
                        existingPending,
                        false,
                        "Preserved higher outstanding required version"
                );
            }

            logSafeInfo("Application is up to date | installed=" + installedCode
                    + " | remote=" + remote.getLatestVersionCode());
            return UpdateCheckResult.upToDate(
                    installedCode,
                    installedName,
                    "Installed version is up to date"
            );
        }

        // GitHub temporarily unavailable / network error / invalid metadata:
        // NEVER clear stored update state.
        UpdatePreferences.StoredUpdateState existingPending = preferences.getPendingUpdate(installedCode);
        if (existingPending != null) {
            logSafeWarn("GitHub update metadata unavailable (" + fetchResult.getStatus()
                    + "); preserving pending mandatory update | required="
                    + existingPending.getRequiredVersionCode());
            return UpdateCheckResult.updateRequired(
                    installedCode,
                    installedName,
                    existingPending,
                    fetchResult.getStatus() == GitHubUpdateRepository.FetchStatus.NO_INTERNET,
                    fetchResult.getDetail()
            );
        }

        logSafeWarn("GitHub update metadata unavailable (" + fetchResult.getStatus()
                + ") and no update is pending; allowing normal launch");
        return UpdateCheckResult.upToDate(
                installedCode,
                installedName,
                "Update metadata unavailable with no pending update: " + fetchResult.getDetail()
        );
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

    private static final class AndroidInstalledAppInfoProvider implements InstalledAppInfoProvider {
        private final Context appContext;

        AndroidInstalledAppInfoProvider(Context appContext) {
            this.appContext = appContext;
        }

        @Override
        public long getInstalledVersionCode() {
            try {
                PackageInfo info = appContext.getPackageManager()
                        .getPackageInfo(appContext.getPackageName(), 0);
                return PackageInfoCompat.getLongVersionCode(info);
            } catch (PackageManager.NameNotFoundException e) {
                return 0L;
            }
        }

        @NonNull
        @Override
        public String getInstalledVersionName() {
            try {
                PackageInfo info = appContext.getPackageManager()
                        .getPackageInfo(appContext.getPackageName(), 0);
                return info.versionName != null ? info.versionName : "1.0";
            } catch (PackageManager.NameNotFoundException e) {
                return "1.0";
            }
        }

        @NonNull
        @Override
        public String getPackageName() {
            return appContext.getPackageName();
        }
    }
}
