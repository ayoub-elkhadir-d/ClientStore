package com.client.mystore.controllers.editor;

import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.InvoicePage;

import java.util.ArrayList;
import java.util.List;

/**
 * Computes alignment snap candidates (page centers, edges, margins, and sibling elements)
 * with zoom-aware tolerance and outputs temporary snap guide lines.
 */
public class EditorSnapHelper {

    public static class SnapResult {
        public float snappedX;
        public float snappedY;
        public Float guideX; // vertical line X in doc coords
        public Float guideY; // horizontal line Y in doc coords
    }

    public SnapResult computeSnap(InvoiceDocument doc, InvoicePage page, InvoiceElement moving,
                                  float proposedX, float proposedY, float effectiveScale) {
        SnapResult res = new SnapResult();
        res.snappedX = proposedX;
        res.snappedY = proposedY;
        if (doc == null || page == null || moving == null) return res;

        float tol = Math.max(3f, Math.min(10f, 6f / Math.max(0.25f, effectiveScale)));
        float w = moving.getWidth();
        float h = moving.getHeight();
        float pageW = doc.getPageWidthPt();
        float pageH = doc.getPageHeightPt();
        float margin = doc.getMarginPt();

        List<Float> xTargets = new ArrayList<>();
        xTargets.add(0f);
        xTargets.add(margin);
        xTargets.add(pageW / 2f);
        xTargets.add(pageW - margin);
        xTargets.add(pageW);

        List<Float> yTargets = new ArrayList<>();
        yTargets.add(0f);
        yTargets.add(margin);
        yTargets.add(pageH / 2f);
        yTargets.add(pageH - margin);
        yTargets.add(pageH);

        for (InvoiceElement other : page.getElements()) {
            if (!other.isVisible() || other.getId().equals(moving.getId())) continue;
            xTargets.add(other.getX());
            xTargets.add(other.getX() + other.getWidth() / 2f);
            xTargets.add(other.getX() + other.getWidth());
            yTargets.add(other.getY());
            yTargets.add(other.getY() + other.getHeight() / 2f);
            yTargets.add(other.getY() + other.getHeight());
        }

        // Check left, center, right of moving element against xTargets
        float bestDx = tol + 1f;
        for (float tx : xTargets) {
            float dLeft = Math.abs(proposedX - tx);
            if (dLeft < bestDx) {
                bestDx = dLeft;
                res.snappedX = tx;
                res.guideX = tx;
            }
            float dCenter = Math.abs((proposedX + w / 2f) - tx);
            if (dCenter < bestDx) {
                bestDx = dCenter;
                res.snappedX = tx - w / 2f;
                res.guideX = tx;
            }
            float dRight = Math.abs((proposedX + w) - tx);
            if (dRight < bestDx) {
                bestDx = dRight;
                res.snappedX = tx - w;
                res.guideX = tx;
            }
        }

        // Check top, center, bottom of moving element against yTargets
        float bestDy = tol + 1f;
        for (float ty : yTargets) {
            float dTop = Math.abs(proposedY - ty);
            if (dTop < bestDy) {
                bestDy = dTop;
                res.snappedY = ty;
                res.guideY = ty;
            }
            float dCenter = Math.abs((proposedY + h / 2f) - ty);
            if (dCenter < bestDy) {
                bestDy = dCenter;
                res.snappedY = ty - h / 2f;
                res.guideY = ty;
            }
            float dBottom = Math.abs((proposedY + h) - ty);
            if (dBottom < bestDy) {
                bestDy = dBottom;
                res.snappedY = ty - h;
                res.guideY = ty;
            }
        }

        return res;
    }
}
