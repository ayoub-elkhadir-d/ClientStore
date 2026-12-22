package com.client.mystore.utils.backup;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Validates backup archives and staged restore directories for format compatibility,
 * SQLite integrity, and SHA-256 file checksums.
 */
public class BackupValidator {

    public static class ValidationResult {
        public final boolean valid;
        public final String errorMessage;
        public final int formatVersion;
        public final int schemaVersion;

        public ValidationResult(boolean valid, String errorMessage, int formatVersion, int schemaVersion) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.formatVersion = formatVersion;
            this.schemaVersion = schemaVersion;
        }
    }

    /**
     * Quick pre-upload / pre-extract validation of a backup ZIP file.
     * Supports both v2 (manifest.json + database/main_database.db) and legacy v1 (backup_info.json + database.sqlite).
     */
    public static ValidationResult validateZip(File zipFile, int currentAppDbVersion) {
        if (zipFile == null || !zipFile.exists() || zipFile.length() == 0) {
            return new ValidationResult(false, "ملف النسخة الاحتياطية غير موجود أو فارغ", 0, 0);
        }

        try (ZipFile zf = new ZipFile(zipFile)) {
            ZipEntry v2Manifest = zf.getEntry("manifest.json");
            ZipEntry v2Db = zf.getEntry("database/main_database.db");

            if (v2Manifest != null && v2Db != null) {
                String jsonStr = readZipEntryString(zf, v2Manifest);
                BackupManifest m = BackupManifest.fromJson(jsonStr);
                if (m.backupFormatVersion > BackupManifest.BACKUP_FORMAT_VERSION) {
                    return new ValidationResult(false,
                            "إصدار النسخة الاحتياطية (" + m.backupFormatVersion + ") أحدث من إصدار التطبيق الحالي",
                            m.backupFormatVersion, m.databaseSchemaVersion);
                }
                if (m.databaseSchemaVersion > currentAppDbVersion) {
                    return new ValidationResult(false,
                            "إصدار قاعدة البيانات في النسخة (" + m.databaseSchemaVersion + ") أحدث من التطبيق (" + currentAppDbVersion + "). يرجى تحديث التطبيق أولاً.",
                            m.backupFormatVersion, m.databaseSchemaVersion);
                }
                if (m.status == BackupManifest.Status.FAILED || m.status == BackupManifest.Status.INCOMPLETE) {
                    return new ValidationResult(false,
                            "النسخة الاحتياطية غير مكتملة أو تالفة (" + m.status.name() + ")",
                            m.backupFormatVersion, m.databaseSchemaVersion);
                }
                return new ValidationResult(true, null, m.backupFormatVersion, m.databaseSchemaVersion);
            }

            // Legacy v1 fallback
            ZipEntry v1Info = zf.getEntry("backup_info.json");
            ZipEntry v1Db = zf.getEntry("database.sqlite");
            if (v1Info != null && v1Db != null) {
                String jsonStr = readZipEntryString(zf, v1Info);
                JSONObject info = new JSONObject(jsonStr);
                int dbVer = info.optInt("database_version", 7);
                if (dbVer > currentAppDbVersion) {
                    return new ValidationResult(false,
                            "إصدار قاعدة البيانات غير متوافق (" + dbVer + ")", 1, dbVer);
                }
                return new ValidationResult(true, null, 1, dbVer);
            }

            return new ValidationResult(false, "بنية ملف النسخة الاحتياطية غير صالحة", 0, 0);
        } catch (Exception e) {
            return new ValidationResult(false, "فشل التحقق من ملف ZIP: " + e.getMessage(), 0, 0);
        }
    }

    /**
     * Deep validation on extracted staging directory: verifies SHA-256 checksums and SQLite PRAGMA integrity_check.
     */
    public static ValidationResult validateStagedV2(File stagingDir, BackupManifest manifest, int currentAppDbVersion) {
        if (manifest == null) {
            return new ValidationResult(false, "ملف manifest.json مفقود", 0, 0);
        }
        if (manifest.databaseSchemaVersion > currentAppDbVersion) {
            return new ValidationResult(false,
                    "إصدار قاعدة البيانات في النسخة (" + manifest.databaseSchemaVersion + ") أحدث من التطبيق",
                    manifest.backupFormatVersion, manifest.databaseSchemaVersion);
        }

        File stagedDb = new File(stagingDir, "database/main_database.db");
        if (!stagedDb.exists() || stagedDb.length() == 0) {
            return new ValidationResult(false, "قاعدة البيانات مفقودة داخل النسخة الاحتياطية",
                    manifest.backupFormatVersion, manifest.databaseSchemaVersion);
        }

        // Verify SHA-256 checksums for every file in manifest
        try {
            for (BackupManifest.FileEntry fe : manifest.files) {
                File f = new File(stagingDir, fe.zipPath);
                if (!f.exists()) {
                    return new ValidationResult(false, "ملف مفقود من النسخة: " + fe.zipPath,
                            manifest.backupFormatVersion, manifest.databaseSchemaVersion);
                }
                if (fe.sizeBytes > 0 && f.length() != fe.sizeBytes) {
                    return new ValidationResult(false, "حجم غير متطابق للملف: " + fe.zipPath,
                            manifest.backupFormatVersion, manifest.databaseSchemaVersion);
                }
                if (fe.sha256 != null && !fe.sha256.isEmpty()) {
                    String actual = MediaBackupManager.sha256(f);
                    if (!fe.sha256.equalsIgnoreCase(actual)) {
                        return new ValidationResult(false, "تلف في التحقق الرقمي (SHA-256) للملف: " + fe.zipPath,
                                manifest.backupFormatVersion, manifest.databaseSchemaVersion);
                    }
                }
            }
        } catch (Exception e) {
            return new ValidationResult(false, "فشل التحقق من سلامة الملفات: " + e.getMessage(),
                    manifest.backupFormatVersion, manifest.databaseSchemaVersion);
        }

        // Verify SQLite file readability & integrity
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(stagedDb.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            Cursor c = db.rawQuery("PRAGMA integrity_check;", null);
            boolean ok = false;
            if (c != null) {
                if (c.moveToFirst()) {
                    ok = "ok".equalsIgnoreCase(c.getString(0));
                }
                c.close();
            }
            if (!ok) {
                return new ValidationResult(false, "فشل فحص سلامة قاعدة البيانات (SQLite integrity_check)",
                        manifest.backupFormatVersion, manifest.databaseSchemaVersion);
            }
        } catch (Exception e) {
            return new ValidationResult(false, "قاعدة البيانات غير قابلة للقراءة: " + e.getMessage(),
                    manifest.backupFormatVersion, manifest.databaseSchemaVersion);
        } finally {
            if (db != null) db.close();
        }

        return new ValidationResult(true, null, manifest.backupFormatVersion, manifest.databaseSchemaVersion);
    }

    private static String readZipEntryString(ZipFile zf, ZipEntry entry) throws Exception {
        try (java.io.InputStream is = zf.getInputStream(entry)) {
            byte[] buf = new byte[4096];
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            int len;
            while ((len = is.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }
}
