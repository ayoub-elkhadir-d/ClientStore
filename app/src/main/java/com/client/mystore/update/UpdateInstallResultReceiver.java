package com.client.mystore.update;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.IntentCompat;

/**
 * Receives callbacks from Android's {@link PackageInstaller} session commit.
 *
 * <p>Delivers user-action confirmation intents to the active update UI, and reports cancellations
 * or installation errors without ever prematurely clearing {@code update_required}.</p>
 */
public class UpdateInstallResultReceiver extends BroadcastReceiver {

    public static final String ACTION_INSTALL_RESULT = "com.client.mystore.ACTION_UPDATE_INSTALL_RESULT";

    public interface InstallEventListener {
        void onUserConfirmationRequired(@NonNull Intent confirmIntent);

        void onInstallSucceeded();

        void onInstallCancelled();

        void onInstallFailed(int status, @NonNull String message);
    }

    private static volatile InstallEventListener activeListener;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public static void setListener(@Nullable InstallEventListener listener) {
        activeListener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_INSTALL_RESULT.equals(intent.getAction())) {
            return;
        }

        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        if (statusMessage == null) {
            statusMessage = "";
        }

        Log.i(UpdateConfig.LOG_TAG, "PackageInstaller callback | status=" + status);

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmIntent = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent.class);
            if (confirmIntent == null) {
                dispatchFailure(status, "Missing Android installation confirmation intent");
                return;
            }
            InstallEventListener listener = activeListener;
            if (listener != null) {
                MAIN_HANDLER.post(() -> listener.onUserConfirmationRequired(confirmIntent));
            } else {
                try {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(confirmIntent);
                } catch (Exception e) {
                    Log.w(UpdateConfig.LOG_TAG, "Failed to launch install confirmation activity: "
                            + e.getClass().getSimpleName());
                }
            }
            return;
        }

        if (status == PackageInstaller.STATUS_SUCCESS) {
            // Note: Do NOT clear update_required here. It will only be cleared on the next launch
            // after verifying installed versionCode >= required_version_code.
            InstallEventListener listener = activeListener;
            if (listener != null) {
                MAIN_HANDLER.post(listener::onInstallSucceeded);
            }
            return;
        }

        if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            InstallEventListener listener = activeListener;
            if (listener != null) {
                MAIN_HANDLER.post(listener::onInstallCancelled);
            }
            return;
        }

        dispatchFailure(status, statusMessage);
    }

    private static void dispatchFailure(int status, @NonNull String message) {
        InstallEventListener listener = activeListener;
        if (listener != null) {
            MAIN_HANDLER.post(() -> listener.onInstallFailed(status, message));
        }
    }
}
