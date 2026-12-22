package com.client.mystore.views.editor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.controllers.editor.EditorGestureController;
import com.client.mystore.controllers.editor.EditorSelectionController;
import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.utils.editor.EditorViewportTransform;
import com.client.mystore.utils.editor.InvoiceCanvasRenderer;

/**
 * Interactive document canvas view supporting zoom, pan, element selection,
 * 8-point resize handles, rotation handle, snap alignment guides, and boundary warnings.
 */
public class InvoiceEditorCanvasView extends View {

    public interface OnZoomChangedListener {
        void onZoomChanged(int zoomPercent);
    }

    public interface OnElementActionListener {
        void onElementDoubleTapped(InvoiceElement element);
        void onElementLongPressed(InvoiceElement element, float screenX, float screenY);
        void onElementMutated(InvoiceElement element);
    }

    private final EditorViewportTransform viewport = new EditorViewportTransform();
    private final EditorSelectionController selectionController = new EditorSelectionController();
    private final InvoiceCanvasRenderer renderer = new InvoiceCanvasRenderer();
    private final Matrix drawMatrix = new Matrix();

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint warnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private EditorGestureController gestureController;
    private InvoiceDocument document;
    private int currentPageIndex = 0;
    private TaxInvoice previewInvoice;
    private TaxInvoiceStoreProfile storeProfile;
    private boolean previewMode = false;
    private boolean needsFit = true;

    private OnZoomChangedListener zoomListener;
    private OnElementActionListener actionListener;

    public InvoiceEditorCanvasView(Context context) {
        super(context);
        init(context);
    }

    public InvoiceEditorCanvasView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public InvoiceEditorCanvasView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setLayerType(LAYER_TYPE_HARDWARE, null);
        shadowPaint.setColor(Color.parseColor("#CBD5E1"));
        shadowPaint.setStyle(Paint.Style.FILL);

        borderPaint.setColor(Color.parseColor("#94A3B8"));
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.0f);

        int primary = com.client.mystore.utils.ThemeManager.primary(getContext());
        selPaint.setColor(primary);
        selPaint.setStyle(Paint.Style.STROKE);

        handleFillPaint.setColor(Color.WHITE);
        handleFillPaint.setStyle(Paint.Style.FILL);

        handleStrokePaint.setColor(primary);
        handleStrokePaint.setStyle(Paint.Style.STROKE);

        guidePaint.setColor(Color.parseColor("#EC4899"));
        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setPathEffect(new DashPathEffect(new float[]{4f, 4f}, 0f));

        warnPaint.setColor(Color.parseColor("#F59E0B"));
        warnPaint.setStyle(Paint.Style.STROKE);
        warnPaint.setPathEffect(new DashPathEffect(new float[]{5f, 3f}, 0f));

        gestureController = new EditorGestureController(context, viewport, selectionController,
                new EditorGestureController.Callback() {
                    @Override
                    public void onInvalidate() {
                        invalidate();
                    }

                    @Override
                    public void onZoomChanged(int zoomPercent) {
                        if (zoomListener != null) zoomListener.onZoomChanged(zoomPercent);
                    }

                    @Override
                    public void onElementDoubleTapped(InvoiceElement element) {
                        if (actionListener != null) actionListener.onElementDoubleTapped(element);
                    }

                    @Override
                    public void onElementLongPressed(InvoiceElement element, float screenX, float screenY) {
                        if (actionListener != null) actionListener.onElementLongPressed(element, screenX, screenY);
                    }

                    @Override
                    public void onElementMutated(InvoiceElement element) {
                        if (actionListener != null) actionListener.onElementMutated(element);
                    }
                });
    }

    public EditorSelectionController getSelectionController() {
        return selectionController;
    }

    public void setOnElementActionListener(OnElementActionListener listener) {
        this.actionListener = listener;
    }

    public void setDocument(InvoiceDocument document, TaxInvoice invoice, TaxInvoiceStoreProfile store) {
        this.document = document;
        this.previewInvoice = invoice;
        this.storeProfile = store;
        this.currentPageIndex = 0;
        this.needsFit = true;
        selectionController.clearSelection();
        syncGestureContext();
        invalidate();
    }

    public void setCurrentPageIndex(int index) {
        if (document == null) return;
        this.currentPageIndex = Math.max(0, Math.min(index, document.getPages().size() - 1));
        selectionController.clearSelection();
        syncGestureContext();
        invalidate();
    }

    public int getCurrentPageIndex() {
        return currentPageIndex;
    }

    public void setPreviewMode(boolean previewMode) {
        this.previewMode = previewMode;
        if (previewMode) selectionController.clearSelection();
        invalidate();
    }

    public boolean isPreviewMode() {
        return previewMode;
    }

    public void resetZoom() {
        fitPage();
        invalidate();
    }

    public void setOnZoomChangedListener(OnZoomChangedListener listener) {
        this.zoomListener = listener;
    }

    private void syncGestureContext() {
        if (document != null && gestureController != null) {
            gestureController.setContext(document, document.getPage(currentPageIndex));
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) fitPage();
    }

    private void fitPage() {
        if (document == null || getWidth() <= 0 || getHeight() <= 0) return;
        float pad = 28f * getResources().getDisplayMetrics().density;
        viewport.fitToViewport(getWidth(), getHeight(),
                document.getPageWidthPt(), document.getPageHeightPt(), pad);
        needsFit = false;
        if (zoomListener != null) zoomListener.onZoomChanged(viewport.getZoomPercent());
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.parseColor("#E2E8F0"));
        if (document == null) return;
        if (needsFit) fitPage();

        InvoicePage page = document.getPage(currentPageIndex);
        viewport.applyToMatrix(drawMatrix);

        canvas.save();
        canvas.concat(drawMatrix);

        float w = document.getPageWidthPt();
        float h = document.getPageHeightPt();
        canvas.drawRect(3f, 4f, w + 3f, h + 4f, shadowPaint);

        renderer.drawPage(canvas, document, page, previewInvoice, storeProfile, !previewMode);
        canvas.drawRect(0f, 0f, w, h, borderPaint);

        if (!previewMode) {
            drawSnapGuides(canvas, w, h);
            InvoiceElement sel = selectionController.getSelectedElement(page);
            if (sel != null && sel.isVisible()) {
                drawSelectionOverlay(canvas, sel, w, h);
            }
        }
        canvas.restore();
    }

    private void drawSnapGuides(Canvas canvas, float pageW, float pageH) {
        float invScale = 1f / Math.max(0.25f, viewport.getEffectiveScale());
        guidePaint.setStrokeWidth(1.2f * invScale);
        if (gestureController.activeGuideX != null) {
            float gx = gestureController.activeGuideX;
            canvas.drawLine(gx, 0f, gx, pageH, guidePaint);
        }
        if (gestureController.activeGuideY != null) {
            float gy = gestureController.activeGuideY;
            canvas.drawLine(0f, gy, pageW, gy, guidePaint);
        }
    }

    private void drawSelectionOverlay(Canvas canvas, InvoiceElement el, float pageW, float pageH) {
        float invScale = 1f / Math.max(0.25f, viewport.getEffectiveScale());
        float x1 = el.getX();
        float y1 = el.getY();
        float x2 = x1 + el.getWidth();
        float y2 = y1 + el.getHeight();
        float cx = (x1 + x2) / 2f;
        float cy = (y1 + y2) / 2f;

        boolean outOfBounds = x1 < 0f || y1 < 0f || x2 > pageW || y2 > pageH;

        canvas.save();
        if (Math.abs(el.getRotation()) > 0.01f) {
            canvas.rotate(el.getRotation(), cx, cy);
        }

        selPaint.setStrokeWidth(1.6f * invScale);
        selPaint.setColor(el.isLocked() ? Color.parseColor("#64748B") : com.client.mystore.utils.ThemeManager.primary(getContext()));
        canvas.drawRect(x1, y1, x2, y2, selPaint);

        if (outOfBounds) {
            warnPaint.setStrokeWidth(1.8f * invScale);
            canvas.drawRect(x1 - 2f * invScale, y1 - 2f * invScale,
                    x2 + 2f * invScale, y2 + 2f * invScale, warnPaint);
        }

        if (!el.isLocked()) {
            float hr = 5f * invScale;
            handleStrokePaint.setStrokeWidth(1.4f * invScale);

            float[] hx = {x1, cx, x2, x2, x2, cx, x1, x1};
            float[] hy = {y1, y1, y1, cy, y2, y2, y2, cy};
            for (int i = 0; i < 8; i++) {
                canvas.drawCircle(hx[i], hy[i], hr, handleFillPaint);
                canvas.drawCircle(hx[i], hy[i], hr, handleStrokePaint);
            }

            float rotY = y1 - Math.max(16f, 24f * invScale);
            canvas.drawLine(cx, y1, cx, rotY, selPaint);
            canvas.drawCircle(cx, rotY, hr * 1.15f, handleFillPaint);
            canvas.drawCircle(cx, rotY, hr * 1.15f, handleStrokePaint);
        }

        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            performClick();
        }
        return gestureController.onTouchEvent(event, previewMode);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        renderer.clearCache();
    }
}
