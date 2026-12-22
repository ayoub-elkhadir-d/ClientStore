package com.client.mystore.utils;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import android.text.BidiFormatter;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.client.mystore.R;
import com.client.mystore.models.InvoiceTemplate;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.SalesInvoiceItem;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Intelligent multi-size PDF generator, content-measuring fit-to-page layout engine,
 * thermal receipt renderer (80mm / 58mm), printer capability adapter, and share helper.
 */
public class InvoicePdfGenerator {

    public static final int A4_WIDTH = 595;
    public static final int A4_HEIGHT = 842;
    private static final int MARGIN = 36;
    private static final int ROW_HEIGHT = 24;

    private static final int COLOR_NAVY_DARK = 0xFF0F2D6B;
    private static final int COLOR_BLUE_PRIMARY = 0xFF0F3A8A;
    private static final int COLOR_BLUE_BRIGHT = 0xFF1D4ED8;
    private static final int COLOR_BLUE_WAVE_LIGHT = 0xFF3B82F6;
    private static final int COLOR_SOFT_BG = 0xFFEFF6FF;
    private static final int COLOR_BORDER = 0xFFCBD5E1;
    private static final int COLOR_ROW_DIVIDER = 0xFFE2E8F0;
    private static final int COLOR_TEXT_DARK = 0xFF0F172A;

    private static final float BASE_CONTENT_WIDTH = 539f; // 595 - 2*28
    private static final float MIN_READABLE_SCALE = 0.56f;

    public static class InvoiceRenderResult {
        public final File pdfFile;
        public final int pageCount;
        public final float scaleApplied;
        public final boolean scaledToFit;
        public final boolean readabilityWarning;
        public final String layoutSummary;

        public InvoiceRenderResult(File pdfFile, int pageCount, float scaleApplied,
                                   boolean scaledToFit, boolean readabilityWarning,
                                   String layoutSummary) {
            this.pdfFile = pdfFile;
            this.pageCount = pageCount;
            this.scaleApplied = scaleApplied;
            this.scaledToFit = scaledToFit;
            this.readabilityWarning = readabilityWarning;
            this.layoutSummary = layoutSummary;
        }
    }

    public static int computePageCount(int itemCount, int itemsFirstPage, int itemsPerContinuationPage) {
        if (itemCount <= itemsFirstPage) return 1;
        int remaining = itemCount - itemsFirstPage;
        int extra = (remaining + itemsPerContinuationPage - 1) / Math.max(1, itemsPerContinuationPage);
        return 1 + extra;
    }

    public static File generateBonDeCommandePdf(Context context, SalesInvoice invoice,
                                                StoreProfileManager profile) throws IOException {
        return generateBonDeCommandePdf(context, invoice, profile, PaperConfig.load(context)).pdfFile;
    }

    public static File generateBonDeCommandePdf(Context context, SalesInvoice invoice,
                                                StoreProfileManager profile,
                                                int pageWidth, int pageHeight) throws IOException {
        PaperConfig cfg = new PaperConfig(
                PaperConfig.PRESET_CUSTOM,
                pageWidth * 25.4f / 72f,
                pageHeight * 25.4f / 72f,
                false,
                false,
                8f
        );
        return generateBonDeCommandePdf(context, invoice, profile, cfg).pdfFile;
    }

    public static InvoiceRenderResult generateBonDeCommandePdf(Context context,
                                                               SalesInvoice invoice,
                                                               StoreProfileManager profile,
                                                               PaperConfig config) throws IOException {
        String design = (profile != null) ? profile.getInvoiceDesignTemplate() : StoreProfileManager.DESIGN_BLUE;
        return generateBonDeCommandePdf(context, invoice, profile, config, design);
    }

    public static InvoiceRenderResult generateBonDeCommandePdf(Context context,
                                                               SalesInvoice invoice,
                                                               StoreProfileManager profile,
                                                               PaperConfig config,
                                                               String designTemplate) throws IOException {
        PaperConfig safeCfg = config != null ? config : PaperConfig.forPreset(PaperConfig.PRESET_A4);
        boolean isClassic = StoreProfileManager.DESIGN_CLASSIC.equals(designTemplate);
        if (safeCfg.isThermal()) {
            return renderThermalPdf(context, invoice, profile, safeCfg, isClassic);
        }
        return renderSheetPdf(context, invoice, profile, safeCfg, isClassic);
    }

    // =========================================================================
    // STANDARD / CUSTOM SHEET RENDERER (A4, A5, A6, Landscape, Custom)
    // =========================================================================

    private static InvoiceRenderResult renderSheetPdf(Context context,
                                                      SalesInvoice invoice,
                                                      StoreProfileManager profile,
                                                      PaperConfig config,
                                                      boolean isClassic) throws IOException {
        int pageW = config.getPageWidthPt();
        int pageH = config.getPageHeightPt();
        if (pageH <= 0) {
            pageH = Math.round(pageW * 1.414f);
        }
        float margin = config.getMarginPt();
        float availW = Math.max(140f, pageW - 2f * margin);
        float availH = Math.max(200f, pageH - 2f * margin);

        boolean rtl = LocaleManager.isRtl(context);
        String currency = context.getString(R.string.bon_doc_currency_short);

        // Measure actual wrapped heights at base design width (539pt)
        List<SalesInvoiceItem> items = invoice.getItems() != null ? invoice.getItems() : new ArrayList<>();
        boolean hasDiscount = invoice.getDiscountAmount() > 0.001;

        TextPaint measureBody = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        measureBody.setTextSize(11.5f);
        TextPaint measureBold = new TextPaint(measureBody);
        measureBold.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        float baseCol1W = BASE_CONTENT_WIDTH * 0.46f - 18f;
        List<Float> baseRowHeights = new ArrayList<>();
        float totalRowsBaseH = 0f;
        for (SalesInvoiceItem item : items) {
            StaticLayout nameLayout = buildStaticLayout(
                    item.getProductNameSnapshot(), measureBody, Math.round(baseCol1W), Layout.Alignment.ALIGN_CENTER, rtl);
            float rh = Math.max(28f, nameLayout.getHeight() + 12f);
            baseRowHeights.add(rh);
            totalRowsBaseH += rh;
        }
        if (items.isEmpty()) {
            totalRowsBaseH = 28f;
        }

        List<String> customerCols = buildCustomerColumns(context, invoice, rtl);
        float baseCustColW = (BASE_CONTENT_WIDTH / Math.max(1, customerCols.size())) - 14f;
        float maxCustColH = 0f;
        for (String colText : customerCols) {
            StaticLayout colLayout = buildStaticLayout(
                    colText, measureBody, Math.round(baseCustColW), Layout.Alignment.ALIGN_CENTER, rtl);
            maxCustColH = Math.max(maxCustColH, colLayout.getHeight());
        }
        float baseCustBoxH = Math.max(36f, maxCustColH + 18f);

        int payExtraRows = getPaymentExtraRows(invoice);
        float baseHeaderH = 162f + baseCustBoxH; // top wave + title/logo + info bar + customer card + spacing
        float baseTableHeaderH = 32f;
        float baseTotalsH = (hasDiscount ? 98f : 38f) + (payExtraRows * 29f);
        float baseFooterWaveH = 36f;

        float totalNaturalBaseH = baseHeaderH + baseTableHeaderH + totalRowsBaseH + 18f + baseTotalsH + baseFooterWaveH;

        float widthScale = availW / BASE_CONTENT_WIDTH;
        float fitScale = Math.min(availW / BASE_CONTENT_WIDTH, availH / totalNaturalBaseH);

        float chosenScale;
        boolean scaledToFit = false;
        boolean readabilityWarning = false;

        if (totalNaturalBaseH * widthScale <= availH) {
            chosenScale = widthScale;
        } else if (fitScale >= MIN_READABLE_SCALE) {
            chosenScale = fitScale;
            scaledToFit = true;
        } else {
            chosenScale = Math.max(widthScale, MIN_READABLE_SCALE);
            // If widthScale itself is below MIN_READABLE_SCALE (e.g. A6), use widthScale with multi-page & readable floor
            if (widthScale < MIN_READABLE_SCALE) {
                chosenScale = Math.max(0.48f, widthScale);
            }
            readabilityWarning = true;
        }

        float s = chosenScale;
        float drawContentW = Math.min(availW, BASE_CONTENT_WIDTH * s);
        float leftOffset = margin + (availW - drawContentW) / 2f;

        float topWaveH = 34f * s;
        float bottomWaveH = 34f * s;
        float headerBlockH = 64f * s;
        float infoBarH = 32f * s;
        float customerTabH = 21f * s;
        float customerBoxH = baseCustBoxH * s;
        float tableHeaderH = 30f * s;
        float totalsRowH = 29f * s;
        float totalsFinalH = 36f * s;
        float totalsBoxH = (hasDiscount ? (totalsRowH * 2f) : 0f) + totalsFinalH + (payExtraRows * totalsRowH);

        float firstPageTableY = margin + topWaveH + headerBlockH + 10f * s + infoBarH + 10f * s
                + customerTabH * 0.55f + customerBoxH + 12f * s;
        float contHeaderY = margin + topWaveH + 24f * s;
        float usableBottomY = pageH - margin - bottomWaveH - 8f * s;

        // Build exact page partitions using measured row heights
        List<int[]> pageRanges = new ArrayList<>();
        int idx = 0;
        int pNum = 0;
        while (idx < items.size() || pNum == 0) {
            pNum++;
            float tableTop = (pNum == 1) ? firstPageTableY : contHeaderY;
            float maxForRowsWithTotals = usableBottomY - tableTop - tableHeaderH - totalsBoxH - 12f * s;
            float maxForRowsOnly = usableBottomY - tableTop - tableHeaderH - 6f * s;

            float accH = 0f;
            int start = idx;
            while (idx < items.size()) {
                float nextH = baseRowHeights.get(idx) * s;
                if (accH + nextH <= maxForRowsOnly || idx == start) {
                    accH += nextH;
                    idx++;
                } else {
                    break;
                }
            }
            if (idx == items.size() && accH <= maxForRowsWithTotals) {
                pageRanges.add(new int[]{start, idx, 1});
            } else {
                pageRanges.add(new int[]{start, idx, 0});
                if (idx == items.size()) {
                    pageRanges.add(new int[]{idx, idx, 1});
                }
            }
        }

        PdfDocument doc = new PdfDocument();
        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);

        TextPaint titleDarkPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        titleDarkPaint.setColor(COLOR_NAVY_DARK);
        titleDarkPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        TextPaint subDarkPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        subDarkPaint.setColor(COLOR_BLUE_PRIMARY);
        subDarkPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        TextPaint bodyPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(COLOR_TEXT_DARK);
        bodyPaint.setTextSize(Math.max(7.2f, 11.5f * s));

        TextPaint boldBodyPaint = new TextPaint(bodyPaint);
        boldBodyPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        TextPaint whiteBoldPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        whiteBoldPaint.setColor(Color.WHITE);
        whiteBoldPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        int totalPages = pageRanges.size();
        for (int p = 0; p < totalPages; p++) {
            int[] range = pageRanges.get(p);
            int startIdx = range[0];
            int endIdx = range[1];
            boolean drawTotals = range[2] == 1;

            PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, p + 1).create());
            Canvas c = page.getCanvas();
            c.drawColor(Color.WHITE);

            if (!isClassic) {
                drawTopWave(c, pageW, margin + topWaveH * 0.85f, fillPaint);
                drawBottomWave(c, pageW, pageH, margin + bottomWaveH * 0.85f, fillPaint);
            }

            float tableTopY;
            if (p == 0) {
                String storeName = (profile != null && !profile.getStoreName().trim().isEmpty())
                        ? profile.getStoreName().trim() : "MyStore";
                String storePhone = (profile != null) ? profile.getPhone().trim() : "";
                String storeAddr = (profile != null) ? profile.getAddress().trim() : "";
                String storeEmail = (profile != null) ? profile.getEmail().trim() : "";

                float storeAreaW = drawContentW * 0.56f;
                float docAreaW = drawContentW * 0.40f;
                float storeAreaX = rtl ? (leftOffset + drawContentW - storeAreaW) : leftOffset;
                float docAreaX = rtl ? leftOffset : (leftOffset + drawContentW - docAreaW);

                if (isClassic) {
                    // TEMPLATE 1: Classic Minimal White & Black
                    float headerTopY = margin + 4f * s;
                    float logoSize = 36f * s;
                    float logoGap = 8f * s;
                    boolean hasLogo = profile != null && !profile.getLogoPath().isEmpty();
                    Bitmap logoBmp = hasLogo ? BitmapFactory.decodeFile(profile.getLogoPath()) : null;
                    if (logoBmp != null) {
                        float lx = rtl ? (storeAreaX + storeAreaW - logoSize) : storeAreaX;
                        c.drawBitmap(logoBmp, null, new RectF(lx, headerTopY + 2f * s,
                                lx + logoSize, headerTopY + 2f * s + logoSize), null);
                        logoBmp.recycle();
                    }

                    int storeTextW = Math.max(40, Math.round(logoBmp != null ? (storeAreaW - logoSize - logoGap) : storeAreaW));
                    float storeTextX = (logoBmp != null && !rtl) ? (storeAreaX + logoSize + logoGap) : storeAreaX;

                    titleDarkPaint.setColor(COLOR_TEXT_DARK);
                    titleDarkPaint.setTextSize(Math.max(11f, 18f * s));
                    StaticLayout storeNameSl = buildStaticLayout(storeName, titleDarkPaint, storeTextW, Layout.Alignment.ALIGN_NORMAL, rtl);
                    bodyPaint.setTextSize(Math.max(7f, 9.5f * s));
                    List<StaticLayout> metaLayouts = new ArrayList<>();
                    if (!storePhone.isEmpty()) {
                        metaLayouts.add(buildStaticLayout(wrapBidi(context.getString(R.string.bon_doc_phone_format, storePhone), rtl),
                                bodyPaint, storeTextW, Layout.Alignment.ALIGN_NORMAL, rtl));
                    }
                    if (!storeAddr.isEmpty()) {
                        metaLayouts.add(buildStaticLayout(wrapBidi(context.getString(R.string.bon_doc_address_format, storeAddr), rtl),
                                bodyPaint, storeTextW, Layout.Alignment.ALIGN_NORMAL, rtl));
                    }
                    if (!storeEmail.isEmpty()) {
                        metaLayouts.add(buildStaticLayout(storeEmail, bodyPaint, storeTextW, Layout.Alignment.ALIGN_NORMAL, rtl));
                    }

                    float curStoreY = headerTopY + 2f * s;
                    c.save();
                    c.translate(storeTextX, curStoreY);
                    storeNameSl.draw(c);
                    c.restore();
                    curStoreY += storeNameSl.getHeight() + 3f * s;
                    for (StaticLayout msl : metaLayouts) {
                        c.save();
                        c.translate(storeTextX, curStoreY);
                        msl.draw(c);
                        c.restore();
                        curStoreY += msl.getHeight() + 2f * s;
                    }
                    float storeBottomY = Math.max(headerTopY + (logoBmp != null ? logoSize + 4f * s : 0f), curStoreY);

                    // Document Title Area
                    boolean isReceipt = isPaymentReceipt(invoice);
                    String docTitleStr = context.getString(isReceipt ? R.string.receipt_doc_title : R.string.bon_doc_title);
                    titleDarkPaint.setTextSize(Math.max(11f, 19f * s));
                    StaticLayout docTitleSl = buildStaticLayout(docTitleStr,
                            titleDarkPaint, Math.round(docAreaW), Layout.Alignment.ALIGN_OPPOSITE, rtl);

                    float titleYOffset = Math.max(4f * s, (storeBottomY - headerTopY - docTitleSl.getHeight()) / 2f);
                    c.save();
                    c.translate(docAreaX, headerTopY + titleYOffset);
                    docTitleSl.draw(c);
                    c.restore();
                    float docBottomY = headerTopY + titleYOffset + docTitleSl.getHeight() + 4f * s;

                    float dividerX = leftOffset + (rtl ? docAreaW + 8f * s : storeAreaW + 8f * s);
                    float rule1Y = Math.max(storeBottomY, docBottomY) + 6f * s;
                    strokePaint.setColor(0xFF334155);
                    strokePaint.setStrokeWidth(Math.max(0.9f, 1.1f * s));
                    c.drawLine(dividerX, headerTopY + 2f * s, dividerX, rule1Y - 4f * s, strokePaint);
                    c.drawLine(leftOffset, rule1Y, leftOffset + drawContentW, rule1Y, strokePaint);

                    // Invoice No | Date | Time row
                    float infoRowY = rule1Y + 18f * s;
                    String dateStr = formatDateOnly(invoice);
                    String timeStr = formatTimeOnly(invoice);
                    boldBodyPaint.setTextSize(Math.max(7.2f, 10.5f * s));
                    String numLabel = wrapBidi(context.getString(
                            isReceipt ? R.string.receipt_doc_number_format : R.string.bon_doc_number_format,
                            invoice.getInvoiceNumber()), rtl);
                    String dateLabel = wrapBidi(context.getString(R.string.bon_doc_date_format, dateStr), rtl);
                    String timeLabel = wrapBidi(context.getString(R.string.bon_doc_time_format, timeStr), rtl);

                    if (rtl) {
                        boldBodyPaint.setTextAlign(Paint.Align.RIGHT);
                        c.drawText(numLabel, leftOffset + drawContentW, infoRowY, boldBodyPaint);
                        boldBodyPaint.setTextAlign(Paint.Align.CENTER);
                        c.drawText(dateLabel, leftOffset + drawContentW * 0.50f, infoRowY, boldBodyPaint);
                        boldBodyPaint.setTextAlign(Paint.Align.LEFT);
                        c.drawText(timeLabel, leftOffset, infoRowY, boldBodyPaint);
                    } else {
                        boldBodyPaint.setTextAlign(Paint.Align.LEFT);
                        c.drawText(numLabel, leftOffset, infoRowY, boldBodyPaint);
                        boldBodyPaint.setTextAlign(Paint.Align.CENTER);
                        c.drawText(dateLabel, leftOffset + drawContentW * 0.50f, infoRowY, boldBodyPaint);
                        boldBodyPaint.setTextAlign(Paint.Align.RIGHT);
                        c.drawText(timeLabel, leftOffset + drawContentW, infoRowY, boldBodyPaint);
                    }

                    float rule2Y = infoRowY + 12f * s;
                    c.drawLine(leftOffset, rule2Y, leftOffset + drawContentW, rule2Y, strokePaint);

                    // Customer Info Row (evenly distributed columns)
                    float custTopY = rule2Y + 8f * s;
                    bodyPaint.setTextAlign(Paint.Align.LEFT);
                    bodyPaint.setTextSize(Math.max(7.2f, 10.5f * s));
                    float custRowH = drawEvenCustomerColumns(
                            c, customerCols, leftOffset, custTopY, drawContentW, 0f, s,
                            bodyPaint, strokePaint, 0xFFCBD5E1, rtl);

                    float rule3Y = custTopY + custRowH + 8f * s;
                    strokePaint.setColor(0xFF475569);
                    c.drawLine(leftOffset, rule3Y, leftOffset + drawContentW, rule3Y, strokePaint);
                    tableTopY = rule3Y + 10f * s;
                } else {
                    // TEMPLATE 2: Blue Identity
                    float headerTopY = margin + topWaveH * 0.55f;
                    float logoSize = 36f * s;
                    float logoGap = 8f * s;
                    boolean hasLogo = profile != null && !profile.getLogoPath().isEmpty();
                    Bitmap logoBmp = hasLogo ? BitmapFactory.decodeFile(profile.getLogoPath()) : null;
                    if (logoBmp != null) {
                        float lx = rtl ? (storeAreaX + storeAreaW - logoSize) : storeAreaX;
                        c.drawBitmap(logoBmp, null, new RectF(lx, headerTopY + 4f * s,
                                lx + logoSize, headerTopY + 4f * s + logoSize), null);
                        logoBmp.recycle();
                    }

                    int storeTextW = Math.max(40, Math.round(logoBmp != null ? (storeAreaW - logoSize - logoGap) : storeAreaW));
                    float storeTextX = (logoBmp != null && !rtl) ? (storeAreaX + logoSize + logoGap) : storeAreaX;

                    titleDarkPaint.setColor(COLOR_NAVY_DARK);
                    titleDarkPaint.setTextSize(Math.max(10.5f, 17.5f * s));
                    StaticLayout storeNameSl = buildStaticLayout(storeName, titleDarkPaint, storeTextW, Layout.Alignment.ALIGN_NORMAL, rtl);

                    subDarkPaint.setColor(COLOR_BLUE_PRIMARY);
                    subDarkPaint.setTextSize(Math.max(7f, 9.2f * s));
                    List<StaticLayout> metaLayouts = new ArrayList<>();
                    if (!storePhone.isEmpty()) {
                        metaLayouts.add(buildStaticLayout(wrapBidi(context.getString(R.string.bon_doc_phone_format, storePhone), rtl),
                                subDarkPaint, storeTextW, Layout.Alignment.ALIGN_NORMAL, rtl));
                    }
                    if (!storeAddr.isEmpty()) {
                        metaLayouts.add(buildStaticLayout(wrapBidi(context.getString(R.string.bon_doc_address_format, storeAddr), rtl),
                                subDarkPaint, storeTextW, Layout.Alignment.ALIGN_NORMAL, rtl));
                    }
                    if (!storeEmail.isEmpty()) {
                        metaLayouts.add(buildStaticLayout(storeEmail, subDarkPaint, storeTextW, Layout.Alignment.ALIGN_NORMAL, rtl));
                    }

                    float curStoreY = headerTopY + 4f * s;
                    c.save();
                    c.translate(storeTextX, curStoreY);
                    storeNameSl.draw(c);
                    c.restore();
                    curStoreY += storeNameSl.getHeight() + 3f * s;
                    for (StaticLayout msl : metaLayouts) {
                        c.save();
                        c.translate(storeTextX, curStoreY);
                        msl.draw(c);
                        c.restore();
                        curStoreY += msl.getHeight() + 2f * s;
                    }
                    float storeBottomY = Math.max(headerTopY + (logoBmp != null ? logoSize + 4f * s : 0f), curStoreY);

                    // Document Pill Area (single clear title, no duplicate subtitle)
                    boolean isReceipt = isPaymentReceipt(invoice);
                    String docTitleStr = context.getString(isReceipt ? R.string.receipt_doc_title : R.string.bon_doc_title);
                    RectF titlePillRect = new RectF(docAreaX, headerTopY + 2f * s,
                            docAreaX + docAreaW, headerTopY + 50f * s);
                    fillPaint.setShader(null);
                    fillPaint.setColor(COLOR_BLUE_PRIMARY);
                    c.drawRoundRect(titlePillRect, 10f * s, 10f * s, fillPaint);

                    whiteBoldPaint.setTextAlign(Paint.Align.CENTER);
                    whiteBoldPaint.setTextSize(Math.max(9.5f, 16.5f * s));
                    Paint.FontMetrics fm = whiteBoldPaint.getFontMetrics();
                    float pillTextY = titlePillRect.centerY() - (fm.ascent + fm.descent) / 2f;
                    c.drawText(docTitleStr, titlePillRect.centerX(), pillTextY, whiteBoldPaint);

                    float dividerX = leftOffset + (rtl ? docAreaW + 8f * s : storeAreaW + 8f * s);
                    float infoBarY = Math.max(storeBottomY, headerTopY + 52f * s) + 8f * s;
                    strokePaint.setColor(COLOR_BORDER);
                    strokePaint.setStrokeWidth(Math.max(0.8f, 1.1f * s));
                    c.drawLine(dividerX, headerTopY + 4f * s, dividerX, infoBarY - 6f * s, strokePaint);

                    // Info bar directly below header
                    RectF infoRect = new RectF(leftOffset, infoBarY, leftOffset + drawContentW, infoBarY + infoBarH);
                    fillPaint.setColor(COLOR_SOFT_BG);
                    c.drawRoundRect(infoRect, 9f * s, 9f * s, fillPaint);
                    c.drawRoundRect(infoRect, 9f * s, 9f * s, strokePaint);

                    float div1X = leftOffset + drawContentW * 0.34f;
                    float div2X = leftOffset + drawContentW * 0.78f;
                    c.drawLine(div1X, infoBarY + 6f * s, div1X, infoBarY + infoBarH - 6f * s, strokePaint);
                    c.drawLine(div2X, infoBarY + 6f * s, div2X, infoBarY + infoBarH - 6f * s, strokePaint);

                    boldBodyPaint.setColor(COLOR_TEXT_DARK);
                    boldBodyPaint.setTextSize(Math.max(7.5f, 12f * s));
                    boldBodyPaint.setTextAlign(Paint.Align.CENTER);
                    c.drawText(invoice.getInvoiceNumber(), (leftOffset + div1X) / 2f,
                            infoBarY + infoBarH * 0.65f, boldBodyPaint);
                    c.drawText(formatInvoiceTimestamp(invoice), (div1X + div2X) / 2f,
                            infoBarY + infoBarH * 0.65f, boldBodyPaint);

                    // Customer card
                    float customerBarY = infoBarY + infoBarH + 10f * s;
                    float customerBoxY = customerBarY + customerTabH * 0.55f;
                    RectF custRect = new RectF(leftOffset, customerBoxY, leftOffset + drawContentW, customerBoxY + customerBoxH);
                    fillPaint.setColor(COLOR_SOFT_BG);
                    c.drawRoundRect(custRect, 9f * s, 9f * s, fillPaint);
                    c.drawRoundRect(custRect, 9f * s, 9f * s, strokePaint);

                    float tabW = 132f * s;
                    float tabLeft = rtl ? (leftOffset + drawContentW - tabW) : leftOffset;
                    RectF tabRect = new RectF(tabLeft, customerBarY, tabLeft + tabW, customerBarY + customerTabH);
                    fillPaint.setColor(COLOR_BLUE_PRIMARY);
                    c.drawRoundRect(tabRect, 9f * s, 9f * s, fillPaint);

                    whiteBoldPaint.setTextAlign(Paint.Align.CENTER);
                    whiteBoldPaint.setTextSize(Math.max(7.5f, 10.5f * s));
                    c.drawText(context.getString(R.string.bon_doc_customer_info), tabRect.centerX(), customerBarY + customerTabH * 0.70f, whiteBoldPaint);

                    bodyPaint.setTextAlign(Paint.Align.LEFT);
                    bodyPaint.setTextSize(Math.max(7.2f, 11f * s));
                    drawEvenCustomerColumns(
                            c, customerCols, leftOffset, customerBoxY + 5f * s, drawContentW,
                            customerBoxH - 5f * s, s, bodyPaint, strokePaint, COLOR_BORDER, rtl);

                    tableTopY = customerBoxY + customerBoxH + 12f * s;
                }
            } else {
                boldBodyPaint.setTextSize(Math.max(7.5f, 10.5f * s));
                String contLabel = wrapBidi(context.getString(
                        isPaymentReceipt(invoice) ? R.string.receipt_doc_continued_format : R.string.bon_doc_continued_format,
                        invoice.getInvoiceNumber()), rtl);
                String pageLabel = context.getString(R.string.bon_doc_page_format, p + 1, totalPages);
                if (rtl) {
                    boldBodyPaint.setTextAlign(Paint.Align.RIGHT);
                    c.drawText(contLabel, leftOffset + drawContentW, margin + topWaveH + 10f * s, boldBodyPaint);
                    boldBodyPaint.setTextAlign(Paint.Align.LEFT);
                    c.drawText(pageLabel, leftOffset, margin + topWaveH + 10f * s, boldBodyPaint);
                } else {
                    boldBodyPaint.setTextAlign(Paint.Align.LEFT);
                    c.drawText(contLabel, leftOffset, margin + topWaveH + 10f * s, boldBodyPaint);
                    boldBodyPaint.setTextAlign(Paint.Align.RIGHT);
                    c.drawText(pageLabel, leftOffset + drawContentW, margin + topWaveH + 10f * s, boldBodyPaint);
                }
                tableTopY = contHeaderY;
            }

            // 4-Column Products Table
            int rowCount = endIdx - startIdx;
            float tableBottomY = tableTopY;
            if (rowCount > 0 || p == 0) {
                float rowsTotalH = 0f;
                for (int i = startIdx; i < endIdx; i++) {
                    rowsTotalH += baseRowHeights.get(i) * s;
                }
                // Distribute extra space slightly if single page with few items
                float extraRowPad = 0f;
                if (drawTotals && p == 0 && rowCount > 0) {
                    float spaceLeft = usableBottomY - tableTopY - tableHeaderH - rowsTotalH - totalsBoxH - 18f * s;
                    if (spaceLeft > 20f * s) {
                        extraRowPad = Math.min(12f * s, (spaceLeft * 0.35f) / rowCount);
                        rowsTotalH += extraRowPad * rowCount;
                    }
                }
                if (rowCount == 0) rowsTotalH = 26f * s;

                float tableH = tableHeaderH + rowsTotalH;
                tableBottomY = tableTopY + tableH;

                float wProd = drawContentW * 0.46f;
                float wQty = drawContentW * 0.14f;
                float wUnit = drawContentW * 0.20f;
                float wTotal = drawContentW - wProd - wQty - wUnit;

                float xProd, xQty, xUnit, xTotal;
                float divA, divB, divC;
                if (rtl) {
                    // RTL (left-to-right on canvas): Total | UnitPrice | Qty | Product
                    xTotal = leftOffset;
                    xUnit = xTotal + wTotal;
                    xQty = xUnit + wUnit;
                    xProd = xQty + wQty;
                    divA = xUnit;
                    divB = xQty;
                    divC = xProd;
                } else {
                    // LTR (left-to-right on canvas): Product | Qty | UnitPrice | Total
                    xProd = leftOffset;
                    xQty = xProd + wProd;
                    xUnit = xQty + wQty;
                    xTotal = xUnit + wUnit;
                    divA = xQty;
                    divB = xUnit;
                    divC = xTotal;
                }

                RectF tableRect = new RectF(leftOffset, tableTopY, leftOffset + drawContentW, tableBottomY);
                fillPaint.setColor(Color.WHITE);
                c.drawRoundRect(tableRect, 9f * s, 9f * s, fillPaint);

                Path headerPath = new Path();
                float r = isClassic ? 4f * s : 9f * s;
                headerPath.addRoundRect(
                        new RectF(leftOffset, tableTopY, leftOffset + drawContentW, tableTopY + tableHeaderH),
                        new float[]{r, r, r, r, 0, 0, 0, 0},
                        Path.Direction.CW);
                fillPaint.setColor(isClassic ? 0xFFE5E7EB : COLOR_BLUE_PRIMARY);
                c.drawPath(headerPath, fillPaint);

                TextPaint thPaint = isClassic ? boldBodyPaint : whiteBoldPaint;
                thPaint.setTextSize(Math.max(7.5f, 11.5f * s));
                float headerTextY = tableTopY + tableHeaderH * 0.65f;
                thPaint.setTextAlign(Paint.Align.CENTER);
                c.drawText(context.getString(R.string.bon_doc_col_product), xProd + wProd / 2f, headerTextY, thPaint);
                c.drawText(context.getString(R.string.bon_doc_col_qty), xQty + wQty / 2f, headerTextY, thPaint);
                c.drawText(context.getString(R.string.bon_doc_col_unit_price), xUnit + wUnit / 2f, headerTextY, thPaint);
                c.drawText(context.getString(R.string.bon_doc_col_total), xTotal + wTotal / 2f, headerTextY, thPaint);

                strokePaint.setColor(COLOR_ROW_DIVIDER);
                strokePaint.setStrokeWidth(Math.max(0.7f, 0.9f * s));
                c.drawLine(divA, tableTopY + tableHeaderH, divA, tableBottomY, strokePaint);
                c.drawLine(divB, tableTopY + tableHeaderH, divB, tableBottomY, strokePaint);
                c.drawLine(divC, tableTopY + tableHeaderH, divC, tableBottomY, strokePaint);

                float curY = tableTopY + tableHeaderH;
                bodyPaint.setTextSize(Math.max(7.2f, 11f * s));
                boldBodyPaint.setTextSize(Math.max(7.2f, 11f * s));

                for (int i = startIdx; i < endIdx; i++) {
                    SalesInvoiceItem item = items.get(i);
                    float rh = baseRowHeights.get(i) * s + extraRowPad;

                    bodyPaint.setTextAlign(Paint.Align.LEFT);
                    int nameBoxW = Math.max(40, Math.round(wProd - 14f * s));
                    StaticLayout nameLayout = buildStaticLayout(
                            item.getProductNameSnapshot(), bodyPaint, nameBoxW, Layout.Alignment.ALIGN_CENTER, rtl);
                    c.save();
                    c.translate(xProd + 7f * s, curY + Math.max(2f * s, (rh - nameLayout.getHeight()) / 2f));
                    nameLayout.draw(c);
                    c.restore();

                    float centerY = curY + rh * 0.56f;
                    bodyPaint.setTextAlign(Paint.Align.CENTER);
                    c.drawText(String.valueOf(item.getQuantity()), xQty + wQty / 2f, centerY, bodyPaint);
                    c.drawText(wrapBidi(String.format(Locale.US, "%,.2f %s", item.getUnitPriceApplied(), currency), rtl),
                            xUnit + wUnit / 2f, centerY, bodyPaint);
                    boldBodyPaint.setTextAlign(Paint.Align.CENTER);
                    c.drawText(wrapBidi(String.format(Locale.US, "%,.2f %s", item.getLineTotal(), currency), rtl),
                            xTotal + wTotal / 2f, centerY, boldBodyPaint);

                    curY += rh;
                    if (i < endIdx - 1) {
                        strokePaint.setColor(COLOR_ROW_DIVIDER);
                        c.drawLine(leftOffset, curY, leftOffset + drawContentW, curY, strokePaint);
                    }
                }

                strokePaint.setColor(COLOR_BORDER);
                strokePaint.setStrokeWidth(Math.max(0.8f, 1.1f * s));
                c.drawRoundRect(tableRect, 9f * s, 9f * s, strokePaint);
            }

            if (drawTotals) {
                float totalsTopY = Math.min(usableBottomY - totalsBoxH, tableBottomY + 14f * s);
                totalsTopY = Math.max(tableBottomY + 10f * s, totalsTopY);
                drawTotalsSection(context, c, invoice, leftOffset, totalsTopY, leftOffset + drawContentW, totalsBoxH,
                        totalsRowH, totalsFinalH, hasDiscount, isClassic, s, rtl, currency,
                        fillPaint, strokePaint, boldBodyPaint, whiteBoldPaint);
            }

            doc.finishPage(page);
        }

        File file = writePdfToCache(context, doc, "Bon_" + sanitizeFileName(invoice.getInvoiceNumber()) + ".pdf");
        String summary = context.getString(R.string.bon_doc_summary_pages_format,
                config.getDisplayLabel(), totalPages, Math.round(chosenScale * 100f));
        return new InvoiceRenderResult(file, totalPages, chosenScale, scaledToFit, readabilityWarning, summary);
    }

    // =========================================================================
    // THERMAL PRINTER RENDERER (80mm & 58mm Roll Paper)
    // =========================================================================

    private static InvoiceRenderResult renderThermalPdf(Context context,
                                                        SalesInvoice invoice,
                                                        StoreProfileManager profile,
                                                        PaperConfig config,
                                                        boolean isClassic) throws IOException {
        boolean is58 = config.isThermal58();
        int pageW = config.getPageWidthPt();
        float margin = Math.max(4f, config.getMarginPt());
        float contentW = pageW - 2f * margin;

        TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(COLOR_NAVY_DARK);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        titlePaint.setTextSize(is58 ? 12.5f : 15f);

        TextPaint boldPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        boldPaint.setColor(COLOR_TEXT_DARK);
        boldPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        boldPaint.setTextSize(is58 ? 8.5f : 10f);

        TextPaint bodyPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(COLOR_TEXT_DARK);
        bodyPaint.setTextSize(is58 ? 8f : 9.5f);

        TextPaint whiteBold = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        whiteBold.setColor(Color.WHITE);
        whiteBold.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        whiteBold.setTextSize(is58 ? 10.5f : 12.5f);

        Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dashPaint.setColor(COLOR_BORDER);
        dashPaint.setStrokeWidth(1f);
        dashPaint.setPathEffect(new DashPathEffect(new float[]{4f, 3f}, 0));

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        boolean rtl = LocaleManager.isRtl(context);
        String currency = context.getString(R.string.bon_doc_currency_short);

        // Pre-measure every wrapped block so variable roll-paper height is exact
        String storeName = (profile != null && !profile.getStoreName().trim().isEmpty())
                ? profile.getStoreName().trim() : "MyStore";
        StaticLayout storeLayout = buildStaticLayout(storeName, titlePaint, Math.round(contentW), Layout.Alignment.ALIGN_CENTER, rtl);
        StaticLayout custLayout = buildStaticLayout(buildCustomerSummaryLine(context, invoice, rtl), bodyPaint,
                Math.round(contentW), Layout.Alignment.ALIGN_NORMAL, rtl);

        List<SalesInvoiceItem> items = invoice.getItems() != null ? invoice.getItems() : new ArrayList<>();
        List<StaticLayout> itemNameLayouts = new ArrayList<>();
        float itemsTotalH = 0f;
        for (SalesInvoiceItem item : items) {
            StaticLayout nl = buildStaticLayout(item.getProductNameSnapshot(), boldPaint,
                    Math.round(contentW), Layout.Alignment.ALIGN_CENTER, rtl);
            itemNameLayouts.add(nl);
            itemsTotalH += nl.getHeight() + (is58 ? 18f : 20f);
        }

        boolean hasDiscount = invoice.getDiscountAmount() > 0.001;
        int thermalPayRows = getPaymentExtraRows(invoice);
        float headerH = storeLayout.getHeight() + 46f;
        float custH = custLayout.getHeight() + 14f;
        float totalsH = (hasDiscount ? 38f : 0f) + 34f + (thermalPayRows * 16f);
        float totalContentH = headerH + custH + itemsTotalH + totalsH + 24f;

        int pageH = config.isRollPaper() || config.getPageHeightPt() <= 0
                ? Math.max(180, Math.round(totalContentH + 2f * margin))
                : config.getPageHeightPt();

        PdfDocument doc = new PdfDocument();
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, 1).create());
        Canvas c = page.getCanvas();
        c.drawColor(Color.WHITE);

        float y = margin;
        c.save();
        c.translate(margin, y);
        storeLayout.draw(c);
        c.restore();
        y += storeLayout.getHeight() + 6f;

        boldPaint.setTextAlign(Paint.Align.CENTER);
        String thermalTitle = context.getString(isPaymentReceipt(invoice) ? R.string.receipt_doc_title : R.string.bon_doc_title);
        c.drawText(wrapBidi(thermalTitle + " • " + invoice.getInvoiceNumber(), rtl),
                pageW / 2f, y + 10f, boldPaint);
        y += 16f;
        bodyPaint.setTextAlign(Paint.Align.CENTER);
        c.drawText(formatInvoiceTimestamp(invoice), pageW / 2f, y + 9f, bodyPaint);
        y += 16f;

        c.drawLine(margin, y, pageW - margin, y, dashPaint);
        y += 8f;

        c.save();
        c.translate(margin, y);
        custLayout.draw(c);
        c.restore();
        y += custLayout.getHeight() + 8f;

        c.drawLine(margin, y, pageW - margin, y, dashPaint);
        y += 8f;

        // Compact vertical item blocks (never exceeds printable width)
        for (int i = 0; i < items.size(); i++) {
            SalesInvoiceItem item = items.get(i);
            StaticLayout nl = itemNameLayouts.get(i);
            c.save();
            c.translate(margin, y);
            nl.draw(c);
            c.restore();
            y += nl.getHeight() + 2f;

            String qtyPrice = wrapBidi(String.format(Locale.US, "%d × %,.2f %s",
                    item.getQuantity(), item.getUnitPriceApplied(), currency), rtl);
            String lineTot = wrapBidi(String.format(Locale.US, "%,.2f %s", item.getLineTotal(), currency), rtl);
            if (rtl) {
                bodyPaint.setTextAlign(Paint.Align.RIGHT);
                c.drawText(qtyPrice, pageW - margin, y + 10f, bodyPaint);
                boldPaint.setTextAlign(Paint.Align.LEFT);
                c.drawText(lineTot, margin, y + 10f, boldPaint);
            } else {
                bodyPaint.setTextAlign(Paint.Align.LEFT);
                c.drawText(qtyPrice, margin, y + 10f, bodyPaint);
                boldPaint.setTextAlign(Paint.Align.RIGHT);
                c.drawText(lineTot, pageW - margin, y + 10f, boldPaint);
            }

            y += is58 ? 16f : 18f;
        }

        c.drawLine(margin, y, pageW - margin, y, dashPaint);
        y += 10f;

        if (hasDiscount) {
            String subLbl = context.getString(R.string.bon_doc_subtotal);
            String subVal = wrapBidi(String.format(Locale.US, "%,.2f %s", invoice.getSubtotalOriginal(), currency), rtl);
            String discLbl = context.getString(R.string.bon_doc_discount);
            String discVal = wrapBidi(String.format(Locale.US, "-%,.2f %s", invoice.getDiscountAmount(), currency), rtl);

            bodyPaint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
            c.drawText(subLbl, rtl ? (pageW - margin) : margin, y + 10f, bodyPaint);
            bodyPaint.setTextAlign(rtl ? Paint.Align.LEFT : Paint.Align.RIGHT);
            c.drawText(subVal, rtl ? margin : (pageW - margin), y + 10f, bodyPaint);
            y += 15f;

            bodyPaint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
            c.drawText(discLbl, rtl ? (pageW - margin) : margin, y + 10f, bodyPaint);
            bodyPaint.setTextAlign(rtl ? Paint.Align.LEFT : Paint.Align.RIGHT);
            c.drawText(discVal, rtl ? margin : (pageW - margin), y + 10f, bodyPaint);
            y += 17f;
        }

        RectF totalRect = new RectF(margin, y, pageW - margin, y + 28f);
        fillPaint.setColor(isClassic ? COLOR_TEXT_DARK : COLOR_BLUE_PRIMARY);
        c.drawRoundRect(totalRect, 6f, 6f, fillPaint);

        whiteBold.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
        c.drawText(context.getString(R.string.bon_doc_grand_total), rtl ? (pageW - margin - 6f) : (margin + 6f), y + 18f, whiteBold);
        whiteBold.setTextAlign(rtl ? Paint.Align.LEFT : Paint.Align.RIGHT);
        c.drawText(wrapBidi(String.format(Locale.US, "%,.2f %s", invoice.getTotalNet(), currency), rtl),
                rtl ? (margin + 6f) : (pageW - margin - 6f), y + 18f, whiteBold);
        y += 32f;

        if (thermalPayRows > 0) {
            double remaining = resolveRemainingAmount(invoice);
            if (thermalPayRows == 2) {
                String paidLbl = context.getString(R.string.tax_doc_amount_paid);
                String paidVal = wrapBidi(String.format(Locale.US, "%,.2f %s", invoice.getAmountPaid(), currency), rtl);
                bodyPaint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
                c.drawText(paidLbl, rtl ? (pageW - margin) : margin, y + 10f, bodyPaint);
                bodyPaint.setTextAlign(rtl ? Paint.Align.LEFT : Paint.Align.RIGHT);
                c.drawText(paidVal, rtl ? margin : (pageW - margin), y + 10f, bodyPaint);
                y += 15f;
            }
            String remLbl = context.getString(R.string.tax_doc_remaining);
            String remVal = wrapBidi(String.format(Locale.US, "%,.2f %s", remaining, currency), rtl);
            boldPaint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
            c.drawText(remLbl, rtl ? (pageW - margin) : margin, y + 10f, boldPaint);
            boldPaint.setTextAlign(rtl ? Paint.Align.LEFT : Paint.Align.RIGHT);
            c.drawText(remVal, rtl ? margin : (pageW - margin), y + 10f, boldPaint);
        }

        doc.finishPage(page);

        File file = writePdfToCache(context, doc, "Bon_" + sanitizeFileName(invoice.getInvoiceNumber()) + ".pdf");
        return new InvoiceRenderResult(file, 1, 1.0f, false, false, config.getDisplayLabel());
    }

    private static List<String> buildCustomerColumns(Context context, SalesInvoice invoice, boolean rtl) {
        List<String> cols = new ArrayList<>();
        if (rtl) {
            if (invoice.getCustomerAddress() != null && !invoice.getCustomerAddress().trim().isEmpty()) {
                cols.add(wrapBidi(context.getString(R.string.bon_doc_address_format, invoice.getCustomerAddress().trim()), true));
            }
            if (invoice.getCustomerPhone() != null && !invoice.getCustomerPhone().trim().isEmpty()) {
                cols.add(wrapBidi(context.getString(R.string.bon_doc_phone_format, invoice.getCustomerPhone().trim()), true));
            }
            cols.add(wrapBidi(context.getString(R.string.bon_doc_name_format, invoice.getCustomerName()), true));
        } else {
            cols.add(wrapBidi(context.getString(R.string.bon_doc_name_format, invoice.getCustomerName()), false));
            if (invoice.getCustomerPhone() != null && !invoice.getCustomerPhone().trim().isEmpty()) {
                cols.add(wrapBidi(context.getString(R.string.bon_doc_phone_format, invoice.getCustomerPhone().trim()), false));
            }
            if (invoice.getCustomerAddress() != null && !invoice.getCustomerAddress().trim().isEmpty()) {
                cols.add(wrapBidi(context.getString(R.string.bon_doc_address_format, invoice.getCustomerAddress().trim()), false));
            }
        }
        return cols;
    }

    private static float drawEvenCustomerColumns(Canvas c, List<String> cols,
                                                 float leftOffset, float topY,
                                                 float totalW, float fixedBoxH, float s,
                                                 TextPaint bodyPaint, Paint strokePaint,
                                                 int dividerColor, boolean rtl) {
        int count = Math.max(1, cols.size());
        float colW = totalW / count;
        List<StaticLayout> layouts = new ArrayList<>();
        float maxH = 0f;
        for (String text : cols) {
            StaticLayout sl = buildStaticLayout(
                    text, bodyPaint, Math.max(30, Math.round(colW - 14f * s)), Layout.Alignment.ALIGN_CENTER, rtl);
            layouts.add(sl);
            maxH = Math.max(maxH, sl.getHeight());
        }
        float boxH = fixedBoxH > 0f ? fixedBoxH : Math.max(24f * s, maxH + 6f * s);

        strokePaint.setColor(dividerColor);
        strokePaint.setStrokeWidth(Math.max(0.7f, 0.9f * s));

        for (int i = 0; i < count; i++) {
            float colLeft = leftOffset + i * colW;
            StaticLayout sl = layouts.get(i);
            float textTop = topY + Math.max(2f * s, (boxH - sl.getHeight()) / 2f);
            c.save();
            c.translate(colLeft + 7f * s, textTop);
            sl.draw(c);
            c.restore();

            if (i < count - 1) {
                float divX = colLeft + colW;
                c.drawLine(divX, topY + 6f * s, divX, topY + boxH - 6f * s, strokePaint);
            }
        }
        return boxH;
    }

    private static StaticLayout buildStaticLayout(String text, TextPaint paint, int widthPx,
                                                  Layout.Alignment align, boolean rtl) {
        String safe = text != null ? text : "";
        return StaticLayout.Builder.obtain(safe, 0, safe.length(), paint, Math.max(20, widthPx))
                .setAlignment(align)
                .setTextDirection(rtl ? TextDirectionHeuristics.RTL : TextDirectionHeuristics.LTR)
                .setIncludePad(false)
                .build();
    }

    private static String wrapBidi(String text, boolean rtl) {
        if (text == null || text.isEmpty()) return "";
        return BidiFormatter.getInstance(rtl).unicodeWrap(text);
    }

    private static void drawTotalsSection(Context context, Canvas c, SalesInvoice invoice,
                                          float left, float top, float right, float boxH,
                                          float rowH, float finalH, boolean hasDiscount, boolean isClassic, float s,
                                          boolean rtl, String currency,
                                          Paint fillPaint, Paint strokePaint,
                                          TextPaint boldBodyPaint, TextPaint whiteBoldPaint) {
        float bottom = top + boxH;
        float radius = isClassic ? 4f * s : 9f * s;
        RectF boxRect = new RectF(left, top, right, bottom);

        fillPaint.setColor(isClassic ? Color.WHITE : COLOR_SOFT_BG);
        c.drawRoundRect(boxRect, radius, radius, fillPaint);

        float labelX = rtl ? (right - 12f * s) : (left + 12f * s);
        float valueX = rtl ? (left + 12f * s) : (right - 12f * s);
        Paint.Align labelAlign = rtl ? Paint.Align.RIGHT : Paint.Align.LEFT;
        Paint.Align valueAlign = rtl ? Paint.Align.LEFT : Paint.Align.RIGHT;

        int payRows = getPaymentExtraRows(invoice);
        float curY = top;

        if (hasDiscount) {
            boldBodyPaint.setColor(COLOR_TEXT_DARK);
            boldBodyPaint.setTextSize(Math.max(8f, 12f * s));

            boldBodyPaint.setTextAlign(labelAlign);
            c.drawText(context.getString(R.string.bon_doc_subtotal), labelX, curY + rowH * 0.65f, boldBodyPaint);
            boldBodyPaint.setTextAlign(valueAlign);
            c.drawText(wrapBidi(String.format(Locale.US, "%,.2f %s", invoice.getSubtotalOriginal(), currency), rtl),
                    valueX, curY + rowH * 0.65f, boldBodyPaint);

            curY += rowH;
            strokePaint.setColor(isClassic ? 0xFF94A3B8 : COLOR_ROW_DIVIDER);
            strokePaint.setStrokeWidth(Math.max(0.7f, 1f * s));
            c.drawLine(left, curY, right, curY, strokePaint);

            String discLabel = context.getString(R.string.bon_doc_discount);
            if (SalesInvoice.DISCOUNT_PERCENT.equals(invoice.getDiscountType()) && invoice.getDiscountValue() > 0) {
                double pct = invoice.getDiscountValue();
                String pctStr = (pct == Math.floor(pct))
                        ? String.format(Locale.US, "%.0f%%", pct)
                        : String.format(Locale.US, "%.1f%%", pct);
                discLabel = discLabel + " (" + pctStr + ")";
            }
            boldBodyPaint.setTextAlign(labelAlign);
            c.drawText(discLabel, labelX, curY + rowH * 0.65f, boldBodyPaint);
            boldBodyPaint.setTextAlign(valueAlign);
            c.drawText(wrapBidi(String.format(Locale.US, "%,.2f %s", invoice.getDiscountAmount(), currency), rtl),
                    valueX, curY + rowH * 0.65f, boldBodyPaint);

            curY += rowH;
        }

        float topR = hasDiscount ? 0f : radius;
        float botR = payRows > 0 ? 0f : radius;
        Path finalPath = new Path();
        finalPath.addRoundRect(
                new RectF(left, curY, right, curY + finalH),
                new float[]{topR, topR, topR, topR, botR, botR, botR, botR},
                Path.Direction.CW);
        int accentColor = COLOR_NAVY_DARK;
        fillPaint.setColor(isClassic ? 0xFFF1F5F9 : COLOR_BLUE_PRIMARY);
        c.drawPath(finalPath, fillPaint);

        TextPaint totalPaint = isClassic ? boldBodyPaint : whiteBoldPaint;
        totalPaint.setColor(isClassic ? COLOR_TEXT_DARK : Color.WHITE);
        totalPaint.setTextSize(Math.max(9.5f, 14.5f * s));
        totalPaint.setTextAlign(labelAlign);
        c.drawText(context.getString(R.string.bon_doc_grand_total), labelX, curY + finalH * 0.65f, totalPaint);
        totalPaint.setTextSize(Math.max(10.5f, 17f * s));
        totalPaint.setTextAlign(valueAlign);
        c.drawText(wrapBidi(String.format(Locale.US, "%,.2f %s", invoice.getTotalNet(), currency), rtl),
                valueX, curY + finalH * 0.66f, totalPaint);

        curY += finalH;

        if (payRows > 0) {
            double remaining = resolveRemainingAmount(invoice);
            boldBodyPaint.setTextSize(Math.max(8f, 12f * s));

            if (payRows == 2) {
                boldBodyPaint.setColor(COLOR_TEXT_DARK);
                boldBodyPaint.setTextAlign(labelAlign);
                c.drawText(context.getString(R.string.tax_doc_amount_paid), labelX, curY + rowH * 0.65f, boldBodyPaint);
                boldBodyPaint.setTextAlign(valueAlign);
                c.drawText(wrapBidi(String.format(Locale.US, "%,.2f %s", invoice.getAmountPaid(), currency), rtl),
                        valueX, curY + rowH * 0.65f, boldBodyPaint);

                curY += rowH;
                strokePaint.setColor(isClassic ? 0xFF94A3B8 : COLOR_ROW_DIVIDER);
                strokePaint.setStrokeWidth(Math.max(0.7f, 1f * s));
                c.drawLine(left, curY, right, curY, strokePaint);
            }

            boldBodyPaint.setColor(accentColor);
            boldBodyPaint.setTextAlign(labelAlign);
            c.drawText(context.getString(R.string.tax_doc_remaining), labelX, curY + rowH * 0.65f, boldBodyPaint);
            boldBodyPaint.setTextAlign(valueAlign);
            c.drawText(wrapBidi(String.format(Locale.US, "%,.2f %s", remaining, currency), rtl),
                    valueX, curY + rowH * 0.65f, boldBodyPaint);
            boldBodyPaint.setColor(COLOR_TEXT_DARK);
        }

        strokePaint.setColor(isClassic ? 0xFF94A3B8 : COLOR_BORDER);
        strokePaint.setStrokeWidth(Math.max(0.8f, 1.1f * s));
        c.drawRoundRect(boxRect, radius, radius, strokePaint);
    }

    private static boolean isPaymentReceipt(SalesInvoice invoice) {
        if (invoice == null) return true;
        return !SalesInvoice.DOC_TYPE_DELIVERY_NOTE.equals(invoice.getDocType());
    }

    private static int getPaymentExtraRows(SalesInvoice invoice) {
        if (invoice == null) return 0;
        double remaining = resolveRemainingAmount(invoice);
        if (remaining <= 0.001) return 0;
        if (SalesInvoice.STATUS_PARTIAL.equals(invoice.getStatus())) return 2;
        if (SalesInvoice.STATUS_UNPAID.equals(invoice.getStatus())) return 1;
        return 0;
    }

    private static double resolveRemainingAmount(SalesInvoice invoice) {
        if (invoice == null) return 0.0;
        double remaining = invoice.getRemainingAmount();
        String st = invoice.getStatus();
        if (SalesInvoice.STATUS_UNPAID.equals(st) && remaining <= 0.001 && invoice.getTotalNet() > 0.001) {
            return invoice.getTotalNet();
        }
        if (SalesInvoice.STATUS_PARTIAL.equals(st) && remaining <= 0.001
                && invoice.getTotalNet() > invoice.getAmountPaid() + 0.001) {
            return Math.max(0.0, invoice.getTotalNet() - invoice.getAmountPaid());
        }
        return remaining;
    }

    private static void drawTopWave(Canvas c, float w, float waveH, Paint paint) {
        paint.setShader(new LinearGradient(0, 0, w, waveH,
                COLOR_BLUE_BRIGHT, COLOR_NAVY_DARK, Shader.TileMode.CLAMP));
        Path p1 = new Path();
        p1.moveTo(0, 0);
        p1.lineTo(w, 0);
        p1.lineTo(w, waveH * 0.55f);
        p1.cubicTo(w * 0.72f, waveH * 0.15f, w * 0.35f, waveH * 0.95f, 0, waveH * 0.72f);
        p1.close();
        c.drawPath(p1, paint);

        paint.setShader(null);
        paint.setColor(COLOR_BLUE_WAVE_LIGHT);
        paint.setAlpha(70);
        Path p2 = new Path();
        p2.moveTo(0, 0);
        p2.lineTo(w * 0.55f, 0);
        p2.cubicTo(w * 0.32f, waveH * 0.55f, w * 0.16f, waveH * 0.85f, 0, waveH * 0.95f);
        p2.close();
        c.drawPath(p2, paint);
        paint.setAlpha(255);
    }

    private static void drawBottomWave(Canvas c, float w, float h, float waveH, Paint paint) {
        float topY = h - waveH;
        paint.setShader(new LinearGradient(0, topY, w, h,
                COLOR_BLUE_WAVE_LIGHT, COLOR_NAVY_DARK, Shader.TileMode.CLAMP));
        Path p1 = new Path();
        p1.moveTo(0, h);
        p1.lineTo(w, h);
        p1.lineTo(w, topY + waveH * 0.18f);
        p1.cubicTo(w * 0.65f, topY + waveH * 0.75f, w * 0.30f, topY + waveH * 0.05f, 0, topY + waveH * 0.45f);
        p1.close();
        c.drawPath(p1, paint);

        paint.setShader(null);
        paint.setColor(COLOR_BLUE_PRIMARY);
        paint.setAlpha(150);
        Path p2 = new Path();
        p2.moveTo(0, h);
        p2.lineTo(w, h);
        p2.lineTo(w, topY + waveH * 0.42f);
        p2.cubicTo(w * 0.60f, topY + waveH * 0.92f, w * 0.25f, topY + waveH * 0.30f, 0, topY + waveH * 0.68f);
        p2.close();
        c.drawPath(p2, paint);
        paint.setAlpha(255);
    }

    private static String formatInvoiceTimestamp(SalesInvoice invoice) {
        long ts = invoice.getCreatedAtMillis();
        if (ts > 0) {
            return new SimpleDateFormat("dd/MM/yyyy - HH:mm", Locale.US).format(new Date(ts));
        }
        return invoice.getCreatedAtLabel();
    }

    private static String formatDateOnly(SalesInvoice invoice) {
        long ts = invoice.getCreatedAtMillis();
        if (ts > 0) {
            return new SimpleDateFormat("dd/MM/yyyy", Locale.US).format(new Date(ts));
        }
        return invoice.getCreatedAtLabel();
    }

    private static String formatTimeOnly(SalesInvoice invoice) {
        long ts = invoice.getCreatedAtMillis();
        if (ts > 0) {
            return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(ts));
        }
        return "--:--";
    }

    private static String buildCustomerSummaryLine(Context context, SalesInvoice invoice, boolean rtl) {
        StringBuilder sb = new StringBuilder();
        sb.append(wrapBidi(context.getString(R.string.bon_doc_name_format, invoice.getCustomerName()), rtl));
        if (invoice.getCustomerPhone() != null && !invoice.getCustomerPhone().trim().isEmpty()) {
            sb.append("  |  ").append(wrapBidi(context.getString(R.string.bon_doc_phone_format, invoice.getCustomerPhone().trim()), rtl));
        }
        if (invoice.getCustomerAddress() != null && !invoice.getCustomerAddress().trim().isEmpty()) {
            sb.append("  |  ").append(wrapBidi(context.getString(R.string.bon_doc_address_format, invoice.getCustomerAddress().trim()), rtl));
        }
        return sb.toString();
    }

    public static File generateMoroccanFacturePdf(Context context, SalesInvoice invoice,
                                                  InvoiceTemplate tpl, StoreProfileManager profile) throws IOException {
        PdfDocument doc = new PdfDocument();
        int accentColor = Color.parseColor("#172B4D");
        if (InvoiceTemplate.PRESET_BLUE.equals(tpl.getThemePreset())) {
            accentColor = Color.parseColor("#2563EB");
        } else if (InvoiceTemplate.PRESET_BORDERED.equals(tpl.getThemePreset())) {
            accentColor = Color.parseColor("#0F172A");
        }

        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(accentColor);
        titlePaint.setTextSize(20f);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(Color.parseColor("#0F172A"));
        bodyPaint.setTextSize(10f);

        Paint boldPaint = new Paint(bodyPaint);
        boldPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        Paint mutedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mutedPaint.setColor(Color.parseColor("#475569"));
        mutedPaint.setTextSize(9f);

        Paint headerBgPaint = new Paint();
        headerBgPaint.setColor(accentColor);

        Paint headerTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        headerTextPaint.setColor(Color.WHITE);
        headerTextPaint.setTextSize(9.5f);
        headerTextPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        Paint linePaint = new Paint();
        linePaint.setColor(Color.parseColor("#CBD5E1"));
        linePaint.setStrokeWidth(1f);

        List<SalesInvoiceItem> items = invoice.getItems();
        int itemsFirstPage = 15;
        int itemsNextPage = 23;
        int totalPages = computePageCount(items.size(), itemsFirstPage, itemsNextPage);
        int idx = 0;

        for (int p = 1; p <= totalPages; p++) {
            PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, p).create());
            Canvas c = page.getCanvas();
            c.drawColor(Color.WHITE);

            float y = MARGIN + 14;
            if (p == 1) {
                if (tpl.isShowLogo() && !profile.getLogoPath().isEmpty()) {
                    Bitmap logo = BitmapFactory.decodeFile(profile.getLogoPath());
                    if (logo != null) {
                        c.drawBitmap(logo, null, new RectF(MARGIN, MARGIN, MARGIN + 48, MARGIN + 48), null);
                    }
                }
                float leftX = (tpl.isShowLogo() && !profile.getLogoPath().isEmpty()) ? (MARGIN + 58) : MARGIN;
                c.drawText(profile.getStoreName(), leftX, y, boldPaint);
                y += 13;
                if (!profile.getAddress().isEmpty()) {
                    c.drawText(profile.getAddress(), leftX, y, mutedPaint);
                    y += 12;
                }
                if (!profile.getPhone().isEmpty()) {
                    c.drawText("Tél: " + profile.getPhone(), leftX, y, mutedPaint);
                    y += 12;
                }
                String legalLine = buildLegalLine(profile);
                if (!legalLine.isEmpty()) {
                    c.drawText(legalLine, leftX, y, mutedPaint);
                    y += 12;
                }

                titlePaint.setTextAlign(Paint.Align.RIGHT);
                c.drawText("FACTURE", A4_WIDTH - MARGIN, MARGIN + 18, titlePaint);
                boldPaint.setTextAlign(Paint.Align.RIGHT);
                c.drawText("N° " + invoice.getInvoiceNumber(), A4_WIDTH - MARGIN, MARGIN + 35, boldPaint);
                mutedPaint.setTextAlign(Paint.Align.RIGHT);
                c.drawText("Date: " + invoice.getCreatedAtLabel(), A4_WIDTH - MARGIN, MARGIN + 48, mutedPaint);

                y = Math.max(y + 10, MARGIN + 68);
                c.drawLine(MARGIN, y, A4_WIDTH - MARGIN, y, linePaint);
                y += 16;

                boldPaint.setTextAlign(Paint.Align.LEFT);
                c.drawText("Client: " + invoice.getCustomerName(), MARGIN, y, boldPaint);
                if (!invoice.getCustomerIce().isEmpty()) {
                    mutedPaint.setTextAlign(Paint.Align.RIGHT);
                    c.drawText("ICE Client: " + invoice.getCustomerIce(), A4_WIDTH - MARGIN, y, mutedPaint);
                }
                y += 18;
            } else {
                mutedPaint.setTextAlign(Paint.Align.LEFT);
                c.drawText("FACTURE N° " + invoice.getInvoiceNumber() + " - Page " + p + "/" + totalPages, MARGIN, y, mutedPaint);
                y += 16;
            }

            c.drawRect(MARGIN, y, A4_WIDTH - MARGIN, y + ROW_HEIGHT, headerBgPaint);
            float ty = y + 16;
            headerTextPaint.setTextAlign(Paint.Align.LEFT);
            c.drawText("Désignation", MARGIN + 8, ty, headerTextPaint);
            headerTextPaint.setTextAlign(Paint.Align.RIGHT);
            c.drawText("Qté", 340, ty, headerTextPaint);
            c.drawText("P.U.", 415, ty, headerTextPaint);
            if (tpl.isShowColTva()) {
                c.drawText("TVA", 465, ty, headerTextPaint);
            }
            c.drawText("Total (DH)", A4_WIDTH - MARGIN - 8, ty, headerTextPaint);
            y += ROW_HEIGHT;

            int cap = (p == 1) ? itemsFirstPage : itemsNextPage;
            int countOnPage = 0;
            while (idx < items.size() && countOnPage < cap) {
                SalesInvoiceItem item = items.get(idx++);
                countOnPage++;
                float ry = y + 16;
                bodyPaint.setTextAlign(Paint.Align.LEFT);
                c.drawText(truncate(item.getProductNameSnapshot(), 40), MARGIN + 8, ry, bodyPaint);
                bodyPaint.setTextAlign(Paint.Align.RIGHT);
                c.drawText(String.valueOf(item.getQuantity()), 340, ry, bodyPaint);
                c.drawText(String.format(Locale.US, "%.2f", item.getUnitPriceApplied()), 415, ry, bodyPaint);
                if (tpl.isShowColTva()) {
                    c.drawText(String.format(Locale.US, "%.0f%%", invoice.getTaxRate()), 465, ry, bodyPaint);
                }
                boldPaint.setTextAlign(Paint.Align.RIGHT);
                c.drawText(String.format(Locale.US, "%.2f DH", item.getLineTotal()), A4_WIDTH - MARGIN - 8, ry, boldPaint);
                y += ROW_HEIGHT;
                c.drawLine(MARGIN, y, A4_WIDTH - MARGIN, y, linePaint);
            }

            if (p == totalPages) {
                y += 20;
                boldPaint.setTextAlign(Paint.Align.RIGHT);
                c.drawText(String.format(Locale.US, "Total HT: %.2f DH", invoice.getSubtotalOriginal()), A4_WIDTH - MARGIN, y, bodyPaint);
                y += 14;
                if (invoice.getDiscountAmount() > 0) {
                    c.drawText(String.format(Locale.US, "Remise: -%.2f DH", invoice.getDiscountAmount()), A4_WIDTH - MARGIN, y, bodyPaint);
                    y += 14;
                }
                if (invoice.getTaxAmount() > 0) {
                    c.drawText(String.format(Locale.US, "TVA (%.0f%%): %.2f DH", invoice.getTaxRate(), invoice.getTaxAmount()), A4_WIDTH - MARGIN, y, bodyPaint);
                    y += 14;
                }
                c.drawText(String.format(Locale.US, "Total TTC: %.2f DH", invoice.getTotalNet()), A4_WIDTH - MARGIN, y, boldPaint);

                if (tpl.isShowStamp() && !tpl.getStampImagePath().isEmpty()) {
                    Bitmap stamp = BitmapFactory.decodeFile(tpl.getStampImagePath());
                    if (stamp != null) {
                        c.save();
                        c.rotate(tpl.getStampRotation(), MARGIN + 60, y + 20);
                        c.drawBitmap(stamp, null, new RectF(MARGIN + 15, y - 20, MARGIN + 105, y + 50), null);
                        c.restore();
                    }
                }

                if (tpl.isShowRib() && (!tpl.getRibNumber().isEmpty() || !profile.getRibNumber().isEmpty())) {
                    String bank = !tpl.getBankName().isEmpty() ? tpl.getBankName() : profile.getBankName();
                    String rib = !tpl.getRibNumber().isEmpty() ? tpl.getRibNumber() : profile.getRibNumber();
                    mutedPaint.setTextAlign(Paint.Align.CENTER);
                    c.drawText(bank + " — RIB: " + rib, A4_WIDTH / 2f, A4_HEIGHT - MARGIN, mutedPaint);
                }
            }

            doc.finishPage(page);
        }

        return writePdfToCache(context, doc, "Facture_" + sanitizeFileName(invoice.getInvoiceNumber()) + ".pdf");
    }

    public static void sharePdf(Context context, File pdfFile) {
        if (pdfFile == null || !pdfFile.exists()) return;
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", pdfFile);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(intent, pdfFile.getName()));
    }

    public static List<Bitmap> renderPdfPagesToBitmaps(File pdfFile, float scale) throws IOException {
        if (pdfFile == null || !pdfFile.exists()) {
            throw new IOException("PDF file missing");
        }
        List<Bitmap> pages = new ArrayList<>();
        ParcelFileDescriptor pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY);
        PdfRenderer renderer = new PdfRenderer(pfd);
        try {
            int count = renderer.getPageCount();
            for (int i = 0; i < count; i++) {
                PdfRenderer.Page page = renderer.openPage(i);
                int w = Math.round(page.getWidth() * scale);
                int h = Math.round(page.getHeight() * scale);
                Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                c.drawColor(Color.WHITE);
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                page.close();
                pages.add(bmp);
            }
        } finally {
            renderer.close();
            pfd.close();
        }
        return pages;
    }

    public static File renderPdfToImageFile(Context context, File pdfFile, String invoiceNumber) throws IOException {
        List<Bitmap> pageBitmaps = renderPdfPagesToBitmaps(pdfFile, 2.0f);
        if (pageBitmaps.isEmpty()) throw new IOException("Empty PDF");

        int totalHeight = 0;
        int maxWidth = 0;
        for (Bitmap bmp : pageBitmaps) {
            maxWidth = Math.max(maxWidth, bmp.getWidth());
            totalHeight += bmp.getHeight();
        }

        Bitmap combined = Bitmap.createBitmap(maxWidth, totalHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(combined);
        canvas.drawColor(Color.WHITE);
        int y = 0;
        for (Bitmap bmp : pageBitmaps) {
            canvas.drawBitmap(bmp, 0, y, null);
            y += bmp.getHeight();
            bmp.recycle();
        }

        File dir = new File(context.getCacheDir(), "shared_images");
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, "Invoice_" + sanitizeFileName(invoiceNumber) + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            combined.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        combined.recycle();
        return out;
    }

    public static void shareImage(Context context, File imageFile) {
        if (imageFile == null || !imageFile.exists()) return;
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", imageFile);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("image/png");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(intent, imageFile.getName()));
    }

    public static void printInvoice(Context context, SalesInvoice invoice, StoreProfileManager profile) {
        printInvoice(context, invoice, profile, PaperConfig.load(context));
    }

    public static void printInvoice(Context context, SalesInvoice invoice,
                                    StoreProfileManager profile, PaperConfig config) {
        if (invoice == null || context == null) {
            if (context != null) {
                Toast.makeText(context, context.getString(R.string.bon_print_not_ready), Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (!context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_PRINTING)) {
            showPrintServiceUnavailableDialog(context, context.getString(R.string.bon_print_unsupported));
            return;
        }
        PrintManager printManager = (PrintManager) context.getSystemService(Context.PRINT_SERVICE);
        if (printManager == null) {
            showPrintServiceUnavailableDialog(context, context.getString(R.string.bon_print_unavailable));
            return;
        }
        String jobName = (invoice.getInvoiceNumber() != null && !invoice.getInvoiceNumber().trim().isEmpty())
                ? invoice.getInvoiceNumber().trim()
                : "Invoice";
        PaperConfig safeCfg = config != null ? config : PaperConfig.forPreset(PaperConfig.PRESET_A4);

        PrintAttributes.MediaSize initialMedia;
        if (PaperConfig.PRESET_A5.equals(safeCfg.getPreset())) {
            initialMedia = safeCfg.isLandscape() ? PrintAttributes.MediaSize.ISO_A5.asLandscape()
                    : PrintAttributes.MediaSize.ISO_A5;
        } else if (PaperConfig.PRESET_A6.equals(safeCfg.getPreset())) {
            initialMedia = safeCfg.isLandscape() ? PrintAttributes.MediaSize.ISO_A6.asLandscape()
                    : PrintAttributes.MediaSize.ISO_A6;
        } else {
            initialMedia = (safeCfg.isLandscape() && !safeCfg.isRollPaper())
                    ? PrintAttributes.MediaSize.ISO_A4.asLandscape()
                    : PrintAttributes.MediaSize.ISO_A4;
        }

        try {
            printManager.print(jobName,
                    new DynamicInvoicePrintAdapter(context, invoice, profile, safeCfg),
                    new PrintAttributes.Builder().setMediaSize(initialMedia).build());
        } catch (Exception e) {
            String err = e.getMessage() != null ? e.getMessage() : "";
            showPrintServiceUnavailableDialog(context, context.getString(R.string.bon_print_open_error, err));
        }
    }

    private static void showPrintServiceUnavailableDialog(Context context, String message) {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(context)
                .setTitle(context.getString(R.string.bon_print_service_unavailable_title))
                .setMessage(context.getString(R.string.bon_print_service_unavailable_msg, message))
                .setNegativeButton(context.getString(R.string.cancel), null)
                .setPositiveButton(context.getString(R.string.bon_print_settings_btn), (d, w) -> {
                    try {
                        context.startActivity(new Intent(Settings.ACTION_PRINT_SETTINGS));
                    } catch (Exception ignored) {
                        Toast.makeText(context, context.getString(R.string.bon_print_settings_error), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    public static void printPdf(Context context, File pdfFile, String jobName) {
        if (pdfFile == null || !pdfFile.exists()) return;
        PrintManager printManager = (PrintManager) context.getSystemService(Context.PRINT_SERVICE);
        if (printManager == null) return;
        printManager.print(jobName, new PdfFilePrintAdapter(pdfFile), new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build());
    }

    private static File writePdfToCache(Context context, PdfDocument doc, String fileName) throws IOException {
        File dir = new File(context.getCacheDir(), "pdf_invoices");
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, fileName);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            doc.writeTo(fos);
        } finally {
            doc.close();
        }
        return out;
    }

    private static String buildLegalLine(StoreProfileManager p) {
        StringBuilder sb = new StringBuilder();
        if (!p.getIce().isEmpty()) sb.append("ICE: ").append(p.getIce());
        if (!p.getRc().isEmpty()) appendSep(sb, "RC: " + p.getRc());
        if (!p.getIfNumber().isEmpty()) appendSep(sb, "IF: " + p.getIfNumber());
        if (!p.getTpNumber().isEmpty()) appendSep(sb, "TP: " + p.getTpNumber());
        return sb.toString();
    }

    private static void appendSep(StringBuilder sb, String part) {
        if (sb.length() > 0) sb.append(" | ");
        sb.append(part);
    }

    private static String sanitizeFileName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "invoice";
        return raw.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    /**
     * Validates printer capabilities (MediaSize + MinMargins) and dynamically adapts
     * the invoice layout to the printer's actual printable area.
     */
    private static class DynamicInvoicePrintAdapter extends PrintDocumentAdapter {
        private final Context context;
        private final SalesInvoice invoice;
        private final StoreProfileManager profile;
        private final PaperConfig requestedConfig;
        private File generatedPdf;

        DynamicInvoicePrintAdapter(Context context, SalesInvoice invoice,
                                   StoreProfileManager profile, PaperConfig requestedConfig) {
            this.context = context;
            this.invoice = invoice;
            this.profile = profile;
            this.requestedConfig = requestedConfig;
        }

        @Override
        public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                             CancellationSignal cancellationSignal, LayoutResultCallback callback, Bundle extras) {
            if (cancellationSignal.isCanceled()) {
                callback.onLayoutCancelled();
                return;
            }
            PaperConfig effective = new PaperConfig(
                    requestedConfig.getPreset(),
                    requestedConfig.getWidthMm(),
                    requestedConfig.getHeightMm(),
                    requestedConfig.isLandscape(),
                    requestedConfig.isRollPaper(),
                    requestedConfig.getMarginMm()
            );

            if (newAttributes != null && newAttributes.getMediaSize() != null) {
                PrintAttributes.MediaSize ms = newAttributes.getMediaSize();
                float printerWmm = ms.getWidthMils() * 25.4f / 1000f;
                float printerHmm = ms.getHeightMils() * 25.4f / 1000f;
                if (!ms.isPortrait() && printerWmm < printerHmm) {
                    float tmp = printerWmm;
                    printerWmm = printerHmm;
                    printerHmm = tmp;
                }
                if (!requestedConfig.isThermal() && !requestedConfig.isRollPaper()
                        && Math.abs(printerWmm - requestedConfig.getWidthMm()) > 8f) {
                    effective.setWidthMm(printerWmm);
                    effective.setHeightMm(printerHmm);
                    effective.setRollPaper(false);
                    effective.setLandscape(!ms.isPortrait());
                    final String adaptMsg = context.getString(R.string.bon_print_adapted_format,
                            Math.round(printerWmm), Math.round(printerHmm));
                    new Handler(Looper.getMainLooper()).post(() ->
                            Toast.makeText(context, adaptMsg, Toast.LENGTH_LONG).show());
                }
            }

            if (newAttributes != null && newAttributes.getMinMargins() != null) {
                PrintAttributes.Margins mm = newAttributes.getMinMargins();
                float maxMinMm = Math.max(
                        Math.max(mm.getLeftMils(), mm.getRightMils()),
                        Math.max(mm.getTopMils(), mm.getBottomMils())
                ) * 25.4f / 1000f;
                if (maxMinMm > effective.getMarginMm()) {
                    effective.setMarginMm(maxMinMm);
                }
            }

            try {
                InvoiceRenderResult result = generateBonDeCommandePdf(context, invoice, profile, effective);
                generatedPdf = result.pdfFile;
                PrintDocumentInfo info = new PrintDocumentInfo.Builder(generatedPdf.getName())
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(result.pageCount)
                        .build();
                callback.onLayoutFinished(info, true);
            } catch (Exception e) {
                callback.onLayoutFailed(e.getMessage());
            }
        }

        @Override
        public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                            CancellationSignal cancellationSignal, WriteResultCallback callback) {
            if (generatedPdf == null || !generatedPdf.exists()) {
                callback.onWriteFailed("PDF not ready");
                return;
            }
            try (InputStream in = new FileInputStream(generatedPdf);
                 OutputStream out = new FileOutputStream(destination.getFileDescriptor())) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    if (cancellationSignal.isCanceled()) {
                        callback.onWriteCancelled();
                        return;
                    }
                    out.write(buf, 0, len);
                }
                callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
            } catch (Exception e) {
                callback.onWriteFailed(e.getMessage());
            }
        }
    }

    private static class PdfFilePrintAdapter extends PrintDocumentAdapter {
        private final File pdfFile;

        PdfFilePrintAdapter(File pdfFile) {
            this.pdfFile = pdfFile;
        }

        @Override
        public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                             CancellationSignal cancellationSignal, LayoutResultCallback callback, Bundle extras) {
            if (cancellationSignal.isCanceled()) {
                callback.onLayoutCancelled();
                return;
            }
            PrintDocumentInfo info = new PrintDocumentInfo.Builder(pdfFile.getName())
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build();
            callback.onLayoutFinished(info, true);
        }

        @Override
        public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                            CancellationSignal cancellationSignal, WriteResultCallback callback) {
            try (InputStream in = new FileInputStream(pdfFile);
                 OutputStream out = new FileOutputStream(destination.getFileDescriptor())) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    if (cancellationSignal.isCanceled()) {
                        callback.onWriteCancelled();
                        return;
                    }
                    out.write(buf, 0, len);
                }
                callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
            } catch (Exception e) {
                callback.onWriteFailed(e.getMessage());
            }
        }
    }
}
