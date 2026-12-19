package com.client.mystore.auth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java parser for the GitHub {@code allowed-users.txt} email authorization list.
 *
 * <p>Target JSON format:
 * <pre>
 * {
 *   "users": [
 *     { "email": "user1@gmail.com", "allowed": true },
 *     { "email": "user2@gmail.com", "allowed": false }
 *   ]
 * }
 * </pre>
 *
 * <p>Migration & resilience behavior:
 * <ul>
 *     <li>Matching is exact on trimmed, case-insensitive email addresses.</li>
 *     <li>Also supports JSON map ({@code {"user@gmail.com": true}}), JSON array of user objects,
 *     and line-based {@code email@gmail.com true/false} formats during migration.</li>
 *     <li>Legacy 64-character SHA-256 device-fingerprint lines (present prior to migrating to Gmail
 *     authorization) are safely skipped so they do not crash email lookups.</li>
 *     <li>Duplicate email entries fail closed (if any entry has {@code allowed=false}, access is denied).</li>
 *     <li>HTML error pages, broken JSON, or malformed records fail closed as {@code MALFORMED_FILE}.</li>
 * </ul>
 * </p>
 */
public final class GitHubEmailAllowlistParser {

    private GitHubEmailAllowlistParser() {
    }

    public static AuthCheckResult evaluateEmailAuthorization(String rawContent, String targetEmail) {
        if (targetEmail == null || targetEmail.trim().isEmpty() || !targetEmail.contains("@")) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.INVALID_GOOGLE_TOKEN,
                    "",
                    "Authenticated email is empty or invalid"
            );
        }

        String normalizedEmail = targetEmail.trim().toLowerCase(Locale.US);

        if (rawContent == null) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.MALFORMED_FILE,
                    normalizedEmail,
                    "Authorization file content is null"
            );
        }

        String content = stripBom(rawContent);
        String trimmed = content.trim();
        if (trimmed.isEmpty()) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.NOT_APPROVED,
                    normalizedEmail,
                    "Authorization file has no entries"
            );
        }

        String lowerStart = trimmed.substring(0, Math.min(trimmed.length(), 32)).toLowerCase(Locale.US);
        if (lowerStart.startsWith("<!doctype") || lowerStart.startsWith("<html") || lowerStart.startsWith("<?xml")) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.MALFORMED_FILE,
                    normalizedEmail,
                    "Received HTML/XML instead of authorization data"
            );
        }

        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return evaluateJson(trimmed, normalizedEmail);
        }

        return evaluateLineBased(content, normalizedEmail);
    }

    private static AuthCheckResult evaluateJson(String trimmedJson, String normalizedTarget) {
        Object root;
        try {
            root = new SimpleJsonParser(stripTrailingCommas(trimmedJson)).parse();
        } catch (IllegalArgumentException e) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.MALFORMED_FILE,
                    normalizedTarget,
                    "Invalid JSON syntax in allowed-users.txt"
            );
        }

        List<EmailEntry> entries = new ArrayList<>();
        boolean validStructure;

        if (root instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> rootMap = (Map<String, Object>) root;
            validStructure = extractFromJsonObject(rootMap, entries);
        } else if (root instanceof List) {
            validStructure = extractFromJsonArray((List<?>) root, entries);
        } else {
            validStructure = false;
        }

        if (!validStructure) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.MALFORMED_FILE,
                    normalizedTarget,
                    "Malformed JSON structure in allowed-users.txt"
            );
        }

        return resolveEntries(entries, normalizedTarget);
    }

    /**
     * Removes harmless trailing commas immediately preceding {@code ]} or {@code }} outside JSON
     * string literals so minor manual edits to {@code allowed-users.txt} on GitHub do not break
     * authorization lookups while still failing closed on actual syntax corruption.
     */
    static String stripTrailingCommas(String json) {
        if (json == null || json.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(json.length());
        boolean inString = false;
        boolean escaped = false;
        int len = json.length();
        for (int i = 0; i < len; i++) {
            char c = json.charAt(i);
            if (inString) {
                out.append(c);
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
                out.append(c);
                continue;
            }
            if (c == ',') {
                int j = i + 1;
                while (j < len) {
                    char next = json.charAt(j);
                    if (next == ' ' || next == '\t' || next == '\r' || next == '\n') {
                        j++;
                    } else {
                        break;
                    }
                }
                if (j < len && (json.charAt(j) == ']' || json.charAt(j) == '}')) {
                    // Skip trailing comma before closing bracket/brace
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    private static boolean extractFromJsonObject(Map<String, Object> map, List<EmailEntry> out) {
        if (map.isEmpty()) {
            return true;
        }

        // Primary target schema: { "users": [ { "email": "...", "allowed": true } ] }
        Object usersObj = findCaseInsensitiveKey(map, "users");
        if (usersObj != null) {
            return (usersObj instanceof List) && extractFromJsonArray((List<?>) usersObj, out);
        }

        String[] altArrayKeys = {"allowed_users", "allowedUsers", "accounts", "emails"};
        for (String key : altArrayKeys) {
            Object alt = findCaseInsensitiveKey(map, key);
            if (alt != null) {
                return (alt instanceof List) && extractFromJsonArray((List<?>) alt, out);
            }
        }

        // Map format: { "user1@gmail.com": true, "user2@gmail.com": false }
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = entry.getKey() != null ? entry.getKey().trim() : "";
            if (isLegacySha256(key)) {
                continue;
            }
            if (!isValidEmailFormat(key)) {
                return false;
            }
            Boolean allowed = parseAllowedValue(entry.getValue());
            if (allowed == null) {
                return false;
            }
            out.add(new EmailEntry(key.toLowerCase(Locale.US), allowed));
        }
        return true;
    }

    private static boolean extractFromJsonArray(List<?> list, List<EmailEntry> out) {
        for (Object item : list) {
            if (item instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> obj = (Map<String, Object>) item;
                Object emailObj = findCaseInsensitiveKey(obj, "email");
                if (!(emailObj instanceof String)) {
                    // Check if legacy device-fingerprint object during migration
                    Object fpObj = findCaseInsensitiveKey(obj, "fingerprint");
                    if (fpObj instanceof String && isLegacySha256(((String) fpObj).trim())) {
                        continue;
                    }
                    return false;
                }
                String email = ((String) emailObj).trim().toLowerCase(Locale.US);
                if (!isValidEmailFormat(email)) {
                    return false;
                }
                Object allowedObj = findCaseInsensitiveKey(obj, "allowed");
                if (allowedObj == null) {
                    allowedObj = findCaseInsensitiveKey(obj, "authorized");
                }
                if (allowedObj == null) {
                    allowedObj = findCaseInsensitiveKey(obj, "status");
                }
                Boolean allowed = parseAllowedValue(allowedObj);
                if (allowed == null) {
                    return false;
                }
                out.add(new EmailEntry(email, allowed));
            } else if (item instanceof String) {
                String value = ((String) item).trim().toLowerCase(Locale.US);
                if (isLegacySha256(value)) {
                    continue;
                }
                if (!isValidEmailFormat(value)) {
                    return false;
                }
                out.add(new EmailEntry(value, true));
            } else {
                return false;
            }
        }
        return true;
    }

    private static AuthCheckResult evaluateLineBased(String content, String normalizedTarget) {
        String[] lines = content.split("\\r?\\n");
        List<EmailEntry> entries = new ArrayList<>();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) {
                continue;
            }

            // Safely ignore legacy 64-char SHA-256 fingerprint lines left over before migration
            if (isLegacyFingerprintLine(line)) {
                continue;
            }

            EmailEntry parsed = parseSingleEmailLine(line);
            if (parsed == null) {
                return new AuthCheckResult(
                        AuthCheckResult.Status.MALFORMED_FILE,
                        normalizedTarget,
                        "Malformed entry at line " + (i + 1)
                );
            }
            entries.add(parsed);
        }

        return resolveEntries(entries, normalizedTarget);
    }

    private static EmailEntry parseSingleEmailLine(String line) {
        // Delimited formats: email:true, email=false, email,true, email|true, email;true, email\ttrue
        int delimIdx = findFirstDelimiter(line);
        if (delimIdx > 0) {
            String emailPart = stripQuotes(line.substring(0, delimIdx).trim()).toLowerCase(Locale.US);
            String statusPart = stripQuotes(line.substring(delimIdx + 1).trim());
            int hashIdx = statusPart.indexOf('#');
            if (hashIdx >= 0) {
                statusPart = statusPart.substring(0, hashIdx).trim();
            }
            Boolean allowed = parseStatusString(statusPart);
            if (!isValidEmailFormat(emailPart) || allowed == null) {
                return null;
            }
            return new EmailEntry(emailPart, allowed);
        }

        // Space-separated: email@gmail.com true
        String[] parts = line.split("\\s+");
        if (parts.length >= 2) {
            String emailPart = stripQuotes(parts[0]).toLowerCase(Locale.US);
            Boolean allowed = parseStatusString(stripQuotes(parts[1]));
            if (isValidEmailFormat(emailPart) && allowed != null) {
                return new EmailEntry(emailPart, allowed);
            }
            return null;
        }

        // Plain email per line
        String candidate = stripQuotes(line).toLowerCase(Locale.US);
        if (isValidEmailFormat(candidate)) {
            return new EmailEntry(candidate, true);
        }

        return null;
    }

    private static AuthCheckResult resolveEntries(List<EmailEntry> entries, String normalizedTarget) {
        boolean found = false;
        boolean allowed = false;

        for (EmailEntry entry : entries) {
            if (entry.email.equals(normalizedTarget)) {
                if (!found) {
                    found = true;
                    allowed = entry.allowed;
                } else {
                    // Fail-closed if duplicate entries disagree
                    allowed = allowed && entry.allowed;
                }
            }
        }

        if (!found) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.NOT_APPROVED,
                    normalizedTarget,
                    "Account email is not listed in allowed-users.txt"
            );
        }

        if (allowed) {
            return new AuthCheckResult(
                    AuthCheckResult.Status.AUTHORIZED,
                    normalizedTarget,
                    "Account is authorized"
            );
        }

        return new AuthCheckResult(
                AuthCheckResult.Status.UNAUTHORIZED,
                normalizedTarget,
                "Account is marked allowed=false"
        );
    }

    private static Boolean parseAllowedValue(Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof Number) {
            long n = ((Number) value).longValue();
            if (n == 1L) return Boolean.TRUE;
            if (n == 0L) return Boolean.FALSE;
            return null;
        }
        if (value instanceof String) {
            return parseStatusString((String) value);
        }
        return null;
    }

    private static Boolean parseStatusString(String raw) {
        if (raw == null) return null;
        String token = raw.trim().toLowerCase(Locale.US);
        switch (token) {
            case "true":
            case "1":
            case "yes":
            case "allow":
            case "allowed":
            case "authorized":
            case "active":
            case "approved":
                return Boolean.TRUE;
            case "false":
            case "0":
            case "no":
            case "deny":
            case "denied":
            case "unauthorized":
            case "revoked":
            case "blocked":
            case "disabled":
            case "pending":
                return Boolean.FALSE;
            default:
                return null;
        }
    }

    private static boolean isLegacyFingerprintLine(String line) {
        if (isLegacySha256(line)) {
            return true;
        }
        String[] parts = line.split("[\\s:=|,;]+");
        return parts.length >= 2 && isLegacySha256(parts[0]) && parseStatusString(parts[1]) != null;
    }

    private static boolean isLegacySha256(String value) {
        if (value == null || value.length() != 64) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean hex = (c >= '0' && c <= '9')
                    || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F');
            if (!hex) return false;
        }
        return true;
    }

    static boolean isValidEmailFormat(String email) {
        if (email == null) return false;
        String trimmed = email.trim();
        int at = trimmed.indexOf('@');
        if (at <= 0 || at != trimmed.lastIndexOf('@') || at == trimmed.length() - 1) {
            return false;
        }
        String domain = trimmed.substring(at + 1);
        return domain.contains(".") && !domain.startsWith(".") && !domain.endsWith(".")
                && !trimmed.contains(" ");
    }

    private static int findFirstDelimiter(String line) {
        int best = -1;
        char[] delims = {'|', ',', ';', '=', ':', '\t'};
        for (char d : delims) {
            int idx = line.indexOf(d);
            if (idx > 0 && (best < 0 || idx < best)) {
                best = idx;
            }
        }
        return best;
    }

    private static Object findCaseInsensitiveKey(Map<String, Object> map, String target) {
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(target)) {
                return e.getValue();
            }
        }
        return null;
    }

    private static String stripBom(String text) {
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            return text.substring(1);
        }
        return text;
    }

    private static String stripQuotes(String value) {
        if (value == null) return "";
        String t = value.trim();
        if (t.length() >= 2 && ((t.startsWith("\"") && t.endsWith("\""))
                || (t.startsWith("'") && t.endsWith("'")))) {
            return t.substring(1, t.length() - 1).trim();
        }
        return t;
    }

    private static final class EmailEntry {
        final String email;
        final boolean allowed;

        EmailEntry(String email, boolean allowed) {
            this.email = email;
            this.allowed = allowed;
        }
    }
}
