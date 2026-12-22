package com.client.mystore.poster.cutout;

import android.graphics.Bitmap;
import android.graphics.Color;

import java.nio.FloatBuffer;

/**
 * Mask refinement and transparent-PNG preparation for product cutouts:
 * - Soft confidence-mask alpha ramp preserving semi-transparent/fine edges
 * - Edge-only 3x3 alpha smoothing (keeps interior product details 100% sharp)
 * - Halo suppression on low-alpha fringe pixels
 * - Tight subject-bounds cropping with balanced 4% transparent padding
 */
public final class CutoutRefinementHelper {

    private CutoutRefinementHelper() {
    }

    public static Bitmap refineFromConfidenceMask(Bitmap source, FloatBuffer maskBuffer, boolean refineEdges) {
        if (source == null || maskBuffer == null) return null;
        int w = source.getWidth();
        int h = source.getHeight();
        int total = w * h;

        int[] srcPixels = new int[total];
        source.getPixels(srcPixels, 0, w, 0, 0, w, h);

        float[] conf = new float[total];
        maskBuffer.rewind();
        int limit = Math.min(total, maskBuffer.remaining());
        maskBuffer.get(conf, 0, limit);

        int[] alpha = new int[total];
        for (int i = 0; i < total; i++) {
            float c = conf[i];
            if (c <= 0.16f) {
                alpha[i] = 0;
            } else if (c >= 0.80f) {
                alpha[i] = 255;
            } else {
                float t = (c - 0.16f) / (0.80f - 0.16f);
                // Smoothstep preserves fine/semi-transparent details without hard jagged steps
                float smooth = t * t * (3f - 2f * t);
                alpha[i] = Math.min(255, Math.max(0, Math.round(smooth * 255f)));
            }
        }

        if (refineEdges) {
            alpha = smoothBoundaryAlpha(alpha, w, h);
        }

        int[] outPixels = new int[total];
        for (int i = 0; i < total; i++) {
            int a = alpha[i];
            if (a == 0) {
                outPixels[i] = 0x00000000;
            } else {
                int px = srcPixels[i];
                int r = Color.red(px);
                int g = Color.green(px);
                int b = Color.blue(px);
                outPixels[i] = Color.argb(a, r, g, b);
            }
        }

        int[] bounds = calculateSubjectBounds(outPixels, w, h, 14);
        if (bounds == null) {
            return null;
        }
        return cropWithBalancedPadding(outPixels, w, h, bounds);
    }

    public static Bitmap trimForegroundBitmap(Bitmap foreground) {
        if (foreground == null) return null;
        int w = foreground.getWidth();
        int h = foreground.getHeight();
        int[] pixels = new int[w * h];
        foreground.getPixels(pixels, 0, w, 0, 0, w, h);
        int[] bounds = calculateSubjectBounds(pixels, w, h, 14);
        if (bounds == null) return null;
        return cropWithBalancedPadding(pixels, w, h, bounds);
    }

    /**
     * Pure-Java subject bounding-box calculation.
     * Returns {minX, minY, maxX, maxY} or null if no foreground pixels exceed alphaThreshold.
     */
    public static int[] calculateSubjectBounds(int[] pixels, int w, int h, int alphaThreshold) {
        if (pixels == null || w <= 0 || h <= 0 || pixels.length < w * h) return null;
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int a = (pixels[row + x] >>> 24) & 0xFF;
                if (a > alphaThreshold) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < minX || maxY < minY) return null;
        return new int[]{minX, minY, maxX, maxY};
    }

    private static int[] smoothBoundaryAlpha(int[] alpha, int w, int h) {
        int[] out = alpha.clone();
        for (int y = 1; y < h - 1; y++) {
            int row = y * w;
            for (int x = 1; x < w - 1; x++) {
                int idx = row + x;
                int center = alpha[idx];
                // Only feather edge transitions; leave solid interior & pure background untouched
                if (center > 8 && center < 248) {
                    int sum = alpha[idx - w - 1] + alpha[idx - w] + alpha[idx - w + 1]
                            + alpha[idx - 1] + center * 2 + alpha[idx + 1]
                            + alpha[idx + w - 1] + alpha[idx + w] + alpha[idx + w + 1];
                    out[idx] = Math.min(255, Math.max(0, sum / 10));
                }
            }
        }
        return out;
    }

    private static Bitmap cropWithBalancedPadding(int[] pixels, int w, int h, int[] bounds) {
        int subjW = bounds[2] - bounds[0] + 1;
        int subjH = bounds[3] - bounds[1] + 1;
        int pad = Math.max(8, Math.round(Math.max(subjW, subjH) * 0.04f));

        int outW = subjW + pad * 2;
        int outH = subjH + pad * 2;
        Bitmap trimmed = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        int[] cropped = new int[subjW * subjH];
        for (int row = 0; row < subjH; row++) {
            System.arraycopy(pixels, (bounds[1] + row) * w + bounds[0], cropped, row * subjW, subjW);
        }
        trimmed.setPixels(cropped, 0, subjW, pad, pad, subjW, subjH);
        return trimmed;
    }

    /**
     * Offline border-flood-fill background removal fallback when ML Kit Subject Segmentation
     * is unavailable or fails on studio/solid/gradient backgrounds.
     */
    public static Bitmap removeBorderBackground(Bitmap source) {
        if (source == null || source.isRecycled()) return null;
        int w = source.getWidth();
        int h = source.getHeight();
        if (w < 4 || h < 4) return null;

        int[] pixels = new int[w * h];
        source.getPixels(pixels, 0, w, 0, 0, w, h);
        int[] outPixels = removeBorderBackgroundPixels(pixels, w, h);
        if (outPixels == null) return null;

        int[] bounds = calculateSubjectBounds(outPixels, w, h, 14);
        if (bounds == null) return null;
        return cropWithBalancedPadding(outPixels, w, h, bounds);
    }

    /**
     * Pure-Java border flood-fill background removal on ARGB pixel array.
     * Samples the 4 image borders, flood-fills connected background pixels, and feathers edges.
     */
    public static int[] removeBorderBackgroundPixels(int[] pixels, int w, int h) {
        if (pixels == null || w < 4 || h < 4 || pixels.length < w * h) return null;

        long sumR = 0, sumG = 0, sumB = 0;
        int count = 0;
        for (int x = 0; x < w; x++) {
            int top = pixels[x];
            int bot = pixels[(h - 1) * w + x];
            sumR += ((top >> 16) & 0xFF) + ((bot >> 16) & 0xFF);
            sumG += ((top >> 8) & 0xFF) + ((bot >> 8) & 0xFF);
            sumB += (top & 0xFF) + (bot & 0xFF);
            count += 2;
        }
        for (int y = 1; y < h - 1; y++) {
            int left = pixels[y * w];
            int right = pixels[y * w + (w - 1)];
            sumR += ((left >> 16) & 0xFF) + ((right >> 16) & 0xFF);
            sumG += ((left >> 8) & 0xFF) + ((right >> 8) & 0xFF);
            sumB += (left & 0xFF) + (right & 0xFF);
            count += 2;
        }
        int bgR = (int) (sumR / count);
        int bgG = (int) (sumG / count);
        int bgB = (int) (sumB / count);

        int total = w * h;
        boolean[] visited = new boolean[total];
        int[] queue = new int[total];
        int head = 0, tail = 0;

        float hardDistSq = 38f * 38f;
        float softDistSq = 68f * 68f;

        // Seed BFS from all 4 borders
        for (int x = 0; x < w; x++) {
            int topIdx = x;
            int botIdx = (h - 1) * w + x;
            if (!visited[topIdx] && colorDistSq(pixels[topIdx], bgR, bgG, bgB) <= softDistSq) {
                visited[topIdx] = true;
                queue[tail++] = topIdx;
            }
            if (!visited[botIdx] && colorDistSq(pixels[botIdx], bgR, bgG, bgB) <= softDistSq) {
                visited[botIdx] = true;
                queue[tail++] = botIdx;
            }
        }
        for (int y = 1; y < h - 1; y++) {
            int leftIdx = y * w;
            int rightIdx = y * w + (w - 1);
            if (!visited[leftIdx] && colorDistSq(pixels[leftIdx], bgR, bgG, bgB) <= softDistSq) {
                visited[leftIdx] = true;
                queue[tail++] = leftIdx;
            }
            if (!visited[rightIdx] && colorDistSq(pixels[rightIdx], bgR, bgG, bgB) <= softDistSq) {
                visited[rightIdx] = true;
                queue[tail++] = rightIdx;
            }
        }

        while (head < tail) {
            int idx = queue[head++];
            int x = idx % w;
            int y = idx / w;
            int[] neighbors = {
                    x > 0 ? idx - 1 : -1,
                    x < w - 1 ? idx + 1 : -1,
                    y > 0 ? idx - w : -1,
                    y < h - 1 ? idx + w : -1
            };
            for (int n : neighbors) {
                if (n >= 0 && !visited[n]) {
                    if (colorDistSq(pixels[n], bgR, bgG, bgB) <= softDistSq) {
                        visited[n] = true;
                        queue[tail++] = n;
                    }
                }
            }
        }

        int[] alpha = new int[total];
        int fgCount = 0;
        for (int i = 0; i < total; i++) {
            if (!visited[i]) {
                alpha[i] = 255;
                fgCount++;
            } else {
                float d2 = colorDistSq(pixels[i], bgR, bgG, bgB);
                if (d2 <= hardDistSq) {
                    alpha[i] = 0;
                } else {
                    float t = (d2 - hardDistSq) / (softDistSq - hardDistSq);
                    float smooth = t * t * (3f - 2f * t);
                    alpha[i] = Math.min(255, Math.max(0, Math.round(smooth * 255f)));
                    if (alpha[i] > 14) fgCount++;
                }
            }
        }

        // Guard: if almost nothing was removed or almost nothing remained, return null
        float fgRatio = (float) fgCount / total;
        if (fgRatio < 0.02f || fgRatio > 0.98f) {
            return null;
        }

        alpha = smoothBoundaryAlpha(alpha, w, h);
        int[] out = new int[total];
        for (int i = 0; i < total; i++) {
            int a = alpha[i];
            if (a == 0) {
                out[i] = 0x00000000;
            } else {
                out[i] = (a << 24) | (pixels[i] & 0x00FFFFFF);
            }
        }
        return out;
    }

    private static float colorDistSq(int argb, int r2, int g2, int b2) {
        int r1 = (argb >> 16) & 0xFF;
        int g1 = (argb >> 8) & 0xFF;
        int b1 = argb & 0xFF;
        float dr = r1 - r2;
        float dg = g1 - g2;
        float db = b1 - b2;
        return dr * dr + dg * dg + db * db;
    }
}
