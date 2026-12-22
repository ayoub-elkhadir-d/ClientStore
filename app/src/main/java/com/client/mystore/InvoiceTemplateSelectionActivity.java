package com.client.mystore;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.SalesInvoiceItem;
import com.client.mystore.utils.InvoicePdfGenerator;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.views.ZoomImageView;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

/**
 * Invoice Template Selection Screen ("تصميم الفاتورة"):
 * Lets the user choose between Classic ("التصميم الكلاسيكي") and Blue ("التصميم الأزرق")
 * with live thumbnails reflecting the user's real store profile information.
 */
public class InvoiceTemplateSelectionActivity extends BaseActivity {

    private StoreProfileManager profileManager;
    private String selectedDesign;

    private MaterialCardView cardClassic, cardBlue;
    private View ivCheckClassic, ivCheckBlue;
    private Bitmap classicBmp, blueBmp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_invoice_template_selection);
        profileManager = StoreProfileManager.getInstance(this);
        selectedDesign = profileManager.getInvoiceDesignTemplate();

        cardClassic = findViewById(R.id.card_template_classic);
        cardBlue = findViewById(R.id.card_template_blue);
        ivCheckClassic = findViewById(R.id.iv_check_classic);
        ivCheckBlue = findViewById(R.id.iv_check_blue);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        cardClassic.setOnClickListener(v -> selectTemplate(StoreProfileManager.DESIGN_CLASSIC));
        cardBlue.setOnClickListener(v -> selectTemplate(StoreProfileManager.DESIGN_BLUE));

        findViewById(R.id.btn_preview_selected_template).setOnClickListener(v -> showFullPreview());
        findViewById(R.id.btn_save_selected_template).setOnClickListener(v -> {
            profileManager.setInvoiceDesignTemplate(selectedDesign);
            Toast.makeText(this, "تم حفظ تصميم الفاتورة بنجاح", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        });

        renderThumbnails();
        syncSelectionUi();
    }

    private void selectTemplate(String design) {
        selectedDesign = design;
        syncSelectionUi();
    }

    private void syncSelectionUi() {
        boolean isClassic = StoreProfileManager.DESIGN_CLASSIC.equals(selectedDesign);
        int activeStroke = com.client.mystore.utils.ThemeManager.primary(this);
        int idleStroke = ContextCompat.getColor(this, R.color.stitch_outline_variant);
        float density = getResources().getDisplayMetrics().density;

        cardClassic.setStrokeColor(isClassic ? activeStroke : idleStroke);
        cardClassic.setStrokeWidth(Math.round((isClassic ? 2.5f : 1f) * density));
        ivCheckClassic.setVisibility(isClassic ? View.VISIBLE : View.GONE);

        cardBlue.setStrokeColor(!isClassic ? activeStroke : idleStroke);
        cardBlue.setStrokeWidth(Math.round((!isClassic ? 2.5f : 1f) * density));
        ivCheckBlue.setVisibility(!isClassic ? View.VISIBLE : View.GONE);
    }

    private void renderThumbnails() {
        SalesInvoice sample = buildPreviewSample();
        PaperConfig a4 = PaperConfig.forPreset(PaperConfig.PRESET_A4);

        try {
            InvoicePdfGenerator.InvoiceRenderResult resClassic = InvoicePdfGenerator.generateBonDeCommandePdf(
                    this, sample, profileManager, a4, StoreProfileManager.DESIGN_CLASSIC);
            List<Bitmap> cPages = InvoicePdfGenerator.renderPdfPagesToBitmaps(resClassic.pdfFile, 1.5f);
            if (!cPages.isEmpty()) {
                classicBmp = cPages.get(0);
                ((ImageView) findViewById(R.id.iv_preview_classic)).setImageBitmap(classicBmp);
            }
        } catch (Exception ignored) {}

        try {
            InvoicePdfGenerator.InvoiceRenderResult resBlue = InvoicePdfGenerator.generateBonDeCommandePdf(
                    this, sample, profileManager, a4, StoreProfileManager.DESIGN_BLUE);
            List<Bitmap> bPages = InvoicePdfGenerator.renderPdfPagesToBitmaps(resBlue.pdfFile, 1.5f);
            if (!bPages.isEmpty()) {
                blueBmp = bPages.get(0);
                ((ImageView) findViewById(R.id.iv_preview_blue)).setImageBitmap(blueBmp);
            }
        } catch (Exception ignored) {}
    }

    private void showFullPreview() {
        Bitmap bmp = StoreProfileManager.DESIGN_CLASSIC.equals(selectedDesign) ? classicBmp : blueBmp;
        if (bmp == null) return;
        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ZoomImageView zoomView = new ZoomImageView(this);
        zoomView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        zoomView.setBackgroundColor(Color.WHITE);
        zoomView.setImageBitmap(bmp);
        zoomView.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(zoomView);
        dialog.show();
    }

    private SalesInvoice buildPreviewSample() {
        SalesInvoice inv = new SalesInvoice();
        inv.setInvoiceNumber(profileManager.peekNextInvoiceNumber());
        inv.setCreatedAtMillis(System.currentTimeMillis());
        inv.setCustomerName("أحمد العمراني");
        inv.setCustomerPhone("06 00 00 00 00");
        inv.setCustomerAddress("مراكش");
        List<SalesInvoiceItem> items = new ArrayList<>();
        items.add(new SalesInvoiceItem(1L, "مصباح LED", 299.0, 299.0, 200.0, 2));
        items.add(new SalesInvoiceItem(2L, "سماعات بلوتوث", 120.0, 120.0, 80.0, 3));
        items.add(new SalesInvoiceItem(3L, "شاحن سريع", 100.0, 100.0, 60.0, 1));
        inv.setItems(items);
        inv.setSubtotalOriginal(1058.0);
        inv.setDiscountType(SalesInvoice.DISCOUNT_PERCENT);
        inv.setDiscountValue(10.0);
        inv.setDiscountAmount(105.80);
        inv.setTotalNet(952.20);
        return inv;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (classicBmp != null && !classicBmp.isRecycled()) classicBmp.recycle();
        if (blueBmp != null && !blueBmp.isRecycled()) blueBmp.recycle();
    }
}
