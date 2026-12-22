package com.client.mystore.poster.cutout;

import android.content.Context;
import android.graphics.Bitmap;

/**
 * Replaceable interface for product background removal engines.
 * Primary implementation runs on-device via ML Kit Subject Segmentation.
 */
public interface BackgroundRemovalService {

    final class CutoutResult {
        public final boolean success;
        public final Bitmap cutoutBitmap;
        public final long processingTimeMs;
        public final String statusMessage;

        public CutoutResult(boolean success, Bitmap cutoutBitmap, long processingTimeMs, String statusMessage) {
            this.success = success;
            this.cutoutBitmap = cutoutBitmap;
            this.processingTimeMs = processingTimeMs;
            this.statusMessage = statusMessage;
        }
    }

    CutoutResult removeBackground(Context context, Bitmap sourceBitmap, boolean refineEdges);
}
