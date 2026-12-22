package com.client.mystore.utils.editor;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristic;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.util.LruCache;

import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceItem;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.client.mystore.models.editor.ImageElement;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.models.editor.LineElement;
import com.client.mystore.models.editor.ShapeElement;
import com.client.mystore.models.editor.TableElement;
import com.client.mystore.models.editor.TextElement;

import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * Unified Canvas renderer for {@link InvoicePage}.
 * Supports full typography, RTL/LTR directionality, aspect-ratio-safe image cropping/rounding,
 * horizontal/vertical lines, shapes, and overflow detection without clipping text.
 */
public class InvoiceCanvasRenderer {

    private final LruCache<String, Bitmap> bitmapCache = new LruCache<>(16);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint overflowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public InvoiceCanvasRenderer() {
        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setColor(Color.parseColor("#93C5FD"));
        guidePaint.setStrokeWidth(0.8f);
        guidePaint.setPathEffect(new DashPathEffect(new float[]{4f, 4f}, 0f));

        overflowPaint.setStyle(Paint.Style.STROKE);
        overflowPaint.setColor(Color.parseColor("#EF4444"));
        overflowPaint.setStrokeWidth(1.0f);
        overflowPaint.setPathEffect(new DashPathEffect(new float[]{3f, 2f}, 0f));
    }

    public void clearCache() {
        bitmapCache.evictAll();
    }

    public void drawPage(Canvas canvas, InvoiceDocument doc, InvoicePage page,
                         TaxInvoice invoice, TaxInvoiceStoreProfile store, boolean editorMode) {
        if (canvas == null || doc == null || page == null) return;
        float w = doc.getPageWidthPt();
        float h = doc.getPageHeightPt();

        canvas.save();
        canvas.clipRect(0f, 0f, w, h);

        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(page.getBackgroundColor());
        canvas.drawRect(0f, 0f, w, h, paint);

        if (editorMode) {
            float m = doc.getMarginPt();
            canvas.drawRect(m, m, Math.max(m, w - m), Math.max(m, h - m), guidePaint);
        }

        List<InvoiceElement> ordered = page.getElementsSortedByZ();
        for (InvoiceElement el : ordered) {
            if (!el.isVisible()) continue;
            drawElement(canvas, el, invoice, store, editorMode);
        }

        canvas.restore();
    }

    private void drawElement(Canvas canvas, InvoiceElement el,
                             TaxInvoice invoice, TaxInvoiceStoreProfile store, boolean editorMode) {
        canvas.save();
        float cx = el.getX() + el.getWidth() / 2f;
        float cy = el.getY() + el.getHeight() / 2f;
        if (Math.abs(el.getRotation()) > 0.01f) {
            canvas.rotate(el.getRotation(), cx, cy);
        }

        int alpha = Math.round(el.getOpacity() * 255f);

        if (el instanceof DynamicInvoiceElement) {
            DynamicInvoiceElement dyn = (DynamicInvoiceElement) el;
            String resolved = DynamicFieldResolver.resolve(dyn, invoice, store);
            if (!resolved.isEmpty()) {
                drawTextBox(canvas, dyn, resolved, alpha, editorMode);
            }
        } else if (el instanceof TextElement) {
            TextElement te = (TextElement) el;
            drawTextBox(canvas, te, te.getText(), alpha, editorMode);
        } else if (el instanceof ImageElement) {
            drawImage(canvas, (ImageElement) el, store, alpha);
        } else if (el instanceof ShapeElement) {
            drawShape(canvas, (ShapeElement) el, alpha);
        } else if (el instanceof LineElement) {
            drawLine(canvas, (LineElement) el, alpha);
        } else if (el instanceof TableElement) {
            drawTable(canvas, (TableElement) el, invoice, alpha);
        }

        canvas.restore();
    }

    private void drawTextBox(Canvas canvas, TextElement te, String text, int alpha, boolean editorMode) {
        float pad = te.getPaddingPt();
        float innerW = Math.max(8f, te.getWidth() - 2f * pad);

        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(te.getTextColor());
        tp.setAlpha(alpha);
        tp.setTextSize(te.getFontSizePt());
        tp.setLetterSpacing(te.getLetterSpacing());

        Typeface base = Typeface.DEFAULT;
        if (TextElement.FONT_SANS.equals(te.getFontFamily())) base = Typeface.SANS_SERIF;
        else if (TextElement.FONT_SERIF.equals(te.getFontFamily())) base = Typeface.SERIF;
        else if (TextElement.FONT_MONO.equals(te.getFontFamily())) base = Typeface.MONOSPACE;

        int style = Typeface.NORMAL;
        if (te.isBold() && te.isItalic()) style = Typeface.BOLD_ITALIC;
        else if (te.isBold()) style = Typeface.BOLD;
        else if (te.isItalic()) style = Typeface.ITALIC;
        tp.setTypeface(Typeface.create(base, style));
        tp.setUnderlineText(te.isUnderline());
        tp.setStrikeThruText(te.isStrikethrough());

        Layout.Alignment align = Layout.Alignment.ALIGN_NORMAL;
        if (TextElement.ALIGN_CENTER.equals(te.getAlignment())) align = Layout.Alignment.ALIGN_CENTER;
        else if (TextElement.ALIGN_RIGHT.equals(te.getAlignment())) align = Layout.Alignment.ALIGN_OPPOSITE;

        TextDirectionHeuristic dir = TextDirectionHeuristics.FIRSTSTRONG_RTL;
        if (TextElement.DIR_RTL.equals(te.getTextDirection())) dir = TextDirectionHeuristics.RTL;
        else if (TextElement.DIR_LTR.equals(te.getTextDirection())) dir = TextDirectionHeuristics.LTR;

        float safeLineSpacing = Math.max(1.05f, te.getLineSpacingMult());
        StaticLayout sl = StaticLayout.Builder.obtain(
                        text, 0, text.length(), tp, Math.max(8, Math.round(innerW)))
                .setAlignment(align)
                .setLineSpacing(0f, safeLineSpacing)
                .setIncludePad(true)
                .setTextDirection(dir)
                .build();

        float contentH = sl.getHeight() + 2f * pad;
        float boxH = Math.max(te.getHeight(), contentH);

        if (te.getBackgroundColor() != Color.TRANSPARENT) {
            paint.reset();
            paint.setAntiAlias(true);
            paint.setColor(te.getBackgroundColor());
            paint.setAlpha(alpha);
            RectF bg = new RectF(te.getX(), te.getY(), te.getX() + te.getWidth(), te.getY() + boxH);
            canvas.drawRoundRect(bg, te.getCornerRadiusPt(), te.getCornerRadiusPt(), paint);
        }

        float offsetY = pad;
        if (contentH <= te.getHeight()) {
            if (TextElement.VALIGN_CENTER.equals(te.getVerticalAlignment())) {
                offsetY = (te.getHeight() - sl.getHeight()) / 2f;
            } else if (TextElement.VALIGN_BOTTOM.equals(te.getVerticalAlignment())) {
                offsetY = Math.max(pad, te.getHeight() - sl.getHeight() - pad);
            }
        } else if (editorMode) {
            // Visual overflow warning without clipping text
            canvas.drawRect(te.getX(), te.getY(), te.getX() + te.getWidth(), te.getY() + te.getHeight(), overflowPaint);
        }

        canvas.save();
        canvas.translate(te.getX() + pad, te.getY() + offsetY);
        sl.draw(canvas);
        canvas.restore();
    }

    private void drawImage(Canvas canvas, ImageElement ie, TaxInvoiceStoreProfile store, int alpha) {
        String path = ImageElement.SOURCE_STORE_LOGO.equals(ie.getImageSource())
                ? (store != null ? store.logoPath : "")
                : ie.getImagePath();
        if (path == null || path.trim().isEmpty()) return;

        Bitmap bmp = loadCachedBitmap(path);
        if (bmp == null || bmp.getWidth() <= 0 || bmp.getHeight() <= 0) return;

        paint.reset();
        paint.setAntiAlias(true);
        paint.setFilterBitmap(true);
        paint.setAlpha(alpha);

        RectF box = new RectF(ie.getX(), ie.getY(), ie.getX() + ie.getWidth(), ie.getY() + ie.getHeight());
        canvas.save();
        if (ie.getCornerRadiusPt() > 0f) {
            Path clip = new Path();
            clip.addRoundRect(box, ie.getCornerRadiusPt(), ie.getCornerRadiusPt(), Path.Direction.CW);
            canvas.clipPath(clip);
        }

        if (ImageElement.SCALE_CENTER_CROP.equals(ie.getScaleMode())) {
            float viewRatio = ie.getWidth() / Math.max(1f, ie.getHeight());
            float bmpRatio = (float) bmp.getWidth() / bmp.getHeight();
            Rect src;
            if (bmpRatio > viewRatio) {
                int srcW = Math.round(bmp.getHeight() * viewRatio);
                int left = Math.max(0, (bmp.getWidth() - srcW) / 2);
                src = new Rect(left, 0, Math.min(bmp.getWidth(), left + srcW), bmp.getHeight());
            } else {
                int srcH = Math.round(bmp.getWidth() / viewRatio);
                int top = Math.max(0, (bmp.getHeight() - srcH) / 2);
                src = new Rect(0, top, bmp.getWidth(), Math.min(bmp.getHeight(), top + srcH));
            }
            canvas.drawBitmap(bmp, src, box, paint);
        } else {
            float ratio = Math.min(ie.getWidth() / bmp.getWidth(), ie.getHeight() / bmp.getHeight());
            float dw = bmp.getWidth() * ratio;
            float dh = bmp.getHeight() * ratio;
            float dx = ie.getX() + (ie.getWidth() - dw) / 2f;
            float dy = ie.getY() + (ie.getHeight() - dh) / 2f;
            canvas.drawBitmap(bmp, null, new RectF(dx, dy, dx + dw, dy + dh), paint);
        }
        canvas.restore();
    }

    private Bitmap loadCachedBitmap(String path) {
        Bitmap cached = bitmapCache.get(path);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        File f = new File(path);
        if (!f.exists()) return null;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, opts);
        int sample = 1;
        while (opts.outWidth / sample > 1024 || opts.outHeight / sample > 1024) {
            sample *= 2;
        }
        BitmapFactory.Options loadOpts = new BitmapFactory.Options();
        loadOpts.inSampleSize = sample;
        Bitmap decoded = BitmapFactory.decodeFile(path, loadOpts);
        if (decoded != null) {
            bitmapCache.put(path, decoded);
        }
        return decoded;
    }

    private void drawShape(Canvas canvas, ShapeElement se, int alpha) {
        RectF rect = new RectF(se.getX(), se.getY(), se.getX() + se.getWidth(), se.getY() + se.getHeight());
        if (se.getFillColor() != Color.TRANSPARENT) {
            paint.reset();
            paint.setAntiAlias(true);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(se.getFillColor());
            paint.setAlpha(alpha);
            if (ShapeElement.SHAPE_CIRCLE.equals(se.getShapeType())) {
                canvas.drawOval(rect, paint);
            } else {
                canvas.drawRoundRect(rect, se.getCornerRadiusPt(), se.getCornerRadiusPt(), paint);
            }
        }
        if (se.getStrokeWidthPt() > 0f && se.getStrokeColor() != Color.TRANSPARENT) {
            paint.reset();
            paint.setAntiAlias(true);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(se.getStrokeColor());
            paint.setStrokeWidth(se.getStrokeWidthPt());
            paint.setAlpha(alpha);
            if (ShapeElement.SHAPE_CIRCLE.equals(se.getShapeType())) {
                canvas.drawOval(rect, paint);
            } else {
                canvas.drawRoundRect(rect, se.getCornerRadiusPt(), se.getCornerRadiusPt(), paint);
            }
        }
    }

    private void drawLine(Canvas canvas, LineElement le, int alpha) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(le.getStrokeColor());
        paint.setStrokeWidth(le.getStrokeWidthPt());
        paint.setAlpha(alpha);
        if (le.isDashed()) {
            paint.setPathEffect(new DashPathEffect(new float[]{4f, 4f}, 0f));
        }
        if (LineElement.ORIENT_VERTICAL.equals(le.getOrientation())) {
            float midX = le.getX() + le.getWidth() / 2f;
            canvas.drawLine(midX, le.getY(), midX, le.getY() + le.getHeight(), paint);
        } else {
            float midY = le.getY() + le.getHeight() / 2f;
            canvas.drawLine(le.getX(), midY, le.getX() + le.getWidth(), midY, paint);
        }
    }

    private void drawTable(Canvas canvas, TableElement te, TaxInvoice invoice, int alpha) {
        float x = te.getX();
        float y = te.getY();
        float w = te.getWidth();
        float fontSize = te.getFontSizePt();
        float pad = te.getCellPaddingPt();

        float wQty = te.isShowColQty() ? w * 0.10f : 0f;
        float wUnit = te.isShowColUnit() ? w * 0.10f : 0f;
        float wPrice = te.isShowColUnitPrice() ? w * 0.15f : 0f;
        float wDisc = te.isShowColDiscount() ? w * 0.11f : 0f;
        float wVat = te.isShowColVat() ? w * 0.10f : 0f;
        float wTotal = te.isShowColTotal() ? w * 0.17f : 0f;
        float wDesc = Math.max(40f, w - wQty - wUnit - wPrice - wDisc - wVat - wTotal);

        float xQty = x + wDesc;
        float xUnit = xQty + wQty;
        float xPrice = xUnit + wUnit;
        float xDisc = xPrice + wPrice;
        float xVat = xDisc + wDisc;
        float xTotal = xVat + wVat;

        float th = 16f + 2f * pad;
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(te.getHeaderBgColor());
        paint.setAlpha(alpha);
        canvas.drawRect(x, y, x + w, y + th, paint);

        drawCellText(canvas, "Désignation", x + pad, y + pad, wDesc - 2 * pad, fontSize, te.getHeaderTextColor(), true, Layout.Alignment.ALIGN_NORMAL, alpha);
        if (wQty > 0) drawCellText(canvas, "Qté", xQty + 2f, y + pad, wQty - 4f, fontSize, te.getHeaderTextColor(), true, Layout.Alignment.ALIGN_CENTER, alpha);
        if (wUnit > 0) drawCellText(canvas, "Unité", xUnit + 2f, y + pad, wUnit - 4f, fontSize, te.getHeaderTextColor(), true, Layout.Alignment.ALIGN_CENTER, alpha);
        if (wPrice > 0) drawCellText(canvas, "Prix H.T", xPrice + 2f, y + pad, wPrice - pad, fontSize, te.getHeaderTextColor(), true, Layout.Alignment.ALIGN_OPPOSITE, alpha);
        if (wDisc > 0) drawCellText(canvas, "Remise", xDisc + 2f, y + pad, wDisc - 4f, fontSize, te.getHeaderTextColor(), true, Layout.Alignment.ALIGN_OPPOSITE, alpha);
        if (wVat > 0) drawCellText(canvas, "TVA", xVat + 2f, y + pad, wVat - 4f, fontSize, te.getHeaderTextColor(), true, Layout.Alignment.ALIGN_CENTER, alpha);
        if (wTotal > 0) drawCellText(canvas, "Total H.T", xTotal + 2f, y + pad, wTotal - pad, fontSize, te.getHeaderTextColor(), true, Layout.Alignment.ALIGN_OPPOSITE, alpha);

        float curY = y + th;
        List<TaxInvoiceItem> items = invoice != null ? invoice.getItems() : null;
        if (items != null) {
            for (TaxInvoiceItem item : items) {
                StaticLayout descSl = buildCellLayout(item.getDesignation(), wDesc - 2 * pad, fontSize, te.getRowTextColor(), false, Layout.Alignment.ALIGN_NORMAL, alpha);
                float rowH = Math.max(16f + pad, descSl.getHeight() + 2 * pad);
                drawLayoutAt(canvas, descSl, x + pad, curY + pad);
                if (wQty > 0) drawCellText(canvas, formatQty(item.getQuantity()), xQty + 2f, curY + pad, wQty - 4f, fontSize, te.getRowTextColor(), false, Layout.Alignment.ALIGN_CENTER, alpha);
                if (wUnit > 0) drawCellText(canvas, item.getUnit(), xUnit + 2f, curY + pad, wUnit - 4f, fontSize, te.getRowTextColor(), false, Layout.Alignment.ALIGN_CENTER, alpha);
                if (wPrice > 0) drawCellText(canvas, formatMoney(item.getUnitPrice()), xPrice + 2f, curY + pad, wPrice - pad, fontSize, te.getRowTextColor(), false, Layout.Alignment.ALIGN_OPPOSITE, alpha);
                if (wDisc > 0) drawCellText(canvas, item.getLineDiscount() > 0 ? formatMoney(item.getLineDiscount()) : "-", xDisc + 2f, curY + pad, wDisc - 4f, fontSize, te.getRowTextColor(), false, Layout.Alignment.ALIGN_OPPOSITE, alpha);
                if (wVat > 0) {
                    String vat = item.isExempt() ? "Exon." : String.format(Locale.US, "%.0f%%", item.getVatRate());
                    drawCellText(canvas, vat, xVat + 2f, curY + pad, wVat - 4f, fontSize, te.getRowTextColor(), false, Layout.Alignment.ALIGN_CENTER, alpha);
                }
                if (wTotal > 0) drawCellText(canvas, formatMoney(item.getLineNetHt()), xTotal + 2f, curY + pad, wTotal - pad, fontSize, te.getRowTextColor(), false, Layout.Alignment.ALIGN_OPPOSITE, alpha);

                curY += rowH;
                paint.reset();
                paint.setAntiAlias(true);
                paint.setColor(Color.parseColor("#E2E8F0"));
                paint.setStrokeWidth(0.6f);
                paint.setAlpha(alpha);
                canvas.drawLine(x, curY, x + w, curY, paint);
            }
        }

        float bottom = Math.max(curY, y + th);
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(te.getBorderColor());
        paint.setStrokeWidth(te.getBorderWidthPt());
        paint.setAlpha(alpha);
        canvas.drawRect(x, y, x + w, bottom, paint);
        canvas.drawLine(x, y + th, x + w, y + th, paint);
        if (wQty > 0) canvas.drawLine(xQty, y, xQty, bottom, paint);
        if (wUnit > 0) canvas.drawLine(xUnit, y, xUnit, bottom, paint);
        if (wPrice > 0) canvas.drawLine(xPrice, y, xPrice, bottom, paint);
        if (wDisc > 0) canvas.drawLine(xDisc, y, xDisc, bottom, paint);
        if (wVat > 0) canvas.drawLine(xVat, y, xVat, bottom, paint);
        if (wTotal > 0) canvas.drawLine(xTotal, y, xTotal, bottom, paint);
    }

    private void drawCellText(Canvas canvas, String text, float x, float y, float w,
                              float size, int color, boolean bold, Layout.Alignment align, int alpha) {
        drawLayoutAt(canvas, buildCellLayout(text, w, size, color, bold, align, alpha), x, y);
    }

    private StaticLayout buildCellLayout(String text, float w, float size, int color,
                                         boolean bold, Layout.Alignment align, int alpha) {
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(color);
        tp.setAlpha(alpha);
        tp.setTextSize(size);
        tp.setTypeface(bold ? Typeface.create(Typeface.DEFAULT, Typeface.BOLD) : Typeface.DEFAULT);
        String safe = text != null ? text : "";
        return StaticLayout.Builder.obtain(safe, 0, safe.length(), tp, Math.max(8, Math.round(w)))
                .setAlignment(align)
                .setIncludePad(true)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .build();
    }

    private void drawLayoutAt(Canvas canvas, StaticLayout sl, float x, float y) {
        canvas.save();
        canvas.translate(x, y);
        sl.draw(canvas);
        canvas.restore();
    }

    private static String formatMoney(double amount) {
        return String.format(Locale.FRANCE, "%,.2f", amount);
    }

    private static String formatQty(double qty) {
        if (Math.abs(qty - Math.round(qty)) < 0.001) {
            return String.valueOf(Math.round(qty));
        }
        return String.format(Locale.US, "%.2f", qty);
    }
}
