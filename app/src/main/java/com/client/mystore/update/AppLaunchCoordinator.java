package com.client.mystore.update;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.AuthGateActivity;
import com.client.mystore.MandatoryUpdateActivity;
import com.client.mystore.auth.AppAuthManager;
import com.client.mystore.auth.AuthCheckResult;

import java.lang.ref.WeakReference;

/**
 * Coordinates the strict launch and foreground-return verification pipeline:
 *
 * <pre>
 * Installed version reconciliation
 *   -> Google authentication check
 *   -> GitHub account authorization check
 *   -> GitHub mandatory update check (with persistent offline enforcement)
 *   -> Normal application access
 * </pre>
 *
 * <p>Guarantees that account authorization executes before update verification on online launches,
 * and that no protected application screen is displayed until both gates succeed.</p>
 */
public class AppLaunchCoordinator {

    public enum OutcomeType {
        SHOW_SIGN_IN,
        SESSION_EXPIRED,
        AUTH_BLOCKED,
        UPDATE_REQUIRED,
        PROCEED_TO_APP
    }

    public static final class LaunchOutcome {
        private final OutcomeType type;
        private final AuthCheckResult authResult;
        private final UpdateCheckResult updateResult;

        private LaunchOutcome(
                @NonNull OutcomeType type,
                @Nullable AuthCheckResult authResult,
                @Nullable UpdateCheckResult updateResult
        ) {
            this.type = type;
            this.authResult = authResult;
            this.updateResult = updateResult;
        }

        @NonNull
        public static LaunchOutcome showSignIn() {
            return new LaunchOutcome(OutcomeType.SHOW_SIGN_IN, null, null);
        }

        @NonNull
        public static LaunchOutcome sessionExpired() {
            return new LaunchOutcome(OutcomeType.SESSION_EXPIRED, null, null);
        }

        @NonNull
        public static LaunchOutcome authBlocked(@NonNull AuthCheckResult authResult) {
            return new LaunchOutcome(OutcomeType.AUTH_BLOCKED, authResult, null);
        }

        @NonNull
        public static LaunchOutcome updateRequired(@NonNull UpdateCheckResult updateResult) {
            return new LaunchOutcome(OutcomeType.UPDATE_REQUIRED, null, updateResult);
        }

        @NonNull
        public static LaunchOutcome proceedToApp(@NonNull UpdateCheckResult updateResult) {
            return new LaunchOutcome(OutcomeType.PROCEED_TO_APP, null, updateResult);
        }

        @NonNull
        public OutcomeType getType() {
            return type;
        }

        @Nullable
        public AuthCheckResult getAuthResult() {
            return authResult;
        }

        @Nullable
        public UpdateCheckResult getUpdateResult() {
            return updateResult;
        }
    }

    public interface LaunchCallback {
        void onOutcome(@NonNull LaunchOutcome outcome);
    }

    interface NavigationBlocker {
        void blockToAuth(@NonNull AuthCheckResult result);

        void blockToMandatoryUpdate(@NonNull UpdateCheckResult result);
    }

    private static volatile AppLaunchCoordinator instance;

    private final Context appContext;
    private final AppAuthManager authManager;
    private final UpdateManager updateManager;
    private final Handler mainHandler;
    private final NavigationBlocker navigationBlocker;

    // Strictly in-memory flag confirming BOTH auth and update gates passed in the current process
    private volatile boolean launchGatePassed = false;
    private volatile boolean offlineModeActive = false;

    // Foreground/background lifecycle tracking
    private boolean lifecycleRegistered = false;
    private int startedActivities = 0;
    private boolean isChangingConfigurations = false;
    private WeakReference<Activity> currentActivityRef = new WeakReference<>(null);

    private AppLaunchCoordinator(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.authManager = AppAuthManager.getInstance(this.appContext);
        this.updateManager = UpdateManager.getInstance(this.appContext);
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.navigationBlocker = new NavigationBlocker() {
            @Override
            public void blockToAuth(@NonNull AuthCheckResult result) {
                authManager.blockAccessImmediately(result);
            }

            @Override
            public void blockToMandatoryUpdate(@NonNull UpdateCheckResult result) {
                routeToMandatoryUpdateImmediately();
            }
        };
    }

    /**
     * Package-private constructor for deterministic JVM unit tests.
     */
    AppLaunchCoordinator(
            @NonNull AppAuthManager authManager,
            @NonNull UpdateManager updateManager,
            @NonNull NavigationBlocker navigationBlocker
    ) {
        this.appContext = null;
        this.authManager = authManager;
        this.updateManager = updateManager;
        this.mainHandler = null;
        this.navigationBlocker = navigationBlocker;
    }

    public static AppLaunchCoordinator getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (AppLaunchCoordinator.class) {
                if (instance == null) {
                    instance = new AppLaunchCoordinator(context);
                }
            }
        }
        return instance;
    }

    public boolean isLaunchGatePassed() {
        return launchGatePassed;
    }

    public void resetLaunchGate() {
        launchGatePassed = false;
        offlineModeActive = false;
        authManager.resetInMemoryAuthorization();
    }

    /**
     * Allows entering and displaying the app when no internet connection is available.
     */
    public void enterOfflineMode() {
        offlineModeActive = true;
        authManager.grantOfflineSessionAccess();
        launchGatePassed = true;
    }

    /**
     * Evaluates the full launch pipeline for a returning or first-time user:
     * Reconcile installed version -> Google Sign-In check -> GitHub Auth -> GitHub Update Check.
     */
    public void evaluateLaunch(@NonNull LaunchCallback callback) {
        launchGatePassed = false;

        // Step 0: Reconcile installed versionCode (clears update_required ONLY if upgraded!)
        updateManager.reconcileInstalledVersionOnLaunch();

        // Step 1: Verify Google account presence
        if (!authManager.hasStoredSession()) {
            callback.onOutcome(LaunchOutcome.showSignIn());
            return;
        }

        // Step 2: Account authorization (online GitHub allowlist if connected; offline continuity if previously authorized)
        authManager.verifyStoredSession(authResult -> {
            if (authResult.getStatus() == AuthCheckResult.Status.SESSION_EXPIRED) {
                launchGatePassed = false;
                callback.onOutcome(LaunchOutcome.sessionExpired());
                return;
            }
            if (!authResult.isAuthorized()) {
                launchGatePassed = false;
                callback.onOutcome(LaunchOutcome.authBlocked(authResult));
                return;
            }

            // Step 3: Mandatory remote update verification (and persistent offline update gate)
            runUpdateGateAfterAuthorization(callback);
        });
    }

    /**
     * Evaluates a newly received Google ID token followed immediately by GitHub authorization
     * and mandatory update verification.
     */
    public void verifyNewGoogleIdTokenAndCheckUpdate(
            @NonNull String idToken,
            @Nullable String expectedNonce,
            @NonNull LaunchCallback callback
    ) {
        launchGatePassed = false;
        updateManager.reconcileInstalledVersionOnLaunch();

        authManager.verifyNewGoogleIdToken(idToken, expectedNonce, authResult -> {
            if (!authResult.isAuthorized()) {
                launchGatePassed = false;
                callback.onOutcome(LaunchOutcome.authBlocked(authResult));
                return;
            }
            runUpdateGateAfterAuthorization(callback);
        });
    }

    /**
     * Evaluates manual authorization retry from AuthGateActivity followed by update verification.
     */
    public void verifyManualRetryAndCheckUpdate(@NonNull LaunchCallback callback) {
        launchGatePassed = false;
        updateManager.reconcileInstalledVersionOnLaunch();

        authManager.verifyStoredSessionForManualRetry(authResult -> {
            if (authResult.getStatus() == AuthCheckResult.Status.SESSION_EXPIRED) {
                launchGatePassed = false;
                callback.onOutcome(LaunchOutcome.sessionExpired());
                return;
            }
            if (!authResult.isAuthorized()) {
                launchGatePassed = false;
                callback.onOutcome(LaunchOutcome.authBlocked(authResult));
                return;
            }
            runUpdateGateAfterAuthorization(callback);
        });
    }

    private void runUpdateGateAfterAuthorization(@NonNull LaunchCallback callback) {
        updateManager.checkForUpdates(updateResult -> {
            if (updateResult.isUpdateRequired()) {
                launchGatePassed = false;
                callback.onOutcome(LaunchOutcome.updateRequired(updateResult));
                return;
            }
            launchGatePassed = true;
            callback.onOutcome(LaunchOutcome.proceedToApp(updateResult));
        });
    }

    /**
     * Registers global Activity lifecycle monitoring so returning from background re-evaluates
     * both GitHub authorization and GitHub mandatory update status.
     */
    public synchronized void registerLifecycleMonitor(@Nullable Application application) {
        if (lifecycleRegistered || application == null) {
            return;
        }
        lifecycleRegistered = true;

        application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
            }

            @Override
            public void onActivityStarted(@NonNull Activity activity) {
                boolean returningFromBackground = (startedActivities == 0) && !isChangingConfigurations;
                startedActivities++;
                currentActivityRef = new WeakReference<>(activity);
                authManager.trackActiveActivity(activity);

                if (returningFromBackground
                        && !(activity instanceof AuthGateActivity)
                        && !(activity instanceof MandatoryUpdateActivity)) {
                    performBackgroundReturnVerification();
                }
            }

            @Override
            public void onActivityResumed(@NonNull Activity activity) {
                currentActivityRef = new WeakReference<>(activity);
                authManager.trackActiveActivity(activity);
            }

            @Override
            public void onActivityPaused(@NonNull Activity activity) {
            }

            @Override
            public void onActivityStopped(@NonNull Activity activity) {
                isChangingConfigurations = activity.isChangingConfigurations();
                startedActivities = Math.max(0, startedActivities - 1);
            }

            @Override
            public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(@NonNull Activity activity) {
                Activity tracked = currentActivityRef.get();
                if (tracked == activity) {
                    currentActivityRef.clear();
                }
                authManager.clearTrackedActivity(activity);
            }
        });
    }

    /**
     * Re-checks authorization and mandatory update status whenever the app returns to foreground.
     */
    void performBackgroundReturnVerification() {
        updateManager.reconcileInstalledVersionOnLaunch();

        if (offlineModeActive) {
            if (updateManager.isMandatoryUpdatePending()) {
                launchGatePassed = false;
                updateManager.checkForUpdates(updateResult -> {
                    if (updateResult.isUpdateRequired()) {
                        navigationBlocker.blockToMandatoryUpdate(updateResult);
                    }
                });
            }
            return;
        }

        if (!authManager.hasStoredSession()) {
            launchGatePassed = false;
            navigationBlocker.blockToAuth(new AuthCheckResult(
                    AuthCheckResult.Status.SIGN_IN_REQUIRED,
                    "",
                    "No stored Google session"
            ));
            return;
        }

        // Account authorization always runs first on foreground return
        authManager.verifyStoredSession(authResult -> {
            if (!authResult.isAuthorized()) {
                launchGatePassed = false;
                navigationBlocker.blockToAuth(authResult);
                return;
            }

            // Follow with mandatory update verification
            updateManager.checkForUpdates(updateResult -> {
                if (updateResult.isUpdateRequired()) {
                    launchGatePassed = false;
                    navigationBlocker.blockToMandatoryUpdate(updateResult);
                }
            });
        });
    }

    private void routeToMandatoryUpdateImmediately() {
        launchGatePassed = false;
        if (mainHandler == null) {
            return;
        }
        mainHandler.post(() -> {
            Activity active = currentActivityRef.get();
            if (active instanceof MandatoryUpdateActivity) {
                return;
            }
            Context launchCtx = (active != null && !active.isFinishing() && !active.isDestroyed())
                    ? active
                    : appContext;
            if (launchCtx == null) {
                return;
            }

            Log.i(UpdateConfig.LOG_TAG, "Enforcing mandatory update gate from foreground return");
            Intent intent = new Intent(launchCtx, MandatoryUpdateActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            launchCtx.startActivity(intent);

            if (active != null && !active.isFinishing()) {
                active.finish();
            }
        });
    }
}
