package com.client.mystore.poster.engine;

import com.client.mystore.poster.model.PosterDocument;
import com.client.mystore.poster.model.PosterElement;
import com.client.mystore.poster.model.PosterStyle;
import com.client.mystore.poster.model.PosterStyleCatalog;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java layout & overlap validation engine.
 * Checks element bounding boxes, safe-area margins, minimum readable font sizes,
 * and element-to-element collisions (respecting explicit intentional overlap per style).
 */
public final class PosterLayoutValidator {

    public static final float SAFE_MARGIN_RATIO = 0.04f;
    public static final float MIN_READABLE_SP = 11f;

    public static final class ValidationIssue {
        public final String elementA;
        public final String elementB;
        public final String reason;

        public ValidationIssue(String elementA, String elementB, String reason) {
            this.elementA = elementA;
            this.elementB = elementB;
            this.reason = reason;
        }
    }

    private PosterLayoutValidator() {
    }

    public static List<ValidationIssue> validate(PosterDocument doc) {
        List<ValidationIssue> issues = new ArrayList<>();
        if (doc == null) return issues;

        PosterStyle style = PosterStyleCatalog.getById(doc.styleId);
        List<PosterElement> visible = new ArrayList<>();
        for (PosterElement e : doc.elements) {
            if (!e.visible) continue;
            visible.add(e);

            // Safe-area check
            float left = e.x - (e.widthRatio * e.scale) / 2f;
            float right = e.x + (e.widthRatio * e.scale) / 2f;
            float top = e.y - (e.heightRatio * e.scale) / 2f;
            float bottom = e.y + (e.heightRatio * e.scale) / 2f;

            if (left < SAFE_MARGIN_RATIO - 0.001f || right > (1f - SAFE_MARGIN_RATIO + 0.001f)
                    || top < SAFE_MARGIN_RATIO - 0.001f || bottom > (1f - SAFE_MARGIN_RATIO + 0.001f)) {
                issues.add(new ValidationIssue(e.id, "", "CANVAS_OVERFLOW_SAFE_MARGIN"));
            }

            // Minimum readable font size check for text elements
            if (e.type != PosterElement.Type.IMAGE && e.fontSizeSp < Math.max(MIN_READABLE_SP, e.minFontSizeSp)) {
                issues.add(new ValidationIssue(e.id, "", "FONT_BELOW_MINIMUM"));
            }
        }

        // Pairwise collision check
        for (int i = 0; i < visible.size(); i++) {
            PosterElement a = visible.get(i);
            for (int j = i + 1; j < visible.size(); j++) {
                PosterElement b = visible.get(j);
                if (isIntentionalOverlapAllowed(style, a, b)) {
                    continue;
                }
                if (rectsOverlap(a, b)) {
                    issues.add(new ValidationIssue(a.id, b.id, "COLLISION_" + a.type + "_" + b.type));
                }
            }
        }

        return issues;
    }

    private static boolean isIntentionalOverlapAllowed(PosterStyle style, PosterElement a, PosterElement b) {
        if (style == null || !style.allowIntentionalBadgeOverlap) return false;
        return (a.type == PosterElement.Type.IMAGE && b.type == PosterElement.Type.BADGE)
                || (b.type == PosterElement.Type.IMAGE && a.type == PosterElement.Type.BADGE);
    }

    public static boolean rectsOverlap(PosterElement a, PosterElement b) {
        float aL = a.x - (a.widthRatio * a.scale) / 2f;
        float aR = a.x + (a.widthRatio * a.scale) / 2f;
        float aT = a.y - (a.heightRatio * a.scale) / 2f;
        float aB = a.y + (a.heightRatio * a.scale) / 2f;

        float bL = b.x - (b.widthRatio * b.scale) / 2f;
        float bR = b.x + (b.widthRatio * b.scale) / 2f;
        float bT = b.y - (b.heightRatio * b.scale) / 2f;
        float bB = b.y + (b.heightRatio * b.scale) / 2f;

        return aL < bR && aR > bL && aT < bB && aB > bT;
    }
}
