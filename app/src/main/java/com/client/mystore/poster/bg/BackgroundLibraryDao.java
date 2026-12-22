package com.client.mystore.poster.bg;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.poster.model.PosterBackground;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SQLite DAO for poster background metadata, category counts, favorites, and offline status.
 */
public class BackgroundLibraryDao {

    private final DatabaseHelper dbHelper;

    public BackgroundLibraryDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public void seedCatalogIfNeeded(List<PosterBackground> items) {
        if (items == null || items.isEmpty()) return;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            for (PosterBackground bg : items) {
                ContentValues cv = new ContentValues();
                cv.put("asset_id", bg.getAssetId());
                cv.put("title_en", bg.getTitleEn());
                cv.put("title_fr", bg.getTitleFr());
                cv.put("title_ar", bg.getTitleAr());
                cv.put("category", bg.getCategory());
                cv.put("width", bg.getWidth());
                cv.put("height", bg.getHeight());
                cv.put("aspect_ratio", bg.getAspectRatio());
                cv.put("palette_hex", bg.getPaletteHex());
                cv.put("source", bg.getSource());
                cv.put("author", bg.getAuthor());
                cv.put("license_info", bg.getLicenseInfo());
                cv.put("source_url", bg.getSourceUrl());
                cv.put("style_spec", bg.getStyleSpec());
                cv.put("download_status", bg.getDownloadStatus());
                cv.put("created_at", bg.getCreatedAt() > 0 ? bg.getCreatedAt() : System.currentTimeMillis());
                db.insertWithOnConflict(DatabaseHelper.TABLE_POSTER_BACKGROUNDS, null, cv,
                        SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<PosterBackground> query(String category, String searchQuery,
                                        boolean downloadedOnly, boolean favoritesOnly, boolean recentOnly) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();

        if (category != null && !category.isEmpty() && !"ALL".equals(category)) {
            where.append(" AND category = ?");
            args.add(category);
        }
        if (downloadedOnly) {
            where.append(" AND download_status = ?");
            args.add(PosterBackground.STATUS_DOWNLOADED);
        }
        if (favoritesOnly) {
            where.append(" AND is_favorite = 1");
        }
        if (recentOnly) {
            where.append(" AND last_used_at > 0");
        }
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            String q = "%" + searchQuery.trim() + "%";
            where.append(" AND (title_en LIKE ? OR title_fr LIKE ? OR title_ar LIKE ? OR category LIKE ?)");
            args.add(q);
            args.add(q);
            args.add(q);
            args.add(q);
        }

        String orderBy = recentOnly ? "last_used_at DESC, id ASC" : "id ASC";
        List<PosterBackground> out = new ArrayList<>();
        Cursor c = db.query(DatabaseHelper.TABLE_POSTER_BACKGROUNDS, null,
                where.toString(), args.toArray(new String[0]), null, null, orderBy);
        if (c != null) {
            while (c.moveToNext()) {
                out.add(fromCursor(c));
            }
            c.close();
        }
        return out;
    }

    public Map<String, Integer> getCategoryCounts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT category, COUNT(*) FROM " + DatabaseHelper.TABLE_POSTER_BACKGROUNDS
                + " GROUP BY category", null);
        if (c != null) {
            while (c.moveToNext()) {
                counts.put(c.getString(0), c.getInt(1));
            }
            c.close();
        }
        return counts;
    }

    public int getTotalCount() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_POSTER_BACKGROUNDS, null);
        int count = 0;
        if (c != null) {
            if (c.moveToFirst()) count = c.getInt(0);
            c.close();
        }
        return count;
    }

    public int getDownloadedCount() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_POSTER_BACKGROUNDS
                + " WHERE download_status = ?", new String[]{PosterBackground.STATUS_DOWNLOADED});
        int count = 0;
        if (c != null) {
            if (c.moveToFirst()) count = c.getInt(0);
            c.close();
        }
        return count;
    }

    public void updateDownloadResult(String assetId, String status, String imagePath,
                                     String thumbPath, int width, int height) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("download_status", status);
        cv.put("image_path", imagePath);
        cv.put("thumb_path", thumbPath);
        if (width > 0 && height > 0) {
            cv.put("width", width);
            cv.put("height", height);
        }
        db.update(DatabaseHelper.TABLE_POSTER_BACKGROUNDS, cv,
                "asset_id = ?", new String[]{assetId});
    }

    public void setFavorite(String assetId, boolean favorite) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("is_favorite", favorite ? 1 : 0);
        db.update(DatabaseHelper.TABLE_POSTER_BACKGROUNDS, cv,
                "asset_id = ?", new String[]{assetId});
    }

    public void markUsed(String assetId, boolean markUsedInSavedPoster) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("last_used_at", System.currentTimeMillis());
        if (markUsedInSavedPoster) {
            cv.put("is_used_in_poster", 1);
        }
        db.update(DatabaseHelper.TABLE_POSTER_BACKGROUNDS, cv,
                "asset_id = ?", new String[]{assetId});
    }

    private PosterBackground fromCursor(Cursor c) {
        PosterBackground bg = new PosterBackground();
        bg.setId(c.getLong(c.getColumnIndexOrThrow("id")));
        bg.setAssetId(c.getString(c.getColumnIndexOrThrow("asset_id")));
        bg.setTitleEn(c.getString(c.getColumnIndexOrThrow("title_en")));
        bg.setTitleFr(c.getString(c.getColumnIndexOrThrow("title_fr")));
        bg.setTitleAr(c.getString(c.getColumnIndexOrThrow("title_ar")));
        bg.setCategory(c.getString(c.getColumnIndexOrThrow("category")));
        bg.setImagePath(c.getString(c.getColumnIndexOrThrow("image_path")));
        bg.setThumbPath(c.getString(c.getColumnIndexOrThrow("thumb_path")));
        bg.setWidth(c.getInt(c.getColumnIndexOrThrow("width")));
        bg.setHeight(c.getInt(c.getColumnIndexOrThrow("height")));
        bg.setAspectRatio(c.getString(c.getColumnIndexOrThrow("aspect_ratio")));
        bg.setPaletteHex(c.getString(c.getColumnIndexOrThrow("palette_hex")));
        bg.setSource(c.getString(c.getColumnIndexOrThrow("source")));
        bg.setAuthor(c.getString(c.getColumnIndexOrThrow("author")));
        bg.setLicenseInfo(c.getString(c.getColumnIndexOrThrow("license_info")));
        bg.setSourceUrl(c.getString(c.getColumnIndexOrThrow("source_url")));
        bg.setStyleSpec(c.getString(c.getColumnIndexOrThrow("style_spec")));
        bg.setDownloadStatus(c.getString(c.getColumnIndexOrThrow("download_status")));
        bg.setFavorite(c.getInt(c.getColumnIndexOrThrow("is_favorite")) == 1);
        bg.setLastUsedAt(c.getLong(c.getColumnIndexOrThrow("last_used_at")));
        bg.setUsedInPoster(c.getInt(c.getColumnIndexOrThrow("is_used_in_poster")) == 1);
        bg.setCreatedAt(c.getLong(c.getColumnIndexOrThrow("created_at")));
        return bg;
    }
}
