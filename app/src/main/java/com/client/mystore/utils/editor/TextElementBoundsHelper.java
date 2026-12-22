package com.client.mystore.utils.editor;

import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristic;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;

import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.models.editor.TextElement;

/**
 * Measures and updates {@link TextElement} bounding boxes using the exact same
 * {@link TextPaint} and {@link StaticLayout} settings as {@link InvoiceCanvasRenderer}
 * so selection rectangles and hit targets tightly wrap the rendered text.
 */
public final class TextElementBoundsHelper {

    public static final float MIN_TEXT_WIDTH_PT = 24f;
    public static final float MIN_TEXT_HEIGHT_PT = 14f;

    private TextElementBoundsHelper() {
    }

    public static TextPaint createTextPaint(TextElement te) {
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextSize(Math.max(6f, Math.min(72f, te.getFontSizePt())));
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
        return tp;
    }

    /**
     * Recalculates bounds for all {@code autoWidth} text elements across all pages of a document.
     */
    public static void recalculateDocumentTextBounds(InvoiceDocument document,
                                                   TaxInvoice invoice,
                                                   TaxInvoiceStoreProfile store) {
        if (document == null) return;
        for (InvoicePage page : document.getPages()) {
            for (InvoiceElement el : page.getElements()) {
                if (el instanceof TextElement && ((TextElement) el).isAutoWidth()) {
                    recalculateBounds((TextElement) el, document, invoice, store);
                }
            }
        }
    }

    public static void recalculateBounds(TextElement el,
                                         InvoiceDocument document,
                                         TaxInvoice invoice,
                                         TaxInvoiceStoreProfile store) {
        if (el == null) return;
        String text = (el instanceof DynamicInvoiceElement)
                ? DynamicFieldResolver.resolve((DynamicInvoiceElement) el, invoice, store)
                : el.getText();
        if (text == null || text.trim().isEmpty()) {
            text = (el.getLabel() != null && !el.getLabel().trim().isEmpty()) ? el.getLabel() : "Ag";
        }
        float maxW = document != null
                ? Math.max(80f, document.getPageWidthPt() - 2f * document.getMarginPt())
                : 540f;
        measureAndApply(el, text, maxW);
    }

    public static void measureAndApply(TextElement te, String text, float maxWidthPt) {
        if (te == null) return;
        String safeText = (text == null || text.isEmpty()) ? "Ag" : text;
        float pad = te.getPaddingPt();
        TextPaint tp = createTextPaint(te);

        float maxLineW = 0f;
        String[] lines = safeText.split("\\n", -1);
        for (String line : lines) {
            maxLineW = Math.max(maxLineW, tp.measureText(line));
        }
        te.setMeasuredTextWidth(maxLineW);

        if (te.isAutoWidth()) {
            float oldW = te.getWidth();
            float targetW = computeContentWidth(maxLineW, pad, maxWidthPt);
            if (oldW > 0f && Math.abs(oldW - targetW) > 0.5f) {
                if (TextElement.ALIGN_RIGHT.equals(te.getAlignment())) {
                    te.setX(te.getX() + (oldW - targetW));
                } else if (TextElement.ALIGN_CENTER.equals(te.getAlignment())) {
                    te.setX(te.getX() + (oldW - targetW) / 2f);
                }
            }
            te.setWidth(targetW);
        }

        float innerW = Math.max(8f, te.getWidth() - 2f * pad);
        Layout.Alignment align = Layout.Alignment.ALIGN_NORMAL;
        if (TextElement.ALIGN_CENTER.equals(te.getAlignment())) align = Layout.Alignment.ALIGN_CENTER;
        else if (TextElement.ALIGN_RIGHT.equals(te.getAlignment())) align = Layout.Alignment.ALIGN_OPPOSITE;

        TextDirectionHeuristic dir = TextDirectionHeuristics.FIRSTSTRONG_RTL;
        if (TextElement.DIR_RTL.equals(te.getTextDirection())) dir = TextDirectionHeuristics.RTL;
        else if (TextElement.DIR_LTR.equals(te.getTextDirection())) dir = TextDirectionHeuristics.LTR;

        StaticLayout sl = StaticLayout.Builder.obtain(
                        safeText, 0, safeText.length(), tp, Math.max(8, Math.round(innerW)))
                .setAlignment(align)
                .setLineSpacing(0f, Math.max(1.05f, te.getLineSpacingMult()))
                .setIncludePad(true)
                .setTextDirection(dir)
                .build();

        float textH = sl.getHeight();
        te.setMeasuredTextHeight(textH);

        float neededH = Math.max(MIN_TEXT_HEIGHT_PT, textH + 2f * pad);
        if (te.isAutoWidth()) {
            te.setHeight(neededH);
        } else if (neededH > te.getHeight()) {
            te.setHeight(neededH);
        }
    }

    /**
     * Pure helper to compute tight content width for JVM unit testing without Android TextPaint.
     */
    public static float computeContentWidth(float measuredTextWidth, float paddingPt, float maxWidthPt) {
        float safeTextW = Math.max(0f, measuredTextWidth);
        float safePad = Math.max(0f, paddingPt);
        return Math.min(Math.max(MIN_TEXT_WIDTH_PT, maxWidthPt),
                Math.max(MIN_TEXT_WIDTH_PT, safeTextW + 2f * safePad + 4f));
    }
}
