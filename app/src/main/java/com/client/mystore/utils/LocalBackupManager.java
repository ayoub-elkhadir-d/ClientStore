package com.client.mystore.utils;

import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.util.Log;

import androidx.documentfile.provider.DocumentFile;

import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.TemplateDao;
import com.client.mystore.models.BackupRecord;
import com.client.mystore.models.DeletedProduct;
import com.client.mystore.models.InvoiceTemplate;
import com.client.mystore.utils.backup.BackupManifest;
import com.client.mystore.utils.backup.BackupValidator;
import com.client.mystore.utils.backup.MediaBackupManager;
import com.client.mystore.utils.backup.SettingsBackupManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Coordinates full-application v2 backup ZIP creation, integrity validation, retention,
 * SAF persistence, and transactional staged restoration (supporting both v2 and legacy v1 backups).
 */
public class LocalBackupManager {

    public static final String TAG = "MyStoreBackup";
    public static final String BACKUP_DIR_NAME = "backups";
    public static final String IMAGES_DIR_NAME = "product_images";
    public static final String SUPPLIER_RECEIPTS_DIR_NAME = "supplier_receipts";
    public static final String STORE_ASSETS_DIR_NAME = "store_assets";

    public interface ProgressCallback {
        void onStage(String message);
    }

    public static File getBackupDirectory(Context context) {
        return MediaBackupManager.getDir(context, BACKUP_DIR_NAME);
    }

    public static File getImagesDirectory(Context context) {
        return MediaBackupManager.getDir(context, IMAGES_DIR_NAME);
    }

    public static File getSupplierReceiptsDirectory(Context context) {
        return MediaBackupManager.getDir(context, SUPPLIER_RECEIPTS_DIR_NAME);
    }

    public static File getStoreAssetsDirectory(Context context) {
        return MediaBackupManager.getDir(context, STORE_ASSETS_DIR_NAME);
    }

    public static File createBackupZip(Context context, String triggerType) {
        return createBackupZip(context, triggerType, null);
    }

    /**
     * Creates a complete, self-contained v2 compressed ZIP backup containing:
     * - manifest.json & checksums.json
     * - database/main_database.db (after WAL checkpoint) & database/database_metadata.json
     * - media/{product_images,deleted_product_images,supplier_receipts,purchase_receipts,credit_receipts,store_logo}/
     * - invoice_templates/{templates.json,default_template.json,stamps/,images/}
     * - settings/{store_profile.json,app_settings.json,document_settings.json,user_preferences.json}
     * - deleted_products/deleted_products.json & backup_history.json
     */
    public static File createBackupZip(Context context, String triggerType, ProgressCallback progress) {
        long startTime = System.currentTimeMillis();
        Log.i(TAG, "Full v2 backup started. Trigger: " + triggerType);
        notifyStage(progress, "جاري تحضير بيانات التطبيق...");

        DatabaseHelper dbHelper = DatabaseHelper.getInstance(context);
        File backupDir = getBackupDirectory(context);
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String zipFileName = "MyStore_Backup_" + timeStamp + ".zip";
        File zipFile = new File(backupDir, zipFileName);

        String appVersion = resolveAppVersion(context);
        int dbVersion = DatabaseHelper.getDatabaseVersion();
        BackupManifest manifest = BackupManifest.createNew(appVersion, dbVersion, triggerType);
        manifest.dataCategories.addAll(Arrays.asList(
                "database", "products", "product_images", "deleted_products",
                "customers", "suppliers", "supplier_transactions", "stock_movements",
                "sales_invoices", "tax_invoices", "purchase_receipts", "credits",
                "invoice_templates", "store_profile", "settings", "document_settings"
        ));

        File currentDbFile = context.getDatabasePath("mystore.db");

        // Flush WAL checkpoint so mystore.db is standalone and consistent
        notifyStage(progress, "جاري أخذ نسخة متسقة من قاعدة البيانات...");
        SQLiteDatabase writableDb = dbHelper.getWritableDatabase();
        try {
            Cursor c = writableDb.rawQuery("PRAGMA wal_checkpoint(TRUNCATE);", null);
            if (c != null) c.close();
        } catch (Exception e) {
            Log.w(TAG, "WAL checkpoint warning: " + e.getMessage());
        }

        Set<String> addedZipEntries = new HashSet<>();

        try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(zipFile)))) {
            // 1. Database snapshot + metadata
            if (currentDbFile.exists()) {
                MediaBackupManager.addFileEntry(zos, currentDbFile, "database/main_database.db",
                        "database", -1, -1, false, "", addedZipEntries, manifest);
            } else {
                Log.e(TAG, "Database file does not exist: " + currentDbFile.getAbsolutePath());
                return null;
            }

            populateEntityCounts(writableDb, manifest);
            JSONObject dbMeta = new JSONObject();
            dbMeta.put("database_name", "mystore.db");
            dbMeta.put("database_schema_version", dbVersion);
            dbMeta.put("size_bytes", currentDbFile.length());
            dbMeta.put("wal_checkpoint", "TRUNCATE");
            dbMeta.put("entity_counts", new JSONObject(manifest.entityCounts));
            addBytesToZipWithManifest(zos, dbMeta.toString(2).getBytes(StandardCharsets.UTF_8),
                    "database/database_metadata.json", "database_metadata", addedZipEntries, manifest);

            // 2. All persistent media & template assets
            notifyStage(progress, "جاري جمع الصور وملفات الفواتير والقوالب...");
            MediaBackupManager.collectAllMedia(context, dbHelper, zos, addedZipEntries, manifest);

            // 3. Invoice templates JSON export (all templates + default template)
            notifyStage(progress, "جاري نسخ قوالب وتصاميم الفواتير...");
            TemplateDao templateDao = new TemplateDao(dbHelper);
            List<InvoiceTemplate> templates = templateDao.getAllTemplates();
            JSONArray tplArr = new JSONArray();
            for (InvoiceTemplate t : templates) {
                tplArr.put(templateToJson(t));
            }
            addBytesToZipWithManifest(zos, tplArr.toString(2).getBytes(StandardCharsets.UTF_8),
                    "invoice_templates/templates.json", "invoice_templates", addedZipEntries, manifest);

            InvoiceTemplate defTpl = templateDao.getDefaultTemplate();
            if (defTpl != null) {
                addBytesToZipWithManifest(zos, templateToJson(defTpl).toString(2).getBytes(StandardCharsets.UTF_8),
                        "invoice_templates/default_template.json", "invoice_templates", addedZipEntries, manifest);
            }

            // 4. Deleted products JSON
            List<DeletedProduct> deletedList = dbHelper.getAllDeletedProducts();
            JSONArray delArray = new JSONArray();
            for (DeletedProduct dp : deletedList) {
                JSONObject obj = new JSONObject();
                obj.put("id", dp.getId());
                obj.put("original_id", dp.getOriginalProductId());
                obj.put("name", dp.getName());
                obj.put("purchase_price", dp.getPurchasePrice());
                obj.put("selling_price", dp.getSellingPrice());
                obj.put("category", dp.getCategoryName());
                obj.put("deleted_at", dp.getDeletedAt());
                obj.put("image_path", dp.getImagePath());
                delArray.put(obj);
            }
            addBytesToZipWithManifest(zos, delArray.toString(2).getBytes(StandardCharsets.UTF_8),
                    "deleted_products/deleted_products.json", "deleted_products", addedZipEntries, manifest);

            // 5. All persistent settings & store profile
            notifyStage(progress, "جاري نسخ الإعدادات وملف المتجر...");
            Map<String, byte[]> settingsFiles = SettingsBackupManager.exportAllSettingsFiles(context);
            for (Map.Entry<String, byte[]> e : settingsFiles.entrySet()) {
                addBytesToZipWithManifest(zos, e.getValue(), e.getKey(), "settings", addedZipEntries, manifest);
            }

            // 6. Backup history JSON
            List<BackupRecord> records = dbHelper.getAllBackupRecords();
            JSONArray histArray = new JSONArray();
            for (BackupRecord rec : records) {
                JSONObject obj = new JSONObject();
                obj.put("name", rec.getBackupName());
                obj.put("type", rec.getBackupType());
                obj.put("date", rec.getCreatedAt());
                obj.put("size", rec.getFileSize());
                obj.put("is_cloud", rec.isCloud());
                histArray.put(obj);
            }
            addBytesToZipWithManifest(zos, histArray.toString(2).getBytes(StandardCharsets.UTF_8),
                    "backup_history.json", "backup_history", addedZipEntries, manifest);

            // 7. Finalize manifest & checksums.json
            manifest.status = BackupManifest.Status.COMPLETED;
            addBytesToZip(zos, manifest.buildChecksumsJson().toString(2).getBytes(StandardCharsets.UTF_8), "checksums.json");
            addBytesToZip(zos, manifest.toJson().toString(2).getBytes(StandardCharsets.UTF_8), "manifest.json");
            zos.finish();
            zos.flush();
        } catch (Exception e) {
            Log.e(TAG, "Failed to create v2 backup", e);
            if (zipFile.exists()) zipFile.delete();
            return null;
        }

        try {
            // 8. Validate generated ZIP after stream is flushed & closed
            notifyStage(progress, "جاري التحقق من سلامة النسخة الاحتياطية...");
            BackupValidator.ValidationResult vr = BackupValidator.validateZip(zipFile, dbVersion);
            if (!vr.valid) {
                Log.e(TAG, "Generated backup failed validation: " + vr.errorMessage);
                if (zipFile.exists()) zipFile.delete();
                return null;
            }

            long fileSize = zipFile.length();
            Log.i(TAG, "Full v2 ZIP completed: " + zipFile.getAbsolutePath() + " (" + fileSize + " bytes) in "
                    + (System.currentTimeMillis() - startTime) + "ms");

            // Record in backup_history
            BackupRecord record = new BackupRecord();
            record.setBackupName(zipFileName);
            record.setBackupType(triggerType);
            record.setFilePath(zipFile.getAbsolutePath());
            record.setFileSize(fileSize);
            record.setProductCount(dbHelper.getTotalProductCount());
            record.setCategoryCount(dbHelper.getTotalCategoryCount());
            record.setCloud(false);
            dbHelper.insertBackupRecord(record);

            SettingsManager settings = SettingsManager.getInstance(context);
            settings.setLastLocalBackupTime(System.currentTimeMillis());
            settings.setLastLocalBackupName(zipFileName);
            settings.setLastLocalBackupSize(fileSize);

            exportBackupToSaf(context, zipFile);
            enforceLocalRetentionPolicy(context);

            return zipFile;
        } catch (Exception e) {
            Log.e(TAG, "Failed to finalize v2 backup", e);
            if (zipFile.exists()) zipFile.delete();
            return null;
        }
    }

    public static boolean validateBackupZip(File zipFile) {
        return BackupValidator.validateZip(zipFile, DatabaseHelper.getDatabaseVersion()).valid;
    }

    public static boolean restoreFromZip(Context context, File backupZip) {
        return restoreFromZip(context, backupZip, null);
    }

    /**
     * Safely restores the entire application state from a v2 or legacy v1 backup ZIP:
     * 1. Pre-validates ZIP structure & schema compatibility.
     * 2. Extracts to temporary staging directory.
     * 3. Verifies SHA-256 checksums and SQLite PRAGMA integrity_check (for v2).
     * 4. Snapshots current mystore.db for rollback.
     * 5. Closes DB, deletes stale -wal/-shm files, replaces mystore.db.
     * 6. Restores all media files & rewrites SQLite/JSON paths.
     * 7. Restores all settings & store profile.
     * 8. Cleans up staging & safety files, or rolls back completely on error.
     */
    public static boolean restoreFromZip(Context context, File backupZip, ProgressCallback progress) {
        Log.i(TAG, "Restoration started from ZIP: " + (backupZip != null ? backupZip.getAbsolutePath() : "null"));
        notifyStage(progress, "جاري التحقق من ملف النسخة الاحتياطية...");

        int currentDbVersion = DatabaseHelper.getDatabaseVersion();
        BackupValidator.ValidationResult preCheck = BackupValidator.validateZip(backupZip, currentDbVersion);
        if (!preCheck.valid) {
            Log.e(TAG, "Pre-restore validation failed: " + preCheck.errorMessage);
            return false;
        }

        File stagingDir = new File(context.getCacheDir(), "restore_staging_" + System.currentTimeMillis());
        if (!stagingDir.mkdirs()) {
            Log.e(TAG, "Failed to create staging directory");
            return false;
        }

        File currentDbFile = context.getDatabasePath("mystore.db");
        File safetyDbFile = new File(currentDbFile.getParentFile(), "mystore.db.safety");

        try {
            // 1. Extract entire ZIP into staging directory (with zip-slip protection)
            notifyStage(progress, "جاري فك ضغط وفحص الملفات...");
            unzipSafely(backupZip, stagingDir);

            boolean isV2 = new File(stagingDir, "manifest.json").exists()
                    && new File(stagingDir, "database/main_database.db").exists();

            if (isV2) {
                String manifestStr = readFileString(new File(stagingDir, "manifest.json"));
                BackupManifest manifest = BackupManifest.fromJson(manifestStr);

                notifyStage(progress, "جاري التحقق من البصمة الرقمية (SHA-256) وسلامة البيانات...");
                BackupValidator.ValidationResult stagedCheck =
                        BackupValidator.validateStagedV2(stagingDir, manifest, currentDbVersion);
                if (!stagedCheck.valid) {
                    Log.e(TAG, "Staged v2 validation failed: " + stagedCheck.errorMessage);
                    return false;
                }

                // 2. Create safety backup of current DB
                if (currentDbFile.exists()) {
                    copyFile(currentDbFile, safetyDbFile);
                }

                // 3. Close active DB and remove stale WAL/SHM files before replacing
                notifyStage(progress, "جاري استعادة قاعدة البيانات...");
                DatabaseHelper.getInstance(context).close();
                deleteWalSidecars(currentDbFile);

                File stagedDb = new File(stagingDir, "database/main_database.db");
                copyFile(stagedDb, currentDbFile);

                DatabaseHelper newHelper = DatabaseHelper.getInstance(context);

                // 4. Restore all media & rewrite SQLite/JSON paths
                notifyStage(progress, "جاري استعادة الصور وملفات القوالب...");
                MediaBackupManager.restoreMediaAndRewritePaths(context, stagingDir, manifest, newHelper);

                // 5. Restore all settings & store profile
                notifyStage(progress, "جاري استعادة الإعدادات وملف المتجر...");
                restoreStagedSettings(context, stagingDir);

                if (safetyDbFile.exists()) safetyDbFile.delete();
                Log.i(TAG, "Full v2 restoration completed successfully.");
                return true;
            } else {
                return restoreLegacyV1Staged(context, stagingDir, currentDbFile, safetyDbFile, progress);
            }
        } catch (Exception e) {
            Log.e(TAG, "Restoration failed, rolling back safety backup", e);
            if (safetyDbFile.exists()) {
                try {
                    DatabaseHelper.getInstance(context).close();
                    deleteWalSidecars(currentDbFile);
                    copyFile(safetyDbFile, currentDbFile);
                    Log.i(TAG, "Safety rollback completed");
                } catch (Exception ignored) {
                }
            }
            return false;
        } finally {
            deleteRecursive(stagingDir);
        }
    }

    private static void restoreStagedSettings(Context context, File stagingDir) throws Exception {
        File spFile = new File(stagingDir, "settings/store_profile.json");
        if (spFile.exists()) {
            SettingsBackupManager.restoreStoreProfile(context, readFileString(spFile));
        }
        File appFile = new File(stagingDir, "settings/app_settings.json");
        if (appFile.exists()) {
            SettingsBackupManager.restoreAppSettings(context, readFileString(appFile));
        }
        File docFile = new File(stagingDir, "settings/document_settings.json");
        if (docFile.exists()) {
            SettingsBackupManager.restoreDocumentSettings(context, readFileString(docFile));
        }
        File userFile = new File(stagingDir, "settings/user_preferences.json");
        if (userFile.exists()) {
            SettingsBackupManager.restoreUserPreferences(context, readFileString(userFile));
        }
    }

    private static boolean restoreLegacyV1Staged(
            Context context, File stagingDir, File currentDbFile, File safetyDbFile, ProgressCallback progress) throws Exception {
        File v1Db = new File(stagingDir, "database.sqlite");
        if (!v1Db.exists()) return false;

        if (currentDbFile.exists()) {
            copyFile(currentDbFile, safetyDbFile);
        }

        notifyStage(progress, "جاري استعادة قاعدة البيانات (إصدار قديم)...");
        DatabaseHelper.getInstance(context).close();
        deleteWalSidecars(currentDbFile);
        copyFile(v1Db, currentDbFile);

        File imagesDir = getImagesDirectory(context);
        File supplierReceiptsDir = getSupplierReceiptsDirectory(context);
        File storeAssetsDir = getStoreAssetsDirectory(context);

        copyFolderFlat(new File(stagingDir, "images"), imagesDir);
        copyFolderFlat(new File(stagingDir, "deleted_products/images"), imagesDir);
        copyFolderFlat(new File(stagingDir, "supplier_receipts"), supplierReceiptsDir);
        copyFolderFlat(new File(stagingDir, "store_assets"), storeAssetsDir);

        DatabaseHelper newHelper = DatabaseHelper.getInstance(context);
        File infoFile = new File(stagingDir, "backup_info.json");
        if (infoFile.exists()) {
            JSONObject infoJson = new JSONObject(readFileString(infoFile));
            JSONArray manifest = infoJson.optJSONArray("images_manifest");
            if (manifest != null) {
                for (int i = 0; i < manifest.length(); i++) {
                    JSONObject item = manifest.getJSONObject(i);
                    long imageId = item.optLong("image_id", -1);
                    long productId = item.optLong("product_id", -1);
                    boolean isPrimary = item.optBoolean("is_primary", false);
                    String fileName = item.optString("file_name", "");
                    if (!fileName.isEmpty()) {
                        File restored = new File(imagesDir, fileName);
                        if (restored.exists()) {
                            if (imageId != -1) newHelper.updateProductImageRecordPath(imageId, restored.getAbsolutePath());
                            if (isPrimary && productId != -1) newHelper.updateProductPrimaryImagePath(productId, restored.getAbsolutePath());
                        }
                    }
                }
            }
            JSONArray delManifest = infoJson.optJSONArray("deleted_images_manifest");
            if (delManifest != null) {
                for (int i = 0; i < delManifest.length(); i++) {
                    JSONObject item = delManifest.getJSONObject(i);
                    long deletedId = item.optLong("deleted_id", -1);
                    String fileName = item.optString("file_name", "");
                    if (deletedId != -1 && !fileName.isEmpty()) {
                        File restored = new File(imagesDir, fileName);
                        if (restored.exists()) newHelper.updateDeletedProductImagePath(deletedId, restored.getAbsolutePath());
                    }
                }
            }
            JSONArray receiptsManifest = infoJson.optJSONArray("supplier_receipts_manifest");
            if (receiptsManifest != null) {
                SQLiteDatabase writableDb = newHelper.getWritableDatabase();
                for (int i = 0; i < receiptsManifest.length(); i++) {
                    JSONObject item = receiptsManifest.getJSONObject(i);
                    long txId = item.optLong("tx_id", -1);
                    String fileName = item.optString("file_name", "");
                    if (txId != -1 && !fileName.isEmpty()) {
                        File restored = new File(supplierReceiptsDir, fileName);
                        if (restored.exists()) {
                            ContentValues cv = new ContentValues();
                            cv.put(DatabaseHelper.COL_ST_RECEIPT_PATH, restored.getAbsolutePath());
                            writableDb.update(DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, cv,
                                    DatabaseHelper.COL_ST_ID + " = ?", new String[]{String.valueOf(txId)});
                        }
                    }
                }
            }
            JSONObject assetsManifest = infoJson.optJSONObject("store_assets_manifest");
            if (assetsManifest != null) {
                String logoName = assetsManifest.optString("logo_file_name", "");
                if (!logoName.isEmpty()) {
                    File restoredLogo = new File(storeAssetsDir, logoName);
                    if (restoredLogo.exists()) StoreProfileManager.getInstance(context).setLogoPath(restoredLogo.getAbsolutePath());
                }
                JSONArray stamps = assetsManifest.optJSONArray("template_stamps");
                if (stamps != null) {
                    SQLiteDatabase writableDb = newHelper.getWritableDatabase();
                    for (int i = 0; i < stamps.length(); i++) {
                        JSONObject item = stamps.getJSONObject(i);
                        long tplId = item.optLong("template_id", -1);
                        String fileName = item.optString("file_name", "");
                        if (tplId != -1 && !fileName.isEmpty()) {
                            File restoredStamp = new File(storeAssetsDir, fileName);
                            if (restoredStamp.exists()) {
                                ContentValues cv = new ContentValues();
                                cv.put(DatabaseHelper.COL_TPL_STAMP_PATH, restoredStamp.getAbsolutePath());
                                writableDb.update(DatabaseHelper.TABLE_INVOICE_TEMPLATES, cv,
                                        DatabaseHelper.COL_TPL_ID + " = ?", new String[]{String.valueOf(tplId)});
                            }
                        }
                    }
                }
            }
        }

        File spFile = new File(stagingDir, "store_profile.json");
        if (spFile.exists()) {
            SettingsBackupManager.restoreStoreProfile(context, readFileString(spFile));
        }

        if (safetyDbFile.exists()) safetyDbFile.delete();
        return true;
    }

    public static boolean exportBackupToSaf(Context context, File sourceZipFile) {
        if (context == null || sourceZipFile == null || !sourceZipFile.exists()) {
            return false;
        }
        SettingsManager settings = SettingsManager.getInstance(context);
        String treeUriStr = settings.getSafBackupTreeUri();
        if (treeUriStr == null || treeUriStr.trim().isEmpty()) {
            return false;
        }

        try {
            Uri treeUri = Uri.parse(treeUriStr);
            DocumentFile treeDoc = DocumentFile.fromTreeUri(context, treeUri);
            if (treeDoc == null || !treeDoc.canWrite()) {
                return false;
            }

            String finalName = "MyStore_Backup.zip";
            DocumentFile existingFile = treeDoc.findFile(finalName);
            if (existingFile != null && existingFile.exists()) {
                existingFile.delete();
            }

            DocumentFile targetDoc = treeDoc.createFile("application/zip", finalName);
            if (targetDoc == null) {
                return false;
            }

            try (InputStream in = new BufferedInputStream(new FileInputStream(sourceZipFile));
                 OutputStream out = new BufferedOutputStream(context.getContentResolver().openOutputStream(targetDoc.getUri()))) {
                byte[] buffer = new byte[8192];
                int len;
                while ((len = in.read(buffer)) > 0) {
                    out.write(buffer, 0, len);
                }
                out.flush();
            }
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Exception exporting persistent SAF backup", e);
            return false;
        }
    }

    public static boolean restoreFromSafUri(Context context, Uri safUri) {
        if (context == null || safUri == null) return false;
        File tempFile = new File(context.getCacheDir(), "saf_restore_temp.zip");
        try {
            try (InputStream in = new BufferedInputStream(context.getContentResolver().openInputStream(safUri));
                 OutputStream out = new BufferedOutputStream(new FileOutputStream(tempFile))) {
                byte[] buffer = new byte[8192];
                int len;
                while ((len = in.read(buffer)) > 0) {
                    out.write(buffer, 0, len);
                }
                out.flush();
            }
            return restoreFromZip(context, tempFile);
        } catch (Exception e) {
            Log.e(TAG, "Failed reading backup from SAF URI", e);
            return false;
        } finally {
            if (tempFile.exists()) tempFile.delete();
        }
    }

    public static void enforceLocalRetentionPolicy(Context context) {
        int maxRetained = SettingsManager.getInstance(context).getMaxRetainedBackups();
        File backupDir = getBackupDirectory(context);
        File[] files = backupDir.listFiles((dir, name) -> name.endsWith(".zip"));

        if (files != null && files.length > maxRetained) {
            Arrays.sort(files, (f1, f2) -> Long.compare(f1.lastModified(), f2.lastModified()));
            int toDelete = files.length - maxRetained;
            for (int i = 0; i < toDelete; i++) {
                files[i].delete();
            }
        }
    }

    private static void populateEntityCounts(SQLiteDatabase db, BackupManifest manifest) {
        String[] tables = {
                DatabaseHelper.TABLE_CATEGORIES, DatabaseHelper.TABLE_PRODUCTS,
                DatabaseHelper.TABLE_PRODUCT_IMAGES, DatabaseHelper.TABLE_DELETED_PRODUCTS,
                DatabaseHelper.TABLE_TAX_CUSTOMERS, DatabaseHelper.TABLE_SUPPLIERS,
                DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, DatabaseHelper.TABLE_STOCK_MOVEMENTS,
                DatabaseHelper.TABLE_SALES_INVOICES, DatabaseHelper.TABLE_SALES_INVOICE_ITEMS,
                DatabaseHelper.TABLE_TAX_INVOICES, DatabaseHelper.TABLE_TAX_INVOICE_ITEMS,
                DatabaseHelper.TABLE_INVOICES, DatabaseHelper.TABLE_CREDITS,
                DatabaseHelper.TABLE_INVOICE_TEMPLATES
        };
        for (String t : tables) {
            try {
                manifest.entityCounts.put(t, (int) DatabaseUtils.queryNumEntries(db, t));
            } catch (Exception ignored) {
                manifest.entityCounts.put(t, 0);
            }
        }
    }

    private static JSONObject templateToJson(InvoiceTemplate t) throws Exception {
        JSONObject j = new JSONObject();
        j.put("id", t.getId());
        j.put("name", t.getName());
        j.put("is_default", t.isDefault());
        j.put("paper_size", t.getPaperSize());
        j.put("theme_preset", t.getThemePreset());
        j.put("show_logo", t.isShowLogo());
        j.put("show_stamp", t.isShowStamp());
        j.put("stamp_image_path", t.getStampImagePath());
        j.put("stamp_rotation", t.getStampRotation());
        j.put("show_col_tva", t.isShowColTva());
        j.put("show_col_ref", t.isShowColRef());
        j.put("show_col_remise", t.isShowColRemise());
        j.put("show_col_desc", t.isShowColDesc());
        j.put("show_rib", t.isShowRib());
        j.put("bank_name", t.getBankName());
        j.put("rib_number", t.getRibNumber());
        j.put("blocks_json", t.getBlocksJson());
        j.put("editor_version", t.getEditorVersion());
        j.put("updated_at", t.getUpdatedAt());
        return j;
    }

    private static void addBytesToZipWithManifest(
            ZipOutputStream zos, byte[] data, String zipPath, String category,
            Set<String> addedZipEntries, BackupManifest manifest) throws Exception {
        addBytesToZip(zos, data, zipPath);
        addedZipEntries.add(zipPath);

        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(data);
        StringBuilder sb = new StringBuilder(hash.length * 2);
        for (byte b : hash) sb.append(String.format(Locale.US, "%02x", b & 0xff));

        BackupManifest.FileEntry fe = new BackupManifest.FileEntry();
        fe.zipPath = zipPath;
        fe.category = category;
        fe.sizeBytes = data.length;
        fe.sha256 = sb.toString();
        manifest.files.add(fe);
    }

    private static void addBytesToZip(ZipOutputStream zos, byte[] data, String entryName) throws Exception {
        ZipEntry entry = new ZipEntry(entryName);
        zos.putNextEntry(entry);
        zos.write(data);
        zos.closeEntry();
    }

    private static void unzipSafely(File zipFile, File destDir) throws Exception {
        String canonicalDest = destDir.getCanonicalPath();
        byte[] buffer = new byte[8192];
        try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile)))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                File outFile = new File(destDir, entry.getName());
                if (!outFile.getCanonicalPath().startsWith(canonicalDest + File.separator)) {
                    throw new SecurityException("Blocked zip-slip entry: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            fos.write(buffer, 0, len);
                        }
                    }
                }
                zis.closeEntry();
            }
        }
    }

    private static void deleteWalSidecars(File dbFile) {
        if (dbFile == null) return;
        File wal = new File(dbFile.getAbsolutePath() + "-wal");
        File shm = new File(dbFile.getAbsolutePath() + "-shm");
        if (wal.exists()) wal.delete();
        if (shm.exists()) shm.delete();
    }

    private static void copyFolderFlat(File srcDir, File dstDir) throws Exception {
        if (srcDir == null || !srcDir.exists() || !srcDir.isDirectory()) return;
        File[] children = srcDir.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) {
                copyFolderFlat(child, dstDir);
            } else {
                copyFile(child, new File(dstDir, child.getName()));
            }
        }
    }

    private static String readFileString(File file) throws Exception {
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buf = new byte[(int) file.length()];
            int read = 0;
            while (read < buf.length) {
                int r = fis.read(buf, read, buf.length - read);
                if (r < 0) break;
                read += r;
            }
            return new String(buf, 0, read, StandardCharsets.UTF_8);
        }
    }

    private static void deleteRecursive(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursive(c);
            }
        }
        file.delete();
    }

    private static String resolveAppVersion(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.0";
        } catch (Exception e) {
            return "1.0";
        }
    }

    private static void notifyStage(ProgressCallback cb, String msg) {
        if (cb != null) cb.onStage(msg);
    }

    private static void copyFile(File src, File dst) throws Exception {
        try (InputStream in = new FileInputStream(src); FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }
    }
}
