package com.client.mystore.controllers.editor;

import android.content.Context;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;

import androidx.annotation.NonNull;

import com.client.mystore.models.editor.ImageElement;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.models.editor.LineElement;
import com.client.mystore.models.editor.TextElement;
import com.client.mystore.utils.editor.EditorViewportTransform;

import java.util.List;

/**
 * Handles CapCut-style canvas touch gestures with clear priority:
 * 1. Two-finger pinch zoom
 * 2. Selection resize handles (8) & rotation knob
 * 3. Drag unlocked selected element (with snapping guides)
 * 4. Single tap select/deselect, Double tap edit text, Long press context menu
 * 5. Pan canvas when dragging empty area or locked element
 */
public class EditorGestureController {

    public enum HandleType {
        NONE, NW, N, NE, E, SE, S, SW, W, ROTATE
    }

    private enum Mode {
        IDLE, PAN_CANVAS, DRAG_ELEMENT, RESIZE_HANDLE, ROTATE_ELEMENT
    }

    public interface Callback {
        void onInvalidate();
        void onZoomChanged(int zoomPercent);
        void onElementDoubleTapped(InvoiceElement element);
        void onElementLongPressed(InvoiceElement element, float screenX, float screenY);
        void onElementMutated(InvoiceElement element);
    }

    private final EditorViewportTransform viewport;
    private final EditorSelectionController selection;
    private final EditorSnapHelper snapHelper = new EditorSnapHelper();
    private final Callback callback;

    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;

    private InvoiceDocument document;
    private InvoicePage currentPage;

    private Mode mode = Mode.IDLE;
    private HandleType activeHandle = HandleType.NONE;
    private float startScreenX, startScreenY;
    private float lastScreenX, lastScreenY;
    private float startDocX, startDocY;
    private float origX, origY, origW, origH, origRot;
    private float startAngleDeg;

    public Float activeGuideX;
    public Float activeGuideY;

    public EditorGestureController(Context context,
                                   EditorViewportTransform viewport,
                                   EditorSelectionController selection,
                                   Callback callback) {
        this.viewport = viewport;
        this.selection = selection;
        this.callback = callback;

        this.scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(@NonNull ScaleGestureDetector detector) {
                        float nextZoom = viewport.getZoom() * detector.getScaleFactor();
                        viewport.setZoom(nextZoom, detector.getFocusX(), detector.getFocusY());
                        callback.onZoomChanged(viewport.getZoomPercent());
                        callback.onInvalidate();
                        return true;
                    }
                });

        this.gestureDetector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                        if (currentPage == null) return false;
                        float dx = viewport.screenToDocX(e.getX());
                        float dy = viewport.screenToDocY(e.getY());
                        InvoiceElement hit = hitTestElement(currentPage, dx, dy);
                        if (hit != null) {
                            selection.select(currentPage, hit);
                        } else {
                            selection.clearSelection();
                        }
                        callback.onInvalidate();
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(@NonNull MotionEvent e) {
                        if (currentPage == null) return false;
                        float dx = viewport.screenToDocX(e.getX());
                        float dy = viewport.screenToDocY(e.getY());
                        InvoiceElement hit = hitTestElement(currentPage, dx, dy);
                        if (hit instanceof TextElement && !hit.isLocked()) {
                            selection.select(currentPage, hit);
                            callback.onElementDoubleTapped(hit);
                            return true;
                        }
                        return false;
                    }

                    @Override
                    public void onLongPress(@NonNull MotionEvent e) {
                        if (currentPage == null) return;
                        float dx = viewport.screenToDocX(e.getX());
                        float dy = viewport.screenToDocY(e.getY());
                        InvoiceElement hit = hitTestElement(currentPage, dx, dy);
                        if (hit != null) {
                            selection.select(currentPage, hit);
                            mode = Mode.IDLE;
                            callback.onInvalidate();
                            callback.onElementLongPressed(hit, e.getX(), e.getY());
                        }
                    }
                });
    }

    public void setContext(InvoiceDocument document, InvoicePage page) {
        this.document = document;
        this.currentPage = page;
    }

    public boolean onTouchEvent(MotionEvent event, boolean previewMode) {
        scaleDetector.onTouchEvent(event);
        if (!previewMode) {
            gestureDetector.onTouchEvent(event);
        }

        if (event.getPointerCount() >= 2) {
            mode = Mode.IDLE;
            activeGuideX = null;
            activeGuideY = null;
            return true;
        }

        int action = event.getActionMasked();
        float sx = event.getX();
        float sy = event.getY();
        float dx = viewport.screenToDocX(sx);
        float dy = viewport.screenToDocY(sy);

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                startScreenX = sx;
                startScreenY = sy;
                lastScreenX = sx;
                lastScreenY = sy;
                startDocX = dx;
                startDocY = dy;
                activeGuideX = null;
                activeGuideY = null;

                if (previewMode || currentPage == null) {
                    mode = Mode.PAN_CANVAS;
                    return true;
                }

                InvoiceElement selected = selection.getSelectedElement(currentPage);
                if (selected != null && !selected.isLocked()) {
                    HandleType handle = hitTestHandle(selected, dx, dy, viewport.getEffectiveScale());
                    if (handle == HandleType.ROTATE) {
                        mode = Mode.ROTATE_ELEMENT;
                        origRot = selected.getRotation();
                        float cx = selected.getX() + selected.getWidth() / 2f;
                        float cy = selected.getY() + selected.getHeight() / 2f;
                        startAngleDeg = (float) Math.toDegrees(Math.atan2(dy - cy, dx - cx));
                        return true;
                    } else if (handle != HandleType.NONE) {
                        mode = Mode.RESIZE_HANDLE;
                        activeHandle = handle;
                        captureOrigin(selected);
                        return true;
                    } else if (hitTestElementBox(selected, dx, dy)) {
                        mode = Mode.DRAG_ELEMENT;
                        captureOrigin(selected);
                        return true;
                    }
                }
                InvoiceElement directHit = hitTestElement(currentPage, dx, dy);
                if (directHit != null && !directHit.isLocked()) {
                    selection.select(currentPage, directHit);
                    mode = Mode.DRAG_ELEMENT;
                    captureOrigin(directHit);
                    callback.onInvalidate();
                    return true;
                }
                mode = Mode.PAN_CANVAS;
                return true;

            case MotionEvent.ACTION_MOVE:
                if (scaleDetector.isInProgress()) return true;
                InvoiceElement sel = selection.getSelectedElement(currentPage);

                if (mode == Mode.DRAG_ELEMENT && sel != null && !sel.isLocked()) {
                    float rawX = origX + (dx - startDocX);
                    float rawY = origY + (dy - startDocY);
                    EditorSnapHelper.SnapResult snap = snapHelper.computeSnap(
                            document, currentPage, sel, rawX, rawY, viewport.getEffectiveScale());
                    sel.setX(snap.snappedX);
                    sel.setY(snap.snappedY);
                    activeGuideX = snap.guideX;
                    activeGuideY = snap.guideY;
                    callback.onInvalidate();
                    return true;
                } else if (mode == Mode.RESIZE_HANDLE && sel != null && !sel.isLocked()) {
                    applyResize(sel, activeHandle, dx - startDocX, dy - startDocY);
                    callback.onInvalidate();
                    return true;
                } else if (mode == Mode.ROTATE_ELEMENT && sel != null && !sel.isLocked()) {
                    float cx = sel.getX() + sel.getWidth() / 2f;
                    float cy = sel.getY() + sel.getHeight() / 2f;
                    float curAngle = (float) Math.toDegrees(Math.atan2(dy - cy, dx - cx));
                    float rawRot = ((origRot + (curAngle - startAngleDeg)) % 360f + 360f) % 360f;
                    sel.setRotation(snapAngle(rawRot));
                    callback.onInvalidate();
                    return true;
                } else if (mode == Mode.PAN_CANVAS) {
                    viewport.panBy(sx - lastScreenX, sy - lastScreenY);
                    lastScreenX = sx;
                    lastScreenY = sy;
                    callback.onInvalidate();
                    return true;
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if ((mode == Mode.DRAG_ELEMENT || mode == Mode.RESIZE_HANDLE || mode == Mode.ROTATE_ELEMENT)
                        && selection.getSelectedElement(currentPage) != null) {
                    callback.onElementMutated(selection.getSelectedElement(currentPage));
                }
                mode = Mode.IDLE;
                activeHandle = HandleType.NONE;
                activeGuideX = null;
                activeGuideY = null;
                callback.onInvalidate();
                return true;
        }
        return true;
    }

    private void captureOrigin(InvoiceElement el) {
        origX = el.getX();
        origY = el.getY();
        origW = el.getWidth();
        origH = el.getHeight();
    }

    private void applyResize(InvoiceElement el, HandleType handle, float ddx, float ddy) {
        float minW = 14f;
        float minH = (el instanceof LineElement) ? 2f : 10f;
        float maxW = document != null ? document.getPageWidthPt() * 2f : 1200f;
        float maxH = document != null ? document.getPageHeightPt() * 2f : 1800f;

        float nx = origX, ny = origY, nw = origW, nh = origH;

        if (handle == HandleType.E || handle == HandleType.NE || handle == HandleType.SE) {
            nw = clamp(origW + ddx, minW, maxW);
        }
        if (handle == HandleType.W || handle == HandleType.NW || handle == HandleType.SW) {
            float candidateW = clamp(origW - ddx, minW, maxW);
            nx = origX + (origW - candidateW);
            nw = candidateW;
        }
        if (el instanceof TextElement && (handle == HandleType.E || handle == HandleType.W
                || handle == HandleType.NE || handle == HandleType.NW
                || handle == HandleType.SE || handle == HandleType.SW)) {
            ((TextElement) el).setAutoWidth(false);
        }
        if (handle == HandleType.S || handle == HandleType.SE || handle == HandleType.SW) {
            nh = clamp(origH + ddy, minH, maxH);
        }
        if (handle == HandleType.N || handle == HandleType.NE || handle == HandleType.NW) {
            float candidateH = clamp(origH - ddy, minH, maxH);
            ny = origY + (origH - candidateH);
            nh = candidateH;
        }

        // Preserve aspect ratio by default on corner resize for Images
        boolean isCorner = handle == HandleType.NW || handle == HandleType.NE
                || handle == HandleType.SE || handle == HandleType.SW;
        if (isCorner && el instanceof ImageElement && origH > 0f) {
            float ratio = origW / origH;
            nh = clamp(nw / ratio, minH, maxH);
            if (handle == HandleType.NW || handle == HandleType.NE) {
                ny = origY + (origH - nh);
            }
        }

        el.setX(nx);
        el.setY(ny);
        el.setWidth(nw);
        el.setHeight(nh);
    }

    public static InvoiceElement hitTestElement(InvoicePage page, float docX, float docY) {
        if (page == null) return null;
        List<InvoiceElement> sorted = page.getElementsSortedByZ();
        for (int i = sorted.size() - 1; i >= 0; i--) {
            InvoiceElement el = sorted.get(i);
            if (!el.isVisible()) continue;
            if (hitTestElementBox(el, docX, docY)) {
                return el;
            }
        }
        return null;
    }

    public static boolean hitTestElementBox(InvoiceElement el, float docX, float docY) {
        float cx = el.getX() + el.getWidth() / 2f;
        float cy = el.getY() + el.getHeight() / 2f;
        float[] local = rotatePoint(docX, docY, cx, cy, -el.getRotation());
        float pad = 4f;
        return local[0] >= el.getX() - pad
                && local[0] <= el.getX() + el.getWidth() + pad
                && local[1] >= el.getY() - pad
                && local[1] <= el.getY() + el.getHeight() + pad;
    }

    public static HandleType hitTestHandle(InvoiceElement el, float docX, float docY, float effectiveScale) {
        float cx = el.getX() + el.getWidth() / 2f;
        float cy = el.getY() + el.getHeight() / 2f;
        float[] local = rotatePoint(docX, docY, cx, cy, -el.getRotation());
        float lx = local[0];
        float ly = local[1];

        float r = Math.max(8f, 14f / Math.max(0.25f, effectiveScale));
        float x1 = el.getX();
        float y1 = el.getY();
        float x2 = x1 + el.getWidth();
        float y2 = y1 + el.getHeight();
        float mx = (x1 + x2) / 2f;
        float my = (y1 + y2) / 2f;

        float rotY = y1 - Math.max(16f, 24f / Math.max(0.25f, effectiveScale));
        if (dist(lx, ly, mx, rotY) <= r) return HandleType.ROTATE;

        if (dist(lx, ly, x1, y1) <= r) return HandleType.NW;
        if (dist(lx, ly, x2, y1) <= r) return HandleType.NE;
        if (dist(lx, ly, x2, y2) <= r) return HandleType.SE;
        if (dist(lx, ly, x1, y2) <= r) return HandleType.SW;
        if (dist(lx, ly, mx, y1) <= r) return HandleType.N;
        if (dist(lx, ly, x2, my) <= r) return HandleType.E;
        if (dist(lx, ly, mx, y2) <= r) return HandleType.S;
        if (dist(lx, ly, x1, my) <= r) return HandleType.W;

        return HandleType.NONE;
    }

    private static float[] rotatePoint(float px, float py, float cx, float cy, float angleDeg) {
        if (Math.abs(angleDeg) < 0.01f) return new float[]{px, py};
        double rad = Math.toRadians(angleDeg);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double dx = px - cx;
        double dy = py - cy;
        return new float[]{
                (float) (cx + dx * cos - dy * sin),
                (float) (cy + dx * sin + dy * cos)
        };
    }

    private static float snapAngle(float angleDeg) {
        float[] targets = {0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f, 360f};
        for (float t : targets) {
            if (Math.abs(angleDeg - t) <= 4f) {
                return t == 360f ? 0f : t;
            }
        }
        return angleDeg;
    }

    private static float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x1 - x2, y1 - y2);
    }

    private static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }
}
