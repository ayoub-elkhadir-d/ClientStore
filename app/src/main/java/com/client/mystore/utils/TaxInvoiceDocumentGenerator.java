package com.client.mystore.utils;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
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
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.client.mystore.R;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceItem;
import com.client.mystore.models.TaxInvoiceLayoutConfig;
import com.client.mystore.models.TaxInvoiceStoreProfile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Unified rendering engine for Tax Invoices (FACTURE) across Preview, PDF, PNG, PrintManager, and Share.
 * Uses StaticLayout with FIRSTSTRONG_RTL for all text blocks to prevent character overlap or clipping
 * across all paper sizes (A4, A5, A6, Thermal 80mm/58mm, Custom).
 */
public final class TaxInvoiceDocumentGenerator {

    private static final int COLOR_NAVY = Color.parseColor("#1E3A8A");
    private static final int COLOR_DARK = Color.parseColor("#0F172A");
    private static final int COLOR_MUTED = Color.parseColor("#475569");
    private static final int COLOR_BORDER = Color.parseColor("#CBD5E1");
    private static final int COLOR_HEADER_BG = Color.parseColor("#F1F5F9");

    private TaxInvoiceDocumentGenerator() {
    }

    public static List<Bitmap> renderPreviewPages(Context context, TaxInvoice invoice, PaperConfig config) {
        PaperConfig safeCfg = config != null ? config : PaperConfig.forPreset(PaperConfig.PRESET_A4);
        TaxInvoiceLayoutConfig layoutCfg = TaxInvoiceLayoutConfig.load(context);
        int pageW = safeCfg.getPageWidthPt();
        float scale = safeCfg.isThermal() ? 3.0f : 2.2f;

        List<PageSlice> slices = paginate(context, invoice, safeCfg, layoutCfg);
        List<Bitmap> bitmaps = new ArrayList<>(slices.size());
        for (int i = 0; i < slices.size(); i++) {
            PageSlice slice = slices.get(i);
            int pageH = slice.pageHeightPt;
            Bitmap bmp = Bitmap.createBitmap(
                    Math.max(1, Math.round(pageW * scale)),
                    Math.max(1, Math.round(pageH * scale)),
                    Bitmap.Config.ARGB_8888
            );
            Canvas canvas = new Canvas(bmp);
            canvas.drawColor(Color.WHITE);
            canvas.scale(scale, scale);
            drawPage(context, canvas, invoice, safeCfg, layoutCfg, slice, i + 1, slices.size());
            bitmaps.add(bmp);
        }
        return bitmaps;
    }

    public static File exportPdf(Context context, TaxInvoice invoice, PaperConfig config) throws IOException {
        PaperConfig safeCfg = config != null ? config : PaperConfig.forPreset(PaperConfig.PRESET_A4);
        TaxInvoiceLayoutConfig layoutCfg = TaxInvoiceLayoutConfig.load(context);
        int pageW = safeCfg.getPageWidthPt();
        List<PageSlice> slices = paginate(context, invoice, safeCfg, layoutCfg);

        PdfDocument pdf = new PdfDocument();
        try {
            for (int i = 0; i < slices.size(); i++) {
                PageSlice slice = slices.get(i);
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(
                        pageW, slice.pageHeightPt, i + 1).create();
                PdfDocument.Page page = pdf.startPage(info);
                Canvas canvas = page.getCanvas();
                canvas.drawColor(Color.WHITE);
                drawPage(context, canvas, invoice, safeCfg, layoutCfg, slice, i + 1, slices.size());
                pdf.finishPage(page);
            }

            File dir = new File(context.getCacheDir(), "tax_invoices");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IOException("Failed to create cache dir");
            }
            File out = new File(dir, sanitizeFileName(invoice.getInvoiceNumber()) + ".pdf");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                pdf.writeTo(fos);
            }
            return out;
        } finally {
            pdf.close();
        }
    }

    public static File exportPng(Context context, TaxInvoice invoice, PaperConfig config) throws IOException {
        List<Bitmap> pages = renderPreviewPages(context, invoice, config);
        if (pages.isEmpty()) {
            throw new IOException("No pages rendered");
        }
        Bitmap combined;
        if (pages.size() == 1) {
            combined = pages.get(0);
        } else {
            int w = pages.get(0).getWidth();
            int gap = 24;
            int totalH = 0;
            for (int i = 0; i < pages.size(); i++) {
                totalH += pages.get(i).getHeight();
                if (i < pages.size() - 1) totalH += gap;
            }
            combined = Bitmap.createBitmap(w, totalH, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(combined);
            c.drawColor(Color.parseColor("#E2E8F0"));
            int y = 0;
            for (Bitmap p : pages) {
                c.drawBitmap(p, 0, y, null);
                y += p.getHeight() + gap;
                p.recycle();
            }
        }

        File dir = new File(context.getCacheDir(), "tax_invoices");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Failed to create cache dir");
        }
        File out = new File(dir, sanitizeFileName(invoice.getInvoiceNumber()) + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            combined.compress(Bitmap.CompressFormat.PNG, 100, fos);
        } finally {
            combined.recycle();
        }
        return out;
    }

    public static void printInvoice(Activity activity, TaxInvoice invoice, PaperConfig config) {
        if (activity == null || invoice == null) return;
        PaperConfig safeCfg = config != null ? config : PaperConfig.forPreset(PaperConfig.PRESET_A4);
        TaxInvoiceLayoutConfig layoutCfg = TaxInvoiceLayoutConfig.load(activity);
        PrintManager pm = (PrintManager) activity.getSystemService(Context.PRINT_SERVICE);
        if (pm == null) {
            Toast.makeText(activity, R.string.tax_doc_print_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        String jobName = "Facture_" + sanitizeFileName(invoice.getInvoiceNumber());
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(safeCfg.toMediaSize())
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build();

        pm.print(jobName, new PrintDocumentAdapter() {
            private List<PageSlice> slices;

            @Override
            public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                                 CancellationSignal cancellationSignal,
                                 LayoutResultCallback callback, Bundle extras) {
                if (cancellationSignal.isCanceled()) {
                    callback.onLayoutCancelled();
                    return;
                }
                slices = paginate(activity, invoice, safeCfg, layoutCfg);
                PrintDocumentInfo info = new PrintDocumentInfo.Builder(jobName + ".pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(slices.size())
                        .build();
                callback.onLayoutFinished(info, true);
            }

            @Override
            public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                                CancellationSignal cancellationSignal,
                                WriteResultCallback callback) {
                PdfDocument pdf = new PdfDocument();
                try {
                    if (slices == null) slices = paginate(activity, invoice, safeCfg, layoutCfg);
                    int pageW = safeCfg.getPageWidthPt();
                    for (int i = 0; i < slices.size(); i++) {
                        if (cancellationSignal.isCanceled()) {
                            callback.onWriteCancelled();
                            return;
                        }
                        PageSlice slice = slices.get(i);
                        PdfDocument.PageInfo pInfo = new PdfDocument.PageInfo.Builder(
                                pageW, slice.pageHeightPt, i + 1).create();
                        PdfDocument.Page page = pdf.startPage(pInfo);
                        Canvas canvas = page.getCanvas();
                        canvas.drawColor(Color.WHITE);
                        drawPage(activity, canvas, invoice, safeCfg, layoutCfg, slice, i + 1, slices.size());
                        pdf.finishPage(page);
                    }
                    try (FileOutputStream fos = new FileOutputStream(destination.getFileDescriptor())) {
                        pdf.writeTo(fos);
                    }
                    callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                } catch (Exception e) {
                    callback.onWriteFailed(e.getMessage());
                } finally {
                    pdf.close();
                }
            }
        }, attrs);
    }

    public static void sharePdf(Context context, TaxInvoice invoice, PaperConfig config) {
        try {
            File pdf = exportPdf(context, invoice, config);
            shareFile(context, pdf, "application/pdf", context.getString(R.string.tax_form_share_pdf));
        } catch (Exception e) {
            Toast.makeText(context, R.string.error_export_pdf, Toast.LENGTH_SHORT).show();
        }
    }

    public static void shareImage(Context context, TaxInvoice invoice, PaperConfig config) {
        try {
            File png = exportPng(context, invoice, config);
            shareFile(context, png, "image/png", context.getString(R.string.tax_form_share_png));
        } catch (Exception e) {
            Toast.makeText(context, R.string.error_export_image, Toast.LENGTH_SHORT).show();
        }
    }

    private static void shareFile(Context context, File file, String mimeType, String chooserTitle) {
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", file);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(mimeType);
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(intent, chooserTitle));
    }

    private static class PageSlice {
        int startItemIndex;
        int endItemIndexExclusive;
        int pageHeightPt;
        boolean includeTotals;
    }

    private static class DocMetrics {
        boolean rtl;
        Locale locale;
        boolean showVat;
        float pageW;
        float margin;
        float contentW;
        float docScale;
        float minFont;
        float fontMult;
        float secGap;
        float custGap;
        float wDesc, wQty, wUnit, wTva, wTotal;
        float xDesc, xQty, xUnit, xTva, xTotal;
    }

    private static DocMetrics computeMetrics(Context context, TaxInvoice invoice,
                                             TaxInvoiceStoreProfile store, PaperConfig cfg,
                                             TaxInvoiceLayoutConfig layout) {
        DocMetrics m = new DocMetrics();
        m.rtl = LocaleManager.isRtl(context);
        m.locale = LocaleManager.getDisplayLocale(context);
        m.pageW = cfg.getPageWidthPt();
        m.margin = cfg.isThermal() ? cfg.getMarginPt() : Math.max(8f, PaperConfig.mmToPoints(layout.marginMm));
        m.contentW = Math.max(80f, m.pageW - 2f * m.margin);
        m.docScale = Math.max(0.45f, m.contentW / 540f);
        m.minFont = cfg.isThermal58() ? 6.5f : 7.5f;
        m.fontMult = layout.getFontMultiplier();
        m.secGap = 12f * m.docScale * layout.getSectionSpacingMultiplier();
        m.custGap = 6f * m.docScale * layout.getCustomerSpacingMultiplier();

        boolean hasLineVat = false;
        if (invoice != null && invoice.getItems() != null) {
            for (TaxInvoiceItem it : invoice.getItems()) {
                if (!it.isExempt() && it.getVatRate() > 0.001) {
                    hasLineVat = true;
                    break;
                }
            }
        }
        m.showVat = hasLineVat || (invoice != null && invoice.getTotalTva() > 0.001);

        float pDesc = 0.43f, pQty = 0.11f, pUnit = 0.17f, pTva = m.showVat ? 0.11f : 0f;
        if (TaxInvoiceLayoutConfig.COLS_WIDE_DESC.equals(layout.tableColumns)) {
            pDesc = 0.50f;
            pQty = 0.09f;
            pUnit = 0.15f;
            pTva = m.showVat ? 0.10f : 0f;
        } else if (TaxInvoiceLayoutConfig.COLS_COMPACT_DESC.equals(layout.tableColumns)) {
            pDesc = 0.36f;
            pQty = 0.12f;
            pUnit = 0.19f;
            pTva = m.showVat ? 0.12f : 0f;
        }
        if (!m.showVat) {
            pDesc += 0.11f;
        }
        m.wDesc = m.contentW * pDesc;
        m.wQty = m.contentW * pQty;
        m.wUnit = m.contentW * pUnit;
        m.wTva = m.showVat ? m.contentW * pTva : 0f;
        m.wTotal = m.contentW - m.wDesc - m.wQty - m.wUnit - m.wTva;

        if (m.rtl) {
            // RTL order (left-to-right on canvas): Total | [TVA] | UnitPrice | Qty | Description
            m.xTotal = m.margin;
            m.xTva = m.xTotal + m.wTotal;
            m.xUnit = m.xTva + m.wTva;
            m.xQty = m.xUnit + m.wUnit;
            m.xDesc = m.xQty + m.wQty;
        } else {
            // LTR order (left-to-right on canvas): Description | Qty | UnitPrice | [TVA] | Total
            m.xDesc = m.margin;
            m.xQty = m.xDesc + m.wDesc;
            m.xUnit = m.xQty + m.wQty;
            m.xTva = m.xUnit + m.wUnit;
            m.xTotal = m.xTva + m.wTva;
        }
        return m;
    }

    private static float fs(DocMetrics m, float basePt) {
        return Math.max(m.minFont, basePt * m.docScale * m.fontMult);
    }

    private static TaxInvoiceStoreProfile resolveStore(Context context, TaxInvoice invoice) {
        TaxInvoiceStoreProfile store = TaxInvoiceStoreProfile.fromJson(
                invoice.getStoreSnapshotJson(), invoice.getStoreVisibilityJson());
        if (store.storeName == null || store.storeName.trim().isEmpty()) {
            store.refreshSnapshotFrom(StoreProfileManager.getInstance(context));
        }
        return store;
    }

    private static List<PageSlice> paginate(Context context, TaxInvoice invoice,
                                            PaperConfig cfg, TaxInvoiceLayoutConfig layout) {
        TaxInvoiceStoreProfile store = resolveStore(context, invoice);
        DocMetrics m = computeMetrics(context, invoice, store, cfg, layout);
        List<TaxInvoiceItem> items = invoice.getItems();

        float firstHeaderH = drawOrMeasureHeader(context, null, store, invoice, m, layout, 0f);
        float clientBoxH = drawOrMeasureClientBox(context, null, invoice, cfg, m, layout, 0f);
        float tableHeaderH = measureTableHeaderHeight(context, m);
        float totalsH = drawOrMeasureTotals(context, null, invoice, m, 0f);
        float footerH = drawOrMeasureFooter(context, null, store, invoice, m, 0f, 1, 1);

        if (cfg.getPageHeightPt() == 0) {
            float rowsH = 0f;
            for (TaxInvoiceItem item : items) {
                rowsH += measureRowHeight(item, m);
            }
            PageSlice slice = new PageSlice();
            slice.startItemIndex = 0;
            slice.endItemIndexExclusive = items.size();
            slice.includeTotals = true;
            slice.pageHeightPt = Math.max(240, Math.round(
                    m.margin * 2f + firstHeaderH + m.secGap + clientBoxH + m.secGap
                            + tableHeaderH + rowsH + m.secGap + totalsH + m.secGap + footerH));
            List<PageSlice> list = new ArrayList<>(1);
            list.add(slice);
            return list;
        }

        int fixedH = cfg.getPageHeightPt();
        List<PageSlice> pages = new ArrayList<>();
        if (items.isEmpty()) {
            PageSlice s = new PageSlice();
            s.startItemIndex = 0;
            s.endItemIndexExclusive = 0;
            s.includeTotals = true;
            s.pageHeightPt = fixedH;
            pages.add(s);
            return pages;
        }

        int idx = 0;
        while (idx < items.size()) {
            boolean isFirst = pages.isEmpty();
            float topUsed = m.margin + (isFirst
                    ? (firstHeaderH + m.secGap + clientBoxH + m.secGap)
                    : (fs(m, 12f) + m.secGap)) + tableHeaderH;
            float availNoTotals = fixedH - m.margin - topUsed - footerH - m.secGap;
            float availWithTotals = availNoTotals - totalsH - m.secGap;

            int start = idx;
            float used = 0f;
            while (idx < items.size()) {
                float rh = measureRowHeight(items.get(idx), m);
                boolean isLast = (idx == items.size() - 1);
                float limit = isLast ? availWithTotals : availNoTotals;
                if (idx > start && used + rh > limit) {
                    break;
                }
                used += rh;
                idx++;
            }

            boolean allDone = idx >= items.size();
            boolean fitsTotals = used <= availWithTotals;
            PageSlice s = new PageSlice();
            s.startItemIndex = start;
            s.endItemIndexExclusive = idx;
            s.includeTotals = allDone && fitsTotals;
            s.pageHeightPt = fixedH;
            pages.add(s);

            if (allDone && !fitsTotals) {
                PageSlice last = new PageSlice();
                last.startItemIndex = items.size();
                last.endItemIndexExclusive = items.size();
                last.includeTotals = true;
                last.pageHeightPt = fixedH;
                pages.add(last);
            }
        }
        return pages;
    }

    private static void drawPage(Context context, Canvas canvas, TaxInvoice invoice,
                                 PaperConfig cfg, TaxInvoiceLayoutConfig layout,
                                 PageSlice slice, int pageNum, int totalPages) {
        TaxInvoiceStoreProfile store = resolveStore(context, invoice);
        DocMetrics m = computeMetrics(context, invoice, store, cfg, layout);

        float y = m.margin;
        if (pageNum == 1) {
            y += drawOrMeasureHeader(context, canvas, store, invoice, m, layout, y);
            y += m.secGap;
            y += drawOrMeasureClientBox(context, canvas, invoice, cfg, m, layout, y);
            y += m.secGap;
        } else {
            String contTitle = context.getString(R.string.tax_doc_title) + " — "
                    + context.getString(R.string.tax_doc_number_prefix, invoice.getInvoiceNumber());
            StaticLayout cont = buildLayout(contTitle,
                    m.contentW, fs(m, 12f), COLOR_NAVY, true, Layout.Alignment.ALIGN_NORMAL, m.rtl);
            drawLayout(canvas, cont, m.margin, y);
            y += cont.getHeight() + m.secGap;
        }

        // Products table — compact, ends immediately after last row
        if (slice.startItemIndex < slice.endItemIndexExclusive || pageNum == 1) {
            float tableTop = y;
            float th = measureTableHeaderHeight(context, m);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(COLOR_HEADER_BG);
            canvas.drawRect(m.margin, tableTop, m.pageW - m.margin, tableTop + th, paint);

            float pad = 4f * m.docScale;
            float hTextSize = fs(m, 9f);
            Layout.Alignment numAlign = m.rtl ? Layout.Alignment.ALIGN_NORMAL : Layout.Alignment.ALIGN_OPPOSITE;
            drawLayout(canvas, buildLayout(context.getString(R.string.tax_doc_col_desc), m.wDesc - 2 * pad, hTextSize, COLOR_DARK, true, Layout.Alignment.ALIGN_CENTER, m.rtl), m.xDesc + pad, tableTop + 5f * m.docScale);
            drawLayout(canvas, buildLayout(context.getString(R.string.tax_doc_col_qty), m.wQty - 2 * pad, hTextSize, COLOR_DARK, true, Layout.Alignment.ALIGN_CENTER, m.rtl), m.xQty + pad, tableTop + 5f * m.docScale);
            drawLayout(canvas, buildLayout(context.getString(R.string.tax_doc_col_unit_price), m.wUnit - 2 * pad, hTextSize, COLOR_DARK, true, numAlign, m.rtl), m.xUnit + pad, tableTop + 5f * m.docScale);
            if (m.showVat) {
                drawLayout(canvas, buildLayout(context.getString(R.string.tax_doc_col_tva), m.wTva - 2 * pad, hTextSize, COLOR_DARK, true, Layout.Alignment.ALIGN_CENTER, m.rtl), m.xTva + pad, tableTop + 5f * m.docScale);
            }
            drawLayout(canvas, buildLayout(context.getString(R.string.tax_doc_col_total), m.wTotal - 2 * pad, hTextSize, COLOR_DARK, true, numAlign, m.rtl), m.xTotal + pad, tableTop + 5f * m.docScale);

            y = tableTop + th;
            float rowSize = fs(m, 9f);
            List<TaxInvoiceItem> items = invoice.getItems();
            String exemptShort = context.getString(R.string.tax_form_vat_exempt);
            for (int i = slice.startItemIndex; i < slice.endItemIndexExclusive; i++) {
                TaxInvoiceItem item = items.get(i);
                float rowH = measureRowHeight(item, m);

                StaticLayout descSl = buildLayout(item.getDesignation(), Math.max(24f, m.wDesc - 2 * pad),
                        rowSize, COLOR_DARK, false, Layout.Alignment.ALIGN_CENTER, m.rtl);
                drawLayout(canvas, descSl, m.xDesc + pad, y + Math.max(2f * m.docScale, (rowH - descSl.getHeight()) / 2f));

                StaticLayout qtySl = buildLayout(wrapBidi(formatQty(item.getQuantity()), m.rtl),
                        Math.max(16f, m.wQty - 2 * pad), rowSize, COLOR_DARK, false, Layout.Alignment.ALIGN_CENTER, m.rtl);
                drawLayout(canvas, qtySl, m.xQty + pad, y + Math.max(2f * m.docScale, (rowH - qtySl.getHeight()) / 2f));

                StaticLayout unitSl = buildLayout(wrapBidi(formatMoney(item.getUnitPrice()), m.rtl),
                        Math.max(16f, m.wUnit - 2 * pad), rowSize, COLOR_DARK, false, numAlign, m.rtl);
                drawLayout(canvas, unitSl, m.xUnit + pad, y + Math.max(2f * m.docScale, (rowH - unitSl.getHeight()) / 2f));

                if (m.showVat) {
                    String vatLabel = item.isExempt() ? exemptShort : String.format(Locale.US, "%.0f%%", item.getVatRate());
                    StaticLayout vatSl = buildLayout(vatLabel, Math.max(16f, m.wTva - 2 * pad),
                            rowSize, COLOR_DARK, false, Layout.Alignment.ALIGN_CENTER, m.rtl);
                    drawLayout(canvas, vatSl, m.xTva + pad, y + Math.max(2f * m.docScale, (rowH - vatSl.getHeight()) / 2f));
                }

                StaticLayout totalSl = buildLayout(wrapBidi(formatMoney(item.getLineNetHt()), m.rtl),
                        Math.max(16f, m.wTotal - 2 * pad), rowSize, COLOR_DARK, false, numAlign, m.rtl);
                drawLayout(canvas, totalSl, m.xTotal + pad, y + Math.max(2f * m.docScale, (rowH - totalSl.getHeight()) / 2f));

                y += rowH;
                if (i < slice.endItemIndexExclusive - 1) {
                    paint.setColor(Color.parseColor("#E2E8F0"));
                    paint.setStrokeWidth(0.6f * m.docScale);
                    canvas.drawLine(m.margin, y, m.pageW - m.margin, y, paint);
                }
            }

            float tableBottom = y;
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(COLOR_BORDER);
            paint.setStrokeWidth(0.9f * m.docScale);
            canvas.drawRect(m.margin, tableTop, m.pageW - m.margin, tableBottom, paint);
            canvas.drawLine(m.margin, tableTop + th, m.pageW - m.margin, tableTop + th, paint);
            float[] dividers = m.rtl
                    ? (m.showVat ? new float[]{m.xTva, m.xUnit, m.xQty, m.xDesc} : new float[]{m.xUnit, m.xQty, m.xDesc})
                    : (m.showVat ? new float[]{m.xQty, m.xUnit, m.xTva, m.xTotal} : new float[]{m.xQty, m.xUnit, m.xTotal});
            for (float dx : dividers) {
                canvas.drawLine(dx, tableTop, dx, tableBottom, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        if (slice.includeTotals) {
            y += m.secGap;
            y += drawOrMeasureTotals(context, canvas, invoice, m, y);
        }

        float footerH = drawOrMeasureFooter(context, null, store, invoice, m, 0f, pageNum, totalPages);
        float footerTop = Math.max(y + m.secGap, slice.pageHeightPt - m.margin - footerH);
        drawOrMeasureFooter(context, canvas, store, invoice, m, footerTop, pageNum, totalPages);
    }

    /**
     * Draws or measures the Header with strictly separated Logo and Store Info regions.
     */
    private static float drawOrMeasureHeader(Context context, Canvas canvas, TaxInvoiceStoreProfile store,
                                             TaxInvoice invoice, DocMetrics m,
                                             TaxInvoiceLayoutConfig layout, float topY) {
        boolean hasLogo = store.logoPath != null && !store.logoPath.isEmpty()
                && new File(store.logoPath).exists();
        Bitmap logoBmp = hasLogo ? BitmapFactory.decodeFile(store.logoPath) : null;

        boolean twoColumn = m.contentW >= 260f;
        float colGap = 12f * m.docScale;
        float storeAreaW = twoColumn ? (m.contentW * 0.56f) : m.contentW;
        float docAreaW = twoColumn ? (m.contentW - storeAreaW - colGap) : m.contentW;

        float maxLogoDim = Math.min(storeAreaW * 0.28f, Math.min(54f * m.docScale, layout.getLogoBaseSizePt() * m.docScale));
        float logoW = 0f, logoH = 0f;
        if (logoBmp != null && logoBmp.getWidth() > 0 && logoBmp.getHeight() > 0) {
            float ratio = Math.min(maxLogoDim / logoBmp.getWidth(), maxLogoDim / logoBmp.getHeight());
            logoW = logoBmp.getWidth() * ratio;
            logoH = logoBmp.getHeight() * ratio;
        }

        boolean stackLogo = !twoColumn || TaxInvoiceLayoutConfig.STORE_POS_BELOW.equals(layout.storePosition);
        float logoGap = 8f * m.docScale;
        float storeTextW = (logoBmp != null && !stackLogo) ? (storeAreaW - logoW - logoGap) : storeAreaW;
        storeTextW = Math.max(60f, storeTextW);

        Layout.Alignment storeAlign = Layout.Alignment.ALIGN_NORMAL;
        if (TaxInvoiceLayoutConfig.ALIGN_CENTER.equals(layout.storeAlignment) && !twoColumn) {
            storeAlign = Layout.Alignment.ALIGN_CENTER;
        }

        List<StaticLayout> storeLayouts = new ArrayList<>();
        if (layout.showStoreInHeader) {
            String safeStoreName = (store.storeName != null && !store.storeName.trim().isEmpty())
                    ? store.storeName.trim() : "MyStore";
            storeLayouts.add(buildLayout(safeStoreName, storeTextW, fs(m, 13.5f), COLOR_DARK, true, storeAlign, m.rtl));
            if (store.showTel && store.tel != null && !store.tel.trim().isEmpty()) {
                storeLayouts.add(buildLayout(
                        wrapBidi(context.getString(R.string.tax_doc_tel_label) + " : " + store.tel.trim(), m.rtl),
                        storeTextW, fs(m, 8.5f), COLOR_MUTED, false, storeAlign, m.rtl));
            }
            if (store.showAdresse && store.adresse != null && !store.adresse.trim().isEmpty()) {
                storeLayouts.add(buildLayout(store.adresse.trim(), storeTextW, fs(m, 8.5f), COLOR_MUTED, false, storeAlign, m.rtl));
            }
            if (store.showEmail && store.email != null && !store.email.trim().isEmpty()) {
                storeLayouts.add(buildLayout(store.email.trim(), storeTextW, fs(m, 8.3f), COLOR_MUTED, false, storeAlign, m.rtl));
            }
            if (store.showIce && store.ice != null && !store.ice.trim().isEmpty()) {
                storeLayouts.add(buildLayout(wrapBidi("ICE : " + store.ice.trim(), m.rtl),
                        storeTextW, fs(m, 8.3f), COLOR_MUTED, false, storeAlign, m.rtl));
            }
        }

        float storeTextH = 0f;
        for (StaticLayout sl : storeLayouts) storeTextH += sl.getHeight() + 2.5f * m.docScale;
        float storeAreaH = stackLogo
                ? ((logoBmp != null ? logoH + 5f * m.docScale : 0f) + storeTextH)
                : Math.max(logoH, storeTextH);

        Layout.Alignment docAlign = twoColumn ? Layout.Alignment.ALIGN_OPPOSITE : Layout.Alignment.ALIGN_NORMAL;
        String docTitle = context.getString(R.string.tax_doc_title);
        String docNum = context.getString(R.string.tax_doc_number_prefix, wrapBidi(invoice.getInvoiceNumber(), m.rtl));
        String docDate = wrapBidi(context.getString(R.string.tax_doc_date_label) + " : " + invoice.getInvoiceDate(), m.rtl);
        String statusText = resolvePaymentStatusLabel(context, invoice.getPaymentStatus());

        List<StaticLayout> docLayouts = new ArrayList<>();
        docLayouts.add(buildLayout(docTitle, docAreaW, fs(m, 17f), COLOR_NAVY, true, docAlign, m.rtl));
        docLayouts.add(buildLayout(docNum, docAreaW, fs(m, 10f), COLOR_DARK, true, docAlign, m.rtl));
        docLayouts.add(buildLayout(docDate, docAreaW, fs(m, 8.8f), COLOR_MUTED, false, docAlign, m.rtl));
        if (invoice.getDueDate() != null && !invoice.getDueDate().trim().isEmpty()) {
            String dueStr = wrapBidi(context.getString(R.string.tax_doc_due_label) + " : " + invoice.getDueDate().trim(), m.rtl);
            docLayouts.add(buildLayout(dueStr, docAreaW, fs(m, 8.8f), COLOR_MUTED, false, docAlign, m.rtl));
        }
        docLayouts.add(buildLayout(statusText, docAreaW, fs(m, 8.8f), COLOR_NAVY, true, docAlign, m.rtl));

        float docAreaH = 0f;
        for (StaticLayout sl : docLayouts) docAreaH += sl.getHeight() + 2.5f * m.docScale;

        float bodyH = twoColumn ? Math.max(storeAreaH, docAreaH) : (storeAreaH + 8f * m.docScale + docAreaH);
        float totalHeaderH = bodyH + 8f * m.docScale;

        if (canvas != null) {
            float storeAreaX = twoColumn
                    ? (m.rtl ? (m.pageW - m.margin - storeAreaW) : m.margin)
                    : m.margin;
            float docAreaX = twoColumn
                    ? (m.rtl ? m.margin : (m.margin + storeAreaW + colGap))
                    : m.margin;

            if (logoBmp != null) {
                float lx = m.rtl ? (storeAreaX + storeAreaW - logoW) : storeAreaX;
                canvas.drawBitmap(logoBmp, null, new RectF(lx, topY, lx + logoW, topY + logoH), new Paint(Paint.ANTI_ALIAS_FLAG));
                logoBmp.recycle();
            }

            float sx;
            float sy = topY;
            if (stackLogo) {
                sx = storeAreaX;
                if (logoBmp != null) sy += logoH + 5f * m.docScale;
            } else if (logoBmp == null) {
                sx = storeAreaX;
            } else {
                sx = m.rtl ? storeAreaX : (storeAreaX + logoW + logoGap);
            }
            for (StaticLayout sl : storeLayouts) {
                drawLayout(canvas, sl, sx, sy);
                sy += sl.getHeight() + 2.5f * m.docScale;
            }

            float dy = twoColumn ? topY : (topY + storeAreaH + 8f * m.docScale);
            for (StaticLayout sl : docLayouts) {
                drawLayout(canvas, sl, docAreaX, dy);
                dy += sl.getHeight() + 2.5f * m.docScale;
            }

            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(COLOR_NAVY);
            p.setStrokeWidth(1.6f * m.docScale);
            float lineY = topY + bodyH + 5f * m.docScale;
            canvas.drawLine(m.margin, lineY, m.pageW - m.margin, lineY, p);
        } else if (logoBmp != null) {
            logoBmp.recycle();
        }

        return totalHeaderH;
    }

    /**
     * Draws or measures the Customer + Date + Payment block using balanced 2-column grid (no empty columns).
     */
    private static float drawOrMeasureClientBox(Context context, Canvas canvas, TaxInvoice invoice, PaperConfig cfg,
                                                DocMetrics m, TaxInvoiceLayoutConfig layout, float topY) {
        float pad = 7f * m.docScale;
        float innerW = m.contentW - 2f * pad;
        boolean singleCol = cfg.isThermal() || TaxInvoiceLayoutConfig.CUST_STACKED.equals(layout.customerArrangement);

        String telLabel = context.getString(R.string.tax_doc_tel_label);
        List<String> custFields = new ArrayList<>();
        String cName = invoice.getCustomerName().isEmpty()
                ? context.getString(R.string.tax_doc_cash_customer)
                : invoice.getCustomerName();
        custFields.add(cName);
        if (!invoice.getCustomerIce().isEmpty()) custFields.add(wrapBidi("ICE : " + invoice.getCustomerIce(), m.rtl));
        if (!invoice.getCustomerPhone().isEmpty()) custFields.add(wrapBidi(telLabel + " : " + invoice.getCustomerPhone(), m.rtl));
        if (!invoice.getCustomerAddress().isEmpty()) custFields.add(invoice.getCustomerAddress());
        if (!invoice.getCustomerCode().isEmpty()) custFields.add(wrapBidi("Code : " + invoice.getCustomerCode(), m.rtl));
        if (!invoice.getCustomerIf().isEmpty()) custFields.add(wrapBidi("IF : " + invoice.getCustomerIf(), m.rtl));
        if (!invoice.getCustomerEmail().isEmpty()) custFields.add(invoice.getCustomerEmail());

        Layout.Alignment custAlign = Layout.Alignment.ALIGN_NORMAL;
        if (TaxInvoiceLayoutConfig.ALIGN_CENTER.equals(layout.customerAlignment)) custAlign = Layout.Alignment.ALIGN_CENTER;
        else if (TaxInvoiceLayoutConfig.ALIGN_RIGHT.equals(layout.customerAlignment)) {
            custAlign = m.rtl ? Layout.Alignment.ALIGN_NORMAL : Layout.Alignment.ALIGN_OPPOSITE;
        }

        float colW = singleCol ? innerW : (innerW - 10f * m.docScale) / 2f;
        float textSize = fs(m, 9f);
        float nameSize = fs(m, 10.5f);

        List<StaticLayout> leftLayouts = new ArrayList<>();
        List<StaticLayout> rightLayouts = new ArrayList<>();
        List<Float> rowHeights = new ArrayList<>();

        StaticLayout lblClient = buildLayout(context.getString(R.string.tax_doc_customer_section),
                innerW, fs(m, 8.5f), COLOR_NAVY, true, Layout.Alignment.ALIGN_NORMAL, m.rtl);
        float yCursor = pad + lblClient.getHeight() + 4f * m.docScale;

        if (singleCol) {
            for (int i = 0; i < custFields.size(); i++) {
                StaticLayout sl = buildLayout(custFields.get(i), colW, i == 0 ? nameSize : textSize,
                        COLOR_DARK, i == 0, custAlign, m.rtl);
                leftLayouts.add(sl);
                rightLayouts.add(null);
                float rh = sl.getHeight() + m.custGap;
                rowHeights.add(rh);
                yCursor += rh;
            }
        } else {
            for (int i = 0; i < custFields.size(); i += 2) {
                StaticLayout sl1 = buildLayout(custFields.get(i), colW, i == 0 ? nameSize : textSize,
                        COLOR_DARK, i == 0, custAlign, m.rtl);
                StaticLayout sl2 = (i + 1 < custFields.size())
                        ? buildLayout(custFields.get(i + 1), colW, textSize, COLOR_DARK, false, custAlign, m.rtl)
                        : null;
                leftLayouts.add(sl1);
                rightLayouts.add(sl2);
                float rh = Math.max(sl1.getHeight(), sl2 != null ? sl2.getHeight() : 0f) + m.custGap;
                rowHeights.add(rh);
                yCursor += rh;
            }
        }

        // Meta row (DATE + PAYMENT METHOD)
        String dateText = context.getString(R.string.tax_doc_date_label) + " : " + invoice.getInvoiceDate();
        if (!invoice.getOrderReference().isEmpty()) {
            dateText += "  •  " + context.getString(R.string.tax_doc_ref_label) + " : " + invoice.getOrderReference();
        }
        if (!invoice.getDeliveryDate().isEmpty()) {
            dateText += "  •  " + context.getString(R.string.tax_doc_delivery_label) + " : " + invoice.getDeliveryDate();
        }

        String payText = context.getString(R.string.tax_doc_payment_label) + " : " + invoice.getPaymentMethod();
        if (!invoice.getDueDate().isEmpty()) {
            payText += "  •  " + context.getString(R.string.tax_doc_due_label) + " : " + invoice.getDueDate();
        }

        StaticLayout dateSl = buildLayout(wrapBidi(dateText, m.rtl), colW, fs(m, 8.8f), COLOR_DARK,
                false, Layout.Alignment.ALIGN_NORMAL, m.rtl);
        StaticLayout paySl = buildLayout(wrapBidi(payText, m.rtl), colW, fs(m, 8.8f), COLOR_DARK,
                false, singleCol ? Layout.Alignment.ALIGN_NORMAL : Layout.Alignment.ALIGN_OPPOSITE, m.rtl);
        float metaH = singleCol
                ? (dateSl.getHeight() + 3f * m.docScale + paySl.getHeight())
                : Math.max(dateSl.getHeight(), paySl.getHeight());

        float totalH = yCursor + 6f * m.docScale + metaH + pad;

        if (canvas != null) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(COLOR_BORDER);
            p.setStrokeWidth(0.9f * m.docScale);
            canvas.drawRect(m.margin, topY, m.pageW - m.margin, topY + totalH, p);

            float cy = topY + pad;
            drawLayout(canvas, lblClient, m.margin + pad, cy);
            cy += lblClient.getHeight() + 4f * m.docScale;

            float col1X = (m.rtl && !singleCol) ? (m.margin + pad + colW + 10f * m.docScale) : (m.margin + pad);
            float col2X = m.rtl ? (m.margin + pad) : (m.margin + pad + colW + 10f * m.docScale);

            for (int r = 0; r < leftLayouts.size(); r++) {
                drawLayout(canvas, leftLayouts.get(r), col1X, cy);
                if (rightLayouts.get(r) != null) {
                    drawLayout(canvas, rightLayouts.get(r), col2X, cy);
                }
                cy += rowHeights.get(r);
            }

            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.parseColor("#E2E8F0"));
            p.setStrokeWidth(0.7f * m.docScale);
            canvas.drawLine(m.margin, cy, m.pageW - m.margin, cy, p);
            cy += 5f * m.docScale;

            drawLayout(canvas, dateSl, col1X, cy);
            if (singleCol) {
                drawLayout(canvas, paySl, m.margin + pad, cy + dateSl.getHeight() + 3f * m.docScale);
            } else {
                drawLayout(canvas, paySl, col2X, cy);
            }
        }
        return totalH;
    }

    private static float measureTableHeaderHeight(Context context, DocMetrics m) {
        float pad = 4f * m.docScale;
        float hTextSize = fs(m, 9f);
        float h1 = buildLayout(context.getString(R.string.tax_doc_col_desc), m.wDesc - 2 * pad,
                hTextSize, COLOR_DARK, true, Layout.Alignment.ALIGN_NORMAL, m.rtl).getHeight();
        float h2 = buildLayout(context.getString(R.string.tax_doc_col_unit_price), m.wUnit - 2 * pad,
                hTextSize, COLOR_DARK, true, Layout.Alignment.ALIGN_OPPOSITE, m.rtl).getHeight();
        float h3 = buildLayout(context.getString(R.string.tax_doc_col_total), m.wTotal - 2 * pad,
                hTextSize, COLOR_DARK, true, Layout.Alignment.ALIGN_OPPOSITE, m.rtl).getHeight();
        return Math.max(h1, Math.max(h2, h3)) + 10f * m.docScale;
    }

    private static float measureRowHeight(TaxInvoiceItem item, DocMetrics m) {
        float pad = 4f * m.docScale;
        float rowSize = fs(m, 9f);
        StaticLayout sl = buildLayout(item.getDesignation(), Math.max(24f, m.wDesc - 2 * pad),
                rowSize, COLOR_DARK, false, Layout.Alignment.ALIGN_CENTER, m.rtl);
        return Math.max(20f * m.docScale, sl.getHeight() + 10f * m.docScale);
    }

    private static float drawOrMeasureTotals(Context context, Canvas canvas, TaxInvoice invoice, DocMetrics m, float topY) {
        float sumW = Math.min(m.contentW, Math.max(m.contentW * 0.56f, 200f * m.docScale));
        float sumLeft = m.rtl ? m.margin : (m.pageW - m.margin - sumW);
        float labelW = sumW * 0.52f;
        float valW = sumW * 0.48f;
        float sSize = fs(m, 9.2f);
        float ttcSize = fs(m, 10.5f);

        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{context.getString(R.string.tax_doc_subtotal_ht), formatMoney(invoice.getTotalHt()) + " DH"});
        if (invoice.getTotalDiscount() > 0.001) {
            rows.add(new String[]{context.getString(R.string.tax_form_summary_discount), "-" + formatMoney(invoice.getTotalDiscount()) + " DH"});
            rows.add(new String[]{context.getString(R.string.tax_doc_taxable_base), formatMoney(invoice.getTaxableBase()) + " DH"});
        }
        if (m.showVat) {
            if (invoice.getVatBreakdown().isEmpty()) {
                rows.add(new String[]{context.getString(R.string.tax_form_summary_total_tva), "0,00 DH"});
            } else {
                for (Map.Entry<Double, Double> entry : invoice.getVatBreakdown().entrySet()) {
                    rows.add(new String[]{
                            context.getString(R.string.tax_doc_tva_rate_format, formatQty(entry.getKey())),
                            formatMoney(entry.getValue()) + " DH"
                    });
                }
            }
        }

        float lX = m.rtl ? (sumLeft + valW) : sumLeft;
        float vX = m.rtl ? sumLeft : (sumLeft + labelW);

        float y = 0f;
        for (String[] r : rows) {
            StaticLayout lSl = buildLayout(r[0], labelW, sSize, COLOR_DARK, false, Layout.Alignment.ALIGN_NORMAL, m.rtl);
            StaticLayout vSl = buildLayout(r[1], valW, sSize, COLOR_DARK, false, Layout.Alignment.ALIGN_OPPOSITE, m.rtl);
            float rh = Math.max(lSl.getHeight(), vSl.getHeight()) + 4f * m.docScale;
            if (canvas != null) {
                drawLayout(canvas, lSl, lX, topY + y);
                drawLayout(canvas, vSl, vX, topY + y);
            }
            y += rh;
        }

        StaticLayout ttcL = buildLayout(context.getString(R.string.tax_doc_total_ttc),
                labelW - 6f * m.docScale, ttcSize, COLOR_DARK, true, Layout.Alignment.ALIGN_NORMAL, m.rtl);
        StaticLayout ttcV = buildLayout(formatMoney(invoice.getTotalTtc()) + " DH",
                valW - 6f * m.docScale, ttcSize, COLOR_DARK, true, Layout.Alignment.ALIGN_OPPOSITE, m.rtl);
        float ttcH = Math.max(ttcL.getHeight(), ttcV.getHeight()) + 10f * m.docScale;
        if (canvas != null) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(COLOR_HEADER_BG);
            canvas.drawRect(sumLeft, topY + y, sumLeft + sumW, topY + y + ttcH, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(COLOR_BORDER);
            canvas.drawRect(sumLeft, topY + y, sumLeft + sumW, topY + y + ttcH, p);
            float ttcLX = m.rtl ? (sumLeft + valW + 2f * m.docScale) : (sumLeft + 4f * m.docScale);
            float ttcVX = m.rtl ? (sumLeft + 4f * m.docScale) : (sumLeft + labelW + 2f * m.docScale);
            drawLayout(canvas, ttcL, ttcLX, topY + y + 5f * m.docScale);
            drawLayout(canvas, ttcV, ttcVX, topY + y + 5f * m.docScale);
        }
        y += ttcH + 4f * m.docScale;

        String payStatus = invoice.getPaymentStatus();
        double remaining = invoice.getRemainingAmount();
        if (TaxInvoice.STATUS_UNPAID.equals(payStatus) && remaining <= 0.001 && invoice.getTotalTtc() > 0.001) {
            remaining = invoice.getTotalTtc();
        } else if (TaxInvoice.STATUS_PARTIAL.equals(payStatus) && remaining <= 0.001
                && invoice.getTotalTtc() > invoice.getAmountPaid() + 0.001) {
            remaining = Math.max(0.0, invoice.getTotalTtc() - invoice.getAmountPaid());
        }

        boolean showPartialSummary = TaxInvoice.STATUS_PARTIAL.equals(payStatus) && remaining > 0.001;
        boolean showUnpaidSummary = TaxInvoice.STATUS_UNPAID.equals(payStatus) && remaining > 0.001;

        if (showPartialSummary || showUnpaidSummary) {
            int accentColor = COLOR_NAVY;

            if (showPartialSummary) {
                StaticLayout pL = buildLayout(context.getString(R.string.tax_doc_amount_paid),
                        labelW, sSize, COLOR_DARK, false, Layout.Alignment.ALIGN_NORMAL, m.rtl);
                StaticLayout pV = buildLayout(formatMoney(invoice.getAmountPaid()) + " DH",
                        valW, sSize, COLOR_DARK, true, Layout.Alignment.ALIGN_OPPOSITE, m.rtl);
                float ph = Math.max(pL.getHeight(), pV.getHeight()) + 4f * m.docScale;
                if (canvas != null) {
                    drawLayout(canvas, pL, lX, topY + y);
                    drawLayout(canvas, pV, vX, topY + y);
                }
                y += ph;
            }

            StaticLayout rL = buildLayout(context.getString(R.string.tax_doc_remaining),
                    labelW, sSize, accentColor, true, Layout.Alignment.ALIGN_NORMAL, m.rtl);
            StaticLayout rV = buildLayout(formatMoney(remaining) + " DH",
                    valW, sSize, accentColor, true, Layout.Alignment.ALIGN_OPPOSITE, m.rtl);
            float rh = Math.max(rL.getHeight(), rV.getHeight()) + 4f * m.docScale;
            if (canvas != null) {
                drawLayout(canvas, rL, lX, topY + y);
                drawLayout(canvas, rV, vX, topY + y);
            }
            y += rh;
        }
        return y;
    }

    private static float drawOrMeasureFooter(Context context, Canvas canvas, TaxInvoiceStoreProfile store,
                                             TaxInvoice invoice, DocMetrics m,
                                             float topY, int pageNum, int totalPages) {
        StaticLayout pageSl = buildLayout(pageNum + "/" + totalPages, m.contentW,
                fs(m, 8f), COLOR_MUTED, false, Layout.Alignment.ALIGN_OPPOSITE, m.rtl);
        List<String> lines = buildFooterLines(context, store, invoice);
        List<StaticLayout> lineLayouts = new ArrayList<>(lines.size());
        float fy = pageSl.getHeight() + 6f * m.docScale;
        for (String line : lines) {
            StaticLayout sl = buildLayout(wrapBidi(line, m.rtl), m.contentW, fs(m, 7.8f), COLOR_MUTED,
                    false, Layout.Alignment.ALIGN_CENTER, m.rtl);
            lineLayouts.add(sl);
            fy += sl.getHeight() + 4f * m.docScale;
        }

        if (canvas != null) {
            drawLayout(canvas, pageSl, m.margin, topY);
            float divY = topY + pageSl.getHeight() + 3f * m.docScale;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(COLOR_BORDER);
            p.setStrokeWidth(0.8f * m.docScale);
            canvas.drawLine(m.margin, divY, m.pageW - m.margin, divY, p);

            float curY = divY + 5f * m.docScale;
            for (StaticLayout sl : lineLayouts) {
                drawLayout(canvas, sl, m.margin, curY);
                curY += sl.getHeight() + 4f * m.docScale;
            }
        }
        return fy;
    }

    private static List<String> buildFooterLines(Context context, TaxInvoiceStoreProfile store, TaxInvoice invoice) {
        List<String> lines = new ArrayList<>();
        if (store.showAdresse && !store.adresse.isEmpty()) {
            lines.add(store.adresse);
        }

        List<String> legal = new ArrayList<>();
        if (store.showRc && !store.rc.isEmpty()) legal.add("RC : " + store.rc);
        if (store.showIf && !store.ifNumber.isEmpty()) legal.add("IF : " + store.ifNumber);
        if (store.showTp && !store.tpNumber.isEmpty()) legal.add("TP : " + store.tpNumber);
        if (store.showIce && !store.ice.isEmpty()) legal.add("ICE : " + store.ice);
        if (store.showCnss && !store.cnss.isEmpty()) legal.add("CNSS : " + store.cnss);
        if (store.showCapital && !store.capital.isEmpty()) legal.add("Capital : " + TaxInvoiceCalculator.formatCapital(store.capital));
        if (!legal.isEmpty()) {
            lines.add(joinParts(legal));
        }

        String telLabel = context.getString(R.string.tax_doc_tel_label);
        List<String> contact = new ArrayList<>();
        if (store.showEmail && !store.email.isEmpty()) contact.add("E-mail : " + store.email);
        if (store.showTel && !store.tel.isEmpty()) contact.add(telLabel + " : " + store.tel);
        if (store.showFax && !store.fax.isEmpty()) contact.add("Fax : " + store.fax);
        if (!contact.isEmpty()) {
            lines.add(joinParts(contact));
        }

        boolean allowBank = !"Virement".equalsIgnoreCase(invoice.getPaymentMethod())
                || invoice.isIncludeBankOnTransfer();
        if (allowBank) {
            List<String> bank = new ArrayList<>();
            if (store.showBanque && !store.banque.isEmpty()) bank.add("Banque : " + store.banque);
            if (store.showAgence && !store.agence.isEmpty()) bank.add("Agence : " + store.agence);
            if (store.showRib && !store.rib.isEmpty()) bank.add("RIB : " + store.rib);
            if (!bank.isEmpty()) {
                lines.add(joinParts(bank));
            }
        }
        return lines;
    }

    public static String formatCapital(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String cleaned = raw.trim();
        String upper = cleaned.toUpperCase(Locale.US);
        if (upper.contains("DH") || upper.contains("MAD") || upper.contains("د.م")) {
            return cleaned;
        }
        String numeric = cleaned.replaceAll("[\\s,]", "").replace(",", ".");
        try {
            double val = Double.parseDouble(numeric);
            return formatMoney(val) + " DH";
        } catch (NumberFormatException e) {
            return cleaned + " DH";
        }
    }

    private static StaticLayout buildLayout(String text, float width, float textSize,
                                            int color, boolean bold, Layout.Alignment align, boolean rtl) {
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(color);
        tp.setTextSize(textSize);
        tp.setTypeface(bold ? Typeface.create(Typeface.DEFAULT, Typeface.BOLD) : Typeface.DEFAULT);
        String safeText = text != null ? text : "";
        return StaticLayout.Builder.obtain(safeText, 0, safeText.length(), tp, Math.max(16, Math.round(width)))
                .setAlignment(align)
                .setLineSpacing(0f, 1.15f)
                .setIncludePad(true)
                .setTextDirection(rtl ? TextDirectionHeuristics.RTL : TextDirectionHeuristics.LTR)
                .build();
    }

    private static String wrapBidi(String text, boolean rtl) {
        if (text == null || text.isEmpty()) return "";
        return BidiFormatter.getInstance(rtl).unicodeWrap(text);
    }

    private static String resolvePaymentStatusLabel(Context context, String status) {
        if ("PAID_FULL".equals(status)) return context.getString(R.string.tax_form_status_paid_full);
        if ("PAID_PARTIAL".equals(status)) return context.getString(R.string.tax_form_status_paid_partial);
        return context.getString(R.string.tax_form_status_unpaid);
    }

    private static void drawLayout(Canvas canvas, StaticLayout sl, float x, float y) {
        canvas.save();
        canvas.translate(x, y);
        sl.draw(canvas);
        canvas.restore();
    }

    private static String joinParts(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(" • ");
            sb.append(parts.get(i));
        }
        return sb.toString();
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

    private static String sanitizeFileName(String s) {
        if (s == null || s.trim().isEmpty()) return "Facture";
        return s.trim().replaceAll("[^a-zA-Z0-9_-]", "_");
    }
}
