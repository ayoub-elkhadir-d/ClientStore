package com.client.mystore;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.client.mystore.database.SalesInvoiceDao;
import com.client.mystore.database.TemplateDao;
import com.client.mystore.models.InvoiceTemplate;
import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.SalesInvoiceItem;
import com.client.mystore.utils.InvoicePdfGenerator;
import com.client.mystore.utils.StoreProfileManager;
import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Read-only Full A4 Invoice Preview (Stitch S-14).
 * Renders the selected InvoiceTemplate with real SalesInvoice data (or sample preview data)
 * and provides Print, PDF export, and Share actions matching InvoicePdfGenerator output.
 */
public class InvoiceFullPreviewActivity extends BaseActivity {

    public static final String EXTRA_TEMPLATE_ID = "extra_template_id";
    public static final String EXTRA_SALES_INVOICE_ID = "extra_sales_invoice_id";
    public static final String EXTRA_FROM_DESIGNER = "extra_from_designer";

    private TemplateDao templateDao;
    private SalesInvoiceDao salesInvoiceDao;
    private StoreProfileManager storeProfile;

    private InvoiceTemplate template;
    private SalesInvoice invoice;
    private boolean fromDesigner;

    private MaterialCardView cardPaper;
    private LinearLayout llContent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_invoice_full_preview);
        templateDao = new TemplateDao(this);
        salesInvoiceDao = new SalesInvoiceDao(this);
        storeProfile = StoreProfileManager.getInstance(this);

        long templateId = getIntent().getLongExtra(EXTRA_TEMPLATE_ID, -1);
        long invoiceId = getIntent().getLongExtra(EXTRA_SALES_INVOICE_ID, -1);
        fromDesigner = getIntent().getBooleanExtra(EXTRA_FROM_DESIGNER, false);

        template = templateId > 0 ? templateDao.getTemplateById(templateId) : templateDao.getDefaultTemplate();
        if (template == null) template = new InvoiceTemplate();

        invoice = invoiceId > 0 ? salesInvoiceDao.getSalesInvoiceById(invoiceId) : null;
        if (invoice == null) {
            invoice = buildSampleInvoice();
        }

        cardPaper = findViewById(R.id.card_preview_a4_paper);
        llContent = findViewById(R.id.ll_preview_a4_content);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_edit_template).setOnClickListener(v -> openEditTemplate());
        findViewById(R.id.btn_preview_print).setOnClickListener(v -> handlePdfAction(true, false));
        findViewById(R.id.btn_preview_pdf).setOnClickListener(v -> handlePdfAction(false, false));
        findViewById(R.id.btn_preview_share).setOnClickListener(v -> handlePdfAction(false, true));

        renderPreview();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (template != null && template.getId() > 0) {
            InvoiceTemplate refreshed = templateDao.getTemplateById(template.getId());
            if (refreshed != null) {
                template = refreshed;
                renderPreview();
            }
        }
    }

    private void openEditTemplate() {
        if (fromDesigner) {
            finish();
            return;
        }
        Intent intent = new Intent(this, InvoiceDesignerActivity.class);
        if (template != null && template.getId() > 0) {
            intent.putExtra(InvoiceDesignerActivity.EXTRA_TEMPLATE_ID, template.getId());
        }
        startActivity(intent);
    }

    private void handlePdfAction(boolean printMode, boolean shareMode) {
        try {
            File pdf = InvoicePdfGenerator.generateMoroccanFacturePdf(this, invoice, template, storeProfile);
            if (printMode) {
                InvoicePdfGenerator.printPdf(this, pdf, invoice.getInvoiceNumber());
            } else if (shareMode) {
                InvoicePdfGenerator.sharePdf(this, pdf);
            } else {
                Toast.makeText(this, getString(R.string.preview_pdf_saved) + ": " + pdf.getName(), Toast.LENGTH_LONG).show();
                InvoicePdfGenerator.sharePdf(this, pdf);
            }
        } catch (Exception e) {
            Toast.makeText(this, R.string.preview_pdf_error, Toast.LENGTH_SHORT).show();
        }
    }

    private void renderPreview() {
        llContent.removeAllViews();
        int accentColor = Color.parseColor("#172B4D");
        if (InvoiceTemplate.PRESET_BLUE.equals(template.getThemePreset())) {
            accentColor = Color.parseColor("#2563EB");
        } else if (InvoiceTemplate.PRESET_BORDERED.equals(template.getThemePreset())) {
            accentColor = Color.parseColor("#0F172A");
        }

        boolean isBordered = InvoiceTemplate.PRESET_BORDERED.equals(template.getThemePreset());
        cardPaper.setStrokeColor(isBordered ? accentColor : Color.parseColor("#CBD5E1"));
        cardPaper.setStrokeWidth(isBordered ? dp(2) : dp(1));

        List<BlockEntry> blocks = parseBlocks(template.getBlocksJson());
        for (BlockEntry entry : blocks) {
            View blockView = buildBlock(entry.id, entry.align, accentColor);
            if (blockView != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = dp(12);
                blockView.setLayoutParams(lp);
                llContent.addView(blockView);
            }
        }
    }

    private View buildBlock(String blockId, String align, int accentColor) {
        int gravity = "CENTER".equals(align) ? Gravity.CENTER_HORIZONTAL
                : ("END".equals(align) ? Gravity.END : Gravity.START);

        switch (blockId) {
            case InvoiceDesignerActivity.BLOCK_HEADER: {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackgroundColor(accentColor);
                row.setPadding(dp(12), dp(12), dp(12), dp(12));

                if (template.isShowLogo()) {
                    ImageView ivLogo = new ImageView(this);
                    LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(dp(42), dp(42));
                    imgLp.rightMargin = dp(12);
                    ivLogo.setLayoutParams(imgLp);
                    String logoPath = storeProfile.getLogoPath();
                    if (!logoPath.isEmpty() && new File(logoPath).exists()) {
                        Bitmap bmp = BitmapFactory.decodeFile(logoPath);
                        if (bmp != null) ivLogo.setImageBitmap(bmp);
                    } else {
                        ivLogo.setImageResource(R.mipmap.ic_launcher_round);
                    }
                    row.addView(ivLogo);
                }

                LinearLayout left = new LinearLayout(this);
                left.setOrientation(LinearLayout.VERTICAL);
                left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                left.addView(makeText(orDash(storeProfile.getStoreName()), 15, Color.WHITE, true));
                if (!storeProfile.getAddress().isEmpty()) {
                    left.addView(makeText(storeProfile.getAddress(), 10, Color.parseColor("#E2E8F0"), false));
                }
                if (!storeProfile.getPhone().isEmpty()) {
                    left.addView(makeText("Tél: " + storeProfile.getPhone(), 10, Color.parseColor("#E2E8F0"), false));
                }
                row.addView(left);

                LinearLayout right = new LinearLayout(this);
                right.setOrientation(LinearLayout.VERTICAL);
                right.setGravity(Gravity.END);
                right.addView(makeText("FACTURE", 16, Color.WHITE, true));
                right.addView(makeText("N° " + invoice.getInvoiceNumber(), 11, Color.parseColor("#E2E8F0"), false));
                row.addView(right);
                return row;
            }
            case InvoiceDesignerActivity.BLOCK_CLIENT: {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(gravity);
                String dateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        .format(new Date(invoice.getCreatedAtMillis() > 0 ? invoice.getCreatedAtMillis() : System.currentTimeMillis()));
                col.addView(makeText("Client: " + invoice.getCustomerName(),
                        12, Color.parseColor("#0F172A"), true));
                if (!invoice.getCustomerPhone().isEmpty()) {
                    col.addView(makeText("Tél: " + invoice.getCustomerPhone(), 10, Color.parseColor("#475569"), false));
                }
                if (!invoice.getCustomerIce().isEmpty()) {
                    col.addView(makeText("ICE: " + invoice.getCustomerIce(), 10, Color.parseColor("#475569"), false));
                }
                col.addView(makeText("Date: " + dateStr, 10, Color.parseColor("#475569"), false));
                return col;
            }
            case InvoiceDesignerActivity.BLOCK_TABLE: {
                LinearLayout table = new LinearLayout(this);
                table.setOrientation(LinearLayout.VERTICAL);

                StringBuilder headerSb = new StringBuilder();
                if (template.isShowColRef()) headerSb.append("Réf | ");
                if (template.isShowColDesc()) headerSb.append("Désignation | ");
                headerSb.append("Qté | P.U");
                if (template.isShowColRemise()) headerSb.append(" | Rem.");
                if (template.isShowColTva()) headerSb.append(" | TVA");
                headerSb.append(" | Total HT");

                TextView tvHead = makeText(headerSb.toString(), 10, accentColor, true);
                tvHead.setBackgroundColor(Color.parseColor("#F1F5F9"));
                tvHead.setPadding(dp(8), dp(6), dp(8), dp(6));
                table.addView(tvHead);

                for (SalesInvoiceItem item : invoice.getItems()) {
                    StringBuilder rowSb = new StringBuilder();
                    if (template.isShowColRef()) {
                        String ref = item.getProductId() != null ? "PRD-" + item.getProductId() : "-";
                        rowSb.append(ref).append(" | ");
                    }
                    if (template.isShowColDesc()) rowSb.append(item.getProductNameSnapshot()).append(" | ");
                    rowSb.append(item.getQuantity()).append(" | ")
                            .append(String.format(Locale.US, "%.2f", item.getUnitPriceApplied()));
                    if (template.isShowColRemise()) {
                        double rem = Math.max(0.0, item.getUnitPriceStandard() - item.getUnitPriceApplied());
                        rowSb.append(" | ").append(String.format(Locale.US, "%.2f", rem));
                    }
                    if (template.isShowColTva()) {
                        rowSb.append(" | ").append(String.format(Locale.US, "%.0f%%", invoice.getTaxRate()));
                    }
                    rowSb.append(" | ").append(String.format(Locale.US, "%.2f DH", item.getLineTotal()));

                    TextView tvRow = makeText(rowSb.toString(), 10, Color.parseColor("#1E293B"), false);
                    tvRow.setPadding(dp(8), dp(6), dp(8), dp(6));
                    table.addView(tvRow);
                }
                return table;
            }
            case InvoiceDesignerActivity.BLOCK_SUMMARY: {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.END);
                col.addView(makeText(String.format(Locale.US, "Total HT: %.2f DH", invoice.getSubtotalOriginal()),
                        11, Color.parseColor("#334155"), false));
                col.addView(makeText(String.format(Locale.US, "TVA: %.2f DH", invoice.getTaxAmount()),
                        11, Color.parseColor("#334155"), false));
                col.addView(makeText(String.format(Locale.US, "Total TTC: %.2f DH", invoice.getTotalNet()),
                        13, accentColor, true));
                return col;
            }
            case InvoiceDesignerActivity.BLOCK_STAMP: {
                if (!template.isShowStamp()) return null;
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(gravity);
                String stampPath = template.getStampImagePath();
                if (!stampPath.isEmpty() && new File(stampPath).exists()) {
                    ImageView ivStamp = new ImageView(this);
                    ivStamp.setLayoutParams(new LinearLayout.LayoutParams(dp(84), dp(56)));
                    Bitmap bmp = BitmapFactory.decodeFile(stampPath);
                    if (bmp != null) ivStamp.setImageBitmap(bmp);
                    ivStamp.setRotation(template.getStampRotation());
                    col.addView(ivStamp);
                } else {
                    TextView stampBox = makeText("CACHET & SIGNATURE", 10, accentColor, true);
                    stampBox.setPadding(dp(12), dp(10), dp(12), dp(10));
                    stampBox.setRotation(template.getStampRotation());
                    GradientDrawable d = new GradientDrawable();
                    d.setStroke(dp(1), accentColor);
                    d.setCornerRadius(dp(4));
                    stampBox.setBackground(d);
                    col.addView(stampBox);
                }
                return col;
            }
            case InvoiceDesignerActivity.BLOCK_RIB: {
                if (!template.isShowRib()) return null;
                String bank = !template.getBankName().isEmpty() ? template.getBankName() : storeProfile.getBankName();
                String rib = !template.getRibNumber().isEmpty() ? template.getRibNumber() : storeProfile.getRibNumber();
                if (bank.isEmpty() && rib.isEmpty()) return null;
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(gravity);
                if (!bank.isEmpty()) col.addView(makeText("Banque: " + bank, 10, Color.parseColor("#0F172A"), true));
                if (!rib.isEmpty()) col.addView(makeText("RIB: " + rib, 10, Color.parseColor("#475569"), false));
                return col;
            }
            case InvoiceDesignerActivity.BLOCK_FOOTER:
            default: {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                String legal = "ICE: " + orDash(storeProfile.getIce())
                        + " • RC: " + orDash(storeProfile.getRc())
                        + " • IF: " + orDash(storeProfile.getIfNumber())
                        + " • TP: " + orDash(storeProfile.getTpNumber());
                col.addView(makeText(legal, 9, Color.parseColor("#64748B"), false));
                return col;
            }
        }
    }

    private SalesInvoice buildSampleInvoice() {
        SalesInvoice sample = new SalesInvoice();
        sample.setInvoiceNumber(storeProfile.getInvoicePrefix() + "-0001");
        sample.setCustomerName("Société Atlas SARL");
        sample.setCustomerPhone("0600000000");
        sample.setCustomerIce("001234567890012");
        sample.setCreatedAtMillis(System.currentTimeMillis());

        List<SalesInvoiceItem> items = new ArrayList<>();
        SalesInvoiceItem item1 = new SalesInvoiceItem(
                1L,
                "Article Standard A4",
                150.0,
                150.0,
                100.0,
                2
        );
        items.add(item1);

        double subtotal = item1.getLineTotal();
        double taxRate = storeProfile.isVatRegistered() ? storeProfile.getDefaultTvaRate() : 0.0;
        double taxAmount = subtotal * (taxRate / 100.0);

        sample.setItems(items);
        sample.setSubtotalOriginal(subtotal);
        sample.setTaxRate(taxRate);
        sample.setTaxAmount(taxAmount);
        sample.setTotalNet(subtotal + taxAmount);
        return sample;
    }

    private static List<BlockEntry> parseBlocks(String json) {
        List<BlockEntry> list = new ArrayList<>();
        if (json != null && !json.trim().isEmpty()) {
            try {
                JSONArray arr = new JSONArray(json);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    list.add(new BlockEntry(
                            obj.optString("id", InvoiceDesignerActivity.BLOCK_HEADER),
                            obj.optString("align", "START")
                    ));
                }
            } catch (Exception ignored) {
            }
        }
        if (list.isEmpty()) {
            list.add(new BlockEntry(InvoiceDesignerActivity.BLOCK_HEADER, "START"));
            list.add(new BlockEntry(InvoiceDesignerActivity.BLOCK_CLIENT, "START"));
            list.add(new BlockEntry(InvoiceDesignerActivity.BLOCK_TABLE, "START"));
            list.add(new BlockEntry(InvoiceDesignerActivity.BLOCK_SUMMARY, "END"));
            list.add(new BlockEntry(InvoiceDesignerActivity.BLOCK_STAMP, "END"));
            list.add(new BlockEntry(InvoiceDesignerActivity.BLOCK_RIB, "START"));
            list.add(new BlockEntry(InvoiceDesignerActivity.BLOCK_FOOTER, "CENTER"));
        }
        return list;
    }

    private TextView makeText(String text, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    private static String orDash(String s) {
        return s != null && !s.trim().isEmpty() ? s.trim() : "-";
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static class BlockEntry {
        final String id;
        final String align;

        BlockEntry(String id, String align) {
            this.id = id;
            this.align = align;
        }
    }
}
