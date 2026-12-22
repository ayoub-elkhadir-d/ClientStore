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
 * Full-page multi-page zoomable Invoice Document Preview Activity.
 * Uses the exact same PDF rendering engine for preview, PDF export, and printing.
 */
public class InvoicePreviewActivity extends BaseActivity {

    public static final String EXTRA_SALES_INVOICE_ID = "extra_sales_invoice_id";

    private SalesInvoice invoice;
    private File pdfFile;
    private StoreProfileManager profileManager;
    private PaperConfig paperConfig;
    private final List<Bitmap> pageBitmaps = new ArrayList<>();
    private PageAdapter pageAdapter;
    private TextView tvIndicator, tvWarning;
    private ViewPager2 viewPager;

    private final ActivityResultLauncher<Intent> templateLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    renderPreview();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_invoice_preview);

        long invoiceId = getIntent() != null ? getIntent().getLongExtra(EXTRA_SALES_INVOICE_ID, -1) : -1;
        if (invoiceId <= 0) {
            finish();
            return;
        }

        SalesInvoiceDao dao = new SalesInvoiceDao(this);
        profileManager = StoreProfileManager.getInstance(this);
        paperConfig = PaperConfig.load(this);
        invoice = dao.getSalesInvoiceById(invoiceId);
        if (invoice == null) {
            finish();
            return;
        }

        TextView tvTitle = findViewById(R.id.tv_preview_title);
        tvTitle.setText("معاينة الفاتورة • " + invoice.getInvoiceNumber());
        tvIndicator = findViewById(R.id.tv_preview_page_indicator);
        tvWarning = findViewById(R.id.tv_preview_readability_warning);
        viewPager = findViewById(R.id.vp_invoice_preview);

        pageAdapter = new PageAdapter();
        viewPager.setAdapter(pageAdapter);
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                if (pageBitmaps.size() > 1) {
                    tvIndicator.setText(String.format(Locale.US, "%d / %d", position + 1, pageBitmaps.size()));
                }
            }
        });

        findViewById(R.id.btn_preview_back).setOnClickListener(v -> finish());
        PaperToolbarHelper.attachListeners(
                this,
                findViewById(android.R.id.content),
                () -> paperConfig,
                newCfg -> {
                    paperConfig = newCfg;
                    renderPreview();
                },
                () -> templateLauncher.launch(new Intent(this, InvoiceTemplateSelectionActivity.class))
        );

        findViewById(R.id.btn_preview_print).setOnClickListener(v ->
                InvoicePdfGenerator.printInvoice(this, invoice, profileManager, paperConfig));

        findViewById(R.id.btn_preview_share_pdf).setOnClickListener(v ->
                InvoicePdfGenerator.sharePdf(this, pdfFile));

        findViewById(R.id.btn_preview_share_image).setOnClickListener(v -> {
            try {
                File img = InvoicePdfGenerator.renderPdfToImageFile(
                        this, pdfFile, invoice.getInvoiceNumber());
                InvoicePdfGenerator.shareImage(this, img);
            } catch (Exception e) {
                Toast.makeText(this, "تعذر تصدير الفاتورة كصورة", Toast.LENGTH_SHORT).show();
            }
        });

        renderPreview();
    }

    private void renderPreview() {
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
                tvIndicator.setVisibility(View.VISIBLE);
                tvIndicator.setText(String.format(Locale.US, "1 / %d", pageBitmaps.size()));
            } else {
                tvIndicator.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            Toast.makeText(this, "تعذر تجهيز معاينة الفاتورة", Toast.LENGTH_SHORT).show();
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
