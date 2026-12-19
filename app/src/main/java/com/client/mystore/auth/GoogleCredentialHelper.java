package com.client.mystore.auth;

import android.app.Activity;
import android.content.Context;
import android.content.MutableContextWrapper;
import android.os.CancellationSignal;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.GetCredentialInterruptedException;
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException;
import androidx.credentials.exceptions.GetCredentialUnsupportedException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Integrates the official Android Credential Manager + Google Identity library for app sign-in.
 *
 * <p>This helper is completely independent from {@link com.client.mystore.utils.GoogleDriveManager},
 * ensuring application login/sign-out never disrupts Google Drive backup permissions or state.</p>
 *
 * <p>Diagnostic logging uses tag {@link #LOG_TAG} and strictly never logs raw Google ID tokens,
 * nonces, or private credentials.</p>
 */
public final class GoogleCredentialHelper {

    public static final String LOG_TAG = "MyStoreAuth";

    public enum FailureCategory {
        USER_CANCELLED,
        NO_GOOGLE_ACCOUNT,
        ACCOUNT_REAUTH_FAILED,
        SHA1_OR_PACKAGE_MISMATCH,
        INVALID_CLIENT_ID,
        DEVELOPER_CONFIG_ERROR,
        NETWORK_ERROR,
        CREDENTIAL_MANAGER_ERROR
    }

    public static final class FailureInfo {
        private final FailureCategory category;
        private final String exceptionClassName;
        private final String credentialErrorType;
        private final String googleApiErrorCode;
        private final String sanitizedMessage;

        public FailureInfo(
                @NonNull FailureCategory category,
                @NonNull String exceptionClassName,
                @NonNull String credentialErrorType,
                @NonNull String googleApiErrorCode,
                @NonNull String sanitizedMessage
        ) {
            this.category = category;
            this.exceptionClassName = exceptionClassName;
            this.credentialErrorType = credentialErrorType;
            this.googleApiErrorCode = googleApiErrorCode;
            this.sanitizedMessage = sanitizedMessage;
        }

        @NonNull
        public FailureCategory getCategory() {
            return category;
        }

        @NonNull
        public String getExceptionClassName() {
            return exceptionClassName;
        }

        @NonNull
        public String getCredentialErrorType() {
            return credentialErrorType;
        }

        @NonNull
        public String getGoogleApiErrorCode() {
            return googleApiErrorCode;
        }

        @NonNull
        public String getSanitizedMessage() {
            return sanitizedMessage;
        }
    }

    public interface CredentialCallback {
        void onIdTokenReceived(@NonNull String idToken, @NonNull String nonce);

        void onFailure(@NonNull FailureInfo failure);
    }

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern BRACKET_SUBCODE_PATTERN = Pattern.compile("\\[(\\d{4,6})]");
    private static final Pattern BRACKET_ANY_CODE_PATTERN = Pattern.compile("\\[(\\d{1,6})]");
    private static final Pattern PREFIX_STATUS_CODE_PATTERN = Pattern.compile("(?:^|\\s|:\\s*)(\\d{1,5})\\s*:");
    private static final Pattern KEY_VALUE_CODE_PATTERN = Pattern.compile("(?i)(?:statusCode|errorCode|code)\\s*[=:]\\s*(\\d{1,6})");
    private static final Pattern JWT_REDACTION_PATTERN = Pattern.compile("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+");

    private GoogleCredentialHelper() {
    }

    /**
     * Generates a cryptographically strong URL-safe nonce to bind the Google ID token to this sign-in attempt.
     */
    public static String generateNonce() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.NO_WRAP | Base64.URL_SAFE | Base64.NO_PADDING);
    }

    /**
     * Launches the interactive "Sign in with Google" account picker flow via Credential Manager.
     */
    public static void requestInteractiveSignIn(
            @NonNull Activity activity,
            @NonNull String serverClientId,
            @NonNull CredentialCallback callback
    ) {
        String trimmedClientId = serverClientId.trim();
        logSafeInfo("Sign-in request started | mode=INTERACTIVE_SIWG | package="
                + activity.getPackageName()
                + " | clientIdValid=" + AuthConfig.isValidGoogleWebClientId(trimmedClientId)
                + " | clientId=" + maskClientId(trimmedClientId));

        String nonce = generateNonce();
        GetSignInWithGoogleOption signInOption = new GetSignInWithGoogleOption.Builder(trimmedClientId)
                .setNonce(nonce)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build();

        executeCredentialRequest(activity, "INTERACTIVE_SIWG", request, nonce, callback);
    }

    /**
     * Attempts a silent / auto-select Google ID token refresh for previously authorized accounts
     * when a returning user's stored ID token has expired.
     */
    public static void requestSilentTokenRefresh(
            @NonNull Activity activity,
            @NonNull String serverClientId,
            @NonNull CredentialCallback callback
    ) {
        String trimmedClientId = serverClientId.trim();
        logSafeInfo("Sign-in request started | mode=SILENT_REFRESH | package="
                + activity.getPackageName()
                + " | clientIdValid=" + AuthConfig.isValidGoogleWebClientId(trimmedClientId)
                + " | clientId=" + maskClientId(trimmedClientId));

        String nonce = generateNonce();
        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .setServerClientId(trimmedClientId)
                .setNonce(nonce)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        executeCredentialRequest(activity, "SILENT_REFRESH", request, nonce, callback);
    }

    /**
     * Clears Credential Manager state on explicit sign-out so the user can choose any Google account next time.
     * Does not touch Google Drive backup OAuth state.
     */
    public static void clearCredentialState(@NonNull Context context, @NonNull Runnable onComplete) {
        try {
            CredentialManager credentialManager = CredentialManager.create(context.getApplicationContext());
            ClearCredentialStateRequest clearRequest = new ClearCredentialStateRequest();
            Executor mainExecutor = ContextCompat.getMainExecutor(context.getApplicationContext());
            credentialManager.clearCredentialStateAsync(
                    clearRequest,
                    new CancellationSignal(),
                    mainExecutor,
                    new CredentialManagerCallback<>() {
                        @Override
                        public void onResult(Void result) {
                            logSafeInfo("Credential Manager state cleared successfully");
                            onComplete.run();
                        }

                        @Override
                        public void onError(@NonNull ClearCredentialException e) {
                            logSafeWarn("Credential Manager clear state failed | exceptionClass="
                                    + e.getClass().getName()
                                    + " | message=" + sanitizeForLog(e.getMessage()));
                            onComplete.run();
                        }
                    }
            );
        } catch (Exception e) {
            logSafeWarn("Credential Manager clear state threw | exceptionClass=" + e.getClass().getName());
            onComplete.run();
        }
    }

    private static void executeCredentialRequest(
            @NonNull Activity activity,
            @NonNull String mode,
            @NonNull GetCredentialRequest request,
            @NonNull String nonce,
            @NonNull CredentialCallback callback
    ) {
        CredentialManager credentialManager = CredentialManager.create(activity);
        MutableContextWrapper activityWrapper = new MutableContextWrapper(activity);
        Executor mainExecutor = ContextCompat.getMainExecutor(activity);

        try {
            credentialManager.getCredentialAsync(
                    activityWrapper,
                    request,
                    new CancellationSignal(),
                    mainExecutor,
                    new CredentialManagerCallback<>() {
                        @Override
                        public void onResult(GetCredentialResponse response) {
                            handleResponse(mode, response, nonce, callback);
                        }

                        @Override
                        public void onError(@NonNull GetCredentialException e) {
                            FailureInfo failure = classifyCredentialException(e);
                            logSafeError("Credential Manager result=ERROR | mode=" + mode
                                    + " | exceptionClass=" + failure.getExceptionClassName()
                                    + " | credentialErrorType=" + failure.getCredentialErrorType()
                                    + " | googleApiErrorCode=" + failure.getGoogleApiErrorCode()
                                    + " | category=" + failure.getCategory()
                                    + " | idTokenReceived=false"
                                    + " | message=" + failure.getSanitizedMessage());
                            callback.onFailure(failure);
                        }
                    }
            );
        } catch (Exception e) {
            String sanitized = sanitizeForLog(e.getMessage());
            FailureInfo failure = new FailureInfo(
                    FailureCategory.CREDENTIAL_MANAGER_ERROR,
                    e.getClass().getName(),
                    "UNEXPECTED_SYNCHRONOUS_EXCEPTION",
                    extractGoogleApiErrorCode(sanitized),
                    sanitized
            );
            logSafeError("Credential Manager result=SYNC_EXCEPTION | mode=" + mode
                    + " | exceptionClass=" + failure.getExceptionClassName()
                    + " | googleApiErrorCode=" + failure.getGoogleApiErrorCode()
                    + " | category=" + failure.getCategory()
                    + " | idTokenReceived=false"
                    + " | message=" + failure.getSanitizedMessage());
            callback.onFailure(failure);
        }
    }

    private static void handleResponse(
            @NonNull String mode,
            @NonNull GetCredentialResponse response,
            @NonNull String nonce,
            @NonNull CredentialCallback callback
    ) {
        Credential credential = response.getCredential();
        logSafeInfo("Credential Manager result=SUCCESS | mode=" + mode
                + " | credentialClass=" + credential.getClass().getSimpleName()
                + " | credentialType=" + safeString(credential.getType()));

        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            try {
                GoogleIdTokenCredential googleCredential =
                        GoogleIdTokenCredential.createFrom(credential.getData());
                String idToken = googleCredential.getIdToken();
                boolean hasToken = !idToken.trim().isEmpty();
                logSafeInfo("Google ID token extraction | mode=" + mode
                        + " | idTokenReceived=" + hasToken
                        + " | idTokenLength=" + (hasToken ? idToken.trim().length() : 0));

                if (!hasToken) {
                    callback.onFailure(new FailureInfo(
                            FailureCategory.CREDENTIAL_MANAGER_ERROR,
                            "EmptyGoogleIdToken",
                            credential.getType(),
                            "NONE",
                            "Google ID token was empty"
                    ));
                    return;
                }
                callback.onIdTokenReceived(idToken.trim(), nonce);
            } catch (Exception e) {
                String sanitized = sanitizeForLog(e.getMessage());
                String code = (e instanceof GoogleIdTokenParsingException) ? "PARSING_ERROR" : "NONE";
                logSafeError("Google ID token handling failed | mode=" + mode
                        + " | exceptionClass=" + e.getClass().getName()
                        + " | googleApiErrorCode=" + code
                        + " | idTokenReceived=false | message=" + sanitized);
                callback.onFailure(new FailureInfo(
                        FailureCategory.CREDENTIAL_MANAGER_ERROR,
                        e.getClass().getName(),
                        credential.getType(),
                        code,
                        sanitized
                ));
            }
        } else {
            logSafeError("Unsupported credential returned | mode=" + mode
                    + " | credentialType=" + safeString(credential.getType())
                    + " | idTokenReceived=false");
            callback.onFailure(new FailureInfo(
                    FailureCategory.CREDENTIAL_MANAGER_ERROR,
                    credential.getClass().getName(),
                    safeString(credential.getType()),
                    "UNSUPPORTED_CREDENTIAL_TYPE",
                    "Unsupported credential type returned"
            ));
        }
    }

    @NonNull
    static FailureInfo classifyCredentialException(@NonNull GetCredentialException e) {
        String className = e.getClass().getName();
        String rawMessage = safeString(e.getMessage());

        boolean isCancellationException = e instanceof GetCredentialCancellationException;
        boolean isNoCredentialException = e instanceof NoCredentialException;
        boolean isProviderOrUnsupported = e instanceof GetCredentialProviderConfigurationException
                || e instanceof GetCredentialUnsupportedException
                || e instanceof GetCredentialInterruptedException;

        String publicErrorType = resolvePublicErrorType(e);

        return classifyExceptionDetails(
                className,
                publicErrorType,
                rawMessage,
                isCancellationException,
                isNoCredentialException,
                isProviderOrUnsupported
        );
    }

    @NonNull
    private static String resolvePublicErrorType(@NonNull GetCredentialException e) {
        if (e instanceof GetCredentialCancellationException) {
            return "TYPE_USER_CANCELED";
        }
        if (e instanceof NoCredentialException) {
            return "TYPE_NO_CREDENTIAL";
        }
        if (e instanceof GetCredentialProviderConfigurationException) {
            return "TYPE_PROVIDER_CONFIGURATION";
        }
        if (e instanceof GetCredentialUnsupportedException) {
            return "TYPE_UNSUPPORTED";
        }
        if (e instanceof GetCredentialInterruptedException) {
            return "TYPE_INTERRUPTED";
        }
        return e.getClass().getSimpleName();
    }

    /**
     * Pure-Java classifier that distinguishes user cancellation, missing Google accounts,
     * SHA-1/package mismatch, invalid OAuth client ID, developer console misconfiguration,
     * network errors, and Credential Manager errors.
     */
    @NonNull
    public static FailureInfo classifyExceptionDetails(
            @Nullable String exceptionClassName,
            @Nullable String credentialErrorType,
            @Nullable String rawErrorMessage,
            boolean isCancellationException,
            boolean isNoCredentialException,
            boolean isProviderOrUnsupported
    ) {
        String className = safeString(exceptionClassName);
        String errorType = safeString(credentialErrorType);
        String sanitizedMsg = sanitizeForLog(rawErrorMessage);
        String lower = sanitizedMsg.toLowerCase(Locale.US);
        String errorCode = extractGoogleApiErrorCode(sanitizedMsg);

        // 1. Check explicit SHA-1 / package / caller identity mismatch signals first
        // (Google Play Services can return error 28444 or DEVELOPER_ERROR even inside
        // GetCredentialCancellationException or GetCredentialUnknownException)
        if (isSha1OrPackageMismatch(lower, errorCode)) {
            return new FailureInfo(
                    FailureCategory.SHA1_OR_PACKAGE_MISMATCH,
                    className,
                    errorType,
                    errorCode,
                    sanitizedMsg
            );
        }

        // 1b. Account reauth failure (e.g. "[16] Account reauth failed.") — commonly caused by
        // active VPN, Google account needing re-login, outdated Play Services, or OAuth Testing mode
        if (isAccountReauthError(lower)) {
            return new FailureInfo(
                    FailureCategory.ACCOUNT_REAUTH_FAILED,
                    className,
                    errorType,
                    errorCode,
                    sanitizedMsg
            );
        }

        // 2. Check explicit invalid OAuth Client ID signals
        if (isInvalidClientIdError(lower, errorCode)) {
            return new FailureInfo(
                    FailureCategory.INVALID_CLIENT_ID,
                    className,
                    errorType,
                    errorCode,
                    sanitizedMsg
            );
        }

        // 3. Check general Google Cloud / Play Services developer configuration errors
        if (isDeveloperConfigError(lower, errorCode)) {
            return new FailureInfo(
                    FailureCategory.DEVELOPER_CONFIG_ERROR,
                    className,
                    errorType,
                    errorCode,
                    sanitizedMsg
            );
        }

        // 4. Check network errors
        if (isNetworkError(lower, errorCode)) {
            return new FailureInfo(
                    FailureCategory.NETWORK_ERROR,
                    className,
                    errorType,
                    errorCode,
                    sanitizedMsg
            );
        }

        // 5. No available Google accounts / credentials on device
        if (isNoCredentialException
                || errorType.contains("TYPE_NO_CREDENTIAL")
                || lower.contains("no credentials available")
                || lower.contains("no matching credentials")
                || lower.contains("cannot find a matching credential")) {
            return new FailureInfo(
                    FailureCategory.NO_GOOGLE_ACCOUNT,
                    className,
                    errorType,
                    errorCode,
                    sanitizedMsg
            );
        }

        // 6. Explicit provider/unsupported/interrupted Credential Manager failures
        if (isProviderOrUnsupported) {
            return new FailureInfo(
                    FailureCategory.CREDENTIAL_MANAGER_ERROR,
                    className,
                    errorType,
                    errorCode,
                    sanitizedMsg
            );
        }

        // 7. User cancellation — ONLY when it is actually a cancellation exception AND does not
        // indicate a technical/GMS failure (e.g., [28436] cooldown, [28444], developer error, etc.)
        if (isCancellationException || errorType.contains("TYPE_USER_CANCELED")) {
            if (isTechnicalCancellation(lower, errorCode)) {
                return new FailureInfo(
                        FailureCategory.CREDENTIAL_MANAGER_ERROR,
                        className,
                        errorType,
                        errorCode,
                        sanitizedMsg
                );
            }
            return new FailureInfo(
                    FailureCategory.USER_CANCELLED,
                    className,
                    errorType,
                    errorCode,
                    sanitizedMsg
            );
        }

        // 8. Fallback: generic Credential Manager / Play Services error (NEVER "User cancelled")
        return new FailureInfo(
                FailureCategory.CREDENTIAL_MANAGER_ERROR,
                className,
                errorType,
                errorCode,
                sanitizedMsg
        );
    }

    private static boolean isSha1OrPackageMismatch(String lower, String errorCode) {
        return "28444".equals(errorCode)
                || lower.contains("[28444]")
                || lower.contains("28444")
                || lower.contains("caller not whitelisted")
                || lower.contains("sha-1")
                || lower.contains("sha1")
                || lower.contains("certificate fingerprint")
                || lower.contains("package name")
                || lower.contains("cannot be verified")
                || lower.contains("developer console is not set up correctly");
    }

    private static boolean isAccountReauthError(String lower) {
        return lower.contains("reauth failed")
                || lower.contains("account reauth");
    }

    private static boolean isInvalidClientIdError(String lower, String errorCode) {
        return "28442".equals(errorCode)
                || "28443".equals(errorCode)
                || lower.contains("invalid_client")
                || lower.contains("invalid client")
                || lower.contains("serverclientid")
                || lower.contains("server client id")
                || lower.contains("client id")
                || lower.contains("invalid audience")
                || lower.contains("oauth client was not found");
    }

    private static boolean isDeveloperConfigError(String lower, String errorCode) {
        return "10".equals(errorCode)
                || "12500".equals(errorCode)
                || lower.contains("developer_error")
                || lower.contains("developer error")
                || lower.contains("misconfigured")
                || lower.contains("missing or incorrect scope")
                || lower.contains("oauth")
                || lower.contains("api_not_connected")
                || lower.contains("sign_in_failed");
    }

    private static boolean isNetworkError(String lower, String errorCode) {
        return "7".equals(errorCode)
                || lower.contains("network_error")
                || lower.contains("network error")
                || lower.contains("unable to resolve host")
                || lower.contains("timed out")
                || lower.contains("timeout")
                || lower.contains("no internet")
                || lower.contains("connection failed");
    }

    private static boolean isTechnicalCancellation(String lower, String errorCode) {
        // GMS error 28436 (temporary cooldown block), 8 (INTERNAL_ERROR), 13 (ERROR), 15 (TIMEOUT),
        // or missing provider/sync failures should NOT be misrepresented as manual user cancellation.
        switch (errorCode) {
            case "28436":
            case "8":
            case "13":
            case "15":
                return true;
            default:
                break;
        }
        return lower.contains("temporarily blocked")
                || lower.contains("too many canceled")
                || lower.contains("internal error")
                || lower.contains("unable to get sync account")
                || lower.contains("provider")
                || lower.contains("cannot find");
    }

    @NonNull
    public static String extractGoogleApiErrorCode(@Nullable String message) {
        if (message == null || message.trim().isEmpty()) {
            return "NONE";
        }
        // Prefer specific 4-6 digit bracketed GMS sub-codes such as [28444] or [28436]
        String subCode = findFirstGroup(BRACKET_SUBCODE_PATTERN, message);
        if (subCode != null) {
            return subCode;
        }
        // Then check general bracketed status codes such as [16] in "[16] Account reauth failed."
        String bracketCode = findFirstGroup(BRACKET_ANY_CODE_PATTERN, message);
        if (bracketCode != null) {
            return bracketCode;
        }
        String kvCode = findFirstGroup(KEY_VALUE_CODE_PATTERN, message);
        if (kvCode != null) {
            return kvCode;
        }
        String prefixCode = findFirstGroup(PREFIX_STATUS_CODE_PATTERN, message);
        if (prefixCode != null) {
            return prefixCode;
        }
        String upper = message.toUpperCase(Locale.US);
        if (upper.contains("DEVELOPER_ERROR")) return "10";
        if (upper.contains("NETWORK_ERROR")) return "7";
        if (upper.contains("INTERNAL_ERROR")) return "8";
        if (upper.contains("CANCELED")) return "16";
        return "NONE";
    }

    @Nullable
    private static String findFirstGroup(@NonNull Pattern pattern, @NonNull String input) {
        Matcher matcher = pattern.matcher(input);
        return matcher.find() ? matcher.group(1) : null;
    }

    @NonNull
    public static String sanitizeForLog(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        String redacted = JWT_REDACTION_PATTERN.matcher(raw.trim()).replaceAll("[REDACTED_TOKEN]");
        return redacted.length() > 300 ? redacted.substring(0, 300) + "..." : redacted;
    }

    @NonNull
    static String maskClientId(@Nullable String clientId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            return "(empty)";
        }
        String trimmed = clientId.trim();
        int dashIdx = trimmed.indexOf('-');
        if (dashIdx > 0 && trimmed.endsWith(".apps.googleusercontent.com")) {
            return trimmed.substring(0, dashIdx) + "-***.apps.googleusercontent.com";
        }
        if (trimmed.length() <= 10) {
            return "***";
        }
        return trimmed.substring(0, 6) + "...";
    }

    private static String safeString(@Nullable String value) {
        return value != null ? value.trim() : "";
    }

    private static void logSafeInfo(String message) {
        try {
            Log.i(LOG_TAG, message);
        } catch (RuntimeException ignored) {
            // Ignored in JVM unit tests where android.util.Log is not mocked
        }
    }

    private static void logSafeWarn(String message) {
        try {
            Log.w(LOG_TAG, message);
        } catch (RuntimeException ignored) {
        }
    }

    private static void logSafeError(String message) {
        try {
            Log.e(LOG_TAG, message);
        } catch (RuntimeException ignored) {
        }
    }
}
