package com.client.mystore.poster.engine;

import android.graphics.RectF;

import com.client.mystore.poster.model.PosterConfig;

/**
 * Dynamic, non-overlapping layout calculator for promotional posters.
 * Adjusts image area, font scales, and info blocks based on content density and aspect ratio.
 */
public final class PosterLayoutEngine {

    public static final class LayoutPlan {
        public final int canvasW;
        public final int canvasH;
        public final RectF headerRect;
        public final RectF imageRect;
        public final RectF textRect;
        public final RectF priceRect;
        public final RectF footerRect;
        public final float titleScale;
        public final float bodyScale;
        public final boolean compactMode;
        public final boolean overflowWarning;

        public LayoutPlan(int canvasW, int canvasH, RectF headerRect, RectF imageRect,
                          RectF textRect, RectF priceRect, RectF footerRect,
                          float titleScale, float bodyScale, boolean compactMode, boolean overflowWarning) {
            this.canvasW = canvasW;
            this.canvasH = canvasH;
            this.headerRect = headerRect;
            this.imageRect = imageRect;
            this.textRect = textRect;
            this.priceRect = priceRect;
            this.footerRect = footerRect;
            this.titleScale = titleScale;
            this.bodyScale = bodyScale;
            this.compactMode = compactMode;
            this.overflowWarning = overflowWarning;
        }
    }

    private PosterLayoutEngine() {
    }

    public static LayoutPlan compute(PosterConfig cfg, int activeFeatureCount,
                                     int activeServiceCount, int activePromoCount,
                                     int titleLen, int descLen) {
        int w = 1080;
        int h = 1350;
        if (cfg != null) {
            if (PosterConfig.RATIO_SQUARE.equals(cfg.aspectRatio)) {
                w = 1080;
                h = 1080;
            } else if (PosterConfig.RATIO_LANDSCAPE.equals(cfg.aspectRatio)) {
                w = 1280;
                h = 720;
            }
        }

        int densityScore = activeFeatureCount + activeServiceCount + activePromoCount
                + (titleLen > 28 ? 2 : 0) + (descLen > 60 ? 2 : (descLen > 0 ? 1 : 0));
        boolean compact = densityScore >= 6;
        boolean overflowWarning = densityScore >= 11
                || (PosterConfig.RATIO_LANDSCAPE.equals(cfg != null ? cfg.aspectRatio : "") && densityScore >= 8);

        float titleScale = compact ? 0.86f : 1.0f;
        float bodyScale = compact ? 0.88f : 1.0f;
        float pad = w * 0.05f;

        if (PosterConfig.RATIO_LANDSCAPE.equals(cfg != null ? cfg.aspectRatio : "")) {
            // Side-by-side non-overlapping landscape layout: Product left/right, Info opposite
            float headerH = h * 0.13f;
            float footerH = h * 0.12f;
            float midTop = headerH + pad * 0.4f;
            float midBot = h - footerH - pad * 0.4f;
            float splitX = w * 0.46f;

            RectF headerRect = new RectF(pad, pad * 0.4f, w - pad, headerH);
            RectF imageRect = new RectF(pad, midTop, splitX - pad * 0.4f, midBot);
            float priceH = (midBot - midTop) * 0.28f;
            RectF textRect = new RectF(splitX + pad * 0.4f, midTop, w - pad, midBot - priceH - 12f);
            RectF priceRect = new RectF(splitX + pad * 0.4f, midBot - priceH, w - pad, midBot);
            RectF footerRect = new RectF(pad, h - footerH, w - pad, h - pad * 0.4f);

            return new LayoutPlan(w, h, headerRect, imageRect, textRect, priceRect, footerRect,
                    titleScale, bodyScale, compact, overflowWarning);
        }

        // Portrait (4:5) & Square (1:1) vertical stacked non-overlapping zones
        float headerH = h * 0.10f;
        float footerH = h * 0.09f;
        float priceH = h * 0.11f;
        float bodyAvail = h - headerH - footerH - priceH - pad * 1.6f;

        float imageRatio = compact ? 0.48f : 0.56f;
        float imageH = bodyAvail * imageRatio;
        float textH = bodyAvail - imageH - pad * 0.4f;

        float curY = pad * 0.5f;
        RectF headerRect = new RectF(pad, curY, w - pad, curY + headerH);
        curY = headerRect.bottom + pad * 0.3f;
        RectF imageRect = new RectF(pad, curY, w - pad, curY + imageH);
        curY = imageRect.bottom + pad * 0.35f;
        RectF textRect = new RectF(pad, curY, w - pad, curY + textH);
        curY = textRect.bottom + pad * 0.25f;
        RectF priceRect = new RectF(pad, curY, w - pad, curY + priceH);
        RectF footerRect = new RectF(pad, h - footerH - pad * 0.35f, w - pad, h - pad * 0.35f);

        return new LayoutPlan(w, h, headerRect, imageRect, textRect, priceRect, footerRect,
                titleScale, bodyScale, compact, overflowWarning);
    }

    public static double computeDiscountPercent(double sellingPrice, double previousPrice) {
        if (sellingPrice <= 0.0 || previousPrice <= sellingPrice) return 0.0;
        return Math.round(((previousPrice - sellingPrice) / previousPrice) * 100.0);
    }
}
