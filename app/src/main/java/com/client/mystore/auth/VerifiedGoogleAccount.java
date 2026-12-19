package com.client.mystore.auth;

import java.util.Locale;

/**
 * Immutable representation of a Google account whose OpenID Connect ID token has been
 * cryptographically verified (RS256 signature, issuer, audience, expiry, and verified email),
 * together with its last confirmed online GitHub authorization state for offline continuity.
 */
public final class VerifiedGoogleAccount {

    private final String email;
    private final String subject;
    private final String displayName;
    private final String idToken;
    private final long issuedAtEpochSec;
    private final long expiresAtEpochSec;
    private final boolean emailVerified;
    private final boolean previouslyAuthorized;
    private final long lastAuthorizedAtEpochSec;

    public VerifiedGoogleAccount(
            String email,
            String subject,
            String displayName,
            String idToken,
            long issuedAtEpochSec,
            long expiresAtEpochSec,
            boolean emailVerified
    ) {
        this(email, subject, displayName, idToken, issuedAtEpochSec, expiresAtEpochSec,
                emailVerified, false, 0L);
    }

    public VerifiedGoogleAccount(
            String email,
            String subject,
            String displayName,
            String idToken,
            long issuedAtEpochSec,
            long expiresAtEpochSec,
            boolean emailVerified,
            boolean previouslyAuthorized,
            long lastAuthorizedAtEpochSec
    ) {
        this.email = email != null ? email.trim().toLowerCase(Locale.US) : "";
        this.subject = subject != null ? subject.trim() : "";
        this.displayName = displayName != null ? displayName.trim() : "";
        this.idToken = idToken != null ? idToken : "";
        this.issuedAtEpochSec = issuedAtEpochSec;
        this.expiresAtEpochSec = expiresAtEpochSec;
        this.emailVerified = emailVerified;
        this.previouslyAuthorized = previouslyAuthorized;
        this.lastAuthorizedAtEpochSec = Math.max(0L, lastAuthorizedAtEpochSec);
    }

    public String getEmail() {
        return email;
    }

    public String getSubject() {
        return subject;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getIdToken() {
        return idToken;
    }

    public long getIssuedAtEpochSec() {
        return issuedAtEpochSec;
    }

    public long getExpiresAtEpochSec() {
        return expiresAtEpochSec;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public boolean isPreviouslyAuthorized() {
        return previouslyAuthorized;
    }

    public long getLastAuthorizedAtEpochSec() {
        return lastAuthorizedAtEpochSec;
    }

    public VerifiedGoogleAccount withAuthorizationState(boolean authorized, long authorizedAtEpochSec) {
        return new VerifiedGoogleAccount(
                email,
                subject,
                displayName,
                idToken,
                issuedAtEpochSec,
                expiresAtEpochSec,
                emailVerified,
                authorized,
                authorized ? authorizedAtEpochSec : 0L
        );
    }
}
