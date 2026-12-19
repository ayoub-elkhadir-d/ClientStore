package com.client.mystore;

import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;

import com.client.mystore.update.ApkDownloadManager;
import com.client.mystore.update.ApkInstallationManager;
import com.client.mystore.update.ApkVerifier;
import com.client.mystore.update.UpdateInstallResultReceiver;
import com.client.mystore.update.UpdateManager;
import com.client.mystore.update.UpdatePreferences;
import com.client.mystore.utils.NetworkUtils;
import com.client.mystore.utils.SettingsManager;
import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mandatory Arabic RTL update gate screen.
 *
 * <p>Enforces that the user downloads, verifies, and installs the required APK version before
 * accessing any application screen. Provides no Skip, Later, or Close bypasses, and intercepts
 * Android Back to exit the application cleanly.</p>
 */
public class MandatoryUpdateActivity extends BaseActivity implements UpdateInstallResultReceiver.InstallEventListener {

    private static final String STATE_FEEDBACK = "state_update_feedback";
    private static final String STATE_VERIFIED_APK_PATH = "state_verified_apk_path";
    private static final String STATE_AWAITING_PERMISSION = "state_awaiting_permission";

    private UpdateManager updateManager;
    private ApkDownloadManager downloadManager;
    private ApkVerifier apkVerifier;
    private ApkInstallationManager installationManager;
    private ExecutorService verifyInstallExecutor;

    private TextView tvCurrentVersion;
    private TextView tvRequiredVersion;
    private View cardReleaseNotes;
    private TextView tvReleaseNotes;
    private View layoutProgressContainer;
    private ProgressBar progressDownload;
    private TextView tvProgressStatus;
    private TextView tvProgressDetail;
    private TextView tvFeedback;
    private MaterialButton btnDownloadAndInstall;

    private UpdatePreferences.StoredUpdateState pendingState;
    private boolean operationInProgress = false;
    private String verifiedApkPath = "";
    private boolean awaitingUnknownSourcesPermission = false;

    private final ActivityResultLauncher<Intent> unknownSourcesLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (awaitingUnknownSourcesPermission) {
                    awaitingUnknownSourcesPermission = false;
                    handleReturnFromUnknownSourcesSettings();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SettingsManager.applyTheme(SettingsManager.getInstance(this).getThemeMode());
        super.onCreate(savedInstanceState);

        updateManager = UpdateManager.getInstance(this);
        downloadManager = new ApkDownloadManager(this);
        apkVerifier = new ApkVerifier(this);
        installationManager = new ApkInstallationManager(this);
        verifyInstallExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "MyStore-ApkVerifyInstall");
            t.setDaemon(true);
            return t;
        });

        // Reconcile installed versionCode first; if app has been upgraded, leave gate cleanly
        if (leaveGateIfUpdateSatisfied()) {
            return;
        }

        setContentView(R.layout.activity_mandatory_update);

        initViews();
        setupBackPressBlocking();
        bindPendingUpdateInfo();

        if (savedInstanceState != null) {
            verifiedApkPath = savedInstanceState.getString(STATE_VERIFIED_APK_PATH, "");
            awaitingUnknownSourcesPermission = savedInstanceState.getBoolean(STATE_AWAITING_PERMISSION, false);
            String savedFeedback = savedInstanceState.getString(STATE_FEEDBACK, "");
            if (!savedFeedback.isEmpty()) {
                showFeedback(savedFeedback);
            }
        } else if (!NetworkUtils.isNetworkAvailable(this)) {
            showFeedback(getString(R.string.update_offline_required_message));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        UpdateInstallResultReceiver.setListener(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (leaveGateIfUpdateSatisfied()) {
            return;
        }
        bindPendingUpdateInfo();
        if (!operationInProgress && !NetworkUtils.isNetworkAvailable(this)
                && tvFeedback.getVisibility() != View.VISIBLE) {
            showFeedback(getString(R.string.update_offline_required_message));
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        UpdateInstallResultReceiver.setListener(null);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (downloadManager != null) {
            downloadManager.cancelCurrentDownload();
        }
        if (verifyInstallExecutor != null) {
            verifyInstallExecutor.shutdownNow();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_VERIFIED_APK_PATH, verifiedApkPath);
        outState.putBoolean(STATE_AWAITING_PERMISSION, awaitingUnknownSourcesPermission);
        if (tvFeedback != null && tvFeedback.getVisibility() == View.VISIBLE) {
            outState.putString(STATE_FEEDBACK, tvFeedback.getText().toString());
        }
    }

    private boolean leaveGateIfUpdateSatisfied() {
        updateManager.reconcileInstalledVersionOnLaunch();
        pendingState = updateManager.getPendingUpdateState();
        if (pendingState == null) {
            Intent gateIntent = new Intent(this, AuthGateActivity.class);
            gateIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(gateIntent);
            finish();
            return true;
        }
        return false;
    }

    private void initViews() {
        tvCurrentVersion = findViewById(R.id.tv_update_current_version);
        tvRequiredVersion = findViewById(R.id.tv_update_required_version);
        cardReleaseNotes = findViewById(R.id.card_release_notes);
        tvReleaseNotes = findViewById(R.id.tv_update_release_notes);
        layoutProgressContainer = findViewById(R.id.layout_update_progress);
        progressDownload = findViewById(R.id.progress_update_download);
        tvProgressStatus = findViewById(R.id.tv_update_progress_status);
        tvProgressDetail = findViewById(R.id.tv_update_progress_detail);
        tvFeedback = findViewById(R.id.tv_update_feedback);
        btnDownloadAndInstall = findViewById(R.id.btn_download_and_install);

        btnDownloadAndInstall.setOnClickListener(v -> startDownloadVerifyAndInstall());
    }

    private void setupBackPressBlocking() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Never allow navigating back to MainActivity or any protected screen
                finishAffinity();
            }
        });
    }

    private void bindPendingUpdateInfo() {
        if (pendingState == null) {
            return;
        }
        long installedCode = updateManager.getInstalledVersionCode();
        String installedName = updateManager.getInstalledVersionName();
        tvCurrentVersion.setText(getString(R.string.update_version_format, installedName, installedCode));

        String reqName = !pendingState.getRequiredVersionName().isEmpty()
                ? pendingState.getRequiredVersionName()
                : String.valueOf(pendingState.getRequiredVersionCode());
        tvRequiredVersion.setText(getString(
                R.string.update_version_format,
                reqName,
                pendingState.getRequiredVersionCode()
        ));

        String notes = pendingState.getRequiredReleaseNotes();
        if (!notes.isEmpty()) {
            tvReleaseNotes.setText(notes);
            cardReleaseNotes.setVisibility(View.VISIBLE);
        } else {
            tvReleaseNotes.setText(R.string.update_default_release_notes);
            cardReleaseNotes.setVisibility(View.VISIBLE);
        }
    }

    private void startDownloadVerifyAndInstall() {
        if (operationInProgress || pendingState == null) {
            return;
        }

        // Step 1: Verify internet connectivity
        if (!NetworkUtils.isNetworkAvailable(this)) {
            showFeedback(getString(R.string.update_offline_required_message));
            return;
        }

        clearFeedback();
        setBusyState(true, getString(R.string.update_status_preparing), "", true, 0);

        final UpdatePreferences.StoredUpdateState target = pendingState;

        // Step 2 & 3: Download APK from configured GitHub Releases URL with real progress
        downloadManager.downloadApkAsync(
                target.getRequiredApkUrl(),
                target.getRequiredVersionCode(),
                (bytesDownloaded, totalBytes, percent) -> runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (percent >= 0 && totalBytes > 0L) {
                        String detail = String.format(
                                Locale.US,
                                "%d%% • %.2f / %.2f MB",
                                percent,
                                bytesDownloaded / (1024.0 * 1024.0),
                                totalBytes / (1024.0 * 1024.0)
                        );
                        setBusyState(true, getString(R.string.update_status_downloading), detail, false, percent);
                    } else {
                        String detail = String.format(
                                Locale.US,
                                "%.2f MB",
                                bytesDownloaded / (1024.0 * 1024.0)
                        );
                        setBusyState(true, getString(R.string.update_status_downloading), detail, true, 0);
                    }
                }),
                downloadResult -> runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!downloadResult.isSuccess() || downloadResult.getApkFile() == null) {
                        setBusyState(false, "", "", false, 0);
                        showFeedback(mapDownloadError(downloadResult.getStatus()));
                        return;
                    }
                    verifyAndInstallDownloadedApk(downloadResult.getApkFile(), target);
                })
        );
    }

    private void verifyAndInstallDownloadedApk(
            @NonNull File apkFile,
            @NonNull UpdatePreferences.StoredUpdateState target
    ) {
        setBusyState(true, getString(R.string.update_status_verifying), "", true, 0);

        verifyInstallExecutor.execute(() -> {
            ApkVerifier.VerificationResult verification = apkVerifier.verify(
                    apkFile,
                    target.getRequiredApkSha256(),
                    target.getRequiredVersionCode()
            );

            if (!verification.isValid()) {
                // Delete rejected APK immediately
                //noinspection ResultOfMethodCallIgnored
                apkFile.delete();
                verifiedApkPath = "";
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setBusyState(false, "", "", false, 0);
                    showFeedback(mapVerificationError(verification.getStatus()));
                });
                return;
            }

            verifiedApkPath = apkFile.getAbsolutePath();

            if (!installationManager.canRequestPackageInstalls()) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setBusyState(false, "", "", false, 0);
                    awaitingUnknownSourcesPermission = true;
                    showFeedback(getString(R.string.update_permission_unknown_sources_needed));
                    try {
                        unknownSourcesLauncher.launch(installationManager.createUnknownSourcesSettingsIntent());
                    } catch (Exception e) {
                        awaitingUnknownSourcesPermission = false;
                        showFeedback(getString(R.string.update_error_install_launch_failed));
                    }
                });
                return;
            }

            commitVerifiedApkOnBackground(apkFile);
        });
    }

    private void handleReturnFromUnknownSourcesSettings() {
        if (!installationManager.canRequestPackageInstalls()) {
            showFeedback(getString(R.string.update_permission_unknown_sources_denied));
            return;
        }
        if (verifiedApkPath == null || verifiedApkPath.isEmpty() || pendingState == null) {
            return;
        }
        File apkFile = new File(verifiedApkPath);
        if (!apkFile.exists()) {
            verifiedApkPath = "";
            return;
        }
        clearFeedback();
        verifyAndInstallDownloadedApk(apkFile, pendingState);
    }

    private void commitVerifiedApkOnBackground(@NonNull File verifiedApkFile) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            setBusyState(true, getString(R.string.update_status_installing), "", true, 0);
        });

        ApkInstallationManager.LaunchResult launchResult =
                installationManager.commitVerifiedApkInstall(verifiedApkFile);

        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (launchResult.getStatus() == ApkInstallationManager.LaunchStatus.NEEDS_UNKNOWN_SOURCES_PERMISSION) {
                setBusyState(false, "", "", false, 0);
                awaitingUnknownSourcesPermission = true;
                showFeedback(getString(R.string.update_permission_unknown_sources_needed));
                try {
                    unknownSourcesLauncher.launch(installationManager.createUnknownSourcesSettingsIntent());
                } catch (Exception e) {
                    awaitingUnknownSourcesPermission = false;
                    showFeedback(getString(R.string.update_error_install_launch_failed));
                }
            } else if (launchResult.getStatus() != ApkInstallationManager.LaunchStatus.SESSION_COMMITTED) {
                setBusyState(false, "", "", false, 0);
                showFeedback(getString(R.string.update_error_install_launch_failed));
            }
            // When SESSION_COMMITTED, wait for UpdateInstallResultReceiver to trigger system confirmation
        });
    }

    @Override
    public void onUserConfirmationRequired(@NonNull Intent confirmIntent) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        try {
            startActivity(confirmIntent);
        } catch (Exception e) {
            setBusyState(false, "", "", false, 0);
            showFeedback(getString(R.string.update_error_install_launch_failed));
        }
    }

    @Override
    public void onInstallSucceeded() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        // Never assume state should clear without re-verifying installed versionCode
        if (!leaveGateIfUpdateSatisfied()) {
            setBusyState(false, "", "", false, 0);
        }
    }

    @Override
    public void onInstallCancelled() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        setBusyState(false, "", "", false, 0);
        showFeedback(getString(R.string.update_error_install_cancelled));
    }

    @Override
    public void onInstallFailed(int status, @NonNull String message) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        setBusyState(false, "", "", false, 0);
        if (status == PackageInstaller.STATUS_FAILURE_STORAGE) {
            showFeedback(getString(R.string.update_error_insufficient_storage));
        } else if (status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE
                || status == PackageInstaller.STATUS_FAILURE_CONFLICT) {
            showFeedback(getString(R.string.update_error_signature_mismatch));
        } else if (status == PackageInstaller.STATUS_FAILURE_INVALID) {
            showFeedback(getString(R.string.update_error_invalid_apk));
        } else {
            showFeedback(getString(R.string.update_error_install_failed));
        }
    }

    private String mapDownloadError(@NonNull ApkDownloadManager.Status status) {
        switch (status) {
            case NO_INTERNET:
                return getString(R.string.update_offline_required_message);
            case INVALID_URL:
                return getString(R.string.update_error_invalid_url);
            case INSUFFICIENT_STORAGE:
                return getString(R.string.update_error_insufficient_storage);
            case DOWNLOAD_INTERRUPTED:
            case HTTP_ERROR:
            case CANCELLED:
            default:
                return getString(R.string.update_error_download_failed);
        }
    }

    private String mapVerificationError(@NonNull ApkVerifier.Status status) {
        switch (status) {
            case CHECKSUM_MISMATCH:
                return getString(R.string.update_error_checksum_mismatch);
            case PACKAGE_NAME_MISMATCH:
                return getString(R.string.update_error_package_mismatch);
            case VERSION_CODE_TOO_LOW:
                return getString(R.string.update_error_version_too_low);
            case SIGNATURE_MISMATCH:
                return getString(R.string.update_error_signature_mismatch);
            case FILE_MISSING:
            case IO_ERROR:
            case INVALID_APK:
            default:
                return getString(R.string.update_error_invalid_apk);
        }
    }

    private void setBusyState(
            boolean busy,
            @NonNull String statusText,
            @NonNull String detailText,
            boolean indeterminate,
            int progressPercent
    ) {
        operationInProgress = busy;
        btnDownloadAndInstall.setEnabled(!busy);
        if (busy) {
            layoutProgressContainer.setVisibility(View.VISIBLE);
            progressDownload.setIndeterminate(indeterminate);
            if (!indeterminate) {
                progressDownload.setMax(100);
                progressDownload.setProgress(Math.max(0, Math.min(100, progressPercent)));
            }
            tvProgressStatus.setText(statusText);
            if (!detailText.isEmpty()) {
                tvProgressDetail.setText(detailText);
                tvProgressDetail.setVisibility(View.VISIBLE);
            } else {
                tvProgressDetail.setVisibility(View.GONE);
            }
        } else {
            layoutProgressContainer.setVisibility(View.GONE);
        }
    }

    private void showFeedback(@NonNull String message) {
        tvFeedback.setText(message);
        tvFeedback.setVisibility(View.VISIBLE);
    }

    private void clearFeedback() {
        tvFeedback.setText("");
        tvFeedback.setVisibility(View.GONE);
    }
}
