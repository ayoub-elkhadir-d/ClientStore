package com.client.mystore;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.client.mystore.database.TaxInvoiceDao;
import com.client.mystore.dialogs.PaperConfigBottomSheet;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.utils.TaxInvoiceDocumentGenerator;
import com.client.mystore.utils.editor.InvoiceCanvasRenderer;
import com.client.mystore.utils.editor.InvoiceEditorExporter;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Historical Tax Invoice (Facture) Viewer.
 * Always renders using the saved invoice's own customer/store/template snapshots
 * so historical invoices never change when store info or default templates change.
 */
public class TaxInvoiceDetailsActivity extends BaseActivity {

    public static final String EXTRA_TAX_INVOICE_ID = "extra_tax_invoice_id";

    private TaxInvoice invoice;
    private PaperConfig paperConfig;
    private LinearLayout containerPages;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_tax_invoice_details);

        long id = getIntent().getLongExtra(EXTRA_TAX_INVOICE_ID, -1L);
        if (id <= 0) {
            Toast.makeText(this, "لم يتم العثور على الفاتورة", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        invoice = new TaxInvoiceDao(this).getTaxInvoiceById(id);
        if (invoice == null) {
            Toast.makeText(this, "لم يتم العثور على الفاتورة", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        paperConfig = PaperConfig.load(this);
        containerPages = findViewById(R.id.container_tax_det_pages);

        TextView tvTitle = findViewById(R.id.tv_tax_det_title);
        tvTitle.setText("Facture N° " + invoice.getInvoiceNumber());

        findViewById(R.id.btn_tax_det_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_tax_det_paper).setOnClickListener(v ->
                PaperConfigBottomSheet.newInstance(paperConfig, updated -> {
                    paperConfig = updated;
                    paperConfig.save(this);
                    renderPages();
                }).show(getSupportFragmentManager(), PaperConfigBottomSheet.TAG));

        findViewById(R.id.btn_tax_det_print).setOnClickListener(v -> printHistorical(this, invoice, paperConfig));
        findViewById(R.id.btn_tax_det_pdf).setOnClickListener(v -> exportPdfHistorical(this, invoice, paperConfig));
        findViewById(R.id.btn_tax_det_image).setOnClickListener(v -> exportImageHistorical(this, invoice, paperConfig));
        findViewById(R.id.btn_tax_det_share).setOnClickListener(v -> showShareHistorical(this, invoice, paperConfig));

        renderPages();
    }

    private void renderPages() {
        containerPages.removeAllViews();
        List<Bitmap> pages = renderHistoricalPages(this, invoice, paperConfig);
        for (Bitmap bmp : pages) {
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = 24;
            card.setLayoutParams(lp);
            card.setRadius(16f);
            card.setCardElevation(6f);

            ImageView iv = new ImageView(this);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageBitmap(bmp);
            card.addView(iv);
            containerPages.addView(card);
        }
    }

    public static TaxInvoiceStoreProfile resolveHistoricalStore(TaxInvoice inv) {
        return TaxInvoiceStoreProfile.fromJson(
                inv.getStoreSnapshotJson(), inv.getStoreVisibilityJson());
    }

    public static InvoiceDocument parseHistoricalDocument(TaxInvoice inv) {
        String snap = inv != null ? inv.getTemplateJsonSnapshot() : null;
        if (snap == null || snap.trim().isEmpty()) {
            return null;
        }
        try {
            return InvoiceDocument.fromJsonString(snap);
        } catch (Exception e) {
            return null;
        }
    }

    public static List<Bitmap> renderHistoricalPages(Context ctx, TaxInvoice inv, PaperConfig cfg) {
        InvoiceDocument customDoc = parseHistoricalDocument(inv);
        if (customDoc == null) {
            return TaxInvoiceDocumentGenerator.renderPreviewPages(ctx, inv, cfg);
        }
        customDoc.applyPaperConfig(cfg);
        TaxInvoiceStoreProfile store = resolveHistoricalStore(inv);
        List<Bitmap> pages = new ArrayList<>();
        InvoiceCanvasRenderer renderer = new InvoiceCanvasRenderer();
        float scale = (cfg != null && cfg.isThermal()) ? 2.4f : 1.8f;
        int w = Math.max(120, Math.round(customDoc.getPageWidthPt() * scale));
        int h = Math.max(160, Math.round(customDoc.getPageHeightPt() * scale));
        try {
            for (InvoicePage page : customDoc.getPages()) {
                Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                c.drawColor(Color.WHITE);
                c.scale(scale, scale);
                renderer.drawPage(c, customDoc, page, inv, store, false);
                pages.add(bmp);
            }
        } finally {
            renderer.clearCache();
        }
        return pages;
    }

    public static void printHistorical(Activity activity, TaxInvoice inv, PaperConfig cfg) {
        InvoiceDocument customDoc = parseHistoricalDocument(inv);
        if (customDoc != null) {
            InvoiceEditorExporter.printDocument(activity, customDoc, inv, resolveHistoricalStore(inv), cfg);
        } else {
            TaxInvoiceDocumentGenerator.printInvoice(activity, inv, cfg);
        }
    }

    public static void exportPdfHistorical(Context ctx, TaxInvoice inv, PaperConfig cfg) {
        try {
            InvoiceDocument customDoc = parseHistoricalDocument(inv);
            if (customDoc != null) {
                TaxInvoiceStoreProfile store = resolveHistoricalStore(inv);
                File pdf = InvoiceEditorExporter.exportPdf(ctx, customDoc, inv, store, cfg);
                Toast.makeText(ctx, "تم إنشاء PDF: " + pdf.getName(), Toast.LENGTH_SHORT).show();
                InvoiceEditorExporter.sharePdf(ctx, customDoc, inv, store, cfg);
            } else {
                File pdf = TaxInvoiceDocumentGenerator.exportPdf(ctx, inv, cfg);
                Toast.makeText(ctx, "تم إنشاء PDF: " + pdf.getName(), Toast.LENGTH_SHORT).show();
                TaxInvoiceDocumentGenerator.sharePdf(ctx, inv, cfg);
            }
        } catch (Exception e) {
            Toast.makeText(ctx, "تعذر تصدير PDF", Toast.LENGTH_SHORT).show();
        }
    }

    public static void exportImageHistorical(Context ctx, TaxInvoice inv, PaperConfig cfg) {
        try {
            InvoiceDocument customDoc = parseHistoricalDocument(inv);
            if (customDoc != null) {
                TaxInvoiceStoreProfile store = resolveHistoricalStore(inv);
                List<File> pngs = InvoiceEditorExporter.exportImages(ctx, customDoc, inv, store, cfg, true);
                String name = pngs.isEmpty() ? "invoice.png" : pngs.get(0).getName();
                Toast.makeText(ctx, "تم إنشاء الصورة: " + name, Toast.LENGTH_SHORT).show();
                InvoiceEditorExporter.shareImages(ctx, customDoc, inv, store, cfg, true);
            } else {
                File png = TaxInvoiceDocumentGenerator.exportPng(ctx, inv, cfg);
                Toast.makeText(ctx, "تم إنشاء الصورة: " + png.getName(), Toast.LENGTH_SHORT).show();
                TaxInvoiceDocumentGenerator.shareImage(ctx, inv, cfg);
            }
        } catch (Exception e) {
            Toast.makeText(ctx, "تعذر تصدير الصورة", Toast.LENGTH_SHORT).show();
        }
    }

    public static void showShareHistorical(Context ctx, TaxInvoice inv, PaperConfig cfg) {
        InvoiceDocument customDoc = parseHistoricalDocument(inv);
        new MaterialAlertDialogBuilder(ctx)
                .setTitle("مشاركة الفاتورة")
                .setItems(new String[]{"مشاركة كـ PDF", "مشاركة كصورة (PNG)"}, (d, which) -> {
                    if (which == 0) {
                        if (customDoc != null) {
                            InvoiceEditorExporter.sharePdf(ctx, customDoc, inv, resolveHistoricalStore(inv), cfg);
                        } else {
                            TaxInvoiceDocumentGenerator.sharePdf(ctx, inv, cfg);
                        }
                    } else {
                        if (customDoc != null) {
                            InvoiceEditorExporter.shareImages(ctx, customDoc, inv, resolveHistoricalStore(inv), cfg, true);
                        } else {
                            TaxInvoiceDocumentGenerator.shareImage(ctx, inv, cfg);
                        }
                    }
                })
                .show();
    }
}
