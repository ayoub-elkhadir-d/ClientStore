package com.client.mystore.poster.bg;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.StatFs;

import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.poster.model.PosterBackground;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/**
 * Manages offline background storage, batch generation/download, integrity verification,
 * thumbnail generation, and safe deletion preserving assets used by saved posters.
 */
public class BackgroundLibraryManager {

    public static final int MIN_VALID_DIMENSION = 400;
    public static final int THUMB_WIDTH = 270;
    public static final int THUMB_HEIGHT = 338;
    private static final long MIN_FREE_BYTES = 15L * 1024L * 1024L;

    public interface BatchProgressListener {
        void onProgress(int completed, int total, PosterBackground current);
        void onComplete(int succeeded, int failed);
    }

    private final Context appContext;
    private final BackgroundLibraryDao dao;

    public BackgroundLibraryManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.dao = new BackgroundLibraryDao(DatabaseHelper.getInstance(appContext));
    }

    public BackgroundLibraryDao getDao() {
        return dao;
    }

    public void ensureCatalogSeeded() {
        dao.seedCatalogIfNeeded(PosterBackgroundCatalog.buildInitialCatalog());
    }

    public void ensureStarterPackReady() {
        ensureCatalogSeeded();
        List<PosterBackground> all = dao.query("ALL", null, false, false, false);
        // Materialize 1 starter asset per category (20 assets) if none are downloaded yet
        if (dao.getDownloadedCount() == 0 && !all.isEmpty()) {
            for (int i = 0; i < all.size(); i += 5) {
                downloadSingle(all.get(i));
            }
        }
    }

    public boolean downloadSingle(PosterBackground bg) {
        if (bg == null || bg.getAssetId() == null) return false;
        if (bg.isDownloaded() && verifyImageFile(bg.getImagePath(), MIN_VALID_DIMENSION, MIN_VALID_DIMENSION)) {
            return true; // Duplicate prevention
        }
        if (!hasEnoughStorage()) {
            dao.updateDownloadResult(bg.getAssetId(), PosterBackground.STATUS_FAILED, null, null, 0, 0);
            return false;
        }

        File fullDir = new File(appContext.getFilesDir(), "poster_backgrounds/full");
        File thumbDir = new File(appContext.getFilesDir(), "poster_backgrounds/thumbs");
        if (!fullDir.exists()) fullDir.mkdirs();
        if (!thumbDir.exists()) thumbDir.mkdirs();

        File fullFile = new File(fullDir, bg.getAssetId() + ".webp");
        File thumbFile = new File(thumbDir, bg.getAssetId() + "_thumb.webp");

        Bitmap fullBmp = null;
        Bitmap thumbBmp = null;
        try {
            int targetW = bg.getWidth() > 0 ? bg.getWidth() : 1080;
            int targetH = bg.getHeight() > 0 ? bg.getHeight() : 1350;
            fullBmp = StudioBackgroundRenderer.render(bg, targetW, targetH);
            try (FileOutputStream fos = new FileOutputStream(fullFile)) {
                fullBmp.compress(Bitmap.CompressFormat.WEBP, 90, fos);
            }

            if (!verifyImageFile(fullFile.getAbsolutePath(), MIN_VALID_DIMENSION, MIN_VALID_DIMENSION)) {
                fullFile.delete();
                dao.updateDownloadResult(bg.getAssetId(), PosterBackground.STATUS_FAILED, null, null, 0, 0);
                return false;
            }

            thumbBmp = StudioBackgroundRenderer.render(bg, THUMB_WIDTH, THUMB_HEIGHT);
            try (FileOutputStream tfos = new FileOutputStream(thumbFile)) {
                thumbBmp.compress(Bitmap.CompressFormat.WEBP, 82, tfos);
            }

            bg.setDownloadStatus(PosterBackground.STATUS_DOWNLOADED);
            bg.setImagePath(fullFile.getAbsolutePath());
            bg.setThumbPath(thumbFile.getAbsolutePath());
            dao.updateDownloadResult(bg.getAssetId(), PosterBackground.STATUS_DOWNLOADED,
                    fullFile.getAbsolutePath(), thumbFile.getAbsolutePath(), targetW, targetH);
            return true;
        } catch (Exception e) {
            if (fullFile.exists()) fullFile.delete();
            if (thumbFile.exists()) thumbFile.delete();
            dao.updateDownloadResult(bg.getAssetId(), PosterBackground.STATUS_FAILED, null, null, 0, 0);
            return false;
        } finally {
            if (fullBmp != null && !fullBmp.isRecycled()) fullBmp.recycle();
            if (thumbBmp != null && !thumbBmp.isRecycled()) thumbBmp.recycle();
        }
    }

    public void downloadBatch(List<PosterBackground> targets, BatchProgressListener listener) {
        if (targets == null || targets.isEmpty()) {
            if (listener != null) listener.onComplete(0, 0);
            return;
        }
        int total = targets.size();
        int succeeded = 0;
        int failed = 0;
        for (int i = 0; i < total; i++) {
            PosterBackground bg = targets.get(i);
            if (downloadSingle(bg)) {
                succeeded++;
            } else {
                failed++;
            }
            if (listener != null) {
                listener.onProgress(i + 1, total, bg);
            }
        }
        if (listener != null) {
            listener.onComplete(succeeded, failed);
        }
    }

    public boolean deleteDownloadedSafely(PosterBackground bg) {
        if (bg == null || bg.isUsedInPoster()) {
            return false;
        }
        if (bg.getImagePath() != null) {
            File f = new File(bg.getImagePath());
            if (f.exists()) f.delete();
        }
        if (bg.getThumbPath() != null) {
            File tf = new File(bg.getThumbPath());
            if (tf.exists()) tf.delete();
        }
        bg.setDownloadStatus(PosterBackground.STATUS_AVAILABLE);
        bg.setImagePath(null);
        bg.setThumbPath(null);
        dao.updateDownloadResult(bg.getAssetId(), PosterBackground.STATUS_AVAILABLE, null, null, 0, 0);
        return true;
    }

    public static boolean verifyImageFile(String path, int minW, int minH) {
        if (path == null || path.isEmpty()) return false;
        File f = new File(path);
        if (!f.exists() || f.length() < 512) return false;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, opts);
        return opts.outWidth >= minW && opts.outHeight >= minH;
    }

    public long getTotalStorageBytes() {
        File dir = new File(appContext.getFilesDir(), "poster_backgrounds");
        return folderSize(dir);
    }

    private long folderSize(File dir) {
        if (dir == null || !dir.exists()) return 0L;
        long total = 0L;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                total += f.isDirectory() ? folderSize(f) : f.length();
            }
        }
        return total;
    }

    private boolean hasEnoughStorage() {
        try {
            StatFs stat = new StatFs(appContext.getFilesDir().getAbsolutePath());
            return stat.getAvailableBytes() > MIN_FREE_BYTES;
        } catch (Exception ignored) {
            return true;
        }
    }
}
