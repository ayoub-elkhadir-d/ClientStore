package com.client.mystore;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.client.mystore.database.SalesInvoiceDao;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.SalesInvoice;
import com.client.mystore.utils.InvoicePdfGenerator;
import com.client.mystore.utils.PaperToolbarHelper;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.views.ZoomImageView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sales Invoice Details Activity displaying the full-page Invoice Document Design
 * with zoom, multi-page support, Print, Share PDF, Share as Image, and Mark Paid.
 */
public class SalesInvoiceDetailsActivity extends BaseActivity {

    public static final String EXTRA_SALES_INVOICE_ID = "extra_sales_invoice_id";

    private long invoiceId = -1;
    private SalesInvoiceDao salesInvoiceDao;
    private StoreProfileManager profileManager;
    private PaperConfig paperConfig;
    private SalesInvoice invoice;
    private File pdfFile;
    private final List<Bitmap> pageBitmaps = new ArrayList<>();
    private PageAdapter pageAdapter;
    private TextView tvPageIndicator, tvWarning;
    private ViewPager2 viewPager;

    private final ActivityResultLauncher<Intent> templateLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    renderDocumentPages();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_sales_invoice_details);
        salesInvoiceDao = new SalesInvoiceDao(this);
        profileManager = StoreProfileManager.getInstance(this);
        paperConfig = PaperConfig.load(this);

        if (getIntent() != null) {
            invoiceId = getIntent().getLongExtra(EXTRA_SALES_INVOICE_ID, -1);
        }
        if (invoiceId <= 0) {
            finish();
            return;
        }

        tvPageIndicator = findViewById(R.id.tv_details_page_indicator);
        tvWarning = findViewById(R.id.tv_details_readability_warning);
        viewPager = findViewById(R.id.vp_invoice_details);
        pageAdapter = new PageAdapter();
        viewPager.setAdapter(pageAdapter);
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                if (pageBitmaps.size() > 1) {
                    tvPageIndicator.setText(String.format(Locale.US, "%d / %d", position + 1, pageBitmaps.size()));
                }
            }
        });

        PaperToolbarHelper.attachListeners(
                this,
                findViewById(android.R.id.content),
                () -> paperConfig,
                newCfg -> {
                    paperConfig = newCfg;
                    renderDocumentPages();
                },
                () -> templateLauncher.launch(new Intent(this, InvoiceTemplateSelectionActivity.class))
        );

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_bon_print).setOnClickListener(v -> {
            if (invoice != null) {
                InvoicePdfGenerator.printInvoice(this, invoice, profileManager, paperConfig);
            }
        });
        findViewById(R.id.btn_bon_export_pdf).setOnClickListener(v -> {
            if (pdfFile != null) {
                InvoicePdfGenerator.sharePdf(this, pdfFile);
            }
        });
        findViewById(R.id.btn_bon_share).setOnClickListener(v -> shareAsImage());
        findViewById(R.id.btn_bon_mark_paid).setOnClickListener(v -> markFullyPaid());

        loadInvoice();
    }

    private void loadInvoice() {
        invoice = salesInvoiceDao.getSalesInvoiceById(invoiceId);
        if (invoice == null) {
            finish();
            return;
        }

        boolean isReceipt = !SalesInvoice.DOC_TYPE_DELIVERY_NOTE.equals(invoice.getDocType());
        ((TextView) findViewById(R.id.tv_details_header_title))
                .setText(getString(isReceipt ? R.string.receipt_details_title : R.string.sales_invoice_details_title)
                        + " • " + invoice.getInvoiceNumber());

        TextView pill = findViewById(R.id.tv_bon_hero_status_pill);
        if (SalesInvoice.STATUS_PAID.equals(invoice.getStatus())) {
            pill.setText(R.string.sales_filter_paid);
            pill.setBackgroundResource(R.drawable.bg_status_pill_success);
            pill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_secondary_container));
        } else if (SalesInvoice.STATUS_PARTIAL.equals(invoice.getStatus())) {
            pill.setText(R.string.sales_filter_partial);
            pill.setBackgroundResource(R.drawable.bg_status_pill_warning);
            pill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_tertiary_container));
        } else {
            pill.setText(R.string.sales_filter_unpaid);
            pill.setBackgroundResource(R.drawable.bg_status_pill_error);
            pill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_error_container));
        }

        findViewById(R.id.btn_bon_mark_paid)
                .setVisibility(invoice.getRemainingAmount() > 0.01 ? View.VISIBLE : View.GONE);

        bindRealizedProfitCard();
        renderDocumentPages();
    }

    private void bindRealizedProfitCard() {
        View llMetrics = findViewById(R.id.ll_receipt_profit_metrics);
        TextView tvUnavailable = findViewById(R.id.tv_receipt_profit_unavailable);
        TextView tvNote = findViewById(R.id.tv_receipt_profit_note);
        TextView tvSales = findViewById(R.id.tv_receipt_profit_sales);
        TextView tvCost = findViewById(R.id.tv_receipt_profit_cost);
        TextView tvProfit = findViewById(R.id.tv_receipt_profit_value);
        if (llMetrics == null || tvUnavailable == null) return;

        com.client.mystore.utils.ReceiptProfitCalculator.ProfitSummary profit =
                com.client.mystore.utils.ReceiptProfitCalculator.calculate(
                        invoice, salesInvoiceDao.getBatchAllocationsForInvoice(invoice.getId()));

        if (!profit.available) {
            llMetrics.setVisibility(View.GONE);
            if (tvNote != null) tvNote.setVisibility(View.GONE);
            tvUnavailable.setVisibility(View.VISIBLE);
            return;
        }

        tvUnavailable.setVisibility(View.GONE);
        llMetrics.setVisibility(View.VISIBLE);
        if (tvNote != null) {
            tvNote.setVisibility(profit.isPartialOrUnpaidSale ? View.VISIBLE : View.GONE);
        }
        String currency = getString(R.string.bon_doc_currency_short);
        tvSales.setText(String.format(java.util.Locale.US, "%,.2f %s", profit.salesAmount, currency));
        tvCost.setText(String.format(java.util.Locale.US, "%,.2f %s", profit.purchaseCost, currency));
        tvProfit.setText(String.format(java.util.Locale.US, "%,.2f %s", profit.realizedProfit, currency));
        tvProfit.setTextColor(ContextCompat.getColor(this,
                profit.realizedProfit >= 0.0 ? R.color.accent_green : R.color.danger));
    }

    private void renderDocumentPages() {
        if (invoice == null) return;
        recycleBitmaps();
        try {
            InvoicePdfGenerator.InvoiceRenderResult result =
                    InvoicePdfGenerator.generateBonDeCommandePdf(this, invoice, profileManager, paperConfig);
            pdfFile = result.pdfFile;
            pageBitmaps.addAll(InvoicePdfGenerator.renderPdfPagesToBitmaps(pdfFile, 2.0f));
            pageAdapter.notifyDataSetChanged();
            viewPager.setCurrentItem(0, false);
            PaperToolbarHelper.updateToolbar(findViewById(android.R.id.content), paperConfig, result);
            tvWarning.setVisibility(result.readabilityWarning ? View.VISIBLE : View.GONE);
            if (pageBitmaps.size() > 1) {
                tvPageIndicator.setVisibility(View.VISIBLE);
                tvPageIndicator.setText(String.format(Locale.US, "1 / %d", pageBitmaps.size()));
            } else {
                tvPageIndicator.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            Toast.makeText(this, "تعذر تجهيز عرض الفاتورة", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareAsImage() {
        if (invoice == null || pdfFile == null) return;
        try {
            File img = InvoicePdfGenerator.renderPdfToImageFile(
                    this, pdfFile, invoice.getInvoiceNumber());
            InvoicePdfGenerator.shareImage(this, img);
        } catch (Exception e) {
            Toast.makeText(this, "تعذر تصدير الفاتورة كصورة", Toast.LENGTH_SHORT).show();
        }
    }

    private void markFullyPaid() {
        if (invoice == null) return;
        boolean ok = salesInvoiceDao.updateSalesInvoicePayment(
                invoiceId, invoice.getTotalNet(), SalesInvoice.STATUS_PAID, invoice.getPaymentMethod());
        if (ok) {
            Toast.makeText(this, R.string.payment_recorded_success, Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            loadInvoice();
        }
    }

    private void recycleBitmaps() {
        for (Bitmap bmp : pageBitmaps) {
            if (bmp != null && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
        pageBitmaps.clear();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        recycleBitmaps();
    }

    private class PageAdapter extends RecyclerView.Adapter<PageAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ZoomImageView iv = new ZoomImageView(parent.getContext());
            iv.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setBackgroundColor(android.graphics.Color.WHITE);
            return new VH(iv);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            holder.imageView.setImageBitmap(pageBitmaps.get(position));
        }

        @Override
        public int getItemCount() {
            return pageBitmaps.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ZoomImageView imageView;

            VH(@NonNull ZoomImageView itemView) {
                super(itemView);
                this.imageView = itemView;
            }
        }
    }
}
