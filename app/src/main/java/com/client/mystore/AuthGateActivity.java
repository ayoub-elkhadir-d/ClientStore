package com.client.mystore;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;

import com.client.mystore.auth.AppAuthManager;
import com.client.mystore.auth.AuthCheckResult;
import com.client.mystore.auth.AuthConfig;
import com.client.mystore.auth.GoogleCredentialHelper;
import com.client.mystore.update.AppLaunchCoordinator;
import com.client.mystore.utils.NetworkUtils;
import com.client.mystore.utils.SettingsManager;
import com.google.android.material.button.MaterialButton;

/**
 * Entry gate activity managing Google Gmail authentication (Credential Manager),
 * online GitHub email authorization on every launch when connected, and silent offline
 * continuity for previously authorized sessions.
 *
 * <p>Behavior:
 * <ul>
 *     <li>First-time / signed-out user: displays the Arabic RTL Google Sign-In screen.</li>
 *     <li>Returning user: keeps login UI hidden and silently verifies via {@link AppAuthManager}
 *     (online GitHub check when internet is available; local verified continuity when offline or
 *     during temporary GitHub outages).</li>
 *     <li>Revoked / unauthorized / unapproved: displays the Arabic RTL unauthorized screen with
 *     "إعادة التحقق" (requiring internet) and an option to switch Google account.</li>
 *     <li>Blocks Android Back from bypassing authentication or authorization.</li>
 * </ul>
 * </p>
 */
public class AuthGateActivity extends BaseActivity {

    public static final String EXTRA_PRE_CHECK_STATUS = "extra_auth_pre_check_status";
    public static final String EXTRA_PRE_CHECK_EMAIL = "extra_auth_pre_check_email";

    private static final String STATE_MODE = "state_auth_gate_mode";
    private static final String STATE_FEEDBACK = "state_auth_gate_feedback";
    private static final String STATE_EMAIL = "state_auth_gate_email";
    private static final String STATE_STATUS = "state_auth_gate_status";

    private static final int MODE_SILENT = 0;
    private static final int MODE_LOGIN = 1;
    private static final int MODE_UNAUTHORIZED = 2;

    private AppAuthManager authManager;
    private AppLaunchCoordinator launchCoordinator;

    // Login screen views
    private View layoutLoginContainer;
    private TextView tvLoginFeedback;
    private ProgressBar progressLogin;
    private MaterialButton btnGoogleSignIn;

    // Unauthorized / Retry screen views
    private View layoutUnauthorizedContainer;
    private TextView tvUnauthorizedTitle;
    private TextView tvUnauthorizedMessage;
    private View layoutAccountBadge;
    private TextView tvAuthAccountEmail;
    private TextView tvUnauthorizedFeedback;
    private MaterialButton btnRecheckAuth;
    private MaterialButton btnSwitchAccount;

    private int currentMode = MODE_SILENT;
    private String currentEmail = "";
    private AuthCheckResult.Status currentBlockedStatus = AuthCheckResult.Status.UNAUTHORIZED;
    private boolean actionInProgress = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SettingsManager.applyTheme(SettingsManager.getInstance(this).getThemeMode());
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth_gate);

        authManager = AppAuthManager.getInstance(this);
        launchCoordinator = AppLaunchCoordinator.getInstance(this);

        initViews();
        setupBackPressProtection();

        if (savedInstanceState != null) {
            int savedMode = savedInstanceState.getInt(STATE_MODE, MODE_SILENT);
            String savedFeedback = savedInstanceState.getString(STATE_FEEDBACK, "");
            String savedEmail = savedInstanceState.getString(STATE_EMAIL, "");
            String savedStatusName = savedInstanceState.getString(STATE_STATUS, AuthCheckResult.Status.UNAUTHORIZED.name());
            if (savedMode == MODE_LOGIN) {
                showLoginScreen(savedFeedback);
                return;
            } else if (savedMode == MODE_UNAUTHORIZED) {
                showBlockedScreen(parseStatusSafely(savedStatusName), savedEmail, savedFeedback);
                return;
            }
        }

        handleEntryIntent(getIntent());
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleEntryIntent(intent);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_MODE, currentMode);
        outState.putString(STATE_EMAIL, currentEmail);
        outState.putString(STATE_STATUS, currentBlockedStatus.name());
        if (currentMode == MODE_LOGIN && tvLoginFeedback.getVisibility() == View.VISIBLE) {
            outState.putString(STATE_FEEDBACK, tvLoginFeedback.getText().toString());
        } else if (currentMode == MODE_UNAUTHORIZED && tvUnauthorizedFeedback.getVisibility() == View.VISIBLE) {
            outState.putString(STATE_FEEDBACK, tvUnauthorizedFeedback.getText().toString());
        }
    }

    private void initViews() {
        layoutLoginContainer = findViewById(R.id.layout_login_container);
        tvLoginFeedback = findViewById(R.id.tv_login_feedback);
        progressLogin = findViewById(R.id.progress_login);
        btnGoogleSignIn = findViewById(R.id.btn_google_sign_in);

        layoutUnauthorizedContainer = findViewById(R.id.layout_unauthorized_container);
        tvUnauthorizedTitle = findViewById(R.id.tv_unauthorized_title);
        tvUnauthorizedMessage = findViewById(R.id.tv_unauthorized_message);
        layoutAccountBadge = findViewById(R.id.layout_account_badge);
        tvAuthAccountEmail = findViewById(R.id.tv_auth_account_email);
        tvUnauthorizedFeedback = findViewById(R.id.tv_unauthorized_feedback);
        btnRecheckAuth = findViewById(R.id.btn_recheck_auth);
        btnSwitchAccount = findViewById(R.id.btn_switch_account);

        btnGoogleSignIn.setOnClickListener(v -> startInteractiveGoogleSignIn());
        btnRecheckAuth.setOnClickListener(v -> handleRecheckClick());
        btnSwitchAccount.setOnClickListener(v -> handleSwitchAccountClick());
    }

    private void setupBackPressProtection() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finishAffinity();
            }
        });
    }

    private void handleEntryIntent(Intent intent) {
        String preCheckStatusName = intent != null ? intent.getStringExtra(EXTRA_PRE_CHECK_STATUS) : null;
        String preCheckEmail = intent != null ? intent.getStringExtra(EXTRA_PRE_CHECK_EMAIL) : null;

        if (preCheckStatusName != null && !preCheckStatusName.isEmpty()) {
            launchCoordinator.resetLaunchGate();
            AuthCheckResult.Status status = parseStatusSafely(preCheckStatusName);
            String email = (preCheckEmail != null && !preCheckEmail.isEmpty())
                    ? preCheckEmail
                    : authManager.getSignedInEmail();
            handleAuthOutcome(new AuthCheckResult(status, email, ""), false);
            return;
        }

        // Every fresh launch re-evaluates the full pipeline:
        // Installed version reconciliation -> Google auth -> GitHub auth -> GitHub update check
        launchCoordinator.resetLaunchGate();

        if (!authManager.hasStoredSession()) {
            // First-time user or user explicitly signed out -> show Google Sign-In screen
            showLoginScreen(null);
            return;
        }

        // Returning user -> hide login UI and silently execute Auth -> Update launch pipeline
        runSilentReturningUserCheck();
    }

    private void runSilentReturningUserCheck() {
        currentMode = MODE_SILENT;
        layoutLoginContainer.setVisibility(View.GONE);
        layoutUnauthorizedContainer.setVisibility(View.GONE);

        launchCoordinator.evaluateLaunch(outcome -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            handleLaunchOutcome(outcome, false);
        });
    }

    private void attemptSilentCredentialRefresh() {
        String clientId = authManager.getGoogleWebClientId();
        if (!AuthConfig.isValidGoogleWebClientId(clientId)) {
            showLoginScreen(getString(R.string.auth_error_missing_client_id));
            return;
        }
        if (!NetworkUtils.isNetworkAvailable(this)) {
            showBlockedScreen(
                    AuthCheckResult.Status.NO_INTERNET,
                    authManager.getSignedInEmail(),
                    getString(R.string.auth_error_no_internet)
            );
            return;
        }

        GoogleCredentialHelper.requestSilentTokenRefresh(this, clientId, new GoogleCredentialHelper.CredentialCallback() {
            @Override
            public void onIdTokenReceived(@NonNull String idToken, @NonNull String nonce) {
                if (isFinishing() || isDestroyed()) return;
                launchCoordinator.verifyNewGoogleIdTokenAndCheckUpdate(idToken, nonce, outcome -> {
                    if (isFinishing() || isDestroyed()) return;
                    handleLaunchOutcome(outcome, false);
                });
            }

            @Override
            public void onFailure(@NonNull GoogleCredentialHelper.FailureInfo failure) {
                if (isFinishing() || isDestroyed()) return;
                if (failure.getCategory() == GoogleCredentialHelper.FailureCategory.NETWORK_ERROR) {
                    showBlockedScreen(
                            AuthCheckResult.Status.NETWORK_ERROR,
                            authManager.getSignedInEmail(),
                            getString(R.string.auth_error_network_sign_in)
                    );
                } else {
                    showLoginScreen(getString(R.string.auth_error_session_expired));
                }
            }
        });
    }

    private void startInteractiveGoogleSignIn() {
        if (actionInProgress) {
            return;
        }

        String clientId = authManager.getGoogleWebClientId();
        if (!AuthConfig.isValidGoogleWebClientId(clientId)) {
            showLoginScreen(getString(R.string.auth_error_missing_client_id));
            return;
        }

        if (!NetworkUtils.isNetworkAvailable(this)) {
            showLoginScreen(getString(R.string.auth_error_no_internet));
            return;
        }

        setLoginLoading(true);
        GoogleCredentialHelper.requestInteractiveSignIn(this, clientId, new GoogleCredentialHelper.CredentialCallback() {
            @Override
            public void onIdTokenReceived(@NonNull String idToken, @NonNull String nonce) {
                if (isFinishing() || isDestroyed()) return;
                launchCoordinator.verifyNewGoogleIdTokenAndCheckUpdate(idToken, nonce, outcome -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoginLoading(false);
                    handleLaunchOutcome(outcome, false);
                });
            }

            @Override
            public void onFailure(@NonNull GoogleCredentialHelper.FailureInfo failure) {
                if (isFinishing() || isDestroyed()) return;
                setLoginLoading(false);
                showLoginScreen(mapCredentialFailureToArabicMessage(failure));
            }
        });
    }

    @NonNull
    private String mapCredentialFailureToArabicMessage(@NonNull GoogleCredentialHelper.FailureInfo failure) {
        String baseMessage;
        switch (failure.getCategory()) {
            case USER_CANCELLED:
                return getString(R.string.auth_error_cancelled);
            case NO_GOOGLE_ACCOUNT:
                baseMessage = getString(R.string.auth_error_no_google_account);
                break;
            case ACCOUNT_REAUTH_FAILED:
                baseMessage = getString(R.string.auth_error_account_reauth);
                break;
            case SHA1_OR_PACKAGE_MISMATCH:
                baseMessage = getString(R.string.auth_error_sha1_package_mismatch);
                break;
            case INVALID_CLIENT_ID:
                baseMessage = getString(R.string.auth_error_invalid_client_id);
                break;
            case DEVELOPER_CONFIG_ERROR:
                baseMessage = getString(R.string.auth_error_developer_config);
                break;
            case NETWORK_ERROR:
                baseMessage = getString(R.string.auth_error_network_sign_in);
                break;
            case CREDENTIAL_MANAGER_ERROR:
            default:
                baseMessage = getString(R.string.auth_error_credential_manager);
                break;
        }
        String code = failure.getGoogleApiErrorCode();
        if (!code.isEmpty() && !"NONE".equals(code)) {
            return baseMessage + " (GMS_" + code + ")";
        }
        return baseMessage;
    }

    private void handleRecheckClick() {
        if (actionInProgress) {
            return;
        }

        // Manual retry always requires internet access and performs a fresh GitHub request
        if (!NetworkUtils.isNetworkAvailable(this)) {
            showBlockedScreen(
                    AuthCheckResult.Status.NO_INTERNET,
                    currentEmail,
                    getString(R.string.auth_error_no_internet)
            );
            return;
        }

        actionInProgress = true;
        btnRecheckAuth.setEnabled(false);
        btnSwitchAccount.setEnabled(false);
        btnRecheckAuth.setText(R.string.auth_rechecking_button);
        tvUnauthorizedFeedback.setVisibility(View.GONE);

        launchCoordinator.verifyManualRetryAndCheckUpdate(outcome -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            actionInProgress = false;
            btnRecheckAuth.setEnabled(true);
            btnSwitchAccount.setEnabled(true);
            btnRecheckAuth.setText(R.string.auth_recheck_button);
            handleLaunchOutcome(outcome, true);
        });
    }

    private void handleLaunchOutcome(@NonNull AppLaunchCoordinator.LaunchOutcome outcome, boolean fromRecheckButton) {
        switch (outcome.getType()) {
            case PROCEED_TO_APP:
                proceedToApplication();
                break;
            case UPDATE_REQUIRED:
                proceedToMandatoryUpdate();
                break;
            case SESSION_EXPIRED:
                attemptSilentCredentialRefresh();
                break;
            case SHOW_SIGN_IN:
                showLoginScreen(null);
                break;
            case AUTH_BLOCKED:
            default:
                AuthCheckResult authResult = outcome.getAuthResult();
                if (authResult != null) {
                    handleAuthOutcome(authResult, fromRecheckButton);
                } else {
                    showLoginScreen(null);
                }
                break;
        }
    }

    private void proceedToMandatoryUpdate() {
        Intent updateIntent = new Intent(this, MandatoryUpdateActivity.class);
        updateIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(updateIntent);
        disableActivityTransition();
        finish();
    }

    private void handleSwitchAccountClick() {
        if (actionInProgress) {
            return;
        }
        actionInProgress = true;
        btnSwitchAccount.setEnabled(false);
        btnRecheckAuth.setEnabled(false);

        authManager.signOut(this, () -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            actionInProgress = false;
            btnSwitchAccount.setEnabled(true);
            btnRecheckAuth.setEnabled(true);
            showLoginScreen(null);
        });
    }

    private void handleAuthOutcome(@NonNull AuthCheckResult result, boolean fromRecheckButton) {
        if (result.isAuthorized()) {
            proceedToApplication();
            return;
        }

        String email = !result.getEmail().isEmpty() ? result.getEmail() : authManager.getSignedInEmail();

        switch (result.getStatus()) {
            case SIGN_IN_REQUIRED:
                showLoginScreen(null);
                break;
            case SESSION_EXPIRED:
                showLoginScreen(getString(R.string.auth_error_session_expired));
                break;
            case INVALID_GOOGLE_TOKEN:
                showLoginScreen(appendSafeDiagnosticCode(
                        getString(R.string.auth_error_invalid_google),
                        classifySafeTokenCode(result.getSanitizedReason())
                ));
                break;
            case MISSING_CLIENT_ID:
                showLoginScreen(getString(R.string.auth_error_missing_client_id));
                break;
            case NO_INTERNET:
                if (email.isEmpty()) {
                    showLoginScreen(getString(R.string.auth_error_no_internet));
                } else {
                    showBlockedScreen(AuthCheckResult.Status.NO_INTERNET, email, getString(R.string.auth_error_no_internet));
                }
                break;
            case GITHUB_UNAVAILABLE:
            case MALFORMED_FILE:
            case NETWORK_ERROR:
                String serverFeedback = appendSafeDiagnosticCode(
                        getString(R.string.auth_error_github_unavailable),
                        classifySafeAuthServiceCode(result.getStatus())
                );
                if (email.isEmpty()) {
                    showLoginScreen(serverFeedback);
                } else {
                    showBlockedScreen(result.getStatus(), email, serverFeedback);
                }
                break;
            case NOT_APPROVED:
                showBlockedScreen(AuthCheckResult.Status.NOT_APPROVED, email, getString(R.string.auth_not_approved_detail));
                break;
            case UNAUTHORIZED:
            default:
                showBlockedScreen(
                        AuthCheckResult.Status.UNAUTHORIZED,
                        email,
                        fromRecheckButton ? getString(R.string.auth_still_unauthorized) : null
                );
                break;
        }
    }

    private void showLoginScreen(String feedbackMessage) {
        currentMode = MODE_LOGIN;
        layoutUnauthorizedContainer.setVisibility(View.GONE);
        layoutLoginContainer.setVisibility(View.VISIBLE);
        setLoginLoading(false);

        if (feedbackMessage != null && !feedbackMessage.trim().isEmpty()) {
            tvLoginFeedback.setText(feedbackMessage);
            tvLoginFeedback.setVisibility(View.VISIBLE);
        } else {
            tvLoginFeedback.setText("");
            tvLoginFeedback.setVisibility(View.GONE);
        }
    }

    private void showBlockedScreen(AuthCheckResult.Status status, String email, String feedbackMessage) {
        currentMode = MODE_UNAUTHORIZED;
        currentBlockedStatus = status != null ? status : AuthCheckResult.Status.UNAUTHORIZED;
        currentEmail = email != null ? email.trim() : "";

        layoutLoginContainer.setVisibility(View.GONE);
        layoutUnauthorizedContainer.setVisibility(View.VISIBLE);

        // Distinguish temporary server/network errors from explicit authorization rejection
        if (currentBlockedStatus == AuthCheckResult.Status.GITHUB_UNAVAILABLE
                || currentBlockedStatus == AuthCheckResult.Status.NETWORK_ERROR
                || currentBlockedStatus == AuthCheckResult.Status.MALFORMED_FILE) {
            tvUnauthorizedTitle.setText(R.string.auth_temp_unavailable_title);
            tvUnauthorizedMessage.setText(R.string.auth_temp_unavailable_message);
        } else if (currentBlockedStatus == AuthCheckResult.Status.NO_INTERNET) {
            tvUnauthorizedTitle.setText(R.string.auth_internet_required_title);
            tvUnauthorizedMessage.setText(R.string.auth_internet_required_message);
        } else {
            tvUnauthorizedTitle.setText(R.string.auth_unauthorized_title);
            tvUnauthorizedMessage.setText(R.string.auth_unauthorized_message);
        }

        if (!currentEmail.isEmpty()) {
            tvAuthAccountEmail.setText(currentEmail);
            layoutAccountBadge.setVisibility(View.VISIBLE);
        } else {
            layoutAccountBadge.setVisibility(View.GONE);
        }

        if (feedbackMessage != null && !feedbackMessage.trim().isEmpty()) {
            tvUnauthorizedFeedback.setText(feedbackMessage);
            tvUnauthorizedFeedback.setVisibility(View.VISIBLE);
        } else {
            tvUnauthorizedFeedback.setText("");
            tvUnauthorizedFeedback.setVisibility(View.GONE);
        }
    }

    private void setLoginLoading(boolean loading) {
        actionInProgress = loading;
        btnGoogleSignIn.setEnabled(!loading);
        btnGoogleSignIn.setText(loading ? R.string.auth_signing_in : R.string.auth_google_sign_in_button);
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            tvLoginFeedback.setVisibility(View.GONE);
        }
    }

    private void proceedToApplication() {
        Intent mainIntent = new Intent(this, MainActivity.class);
        Intent incoming = getIntent();
        if (incoming != null && incoming.getExtras() != null) {
            Bundle forwarded = new Bundle(incoming.getExtras());
            forwarded.remove(EXTRA_PRE_CHECK_STATUS);
            forwarded.remove(EXTRA_PRE_CHECK_EMAIL);
            if (!forwarded.isEmpty()) {
                mainIntent.putExtras(forwarded);
            }
        }
        mainIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(mainIntent);
        disableActivityTransition();
        finish();
    }

    @SuppressWarnings("deprecation")
    private void disableActivityTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
        } else {
            overridePendingTransition(0, 0);
        }
    }

    @NonNull
    private static String appendSafeDiagnosticCode(@NonNull String message, @NonNull String code) {
        return code.isEmpty() ? message : message + " (" + code + ")";
    }

    @NonNull
    private static String classifySafeTokenCode(String detail) {
        if (detail == null || detail.isEmpty()) {
            return "TOKEN_ERR";
        }
        if (detail.contains("future")) return "TOKEN_CLOCK";
        if (detail.contains("nonce")) return "TOKEN_NONCE";
        if (detail.contains("audience")) return "TOKEN_AUD";
        if (detail.contains("issuer")) return "TOKEN_ISS";
        if (detail.contains("not verified")) return "EMAIL_UNVERIFIED";
        if (detail.contains("signing key")) return "TOKEN_KID";
        if (detail.contains("signature") || detail.contains("Signature")) return "TOKEN_SIG";
        if (detail.contains("Malformed") || detail.contains("Base64")) return "TOKEN_FMT";
        return "TOKEN_ERR";
    }

    @NonNull
    private static String classifySafeAuthServiceCode(AuthCheckResult.Status status) {
        if (status == AuthCheckResult.Status.MALFORMED_FILE) return "FILE_FORMAT";
        if (status == AuthCheckResult.Status.GITHUB_UNAVAILABLE) return "SERVER_HTTP";
        if (status == AuthCheckResult.Status.NETWORK_ERROR) return "NET_ERR";
        return "";
    }

    private static AuthCheckResult.Status parseStatusSafely(String name) {
        try {
            return AuthCheckResult.Status.valueOf(name);
        } catch (IllegalArgumentException e) {
            return AuthCheckResult.Status.UNAUTHORIZED;
        }
    }
}
