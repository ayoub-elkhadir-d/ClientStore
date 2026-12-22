package com.client.mystore.utils.editor;

import android.graphics.Matrix;
import android.graphics.PointF;

/**
 * Maps between resolution-independent Document coordinates (pt) and Screen coordinates (px).
 * Changing phone screen size or zooming/panning never mutates saved document coordinates.
 */
public class EditorViewportTransform {

    public static final float MIN_ZOOM = 0.25f;
    public static final float MAX_ZOOM = 4.0f;

    private float fitScale = 1.0f;
    private float zoom = 1.0f;
    private float panX = 0f;
    private float panY = 0f;

    public void fitToViewport(float viewWidthPx, float viewHeightPx,
                              float pageWidthPt, float pageHeightPt, float paddingPx) {
        if (viewWidthPx <= 0 || viewHeightPx <= 0 || pageWidthPt <= 0 || pageHeightPt <= 0) {
            return;
        }
        float availW = Math.max(40f, viewWidthPx - 2f * paddingPx);
        float availH = Math.max(40f, viewHeightPx - 2f * paddingPx);
        fitScale = Math.min(availW / pageWidthPt, availH / pageHeightPt);
        zoom = 1.0f;
        float drawnW = pageWidthPt * fitScale;
        float drawnH = pageHeightPt * fitScale;
        panX = (viewWidthPx - drawnW) / 2f;
        panY = (viewHeightPx - drawnH) / 2f;
    }

    public float getEffectiveScale() {
        return fitScale * zoom;
    }

    public float getZoom() {
        return zoom;
    }

    public int getZoomPercent() {
        return Math.round(zoom * 100f);
    }

    public void setZoom(float newZoom, float focalScreenX, float focalScreenY) {
        float clamped = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, newZoom));
        float oldScale = getEffectiveScale();
        float newScale = fitScale * clamped;
        if (oldScale > 0f && Math.abs(newScale - oldScale) > 0.0001f) {
            float docX = (focalScreenX - panX) / oldScale;
            float docY = (focalScreenY - panY) / oldScale;
            panX = focalScreenX - docX * newScale;
            panY = focalScreenY - docY * newScale;
        }
        zoom = clamped;
    }

    public void panBy(float dxPx, float dyPx) {
        panX += dxPx;
        panY += dyPx;
    }

    public float getPanX() {
        return panX;
    }

    public float getPanY() {
        return panY;
    }

    public void applyToMatrix(Matrix outMatrix) {
        outMatrix.reset();
        float s = getEffectiveScale();
        outMatrix.postScale(s, s);
        outMatrix.postTranslate(panX, panY);
    }

    public PointF screenToDoc(float screenX, float screenY) {
        return new PointF(screenToDocX(screenX), screenToDocY(screenY));
    }

    public PointF docToScreen(float docX, float docY) {
        return new PointF(docToScreenX(docX), docToScreenY(docY));
    }

    public float screenToDocX(float screenX) {
        return (screenX - panX) / Math.max(0.0001f, getEffectiveScale());
    }

    public float screenToDocY(float screenY) {
        return (screenY - panY) / Math.max(0.0001f, getEffectiveScale());
    }

    public float docToScreenX(float docX) {
        return docX * getEffectiveScale() + panX;
    }

    public float docToScreenY(float docY) {
        return docY * getEffectiveScale() + panY;
    }
}
