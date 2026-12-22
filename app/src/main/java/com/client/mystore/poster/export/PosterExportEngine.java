package com.client.mystore.poster.export;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;

import com.client.mystore.poster.engine.PosterDocumentRenderer;
import com.client.mystore.poster.model.PosterConfig;
import com.client.mystore.poster.model.PosterDocument;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * High-resolution poster export engine.
 * Renders directly from PosterDocument (never a screen screenshot) into PNG, JPEG, or WebP,
 * validates dimensions, detects excessive upscaling of tiny product images, and manages cache files.
 */
public final class PosterExportEngine {

    public enum Format {
        PNG("png", "image/png"),
        JPEG("jpg", "image/jpeg"),
        WEBP("webp", "image/webp");

        public final String ext;
        public final String mimeType;

        Format(String ext, String mimeType) {
            this.ext = ext;
            this.mimeType = mimeType;
        }
    }

    public enum SizePreset {
        CURRENT,
        WHATSAPP,
        SQUARE_1_1,
        PORTRAIT_4_5,
        LANDSCAPE_16_9
    }

    public static final class ExportResult {
        public final boolean success;
        public final File file;
        public final int width;
        public final int height;
        public final boolean upscaleWarning;
        public final String errorCode;

        private ExportResult(boolean success, File file, int width, int height,
                             boolean upscaleWarning, String errorCode) {
            this.success = success;
            this.file = file;
            this.width = width;
            this.height = height;
            this.upscaleWarning = upscaleWarning;
            this.errorCode = errorCode;
        }

        public static ExportResult ok(File file, int w, int h, boolean upscaleWarning) {
            return new ExportResult(true, file, w, h, upscaleWarning, null);
        }

        public static ExportResult fail(String errorCode) {
            return new ExportResult(false, null, 0, 0, false, errorCode);
        }
    }

    private PosterExportEngine() {
    }

    public static PosterDocument prepareForPreset(PosterDocument source, SizePreset preset) {
        if (source == null) return null;
        PosterDocument copy = source.copy();
        if (preset == SizePreset.SQUARE_1_1) {
            copy.setCanvasForRatio(PosterConfig.RATIO_SQUARE, 0, 0);
        } else if (preset == SizePreset.PORTRAIT_4_5) {
            copy.setCanvasForRatio(PosterConfig.RATIO_PORTRAIT, 0, 0);
        } else if (preset == SizePreset.LANDSCAPE_16_9) {
            copy.setCanvasForRatio(PosterConfig.RATIO_LANDSCAPE, 0, 0);
        } else if (preset == SizePreset.WHATSAPP) {
            // WhatsApp-friendly 1080px max width/height keeping current ratio
            if (copy.canvasWidth < 480 || copy.canvasHeight < 480) {
                copy.setCanvasForRatio(PosterConfig.RATIO_PORTRAIT, 0, 0);
            }
        }
        return copy;
    }

    public static boolean isTinySourceUpscale(String imagePath, int targetWidth) {
        if (imagePath == null || imagePath.trim().isEmpty()) return false;
        File f = new File(imagePath);
        if (!f.exists() || !f.isFile()) return false;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(imagePath, opts);
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return false;
        int maxSrc = Math.max(opts.outWidth, opts.outHeight);
        return maxSrc < 300 && targetWidth > maxSrc * 2.5f;
    }

    public static String buildFilename(String title, Format format) {
        String clean = title != null ? title.trim().replaceAll("[^a-zA-Z0-9\\u0600-\\u06FF_-]+", "_") : "Poster";
        if (clean.isEmpty()) clean = "Poster";
        if (clean.length() > 32) clean = clean.substring(0, 32);
        return String.format(Locale.US, "MyStore_Poster_%s_%d.%s", clean, System.currentTimeMillis(), format.ext);
    }

    public static ExportResult exportToShareCache(Context context, PosterDocument doc,
                                                  SizePreset preset, Format format) {
        if (doc == null) return ExportResult.fail("INVALID_DOCUMENT");
        PosterDocument prepared = prepareForPreset(doc, preset);
        if (prepared.canvasWidth < 480 || prepared.canvasHeight < 480) {
            return ExportResult.fail("INVALID_DIMENSIONS");
        }

        boolean upscaleWarn = isTinySourceUpscale(prepared.productImagePath, prepared.canvasWidth);
        int maxPx = Math.max(prepared.canvasWidth, prepared.canvasHeight);

        Bitmap bmp = null;
        try {
            bmp = PosterDocumentRenderer.render(context, prepared, maxPx, null, false);
            if (bmp == null) {
                return ExportResult.fail("RENDER_FAILED");
            }
            File dir = new File(context.getCacheDir(), "shared_images");
            if (!dir.exists() && !dir.mkdirs()) {
                return ExportResult.fail("STORAGE_FAILED");
            }
            File out = new File(dir, buildFilename(prepared.title, format));
            try (FileOutputStream fos = new FileOutputStream(out)) {
                Bitmap.CompressFormat cf = toCompressFormat(format);
                int quality = format == Format.PNG ? 100 : (format == Format.WEBP ? 92 : 95);
                if (!bmp.compress(cf, quality, fos)) {
                    return ExportResult.fail("COMPRESS_FAILED");
                }
                fos.flush();
            }
            return ExportResult.ok(out, bmp.getWidth(), bmp.getHeight(), upscaleWarn);
        } catch (OutOfMemoryError oom) {
            return ExportResult.fail("OUT_OF_MEMORY");
        } catch (IOException ioe) {
            return ExportResult.fail("STORAGE_FAILED");
        } finally {
            if (bmp != null && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static Bitmap.CompressFormat toCompressFormat(Format format) {
        if (format == Format.PNG) return Bitmap.CompressFormat.PNG;
        if (format == Format.WEBP) {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? Bitmap.CompressFormat.WEBP_LOSSY
                    : Bitmap.CompressFormat.WEBP;
        }
        return Bitmap.CompressFormat.JPEG;
    }
}
