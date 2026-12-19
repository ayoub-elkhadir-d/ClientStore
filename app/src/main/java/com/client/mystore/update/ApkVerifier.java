package com.client.mystore.update;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.pm.PackageInfoCompat;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Verifies the cryptographic integrity, package identity, version code, and signing certificate
 * compatibility of a downloaded APK before launching the official Android installer.
 */
public class ApkVerifier {

    public enum Status {
        VALID,
        FILE_MISSING,
        CHECKSUM_MISMATCH,
        INVALID_APK,
        PACKAGE_NAME_MISMATCH,
        VERSION_CODE_TOO_LOW,
        SIGNATURE_MISMATCH,
        IO_ERROR
    }

    public static final class VerificationResult {
        private final Status status;
        private final String detail;
        private final String computedSha256;

        public VerificationResult(@NonNull Status status, String detail, String computedSha256) {
            this.status = status;
            this.detail = detail != null ? detail : "";
            this.computedSha256 = computedSha256 != null ? computedSha256 : "";
        }

        @NonNull
        public Status getStatus() {
            return status;
        }

        public boolean isValid() {
            return status == Status.VALID;
        }

        @NonNull
        public String getDetail() {
            return detail;
        }

        @NonNull
        public String getComputedSha256() {
            return computedSha256;
        }
    }

    public static final class ApkMetadata {
        private final String packageName;
        private final long versionCode;
        private final Set<String> activeSignerSha256s;
        private final Set<String> signingHistorySha256s;

        public ApkMetadata(
                @NonNull String packageName,
                long versionCode,
                @NonNull Set<String> activeSignerSha256s,
                @NonNull Set<String> signingHistorySha256s
        ) {
            this.packageName = packageName;
            this.versionCode = versionCode;
            this.activeSignerSha256s = Collections.unmodifiableSet(new HashSet<>(activeSignerSha256s));
            this.signingHistorySha256s = Collections.unmodifiableSet(new HashSet<>(signingHistorySha256s));
        }

        @NonNull
        public String getPackageName() {
            return packageName;
        }

        public long getVersionCode() {
            return versionCode;
        }

        @NonNull
        public Set<String> getActiveSignerSha256s() {
            return activeSignerSha256s;
        }

        @NonNull
        public Set<String> getSigningHistorySha256s() {
            return signingHistorySha256s;
        }
    }

    /**
     * Abstraction for reading installed and archive APK metadata (testable on JVM without Android framework).
     */
    public interface ApkInspector {
        @Nullable
        ApkMetadata inspectInstalledApp();

        @Nullable
        ApkMetadata inspectApkFile(@NonNull File apkFile);
    }

    private final ApkInspector inspector;

    public ApkVerifier(@NonNull Context context) {
        this(new AndroidApkInspector(context.getApplicationContext()));
    }

    ApkVerifier(@NonNull ApkInspector inspector) {
        this.inspector = inspector;
    }

    /**
     * Executes all mandatory APK integrity checks in order:
     * <ol>
     *     <li>File exists and is readable.</li>
     *     <li>SHA-256 matches {@code expectedSha256} (constant-time comparison).</li>
     *     <li>APK archive is valid and parseable.</li>
     *     <li>Package name matches the currently installed application.</li>
     *     <li>APK {@code versionCode} is {@code >= requiredVersionCode} and {@code > installedVersionCode}.</li>
     *     <li>APK signing certificate is compatible with the installed application's signing certificate.</li>
     * </ol>
     */
    @NonNull
    public VerificationResult verify(
            @NonNull File apkFile,
            @NonNull String expectedSha256,
            long requiredVersionCode
    ) {
        if (!apkFile.exists() || !apkFile.isFile() || apkFile.length() <= 0L) {
            return new VerificationResult(Status.FILE_MISSING, "Downloaded APK file is missing or empty", "");
        }

        String normalizedExpected = UpdateMetadata.normalizeSha256(expectedSha256);
        if (!UpdateMetadata.isValidSha256(normalizedExpected)) {
            return new VerificationResult(Status.CHECKSUM_MISMATCH, "Expected SHA-256 checksum is invalid", "");
        }

        String actualSha256;
        try {
            actualSha256 = computeFileSha256(apkFile);
        } catch (IOException e) {
            return new VerificationResult(Status.IO_ERROR, "Failed reading APK for SHA-256 calculation", "");
        }

        if (!MessageDigest.isEqual(
                normalizedExpected.getBytes(StandardCharsets.US_ASCII),
                actualSha256.getBytes(StandardCharsets.US_ASCII))) {
            return new VerificationResult(
                    Status.CHECKSUM_MISMATCH,
                    "Downloaded APK SHA-256 checksum mismatch",
                    actualSha256
            );
        }

        ApkMetadata installed = inspector.inspectInstalledApp();
        if (installed == null || installed.getPackageName().isEmpty()) {
            return new VerificationResult(Status.INVALID_APK, "Unable to inspect installed application", actualSha256);
        }

        ApkMetadata downloaded = inspector.inspectApkFile(apkFile);
        if (downloaded == null || downloaded.getPackageName().isEmpty()) {
            return new VerificationResult(Status.INVALID_APK, "Downloaded file is not a valid Android APK", actualSha256);
        }

        if (!installed.getPackageName().equals(downloaded.getPackageName())) {
            return new VerificationResult(
                    Status.PACKAGE_NAME_MISMATCH,
                    "APK package name mismatch: expected " + installed.getPackageName()
                            + ", got " + downloaded.getPackageName(),
                    actualSha256
            );
        }

        long minimumRequired = Math.max(requiredVersionCode, installed.getVersionCode() + 1L);
        if (downloaded.getVersionCode() < minimumRequired) {
            return new VerificationResult(
                    Status.VERSION_CODE_TOO_LOW,
                    "APK versionCode " + downloaded.getVersionCode()
                            + " is lower than required " + minimumRequired,
                    actualSha256
            );
        }

        if (!areSignaturesCompatible(installed, downloaded)) {
            return new VerificationResult(
                    Status.SIGNATURE_MISMATCH,
                    "Downloaded APK signing certificate does not match installed application",
                    actualSha256
            );
        }

        return new VerificationResult(Status.VALID, "APK integrity verified", actualSha256);
    }

    public static boolean areSignaturesCompatible(
            @NonNull ApkMetadata installed,
            @NonNull ApkMetadata downloaded
    ) {
        Set<String> installedSigners = installed.getActiveSignerSha256s();
        Set<String> downloadedSigners = downloaded.getActiveSignerSha256s();

        if (installedSigners.isEmpty() || downloadedSigners.isEmpty()) {
            return false;
        }

        // Standard exact signing certificate match
        if (installedSigners.equals(downloadedSigners)) {
            return true;
        }

        // Support Android APK Signature Scheme v3 key rotation lineage:
        // installed single signer appears in the downloaded APK's verified signing history.
        if (installedSigners.size() == 1 && !downloaded.getSigningHistorySha256s().isEmpty()) {
            return downloaded.getSigningHistorySha256s().containsAll(installedSigners);
        }

        return false;
    }

    @NonNull
    public static String computeFileSha256(@NonNull File file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[16 * 1024];
            try (InputStream is = new FileInputStream(file)) {
                int read;
                while ((read = is.read(buffer)) != -1) {
                    md.update(buffer, 0, read);
                }
            }
            return toHexLower(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 algorithm unavailable", e);
        }
    }

    @NonNull
    public static String computeBytesSha256(@NonNull byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHexLower(md.digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    @NonNull
    private static String toHexLower(@NonNull byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.US, "%02x", b & 0xff));
        }
        return sb.toString();
    }

    private static final class AndroidApkInspector implements ApkInspector {
        private final Context appContext;

        AndroidApkInspector(Context appContext) {
            this.appContext = appContext;
        }

        @Nullable
        @Override
        @SuppressWarnings("deprecation")
        public ApkMetadata inspectInstalledApp() {
            try {
                PackageManager pm = appContext.getPackageManager();
                int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                        ? PackageManager.GET_SIGNING_CERTIFICATES
                        : PackageManager.GET_SIGNATURES;
                PackageInfo info = pm.getPackageInfo(appContext.getPackageName(), flags);
                return toMetadata(info);
            } catch (PackageManager.NameNotFoundException e) {
                return null;
            }
        }

        @Nullable
        @Override
        @SuppressWarnings("deprecation")
        public ApkMetadata inspectApkFile(@NonNull File apkFile) {
            PackageManager pm = appContext.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? PackageManager.GET_SIGNING_CERTIFICATES
                    : PackageManager.GET_SIGNATURES;
            PackageInfo info = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), flags);
            if (info == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // Fallback for legacy v1-only archives on newer Android versions
                info = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), PackageManager.GET_SIGNATURES);
            }
            return info != null ? toMetadata(info) : null;
        }

        @Nullable
        @SuppressWarnings("deprecation")
        private static ApkMetadata toMetadata(@Nullable PackageInfo info) {
            if (info == null || info.packageName == null) {
                return null;
            }
            Set<String> active = new HashSet<>();
            Set<String> history = new HashSet<>();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && info.signingInfo != null) {
                SigningInfo signingInfo = info.signingInfo;
                addSignatureDigests(signingInfo.getApkContentsSigners(), active);
                if (!signingInfo.hasMultipleSigners()) {
                    addSignatureDigests(signingInfo.getSigningCertificateHistory(), history);
                }
            }
            if (active.isEmpty() && info.signatures != null) {
                addSignatureDigests(info.signatures, active);
            }

            long versionCode = PackageInfoCompat.getLongVersionCode(info);
            return new ApkMetadata(info.packageName, versionCode, active, history);
        }

        private static void addSignatureDigests(@Nullable Signature[] signatures, @NonNull Set<String> target) {
            if (signatures == null) return;
            for (Signature sig : signatures) {
                if (sig != null) {
                    String digest = computeBytesSha256(sig.toByteArray());
                    if (!digest.isEmpty()) {
                        target.add(digest);
                    }
                }
            }
        }
    }
}
