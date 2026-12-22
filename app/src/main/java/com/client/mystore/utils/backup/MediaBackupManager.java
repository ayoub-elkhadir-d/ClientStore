package com.client.mystore.utils.backup;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.TemplateDao;
import com.client.mystore.models.DeletedProduct;
import com.client.mystore.models.InvoiceTemplate;
import com.client.mystore.models.ProductImage;
import com.client.mystore.utils.StoreProfileManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Collects all persistent media and template assets into the backup ZIP with SHA-256 checksums,
 * and reconstructs valid application-local file paths in SQLite and JSON snapshots upon restore.
 */
public class MediaBackupManager {

    private static final String TAG = "MyStoreBackup";

    public static final String CAT_PRODUCT_IMAGE = "product_image";
    public static final String CAT_DELETED_PRODUCT_IMAGE = "deleted_product_image";
    public static final String CAT_SUPPLIER_RECEIPT = "supplier_receipt";
    public static final String CAT_PURCHASE_RECEIPT = "purchase_receipt";
    public static final String CAT_CREDIT_RECEIPT = "credit_receipt";
    public static final String CAT_STORE_LOGO = "store_logo";
    public static final String CAT_TEMPLATE_STAMP = "template_stamp";
    public static final String CAT_TEMPLATE_IMAGE = "template_image";

    public static File getDir(Context context, String name) {
        File dir = new File(context.getFilesDir(), name);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = fis.read(buf)) > 0) {
                digest.update(buf, 0, len);
            }
        }
        byte[] hash = digest.digest();
        StringBuilder sb = new StringBuilder(hash.length * 2);
        for (byte b : hash) {
            sb.append(String.format(Locale.US, "%02x", b & 0xff));
        }
        return sb.toString();
    }

    public static BackupManifest.FileEntry addFileEntry(
            ZipOutputStream zos,
            File sourceFile,
            String zipPath,
            String category,
            long recordId,
            long parentId,
            boolean isPrimary,
            String extraKey,
            Set<String> addedZipEntries,
            BackupManifest manifest) throws Exception {

        if (!addedZipEntries.contains(zipPath)) {
            ZipEntry entry = new ZipEntry(zipPath);
            entry.setTime(sourceFile.lastModified());
            zos.putNextEntry(entry);
            try (FileInputStream fis = new FileInputStream(sourceFile)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = fis.read(buf)) > 0) {
                    zos.write(buf, 0, len);
                }
            }
            zos.closeEntry();
            addedZipEntries.add(zipPath);
        }

        BackupManifest.FileEntry fe = new BackupManifest.FileEntry();
        fe.zipPath = zipPath;
        fe.category = category;
        fe.sizeBytes = sourceFile.length();
        fe.sha256 = sha256(sourceFile);
        fe.recordId = recordId;
        fe.parentId = parentId;
        fe.isPrimary = isPrimary;
        fe.extraKey = extraKey != null ? extraKey : "";
        manifest.files.add(fe);
        return fe;
    }

    public static void collectAllMedia(
            Context context,
            DatabaseHelper dbHelper,
            ZipOutputStream zos,
            Set<String> addedZipEntries,
            BackupManifest manifest) throws Exception {

        SQLiteDatabase readableDb = dbHelper.getReadableDatabase();

        // 1. Product images
        List<ProductImage> allImages = dbHelper.getAllProductImages();
        for (ProductImage img : allImages) {
            String path = img.getImagePath();
            if (path == null || path.trim().isEmpty()) continue;
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                String zipPath = "media/product_images/product_" + img.getProductId() + "/" + f.getName();
                addFileEntry(zos, f, zipPath, CAT_PRODUCT_IMAGE,
                        img.getId(), img.getProductId(), img.isPrimary(), "", addedZipEntries, manifest);
            } else {
                manifest.missingFiles.add(CAT_PRODUCT_IMAGE + ":" + path);
            }
        }

        // 2. Deleted product images
        List<DeletedProduct> deletedList = dbHelper.getAllDeletedProducts();
        for (DeletedProduct dp : deletedList) {
            String dpImg = dp.getImagePath();
            if (dpImg == null || dpImg.trim().isEmpty()) continue;
            File f = new File(dpImg);
            if (f.exists() && f.isFile()) {
                String zipPath = "media/deleted_product_images/" + f.getName();
                addFileEntry(zos, f, zipPath, CAT_DELETED_PRODUCT_IMAGE,
                        dp.getId(), -1, false, "", addedZipEntries, manifest);
            } else {
                manifest.missingFiles.add(CAT_DELETED_PRODUCT_IMAGE + ":" + dpImg);
            }
        }

        // 3. Supplier payment receipt images
        collectCursorMedia(readableDb, zos, addedZipEntries, manifest,
                DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS,
                DatabaseHelper.COL_ST_ID, DatabaseHelper.COL_ST_RECEIPT_PATH,
                "media/supplier_receipts/", CAT_SUPPLIER_RECEIPT);

        // 4. Legacy Purchase Receipts (TABLE_INVOICES -> files/invoices/)
        collectCursorMedia(readableDb, zos, addedZipEntries, manifest,
                DatabaseHelper.TABLE_INVOICES,
                DatabaseHelper.COL_INV_ID, DatabaseHelper.COL_INV_IMAGE_PATH,
                "media/purchase_receipts/", CAT_PURCHASE_RECEIPT);

        // 5. Credits & Debts Receipt Photos (TABLE_CREDITS -> files/invoices/)
        collectCursorMedia(readableDb, zos, addedZipEntries, manifest,
                DatabaseHelper.TABLE_CREDITS,
                DatabaseHelper.COL_CREDIT_ID, DatabaseHelper.COL_CREDIT_IMAGE_PATH,
                "media/credit_receipts/", CAT_CREDIT_RECEIPT);

        // 6. Store Logo
        String logoPath = StoreProfileManager.getInstance(context).getLogoPath();
        if (logoPath != null && !logoPath.trim().isEmpty()) {
            File logoFile = new File(logoPath);
            if (logoFile.exists() && logoFile.isFile()) {
                String zipPath = "media/store_logo/logo_" + logoFile.getName();
                addFileEntry(zos, logoFile, zipPath, CAT_STORE_LOGO,
                        -1, -1, false, "", addedZipEntries, manifest);
            } else {
                manifest.missingFiles.add(CAT_STORE_LOGO + ":" + logoPath);
            }
        }

        // 7. Invoice Template Stamps & Editor ImageElement assets
        List<InvoiceTemplate> templates = new TemplateDao(dbHelper).getAllTemplates();
        for (InvoiceTemplate tpl : templates) {
            String stampPath = tpl.getStampImagePath();
            if (stampPath != null && !stampPath.trim().isEmpty()) {
                File stampFile = new File(stampPath);
                if (stampFile.exists() && stampFile.isFile()) {
                    String zipPath = "invoice_templates/stamps/stamp_" + tpl.getId() + "_" + stampFile.getName();
                    addFileEntry(zos, stampFile, zipPath, CAT_TEMPLATE_STAMP,
                            tpl.getId(), -1, false, "", addedZipEntries, manifest);
                } else {
                    manifest.missingFiles.add(CAT_TEMPLATE_STAMP + ":" + stampPath);
                }
            }
            collectTemplateJsonImages(tpl.getBlocksJson(), tpl.getId(),
                    zos, addedZipEntries, manifest);
        }

        // 8. Historical Tax Invoice embedded template_json_snapshot ImageElements
        Cursor tiCursor = readableDb.query(
                DatabaseHelper.TABLE_TAX_INVOICES,
                new String[]{"id", "template_json_snapshot"},
                "template_json_snapshot IS NOT NULL AND template_json_snapshot != ''",
                null, null, null, null);
        if (tiCursor != null) {
            while (tiCursor.moveToNext()) {
                long invId = tiCursor.getLong(0);
                String blocksJson = tiCursor.getString(1);
                collectTemplateJsonImages(blocksJson, invId, zos, addedZipEntries, manifest);
            }
            tiCursor.close();
        }
    }

    private static void collectCursorMedia(
            SQLiteDatabase db,
            ZipOutputStream zos,
            Set<String> addedZipEntries,
            BackupManifest manifest,
            String table,
            String idCol,
            String pathCol,
            String zipPrefix,
            String category) throws Exception {
        Cursor c = db.query(table, new String[]{idCol, pathCol},
                pathCol + " IS NOT NULL AND " + pathCol + " != ''",
                null, null, null, null);
        if (c != null) {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String path = c.getString(1);
                if (path == null || path.trim().isEmpty()) continue;
                File f = new File(path);
                if (f.exists() && f.isFile()) {
                    String zipPath = zipPrefix + id + "_" + f.getName();
                    addFileEntry(zos, f, zipPath, category,
                            id, -1, false, "", addedZipEntries, manifest);
                } else {
                    manifest.missingFiles.add(category + ":" + path);
                }
            }
            c.close();
        }
    }

    private static void collectTemplateJsonImages(
            String jsonStr,
            long ownerId,
            ZipOutputStream zos,
            Set<String> addedZipEntries,
            BackupManifest manifest) throws Exception {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return;
        try {
            JSONObject doc = new JSONObject(jsonStr);
            JSONArray elements = doc.optJSONArray("elements");
            if (elements == null) return;
            for (int i = 0; i < elements.length(); i++) {
                JSONObject el = elements.optJSONObject(i);
                if (el == null) continue;
                String imgPath = el.optString("imagePath", "");
                if (!imgPath.isEmpty()) {
                    File f = new File(imgPath);
                    if (f.exists() && f.isFile()) {
                        String zipPath = "invoice_templates/images/" + f.getName();
                        addFileEntry(zos, f, zipPath, CAT_TEMPLATE_IMAGE,
                                ownerId, -1, false, imgPath, addedZipEntries, manifest);
                    } else {
                        manifest.missingFiles.add(CAT_TEMPLATE_IMAGE + ":" + imgPath);
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed scanning template JSON images: " + e.getMessage());
        }
    }

    /**
     * Copies staged media files into their permanent app-local directories and updates all
     * SQLite and JSON references to point to the reconstructed local paths.
     */
    public static void restoreMediaAndRewritePaths(
            Context context,
            File stagingDir,
            BackupManifest manifest,
            DatabaseHelper dbHelper) throws Exception {

        File productImagesDir = getDir(context, "product_images");
        File invoicesDir = getDir(context, "invoices");
        File supplierReceiptsDir = getDir(context, "supplier_receipts");
        File storeAssetsDir = getDir(context, "store_assets");
        File templateImagesDir = getDir(context, "template_images");

        SQLiteDatabase writableDb = dbHelper.getWritableDatabase();
        Map<String, String> oldToNewImagePath = new HashMap<>();
        String restoredLogoPath = null;

        for (BackupManifest.FileEntry fe : manifest.files) {
            File stagedFile = new File(stagingDir, fe.zipPath);
            if (!stagedFile.exists()) continue;

            File destFile = null;
            String fileName = new File(fe.zipPath).getName();

            if (CAT_PRODUCT_IMAGE.equals(fe.category) || CAT_DELETED_PRODUCT_IMAGE.equals(fe.category)) {
                destFile = new File(productImagesDir, fileName);
            } else if (CAT_SUPPLIER_RECEIPT.equals(fe.category)) {
                destFile = new File(supplierReceiptsDir, fileName);
            } else if (CAT_PURCHASE_RECEIPT.equals(fe.category) || CAT_CREDIT_RECEIPT.equals(fe.category)) {
                destFile = new File(invoicesDir, fileName);
            } else if (CAT_STORE_LOGO.equals(fe.category) || CAT_TEMPLATE_STAMP.equals(fe.category)) {
                destFile = new File(storeAssetsDir, fileName);
            } else if (CAT_TEMPLATE_IMAGE.equals(fe.category)) {
                destFile = new File(templateImagesDir, fileName);
            }

            if (destFile == null) continue;
            copyFile(stagedFile, destFile);
            String newPath = destFile.getAbsolutePath();

            if (CAT_PRODUCT_IMAGE.equals(fe.category)) {
                if (fe.recordId >= 0) {
                    dbHelper.updateProductImageRecordPath(fe.recordId, newPath);
                }
                if (fe.isPrimary && fe.parentId >= 0) {
                    dbHelper.updateProductPrimaryImagePath(fe.parentId, newPath);
                }
            } else if (CAT_DELETED_PRODUCT_IMAGE.equals(fe.category) && fe.recordId >= 0) {
                dbHelper.updateDeletedProductImagePath(fe.recordId, newPath);
            } else if (CAT_SUPPLIER_RECEIPT.equals(fe.category) && fe.recordId >= 0) {
                updateSinglePath(writableDb, DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS,
                        DatabaseHelper.COL_ST_ID, DatabaseHelper.COL_ST_RECEIPT_PATH, fe.recordId, newPath);
            } else if (CAT_PURCHASE_RECEIPT.equals(fe.category) && fe.recordId >= 0) {
                updateSinglePath(writableDb, DatabaseHelper.TABLE_INVOICES,
                        DatabaseHelper.COL_INV_ID, DatabaseHelper.COL_INV_IMAGE_PATH, fe.recordId, newPath);
            } else if (CAT_CREDIT_RECEIPT.equals(fe.category) && fe.recordId >= 0) {
                updateSinglePath(writableDb, DatabaseHelper.TABLE_CREDITS,
                        DatabaseHelper.COL_CREDIT_ID, DatabaseHelper.COL_CREDIT_IMAGE_PATH, fe.recordId, newPath);
            } else if (CAT_STORE_LOGO.equals(fe.category)) {
                restoredLogoPath = newPath;
                StoreProfileManager.getInstance(context).setLogoPath(newPath);
            } else if (CAT_TEMPLATE_STAMP.equals(fe.category) && fe.recordId >= 0) {
                updateSinglePath(writableDb, DatabaseHelper.TABLE_INVOICE_TEMPLATES,
                        DatabaseHelper.COL_TPL_ID, DatabaseHelper.COL_TPL_STAMP_PATH, fe.recordId, newPath);
            } else if (CAT_TEMPLATE_IMAGE.equals(fe.category) && fe.extraKey != null && !fe.extraKey.isEmpty()) {
                oldToNewImagePath.put(fe.extraKey, newPath);
            }
        }

        // Rewrite custom ImageElement paths inside invoice_templates.blocks_json
        if (!oldToNewImagePath.isEmpty()) {
            rewriteJsonImagePathsInTable(writableDb, DatabaseHelper.TABLE_INVOICE_TEMPLATES,
                    DatabaseHelper.COL_TPL_ID, DatabaseHelper.COL_TPL_BLOCKS_JSON, oldToNewImagePath);
            rewriteJsonImagePathsInTable(writableDb, DatabaseHelper.TABLE_TAX_INVOICES,
                    "id", "template_json_snapshot", oldToNewImagePath);
        }

        // Rewrite store_snapshot_json.logoPath in historical tax_invoices
        if (restoredLogoPath != null) {
            rewriteStoreSnapshotLogoPath(writableDb, restoredLogoPath);
        }
    }

    private static void updateSinglePath(SQLiteDatabase db, String table, String idCol, String pathCol, long id, String newPath) {
        ContentValues cv = new ContentValues();
        cv.put(pathCol, newPath);
        db.update(table, cv, idCol + " = ?", new String[]{String.valueOf(id)});
    }

    private static void rewriteJsonImagePathsInTable(
            SQLiteDatabase db, String table, String idCol, String jsonCol, Map<String, String> mapping) {
        Cursor c = db.query(table, new String[]{idCol, jsonCol},
                jsonCol + " IS NOT NULL AND " + jsonCol + " != ''",
                null, null, null, null);
        if (c == null) return;
        while (c.moveToNext()) {
            long id = c.getLong(0);
            String raw = c.getString(1);
            try {
                JSONObject doc = new JSONObject(raw);
                JSONArray elements = doc.optJSONArray("elements");
                if (elements == null) continue;
                boolean changed = false;
                for (int i = 0; i < elements.length(); i++) {
                    JSONObject el = elements.optJSONObject(i);
                    if (el == null) continue;
                    String oldPath = el.optString("imagePath", "");
                    if (!oldPath.isEmpty() && mapping.containsKey(oldPath)) {
                        el.put("imagePath", mapping.get(oldPath));
                        changed = true;
                    }
                }
                if (changed) {
                    ContentValues cv = new ContentValues();
                    cv.put(jsonCol, doc.toString());
                    db.update(table, cv, idCol + " = ?", new String[]{String.valueOf(id)});
                }
            } catch (Exception ignored) {
            }
        }
        c.close();
    }

    private static void rewriteStoreSnapshotLogoPath(SQLiteDatabase db, String newLogoPath) {
        Cursor c = db.query(DatabaseHelper.TABLE_TAX_INVOICES, new String[]{"id", "store_snapshot_json"},
                "store_snapshot_json IS NOT NULL AND store_snapshot_json != ''",
                null, null, null, null);
        if (c == null) return;
        while (c.moveToNext()) {
            long id = c.getLong(0);
            String raw = c.getString(1);
            try {
                JSONObject sp = new JSONObject(raw);
                if (sp.has("logoPath") && !sp.optString("logoPath", "").isEmpty()) {
                    sp.put("logoPath", newLogoPath);
                    ContentValues cv = new ContentValues();
                    cv.put("store_snapshot_json", sp.toString());
                    db.update(DatabaseHelper.TABLE_TAX_INVOICES, cv, "id = ?", new String[]{String.valueOf(id)});
                }
            } catch (Exception ignored) {
            }
        }
        c.close();
    }

    private static void copyFile(File src, File dst) throws Exception {
        try (FileInputStream in = new FileInputStream(src);
             java.io.FileOutputStream out = new java.io.FileOutputStream(dst)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }
    }
}
