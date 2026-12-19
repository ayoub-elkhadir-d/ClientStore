package com.client.mystore.auth;

/**
 * Immutable result of an authentication and GitHub email authorization check.
 * Never carries raw ID tokens, access tokens, or secrets.
 */
public final class AuthCheckResult {

    public enum Status {
        /** Google ID token is valid and GitHub allowlist has allowed=true for this email. */
        AUTHORIZED,
        /** Email exists in GitHub allowlist with allowed=false. */
        UNAUTHORIZED,
        /** Email does not exist in GitHub allowlist (not yet approved). */
        NOT_APPROVED,
        /** Device has no active internet connection. */
        NO_INTERNET,
        /** GitHub allowlist endpoint returned a non-200 HTTP error or could not be fetched. */
        GITHUB_UNAVAILABLE,
        /** GitHub allowlist file is malformed or unreadable. */
        MALFORMED_FILE,
        /** Network timeout, DNS, or TLS error during verification. */
        NETWORK_ERROR,
        /** Google ID token signature, audience, issuer, nonce, or email verification failed. */
        INVALID_GOOGLE_TOKEN,
        /** Previously saved Google ID token has expired and requires re-authentication. */
        SESSION_EXPIRED,
        /** No authenticated Google account session exists yet (or user signed out). */
        SIGN_IN_REQUIRED,
        /** Google OAuth Web Client ID has not been configured in strings.xml. */
        MISSING_CLIENT_ID
    }

    private final Status status;
    private final String email;
    private final String sanitizedReason;

    public AuthCheckResult(Status status, String email, String sanitizedReason) {
        this.status = status != null ? status : Status.NETWORK_ERROR;
        this.email = email != null ? email : "";
        this.sanitizedReason = sanitizedReason != null ? sanitizedReason : "";
    }

    public Status getStatus() {
        return status;
    }

    public String getEmail() {
        return email;
    }

    public String getSanitizedReason() {
        return sanitizedReason;
    }

    public boolean isAuthorized() {
        return status == Status.AUTHORIZED;
    }

    public boolean requiresInteractiveSignIn() {
        return status == Status.SIGN_IN_REQUIRED
                || status == Status.SESSION_EXPIRED
                || status == Status.INVALID_GOOGLE_TOKEN
                || status == Status.MISSING_CLIENT_ID;
    }
}
