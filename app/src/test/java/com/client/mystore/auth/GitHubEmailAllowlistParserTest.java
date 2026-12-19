package com.client.mystore.auth;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GitHubEmailAllowlistParserTest {

    private static final String TARGET_JSON = "{\n"
            + "  \"users\": [\n"
            + "    {\n"
            + "      \"email\": \"user1@gmail.com\",\n"
            + "      \"allowed\": true\n"
            + "    },\n"
            + "    {\n"
            + "      \"email\": \"user2@gmail.com\",\n"
            + "      \"allowed\": false\n"
            + "    }\n"
            + "  ]\n"
            + "}";

    @Test
    public void targetJsonFormat_authorizesAllowedEmailCaseInsensitiveAndTrimmed() {
        AuthCheckResult res = GitHubEmailAllowlistParser.evaluateEmailAuthorization(
                TARGET_JSON, "  USER1@GMAIL.COM  ");
        assertTrue(res.isAuthorized());
        assertEquals(AuthCheckResult.Status.AUTHORIZED, res.getStatus());
        assertEquals("user1@gmail.com", res.getEmail());
    }

    @Test
    public void targetJsonFormat_deniesDisallowedEmail() {
        AuthCheckResult res = GitHubEmailAllowlistParser.evaluateEmailAuthorization(
                TARGET_JSON, "user2@gmail.com");
        assertFalse(res.isAuthorized());
        assertEquals(AuthCheckResult.Status.UNAUTHORIZED, res.getStatus());
    }

    @Test
    public void targetJsonFormat_reportsNotApprovedWhenEmailMissing() {
        AuthCheckResult res = GitHubEmailAllowlistParser.evaluateEmailAuthorization(
                TARGET_JSON, "other@gmail.com");
        assertFalse(res.isAuthorized());
        assertEquals(AuthCheckResult.Status.NOT_APPROVED, res.getStatus());
    }

    @Test
    public void duplicateEmails_failClosedWhenAnyEntryDisallows() {
        String json = "{\"users\":["
                + "{\"email\":\"dup@gmail.com\",\"allowed\":true},"
                + "{\"email\":\"DUP@gmail.com\",\"allowed\":false}"
                + "]}";
        AuthCheckResult res = GitHubEmailAllowlistParser.evaluateEmailAuthorization(json, "dup@gmail.com");
        assertFalse(res.isAuthorized());
        assertEquals(AuthCheckResult.Status.UNAUTHORIZED, res.getStatus());
    }

    @Test
    public void legacyDeviceFingerprintLine_isSafelySkippedDuringMigration() {
        String legacyFile = "25c78405d4c7b482d79fd637a48999de8bf2afefd1dc63bd0766d4af7e5ac807 true\n";
        AuthCheckResult res = GitHubEmailAllowlistParser.evaluateEmailAuthorization(
                legacyFile, "user1@gmail.com");
        assertFalse(res.isAuthorized());
        assertEquals(AuthCheckResult.Status.NOT_APPROVED, res.getStatus());
    }

    @Test
    public void trailingCommasInJson_areToleratedSafely() {
        String jsonWithTrailingComma = "{\n"
                + "  \"users\": [\n"
                + "    {\n"
                + "      \"email\": \"user1@gmail.com\",\n"
                + "      \"allowed\": true,\n"
                + "    },\n"
                + "    {\n"
                + "      \"email\": \"omvusaif833@gmail.com\",\n"
                + "      \"allowed\": true\n"
                + "    },\n"
                + "  ],\n"
                + "}";
        AuthCheckResult res = GitHubEmailAllowlistParser.evaluateEmailAuthorization(
                jsonWithTrailingComma, "omvusaif833@gmail.com");
        assertTrue(res.isAuthorized());
        assertEquals(AuthCheckResult.Status.AUTHORIZED, res.getStatus());
        assertEquals("omvusaif833@gmail.com", res.getEmail());
    }

    @Test
    public void malformedContent_returnsMalformedFile() {
        assertEquals(
                AuthCheckResult.Status.MALFORMED_FILE,
                GitHubEmailAllowlistParser.evaluateEmailAuthorization(
                        "<html><body>500 Server Error</body></html>", "user1@gmail.com").getStatus()
        );
        assertEquals(
                AuthCheckResult.Status.MALFORMED_FILE,
                GitHubEmailAllowlistParser.evaluateEmailAuthorization(
                        "{broken json", "user1@gmail.com").getStatus()
        );
        assertEquals(
                AuthCheckResult.Status.MALFORMED_FILE,
                GitHubEmailAllowlistParser.evaluateEmailAuthorization(
                        "{\"users\":[{\"email\":\"user1@gmail.com\",\"allowed\":\"maybe\"}]}",
                        "user1@gmail.com").getStatus()
        );
    }
}
