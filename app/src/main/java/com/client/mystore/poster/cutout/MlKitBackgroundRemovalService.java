package com.client.mystore.poster.cutout;

import android.content.Context;
import android.graphics.Bitmap;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentationResult;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions;

import java.nio.FloatBuffer;
import java.util.concurrent.TimeUnit;

/**
 * On-device Java background removal using ML Kit Subject Segmentation
 * with automatic offline border-flood-fill fallback when ML Kit's model is unavailable.
 */
public class MlKitBackgroundRemovalService implements BackgroundRemovalService {

    private static final int MAX_PROCESS_DIM = 1024;

    @Override
    public CutoutResult removeBackground(Context context, Bitmap sourceBitmap, boolean refineEdges) {
        if (context == null || sourceBitmap == null || sourceBitmap.isRecycled()) {
            return new CutoutResult(false, null, 0L, "Invalid source image");
        }
        long start = System.currentTimeMillis();
        Bitmap working = scaleForProcessing(sourceBitmap);
        Bitmap cutout = null;
        String note = "OK";

        try {
            SubjectSegmenterOptions options = new SubjectSegmenterOptions.Builder()
                    .enableForegroundConfidenceMask()
                    .enableForegroundBitmap()
                    .build();
            SubjectSegmenter segmenter = SubjectSegmentation.getClient(options);
            InputImage inputImage = InputImage.fromBitmap(working, 0);

            SubjectSegmentationResult segResult =
                    Tasks.await(segmenter.process(inputImage), 12, TimeUnit.SECONDS);

            if (segResult != null) {
                FloatBuffer mask = segResult.getForegroundConfidenceMask();
                if (mask != null) {
                    cutout = CutoutRefinementHelper.refineFromConfidenceMask(working, mask, refineEdges);
                }
                if (cutout == null && segResult.getForegroundBitmap() != null) {
                    cutout = CutoutRefinementHelper.trimForegroundBitmap(segResult.getForegroundBitmap());
                }
            }
        } catch (Exception e) {
            note = e.getMessage() != null ? e.getMessage() : "ML Kit fallback";
        }

        // Offline deterministic fallback if ML Kit model isn't downloaded or failed
        if (cutout == null) {
            cutout = CutoutRefinementHelper.removeBorderBackground(working);
            if (cutout != null) {
                note = "OK (offline studio cutout)";
            }
        }

        if (working != sourceBitmap && !working.isRecycled()) {
            working.recycle();
        }

        long elapsed = System.currentTimeMillis() - start;
        if (cutout == null) {
            return new CutoutResult(false, null, elapsed,
                    "Could not isolate subject cleanly; original image remains available.");
        }
        return new CutoutResult(true, cutout, elapsed, note);
    }

    private static Bitmap scaleForProcessing(Bitmap src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int max = Math.max(w, h);
        if (max <= MAX_PROCESS_DIM) return src;
        float ratio = (float) MAX_PROCESS_DIM / max;
        int nw = Math.max(1, Math.round(w * ratio));
        int nh = Math.max(1, Math.round(h * ratio));
        return Bitmap.createScaledBitmap(src, nw, nh, true);
    }
}
