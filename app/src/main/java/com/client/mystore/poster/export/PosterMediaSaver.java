package com.client.mystore.poster.export;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Saves exported poster files into the device Pictures/MyStore Posters album
 * via MediaStore (API 29+) or public Pictures directory on older Android versions.
 */
public final class PosterMediaSaver {

    public static final String ALBUM_NAME = "MyStore Posters";

    public static final class SaveResult {
        public final boolean success;
        public final Uri uri;
        public final String displayPath;
        public final String errorMessage;

        private SaveResult(boolean success, Uri uri, String displayPath, String errorMessage) {
            this.success = success;
            this.uri = uri;
            this.displayPath = displayPath;
            this.errorMessage = errorMessage;
        }

        public static SaveResult ok(Uri uri, String displayPath) {
            return new SaveResult(true, uri, displayPath, null);
        }

        public static SaveResult fail(String errorMessage) {
            return new SaveResult(false, null, null, errorMessage);
        }
    }

    private PosterMediaSaver() {
    }

    public static SaveResult saveToGallery(Context context, File sourceFile,
                                           PosterExportEngine.Format format) {
        if (sourceFile == null || !sourceFile.exists() || sourceFile.length() == 0) {
            return SaveResult.fail("Missing exported file");
        }
        String fileName = sourceFile.getName();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentResolver resolver = context.getContentResolver();
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            cv.put(MediaStore.Images.Media.MIME_TYPE, format.mimeType);
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + ALBUM_NAME);
            cv.put(MediaStore.Images.Media.IS_PENDING, 1);

            Uri itemUri = null;
            try {
                itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (itemUri == null) {
                    return SaveResult.fail("Could not create MediaStore entry");
                }
                try (FileInputStream in = new FileInputStream(sourceFile);
                     OutputStream out = resolver.openOutputStream(itemUri)) {
                    if (out == null) {
                        return SaveResult.fail("Could not open output stream");
                    }
                    copyStream(in, out);
                }
                cv.clear();
                cv.put(MediaStore.Images.Media.IS_PENDING, 0);
                resolver.update(itemUri, cv, null, null);
                return SaveResult.ok(itemUri, Environment.DIRECTORY_PICTURES + "/" + ALBUM_NAME + "/" + fileName);
            } catch (IOException e) {
                if (itemUri != null) {
                    try {
                        resolver.delete(itemUri, null, null);
                    } catch (Exception ignored) {
                    }
                }
                return SaveResult.fail(e.getMessage() != null ? e.getMessage() : "Storage error");
            }
        } else {
            File picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
            File albumDir = new File(picturesDir, ALBUM_NAME);
            if (!albumDir.exists() && !albumDir.mkdirs()) {
                return SaveResult.fail("Could not create album directory");
            }
            File dst = ensureUniqueFile(albumDir, fileName);
            try (FileInputStream in = new FileInputStream(sourceFile);
                 FileOutputStream out = new FileOutputStream(dst)) {
                copyStream(in, out);
                return SaveResult.ok(Uri.fromFile(dst), dst.getAbsolutePath());
            } catch (IOException e) {
                return SaveResult.fail(e.getMessage() != null ? e.getMessage() : "Storage error");
            }
        }
    }

    private static File ensureUniqueFile(File dir, String name) {
        File candidate = new File(dir, name);
        if (!candidate.exists()) return candidate;
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        int idx = 1;
        while (candidate.exists()) {
            candidate = new File(dir, base + "_" + idx + ext);
            idx++;
        }
        return candidate;
    }

    private static void copyStream(FileInputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[8192];
        int len;
        while ((len = in.read(buf)) > 0) {
            out.write(buf, 0, len);
        }
        out.flush();
    }
}
