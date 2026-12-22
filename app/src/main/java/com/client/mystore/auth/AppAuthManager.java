package com.client.mystore.auth;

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

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Central coordinator for Google Gmail authentication, cryptographic Google ID token validation,
 * encrypted session persistence, online GitHub email allowlist checks, offline continuity for
 * previously authorized sessions, temporary GitHub outage preservation, sign-out, and
 * foreground-return revocation enforcement.
 */
public final class AppAuthManager {

    public interface AuthCallback {
        void onResult(@NonNull AuthCheckResult result);
    }

    interface ClientIdProvider {
        String getWebClientId();
    }

    interface CallbackDispatcher {
        void dispatch(Runnable runnable);
    }

    interface AccessBlocker {
        void block(@NonNull AuthCheckResult result);
    }

    private static volatile AppAuthManager instance;

    private final Context appContext;
    private final GoogleIdTokenVerifier tokenVerifier;
    private final GitHubAuthRepository gitHubRepository;
    private final AuthSessionStore sessionStore;
    private final ClientIdProvider clientIdProvider;
    private final ExecutorService executor;
    private final CallbackDispatcher callbackDispatcher;
    private final AccessBlocker accessBlocker;
    private final Handler mainHandler;

    // Strictly in-memory session authorization flag for the current process launch
    private volatile boolean sessionAuthorized = false;
    private volatile String activeAuthorizedEmail = "";

    // Single-flight deduplication for background verification checks
    private final Object checkLock = new Object();
    private boolean autoCheckInProgress = false;
    private final List<AuthCallback> pendingAutoCallbacks = new ArrayList<>();
    private boolean manualRetryInProgress = false;
    private final List<AuthCallback> pendingManualCallbacks = new ArrayList<>();

    // Foreground/background lifecycle tracking
    private boolean lifecycleRegistered = false;
    private int startedActivities = 0;
    private boolean isChangingConfigurations = false;
    private WeakReference<Activity> currentActivityRef = new WeakReference<>(null);

    private AppAuthManager(Context context) {
        this.appContext = context.getApplicationContext();
        AuthConfig config = AuthConfig.getDefault();
        this.tokenVerifier = new GoogleIdTokenVerifier(config);
        this.gitHubRepository = new GitHubAuthRepository(this.appContext);
        this.sessionStore = new AuthSessionStore(this.appContext);
        this.clientIdProvider = () -> AuthConfig.getGoogleWebClientId(this.appContext);
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "MyStore-AuthVerify");
            t.setDaemon(true);
            return t;
        });
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.callbackDispatcher = mainHandler::post;
        this.accessBlocker = this::blockAccessImmediately;
    }

    /**
     * Package-private constructor for deterministic JVM unit tests.
     */
    AppAuthManager(
            GoogleIdTokenVerifier tokenVerifier,
            GitHubAuthRepository gitHubRepository,
            AuthSessionStore sessionStore,
            ClientIdProvider clientIdProvider,
            ExecutorService executor,
            CallbackDispatcher callbackDispatcher,
            AccessBlocker accessBlocker
    ) {
        this.appContext = null;
        this.tokenVerifier = tokenVerifier;
        this.gitHubRepository = gitHubRepository;
        this.sessionStore = sessionStore;
        this.clientIdProvider = clientIdProvider;
        this.executor = executor;
        this.mainHandler = null;
        this.callbackDispatcher = callbackDispatcher;
        this.accessBlocker = accessBlocker;
    }

    public static AppAuthManager getInstance(Context context) {
        if (instance == null) {
            synchronized (AppAuthManager.class) {
                if (instance == null) {
                    instance = new AppAuthManager(context);
                }
            }
        }
        return instance;
    }

    public boolean isSessionAuthorized() {
        return sessionAuthorized;
    }

    public void resetInMemoryAuthorization() {
        sessionAuthorized = false;
    }

    /**
     * Grants in-memory session access when launching the app offline without requiring an
     * active internet connection.
     */
    public void grantOfflineSessionAccess() {
        sessionAuthorized = true;
    }

    public boolean hasStoredSession() {
        return sessionStore.hasStoredSession();
    }

    public String getSignedInEmail() {
        if (activeAuthorizedEmail != null && !activeAuthorizedEmail.isEmpty()) {
            return activeAuthorizedEmail;
        }
        VerifiedGoogleAccount stored = sessionStore.loadSession();
        return stored != null ? stored.getEmail() : "";
    }

    public String getGoogleWebClientId() {
        return clientIdProvider.getWebClientId();
    }

    /**
     * Verifies a newly obtained Google ID token cryptographically, checks the verified email
     * against GitHub {@code allowed-users.txt}, and persists the verified session + authorization
     * state securely.
     */
    public void verifyNewGoogleIdToken(
            @NonNull String idToken,
            @Nullable String expectedNonce,
            @NonNull AuthCallback callback
    ) {
        executor.execute(() -> {
            String clientId = clientIdProvider.getWebClientId();
            if (!AuthConfig.isValidGoogleWebClientId(clientId)) {
                sessionAuthorized = false;
                dispatchResult(callback, new AuthCheckResult(
                        AuthCheckResult.Status.MISSING_CLIENT_ID,
                        "",
                        "Google Web Client ID is not configured"
                ));
                return;
            }

            if (!gitHubRepository.isConnected()) {
                sessionAuthorized = false;
                dispatchResult(callback, new AuthCheckResult(
                        AuthCheckResult.Status.NO_INTERNET,
                        "",
                        "No active internet connection"
                ));
                return;
            }

            GoogleIdTokenVerifier.VerificationOutcome tokenOutcome =
                    tokenVerifier.verify(idToken, clientId, expectedNonce);

            logSafeInfo("Google ID token cryptographic verification | status=" + tokenOutcome.getStatus()
                    + " | reason=" + tokenOutcome.getSanitizedReason());

            if (!tokenOutcome.isValid()) {
                sessionAuthorized = false;
                AuthCheckResult.Status status;
                switch (tokenOutcome.getStatus()) {
                    case EXPIRED:
                        status = AuthCheckResult.Status.SESSION_EXPIRED;
                        break;
                    case NETWORK_ERROR:
                        status = AuthCheckResult.Status.NETWORK_ERROR;
                        break;
                    default:
                        status = AuthCheckResult.Status.INVALID_GOOGLE_TOKEN;
                        break;
                }
                dispatchResult(callback, new AuthCheckResult(status, "", tokenOutcome.getSanitizedReason()));
                return;
            }

            VerifiedGoogleAccount verifiedAccount = tokenOutcome.getAccount();

            // Check GitHub allowlist using the verified email from the cryptographic JWT payload
            AuthCheckResult authResult = gitHubRepository.checkEmailAuthorization(verifiedAccount.getEmail());
            logSafeInfo("GitHub email authorization check | status=" + authResult.getStatus()
                    + " | authorized=" + authResult.isAuthorized());

            long nowSec = System.currentTimeMillis() / 1000L;
            boolean authorized = authResult.isAuthorized();
            sessionStore.saveSession(verifiedAccount.withAuthorizationState(authorized, authorized ? nowSec : 0L));

            sessionAuthorized = authorized;
            activeAuthorizedEmail = verifiedAccount.getEmail();

            dispatchResult(callback, authResult);
        });
    }

    /**
     * Silently validates the existing encrypted Google session on app launch or foreground return.
     *
     * <ul>
     *     <li>If internet is available: performs a fresh online GitHub allowlist check.</li>
     *     <li>If GitHub explicitly rejects/revokes: revokes local authorization and blocks access.</li>
     *     <li>If internet is unavailable or GitHub is temporarily unavailable: preserves and honors
     *     the previously established local authorization state without signing the user out.</li>
     * </ul>
     *
     * <p>Coalesces concurrent calls (single-flight) to prevent duplicate network requests.</p>
     */
    public void verifyStoredSession(@Nullable AuthCallback callback) {
        enqueueStoredSessionCheck(true, callback);
    }

    /**
     * Performs an explicit manual retry from the unauthorized screen.
     * Strictly requires internet access and a fresh online GitHub authorization check.
     */
    public void verifyStoredSessionForManualRetry(@Nullable AuthCallback callback) {
        enqueueStoredSessionCheck(false, callback);
    }

    private void enqueueStoredSessionCheck(boolean allowOfflineContinuity, @Nullable AuthCallback callback) {
        boolean shouldStart;
        synchronized (checkLock) {
            if (allowOfflineContinuity) {
                if (callback != null) {
                    pendingAutoCallbacks.add(callback);
                }
                if (autoCheckInProgress) {
                    shouldStart = false;
                } else {
                    autoCheckInProgress = true;
                    shouldStart = true;
                }
            } else {
                if (callback != null) {
                    pendingManualCallbacks.add(callback);
                }
                if (manualRetryInProgress) {
                    shouldStart = false;
                } else {
                    manualRetryInProgress = true;
                    shouldStart = true;
                }
            }
        }

        if (!shouldStart) {
            return;
        }

        executor.execute(() -> {
            AuthCheckResult result = runStoredSessionVerificationSync(allowOfflineContinuity);

            List<AuthCallback> toNotify;
            synchronized (checkLock) {
                if (allowOfflineContinuity) {
                    autoCheckInProgress = false;
                    toNotify = new ArrayList<>(pendingAutoCallbacks);
                    pendingAutoCallbacks.clear();
                } else {
                    manualRetryInProgress = false;
                    toNotify = new ArrayList<>(pendingManualCallbacks);
                    pendingManualCallbacks.clear();
                }
            }

            callbackDispatcher.dispatch(() -> {
                for (AuthCallback cb : toNotify) {
                    cb.onResult(result);
                }
            });
        });
    }

    private AuthCheckResult runStoredSessionVerificationSync(boolean allowOfflineContinuity) {
        String clientId = clientIdProvider.getWebClientId();
        if (!AuthConfig.isValidGoogleWebClientId(clientId)) {
            sessionAuthorized = false;
            return new AuthCheckResult(
                    AuthCheckResult.Status.MISSING_CLIENT_ID,
                    "",
                    "Google Web Client ID is not configured"
            );
        }

        VerifiedGoogleAccount stored = sessionStore.loadSession();
        if (stored == null || stored.getEmail().isEmpty() || stored.getIdToken().isEmpty()) {
            sessionAuthorized = false;
            activeAuthorizedEmail = "";
            return new AuthCheckResult(
                    AuthCheckResult.Status.SIGN_IN_REQUIRED,
                    "",
                    "No stored Google session"
            );
        }

        // Offline path: do not attempt GitHub requests repeatedly; preserve session and honor
        // previously established authorization state when automatic launch/return runs.
        if (!gitHubRepository.isConnected()) {
            if (allowOfflineContinuity && stored.isPreviouslyAuthorized()) {
                sessionAuthorized = true;
                activeAuthorizedEmail = stored.getEmail();
                logSafeInfo("Launch check offline | status=AUTHORIZED | source=LOCAL_VERIFIED_SESSION");
                return new AuthCheckResult(
                        AuthCheckResult.Status.AUTHORIZED,
                        stored.getEmail(),
                        "Offline continuity using previously authorized session"
                );
            }
            sessionAuthorized = false;
            return new AuthCheckResult(
                    AuthCheckResult.Status.NO_INTERNET,
                    stored.getEmail(),
                    "No active internet connection"
            );
        }

        // Online path: verify stored Google ID token integrity before checking GitHub
        GoogleIdTokenVerifier.VerificationOutcome tokenOutcome =
                tokenVerifier.verify(stored.getIdToken(), clientId, null);

        long nowSec = System.currentTimeMillis() / 1000L;
        String verifiedEmail;

        if (tokenOutcome.isValid()) {
            verifiedEmail = tokenOutcome.getAccount().getEmail();
        } else if (tokenOutcome.getStatus() == GoogleIdTokenVerifier.OutcomeStatus.EXPIRED) {
            // Cryptographic RS256 signature and claims are valid; only 1-hour JWT exp elapsed.
            // Continue with fresh online GitHub authorization check so authorized returning users
            // are not forced to re-login hourly and revocations are still enforced immediately.
            verifiedEmail = tokenOutcome.getAccount() != null
                    ? tokenOutcome.getAccount().getEmail()
                    : stored.getEmail();
            logSafeInfo("Stored Google ID token expired after prior verification; continuing fresh GitHub check");
        } else if (tokenOutcome.getStatus() == GoogleIdTokenVerifier.OutcomeStatus.NETWORK_ERROR) {
            // Temporary network failure reaching Google JWKS certs -> preserve prior authorization state
            if (allowOfflineContinuity && stored.isPreviouslyAuthorized()) {
                sessionAuthorized = true;
                activeAuthorizedEmail = stored.getEmail();
                logSafeInfo("Google JWKS temporarily unreachable; preserving previously authorized session");
                return new AuthCheckResult(
                        AuthCheckResult.Status.AUTHORIZED,
                        stored.getEmail(),
                        "Preserved previous authorization during temporary Google key network error"
                );
            }
            sessionAuthorized = false;
            return new AuthCheckResult(
                    AuthCheckResult.Status.NETWORK_ERROR,
                    stored.getEmail(),
                    tokenOutcome.getSanitizedReason()
            );
        } else if (isRotatedKeyOnExpiredStoredSession(stored, tokenOutcome, nowSec)) {
            // Google rotates JWKS signing keys periodically; for a previously verified, already
            // expired session protected in Android Keystore, continue with fresh GitHub check.
            verifiedEmail = stored.getEmail();
            logSafeInfo("Stored expired Google ID token key rotated; continuing fresh GitHub check");
        } else {
            // Stored token is tampered, forged, or invalid -> clear session and require Google Sign-In
            sessionAuthorized = false;
            activeAuthorizedEmail = "";
            sessionStore.clearSession();
            return new AuthCheckResult(
                    AuthCheckResult.Status.INVALID_GOOGLE_TOKEN,
                    "",
                    tokenOutcome.getSanitizedReason()
            );
        }

        // Perform a fresh online GitHub allowlist lookup
        AuthCheckResult authResult = gitHubRepository.checkEmailAuthorization(verifiedEmail);
        logSafeInfo("Online GitHub check | status=" + authResult.getStatus()
                + " | authorized=" + authResult.isAuthorized()
                + " | manualRetry=" + !allowOfflineContinuity);

        if (authResult.isAuthorized()) {
            sessionStore.saveSession(stored.withAuthorizationState(true, nowSec));
            sessionAuthorized = true;
            activeAuthorizedEmail = verifiedEmail;
            return authResult;
        }

        if (authResult.getStatus() == AuthCheckResult.Status.UNAUTHORIZED
                || authResult.getStatus() == AuthCheckResult.Status.NOT_APPROVED) {
            // Explicit revocation or removal -> immediately clear offline authorization state
            sessionStore.saveSession(stored.withAuthorizationState(false, 0L));
            sessionAuthorized = false;
            activeAuthorizedEmail = verifiedEmail;
            return authResult;
        }

        // Temporary GitHub server/network/malformed error -> distinguish from explicit rejection
        // and preserve previously established offline authorization state.
        if (allowOfflineContinuity && stored.isPreviouslyAuthorized()) {
            sessionAuthorized = true;
            activeAuthorizedEmail = verifiedEmail;
            logSafeInfo("GitHub temporarily unavailable; preserving previously authorized state | rawStatus="
                    + authResult.getStatus());
            return new AuthCheckResult(
                    AuthCheckResult.Status.AUTHORIZED,
                    verifiedEmail,
                    "Preserved previous authorization while GitHub is temporarily unavailable"
            );
        }

        sessionAuthorized = false;
        activeAuthorizedEmail = verifiedEmail;
        return authResult;
    }

    private static boolean isRotatedKeyOnExpiredStoredSession(
            @NonNull VerifiedGoogleAccount stored,
            @NonNull GoogleIdTokenVerifier.VerificationOutcome outcome,
            long nowSec
    ) {
        return stored.getExpiresAtEpochSec() > 0
                && nowSec > stored.getExpiresAtEpochSec()
                && "Unknown Google signing key".equals(outcome.getSanitizedReason());
    }

    /**
     * Signs out of the application authentication session ONLY.
     * Preserves products, invoices, credits, SQLite database, settings, and Google Drive backup OAuth.
     */
    public void signOut(@NonNull Context context, @NonNull Runnable onComplete) {
        sessionAuthorized = false;
        activeAuthorizedEmail = "";
        sessionStore.clearSession();
        GoogleCredentialHelper.clearCredentialState(context, onComplete);
    }

    /**
     * Package-private sign-out helper for JVM unit tests.
     */
    void signOutForTest() {
        sessionAuthorized = false;
        activeAuthorizedEmail = "";
        sessionStore.clearSession();
    }

    /**
     * Tracks the currently active Activity when lifecycle callbacks are managed by
     * {@link com.client.mystore.update.AppLaunchCoordinator}.
     */
    public void trackActiveActivity(@Nullable Activity activity) {
        currentActivityRef = new WeakReference<>(activity);
    }

    public void clearTrackedActivity(@Nullable Activity activity) {
        Activity tracked = currentActivityRef.get();
        if (tracked == activity) {
            currentActivityRef.clear();
        }
    }

    /**
     * Registers global Activity lifecycle monitoring so returning from background silently
     * re-validates the account against GitHub when internet is available and immediately blocks
     * access if revoked or removed.
     */
    public synchronized void registerLifecycleMonitor(Application application) {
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

                if (returningFromBackground && !(activity instanceof AuthGateActivity)) {
                    performBackgroundReturnVerification();
                }
            }

            @Override
            public void onActivityResumed(@NonNull Activity activity) {
                currentActivityRef = new WeakReference<>(activity);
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
            }
        });
    }

    void performBackgroundReturnVerification() {
        verifyStoredSession(result -> {
            if (!result.isAuthorized()) {
                sessionAuthorized = false;
                accessBlocker.block(result);
            }
        });
    }

    public void blockAccessImmediately(@NonNull AuthCheckResult result) {
        sessionAuthorized = false;
        if (mainHandler == null) {
            return;
        }
        mainHandler.post(() -> {
            Activity active = currentActivityRef.get();
            if (active instanceof AuthGateActivity) {
                return;
            }
            Context launchCtx = (active != null && !active.isFinishing() && !active.isDestroyed())
                    ? active
                    : appContext;
            if (launchCtx == null) {
                return;
            }

            Intent intent = new Intent(launchCtx, AuthGateActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            intent.putExtra(AuthGateActivity.EXTRA_PRE_CHECK_STATUS, result.getStatus().name());
            if (!result.getEmail().isEmpty()) {
                intent.putExtra(AuthGateActivity.EXTRA_PRE_CHECK_EMAIL, result.getEmail());
            }
            launchCtx.startActivity(intent);

            if (active != null && !active.isFinishing()) {
                active.finish();
            }
        });
    }

    private void dispatchResult(@NonNull AuthCallback callback, @NonNull AuthCheckResult result) {
        callbackDispatcher.dispatch(() -> callback.onResult(result));
    }

    private static void logSafeInfo(String message) {
        try {
            Log.i(GoogleCredentialHelper.LOG_TAG, message);
        } catch (RuntimeException ignored) {
            // Ignored in JVM unit tests
        }
    }
}
