package com.client.mystore.poster.model;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.client.mystore.database.DatabaseHelper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * SQLite persistence for custom PosterDocuments.
 * Preserves local copies of referenced background assets so removing a background
 * from the library never breaks saved posters.
 */
public class SavedPosterDao {

    private final Context context;
    private final DatabaseHelper dbHelper;

    public SavedPosterDao(Context context) {
        this.context = context.getApplicationContext();
        this.dbHelper = DatabaseHelper.getInstance(this.context);
    }

    public long save(PosterDocument doc, String sourceBackgroundPath) {
        if (doc == null) return -1L;
        if (sourceBackgroundPath != null && !sourceBackgroundPath.trim().isEmpty()) {
            String preserved = preserveBackgroundAsset(doc.backgroundAssetId, sourceBackgroundPath);
            if (preserved != null) {
                doc.preservedBackgroundPath = preserved;
            }
        }
        doc.updatedAt = System.currentTimeMillis();

        ContentValues cv = new ContentValues();
        cv.put("product_id", doc.productId);
        cv.put("title", doc.title);
        cv.put("style_id", doc.styleId);
        cv.put("background_asset_id", doc.backgroundAssetId);
        cv.put("preserved_bg_path", doc.preservedBackgroundPath);
        cv.put("product_image_path", doc.productImagePath);
        cv.put("aspect_ratio", doc.aspectRatio);
        cv.put("canvas_width", doc.canvasWidth);
        cv.put("canvas_height", doc.canvasHeight);
        cv.put("rtl", doc.rtl ? 1 : 0);
        cv.put("elements_json", doc.toElementsJson());
        cv.put("updated_at", doc.updatedAt);

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        if (doc.id > 0) {
            db.update(DatabaseHelper.TABLE_SAVED_POSTERS, cv, "id = ?",
                    new String[]{String.valueOf(doc.id)});
            return doc.id;
        } else {
            long id = db.insert(DatabaseHelper.TABLE_SAVED_POSTERS, null, cv);
            doc.id = id;
            return id;
        }
    }

    public List<PosterDocument> getForProduct(long productId) {
        List<PosterDocument> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_SAVED_POSTERS, null,
                "product_id = ?", new String[]{String.valueOf(productId)},
                null, null, "updated_at DESC")) {
            while (c.moveToNext()) {
                list.add(fromCursor(c));
            }
        }
        return list;
    }

    public PosterDocument getById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_SAVED_POSTERS, null,
                "id = ?", new String[]{String.valueOf(id)},
                null, null, null)) {
            if (c.moveToFirst()) {
                return fromCursor(c);
            }
        }
        return null;
    }

    private PosterDocument fromCursor(Cursor c) {
        PosterDocument d = new PosterDocument();
        d.id = c.getLong(c.getColumnIndexOrThrow("id"));
        d.productId = c.getLong(c.getColumnIndexOrThrow("product_id"));
        d.title = c.getString(c.getColumnIndexOrThrow("title"));
        d.styleId = c.getString(c.getColumnIndexOrThrow("style_id"));
        d.backgroundAssetId = c.getString(c.getColumnIndexOrThrow("background_asset_id"));
        d.preservedBackgroundPath = c.getString(c.getColumnIndexOrThrow("preserved_bg_path"));
        d.productImagePath = c.getString(c.getColumnIndexOrThrow("product_image_path"));
        d.aspectRatio = c.getString(c.getColumnIndexOrThrow("aspect_ratio"));
        d.canvasWidth = c.getInt(c.getColumnIndexOrThrow("canvas_width"));
        d.canvasHeight = c.getInt(c.getColumnIndexOrThrow("canvas_height"));
        d.rtl = c.getInt(c.getColumnIndexOrThrow("rtl")) == 1;
        d.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        d.loadElementsFromJson(c.getString(c.getColumnIndexOrThrow("elements_json")));
        return d;
    }

    private String preserveBackgroundAsset(String assetId, String srcPath) {
        File src = new File(srcPath);
        if (!src.exists() || !src.isFile()) return null;
        File dir = new File(context.getFilesDir(), "poster_saved_assets");
        if (!dir.exists() && !dir.mkdirs()) return null;
        String safeName = (assetId != null && !assetId.isEmpty() ? assetId : "bg_" + src.getName()) + ".png";
        File dst = new File(dir, safeName);
        if (dst.exists() && dst.length() == src.length()) {
            return dst.getAbsolutePath();
        }
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
            return dst.getAbsolutePath();
        } catch (IOException e) {
            return null;
        }
    }
}
