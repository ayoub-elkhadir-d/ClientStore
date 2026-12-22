package com.client.mystore.utils.editor;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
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
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoicePage;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Unified export engine for {@link InvoiceDocument} using {@link InvoiceCanvasRenderer}.
 * Supports vector/text PdfDocument export, PNG/JPEG image export, Android PrintManager, and FileProvider sharing.
 */
public final class InvoiceEditorExporter {

    private InvoiceEditorExporter() {
    }

    public static File exportPdf(Context context, InvoiceDocument doc, TaxInvoice invoice,
                                 TaxInvoiceStoreProfile store, PaperConfig paperConfig) throws IOException {
        InvoiceDocument targetDoc = adaptCopy(doc, paperConfig);
        InvoiceCanvasRenderer renderer = new InvoiceCanvasRenderer();
        PdfDocument pdf = new PdfDocument();
        try {
            int w = Math.max(120, Math.round(targetDoc.getPageWidthPt()));
            int h = Math.max(160, Math.round(targetDoc.getPageHeightPt()));
            List<InvoicePage> pages = targetDoc.getPages();
            for (int i = 0; i < pages.size(); i++) {
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(w, h, i + 1).create();
                PdfDocument.Page page = pdf.startPage(info);
                Canvas canvas = page.getCanvas();
                canvas.drawColor(Color.WHITE);
                renderer.drawPage(canvas, targetDoc, pages.get(i), invoice, store, false);
                pdf.finishPage(page);
            }

            File dir = ensureExportDir(context);
            String base = sanitize(invoice != null ? invoice.getInvoiceNumber() : targetDoc.getName());
            File out = new File(dir, base + ".pdf");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                pdf.writeTo(fos);
            }
            return out;
        } finally {
            pdf.close();
            renderer.clearCache();
        }
    }

    public static List<File> exportImages(Context context, InvoiceDocument doc, TaxInvoice invoice,
                                          TaxInvoiceStoreProfile store, PaperConfig paperConfig,
                                          boolean asPng) throws IOException {
        InvoiceDocument targetDoc = adaptCopy(doc, paperConfig);
        InvoiceCanvasRenderer renderer = new InvoiceCanvasRenderer();
        List<File> files = new ArrayList<>();
        float scale = (paperConfig != null && paperConfig.isThermal()) ? 2.8f : 2.0f;
        int w = Math.max(120, Math.round(targetDoc.getPageWidthPt() * scale));
        int h = Math.max(160, Math.round(targetDoc.getPageHeightPt() * scale));

        try {
            File dir = ensureExportDir(context);
            String base = sanitize(invoice != null ? invoice.getInvoiceNumber() : targetDoc.getName());
            String ext = asPng ? ".png" : ".jpg";
            Bitmap.CompressFormat fmt = asPng ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG;

            List<InvoicePage> pages = targetDoc.getPages();
            for (int i = 0; i < pages.size(); i++) {
                Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                try {
                    Canvas c = new Canvas(bmp);
                    c.drawColor(Color.WHITE);
                    c.scale(scale, scale);
                    renderer.drawPage(c, targetDoc, pages.get(i), invoice, store, false);

                    String suffix = pages.size() > 1 ? "_p" + (i + 1) : "";
                    File out = new File(dir, base + suffix + ext);
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        bmp.compress(fmt, asPng ? 100 : 92, fos);
                    }
                    files.add(out);
                } finally {
                    bmp.recycle();
                }
            }
            return files;
        } finally {
            renderer.clearCache();
        }
    }

    public static void printDocument(Activity activity, InvoiceDocument doc, TaxInvoice invoice,
                                     TaxInvoiceStoreProfile store, PaperConfig paperConfig) {
        if (activity == null || doc == null) return;
        PrintManager pm = (PrintManager) activity.getSystemService(Context.PRINT_SERVICE);
        if (pm == null) {
            Toast.makeText(activity, "خدمة الطباعة غير متوفرة", Toast.LENGTH_SHORT).show();
            return;
        }
        PaperConfig safeCfg = paperConfig != null ? paperConfig : PaperConfig.forPreset(PaperConfig.PRESET_A4);
        InvoiceDocument targetDoc = adaptCopy(doc, safeCfg);
        String jobName = "Facture_" + sanitize(invoice != null ? invoice.getInvoiceNumber() : targetDoc.getName());

        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(safeCfg.toMediaSize())
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build();

        pm.print(jobName, new PrintDocumentAdapter() {
            @Override
            public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                                 CancellationSignal cancellationSignal,
                                 LayoutResultCallback callback, Bundle extras) {
                if (cancellationSignal.isCanceled()) {
                    callback.onLayoutCancelled();
                    return;
                }
                PrintDocumentInfo info = new PrintDocumentInfo.Builder(jobName + ".pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(targetDoc.getPages().size())
                        .build();
                callback.onLayoutFinished(info, true);
            }

            @Override
            public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                                CancellationSignal cancellationSignal,
                                WriteResultCallback callback) {
                PdfDocument pdf = new PdfDocument();
                InvoiceCanvasRenderer renderer = new InvoiceCanvasRenderer();
                try {
                    int w = Math.max(120, Math.round(targetDoc.getPageWidthPt()));
                    int h = Math.max(160, Math.round(targetDoc.getPageHeightPt()));
                    List<InvoicePage> docPages = targetDoc.getPages();
                    for (int i = 0; i < docPages.size(); i++) {
                        if (cancellationSignal.isCanceled()) {
                            callback.onWriteCancelled();
                            return;
                        }
                        PdfDocument.PageInfo pInfo = new PdfDocument.PageInfo.Builder(w, h, i + 1).create();
                        PdfDocument.Page page = pdf.startPage(pInfo);
                        Canvas canvas = page.getCanvas();
                        canvas.drawColor(Color.WHITE);
                        renderer.drawPage(canvas, targetDoc, docPages.get(i), invoice, store, false);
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
                    renderer.clearCache();
                }
            }
        }, attrs);
    }

    public static void sharePdf(Context context, InvoiceDocument doc, TaxInvoice invoice,
                                TaxInvoiceStoreProfile store, PaperConfig paperConfig) {
        try {
            File pdf = exportPdf(context, doc, invoice, store, paperConfig);
            Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", pdf);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("application/pdf");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(Intent.createChooser(intent, "مشاركة الفاتورة PDF"));
        } catch (Exception e) {
            Toast.makeText(context, "تعذر تصدير PDF", Toast.LENGTH_SHORT).show();
        }
    }

    public static void shareImages(Context context, InvoiceDocument doc, TaxInvoice invoice,
                                   TaxInvoiceStoreProfile store, PaperConfig paperConfig, boolean asPng) {
        try {
            List<File> imgs = exportImages(context, doc, invoice, store, paperConfig, asPng);
            if (imgs.isEmpty()) return;
            String mime = asPng ? "image/png" : "image/jpeg";
            if (imgs.size() == 1) {
                Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", imgs.get(0));
                Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType(mime);
                intent.putExtra(Intent.EXTRA_STREAM, uri);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                context.startActivity(Intent.createChooser(intent, "مشاركة صورة الفاتورة"));
            } else {
                ArrayList<Uri> uris = new ArrayList<>();
                for (File f : imgs) {
                    uris.add(FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", f));
                }
                Intent intent = new Intent(Intent.ACTION_SEND_MULTIPLE);
                intent.setType(mime);
                intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                context.startActivity(Intent.createChooser(intent, "مشاركة صفحات الفاتورة"));
            }
        } catch (Exception e) {
            Toast.makeText(context, "تعذر تصدير الصورة", Toast.LENGTH_SHORT).show();
        }
    }

    private static InvoiceDocument adaptCopy(InvoiceDocument source, PaperConfig cfg) {
        InvoiceDocument copy = InvoiceDocument.fromJsonString(source.toJsonString());
        if (cfg != null) {
            copy.applyPaperConfig(cfg);
        }
        return copy;
    }

    private static File ensureExportDir(Context context) throws IOException {
        File dir = new File(context.getCacheDir(), "editor_exports");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Failed to create export directory");
        }
        return dir;
    }

    private static String sanitize(String s) {
        if (s == null || s.trim().isEmpty()) return "Facture_Design";
        return s.trim().replaceAll("[^a-zA-Z0-9_-]", "_");
    }
}
