package com.client.mystore.auth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests verifying Credential Manager exception classification, Google API error code
 * extraction, and safe log sanitization in {@link GoogleCredentialHelper}.
 */
public class GoogleCredentialHelperTest {

    @Test
    public void accountReauthFailedInsideCancellationException_classifiedAsAccountReauthFailed() {
        GoogleCredentialHelper.FailureInfo failure = GoogleCredentialHelper.classifyExceptionDetails(
                "androidx.credentials.exceptions.GetCredentialCancellationException",
                "android.credentials.GetCredentialException.TYPE_USER_CANCELED",
                "[16] Account reauth failed.",
                true,
                false,
                false
        );

        assertEquals(GoogleCredentialHelper.FailureCategory.ACCOUNT_REAUTH_FAILED, failure.getCategory());
        assertEquals("16", failure.getGoogleApiErrorCode());
    }

    @Test
    public void gms28444Error_classifiedAsSha1OrPackageMismatch() {
        GoogleCredentialHelper.FailureInfo failure = GoogleCredentialHelper.classifyExceptionDetails(
                "androidx.credentials.exceptions.GetCredentialUnknownException",
                "android.credentials.GetCredentialException.TYPE_UNKNOWN",
                "16: [28444] Developer console is not set up correctly.",
                false,
                false,
                false
        );

        assertEquals(GoogleCredentialHelper.FailureCategory.SHA1_OR_PACKAGE_MISMATCH, failure.getCategory());
        assertEquals("28444", failure.getGoogleApiErrorCode());
    }

    @Test
    public void trueUserCancellation_classifiedAsUserCancelled() {
        GoogleCredentialHelper.FailureInfo failure = GoogleCredentialHelper.classifyExceptionDetails(
                "androidx.credentials.exceptions.GetCredentialCancellationException",
                "android.credentials.GetCredentialException.TYPE_USER_CANCELED",
                "Activity is cancelled by the user.",
                true,
                false,
                false
        );

        assertEquals(GoogleCredentialHelper.FailureCategory.USER_CANCELLED, failure.getCategory());
        assertEquals("NONE", failure.getGoogleApiErrorCode());
    }

    @Test
    public void noCredentialException_classifiedAsNoGoogleAccount() {
        GoogleCredentialHelper.FailureInfo failure = GoogleCredentialHelper.classifyExceptionDetails(
                "androidx.credentials.exceptions.NoCredentialException",
                "android.credentials.GetCredentialException.TYPE_NO_CREDENTIAL",
                "No credentials available",
                false,
                true,
                false
        );

        assertEquals(GoogleCredentialHelper.FailureCategory.NO_GOOGLE_ACCOUNT, failure.getCategory());
    }

    @Test
    public void invalidClientIdError_classifiedAsInvalidClientId() {
        GoogleCredentialHelper.FailureInfo failure = GoogleCredentialHelper.classifyExceptionDetails(
                "androidx.credentials.exceptions.GetCredentialUnknownException",
                "android.credentials.GetCredentialException.TYPE_UNKNOWN",
                "10: invalid_client: OAuth client was not found",
                false,
                false,
                false
        );

        assertEquals(GoogleCredentialHelper.FailureCategory.INVALID_CLIENT_ID, failure.getCategory());
        assertEquals("10", failure.getGoogleApiErrorCode());
    }

    @Test
    public void developerErrorCode10_classifiedAsDeveloperConfigError() {
        GoogleCredentialHelper.FailureInfo failure = GoogleCredentialHelper.classifyExceptionDetails(
                "androidx.credentials.exceptions.GetCredentialUnknownException",
                "android.credentials.GetCredentialException.TYPE_UNKNOWN",
                "10: DEVELOPER_ERROR",
                false,
                false,
                false
        );

        assertEquals(GoogleCredentialHelper.FailureCategory.DEVELOPER_CONFIG_ERROR, failure.getCategory());
        assertEquals("10", failure.getGoogleApiErrorCode());
    }

    @Test
    public void networkErrorCode7_classifiedAsNetworkError() {
        GoogleCredentialHelper.FailureInfo failure = GoogleCredentialHelper.classifyExceptionDetails(
                "androidx.credentials.exceptions.GetCredentialUnknownException",
                "android.credentials.GetCredentialException.TYPE_UNKNOWN",
                "7: NETWORK_ERROR: Unable to resolve host",
                false,
                false,
                false
        );

        assertEquals(GoogleCredentialHelper.FailureCategory.NETWORK_ERROR, failure.getCategory());
        assertEquals("7", failure.getGoogleApiErrorCode());
    }

    @Test
    public void gms28436CooldownCancellation_notClassifiedAsUserCancelled() {
        GoogleCredentialHelper.FailureInfo failure = GoogleCredentialHelper.classifyExceptionDetails(
                "androidx.credentials.exceptions.GetCredentialCancellationException",
                "android.credentials.GetCredentialException.TYPE_USER_CANCELED",
                "16: [28436] Caller has been temporarily blocked due to too many canceled sign-in prompts.",
                true,
                false,
                false
        );

        assertEquals(GoogleCredentialHelper.FailureCategory.CREDENTIAL_MANAGER_ERROR, failure.getCategory());
        assertEquals("28436", failure.getGoogleApiErrorCode());
    }

    @Test
    public void providerConfigurationException_classifiedAsCredentialManagerError() {
        GoogleCredentialHelper.FailureInfo failure = GoogleCredentialHelper.classifyExceptionDetails(
                "androidx.credentials.exceptions.GetCredentialProviderConfigurationException",
                "androidx.credentials.TYPE_GET_CREDENTIAL_PROVIDER_CONFIGURATION_EXCEPTION",
                "getCredentialAsync no provider dependencies found",
                false,
                false,
                true
        );

        assertEquals(GoogleCredentialHelper.FailureCategory.CREDENTIAL_MANAGER_ERROR, failure.getCategory());
    }

    @Test
    public void sanitizeForLog_redactsJwtTokensAndMasksClientId() {
        String raw = "Failed token=eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiIxMjM0NSJ9.signaturePart123 end";
        String sanitized = GoogleCredentialHelper.sanitizeForLog(raw);

        assertFalse(sanitized.contains("eyJhbGciOiJSUzI1NiJ9"));
        assertTrue(sanitized.contains("[REDACTED_TOKEN]"));
        assertEquals(
                "383221348854-***.apps.googleusercontent.com",
                GoogleCredentialHelper.maskClientId(
                        "383221348854-p6e6lrt6dq6ftlcul931hbl9sa70smk5.apps.googleusercontent.com"
                )
        );
    }
}
