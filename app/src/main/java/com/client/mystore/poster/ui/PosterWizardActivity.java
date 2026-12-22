package com.client.mystore.poster.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;

import com.client.mystore.BaseActivity;
import com.client.mystore.R;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.Product;
import com.client.mystore.poster.bg.BackgroundLibraryManager;
import com.client.mystore.poster.engine.PosterLayoutEngine;
import com.client.mystore.poster.engine.PosterPreviewRenderer;
import com.client.mystore.poster.model.PosterBackground;
import com.client.mystore.poster.model.PosterConfig;
import com.client.mystore.utils.ImageUtils;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.utils.concurrent.AppExecutors;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/**
 * 4-step Promotional Poster Creation Wizard with live dynamic preview,
 * attribute-aware content selection, and non-overlapping layout validation.
 */
public class PosterWizardActivity extends BaseActivity {

    public static final String EXTRA_PRODUCT_ID = "extra_product_id";

    private Product product;
    private final PosterConfig config = new PosterConfig();
    private StoreProfileManager storeProfile;
    private BackgroundLibraryManager bgManager;
    private PosterBackground selectedBgAsset;
    private Bitmap currentProductBitmap;

    private int currentStep = 1;
    private TextView tvStepLabel;
    private TextView tvOverflowWarn;
    private ImageView ivLivePreview;
    private View step1View, step2View, step3View, step4View;
    private MaterialButton btnPrev, btnNext;

    private final ActivityResultLauncher<Intent> cutoutLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), res -> {
                if (res.getResultCode() == RESULT_OK && res.getData() != null) {
                    String path = res.getData().getStringExtra(ProductCutoutActivity.EXTRA_RESULT_PATH);
                    boolean removed = res.getData().getBooleanExtra(ProductCutoutActivity.EXTRA_BG_REMOVED, false);
                    if (path != null && !path.isEmpty()) {
                        config.imagePath = path;
                        config.isCutout = removed;
                        reloadProductBitmapAndRefresh();
                    }
                }
            });

    private final ActivityResultLauncher<Intent> bgPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), res -> {
                if (res.getResultCode() == RESULT_OK && res.getData() != null) {
                    String assetId = res.getData().getStringExtra(BackgroundBrowserActivity.EXTRA_SELECTED_ASSET_ID);
                    if (assetId != null) {
                        loadSelectedBackground(assetId);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_poster_wizard);

        long productId = getIntent().getLongExtra(EXTRA_PRODUCT_ID, -1L);
        product = DatabaseHelper.getInstance(this).getProductById(productId);
        if (product == null) {
            finish();
            return;
        }

        storeProfile = StoreProfileManager.getInstance(this);
        bgManager = new BackgroundLibraryManager(this);
        config.imagePath = product.getPrimaryImagePath();

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        tvStepLabel = findViewById(R.id.tv_wizard_step_label);
        tvOverflowWarn = findViewById(R.id.tv_wizard_overflow_warn);
        ivLivePreview = findViewById(R.id.iv_wizard_live_preview);

        step1View = findViewById(R.id.layout_wizard_step1);
        step2View = findViewById(R.id.layout_wizard_step2);
        step3View = findViewById(R.id.layout_wizard_step3);
        step4View = findViewById(R.id.layout_wizard_step4);
        btnPrev = findViewById(R.id.btn_wizard_prev);
        btnNext = findViewById(R.id.btn_wizard_next);

        setupStep1();
        setupStep2();
        setupStep3();
        setupStep4();

        btnPrev.setOnClickListener(v -> {
            if (currentStep > 1) showStep(currentStep - 1);
        });
        btnNext.setOnClickListener(v -> {
            if (currentStep < 4) showStep(currentStep + 1);
        });

        showStep(1);
        reloadProductBitmapAndRefresh();
    }

    private void setupStep1() {
        findViewById(R.id.btn_wizard_cutout).setOnClickListener(v -> {
            Intent intent = new Intent(this, ProductCutoutActivity.class);
            intent.putExtra(ProductCutoutActivity.EXTRA_EXISTING_IMAGE_PATH, product.getPrimaryImagePath());
            cutoutLauncher.launch(intent);
        });
        Slider slider = findViewById(R.id.slider_wizard_img_scale);
        slider.addOnChangeListener((s, value, fromUser) -> {
            config.imageScale = value;
            refreshPreview();
        });
    }

    private void setupStep2() {
        LinearLayout coreContainer = findViewById(R.id.container_wizard_core_checks);
        addCheck(coreContainer, getString(R.string.product_name), config.showName, c -> config.showName = c);
        addCheck(coreContainer, getString(R.string.selling_price_label), config.showSellingPrice, c -> config.showSellingPrice = c);
        addCheck(coreContainer, getString(R.string.poster_wizard_prev_price_hint), config.showPreviousPrice, c -> config.showPreviousPrice = c);
        addCheck(coreContainer, getString(R.string.bon_doc_discount), config.showDiscountPercent, c -> config.showDiscountPercent = c);
        if (!product.getDescription().trim().isEmpty()) {
            addCheck(coreContainer, getString(R.string.pref_show_description), config.showDescription, c -> config.showDescription = c);
        }
        if (product.getCategoryName() != null && !product.getCategoryName().trim().isEmpty()) {
            addCheck(coreContainer, getString(R.string.category), config.showCategory, c -> config.showCategory = c);
        }
        if (product.getColor() != null && !product.getColor().trim().isEmpty()) {
            addCheck(coreContainer, getString(R.string.color), config.showColor, c -> config.showColor = c);
        }
        if (product.getSize() != null && !product.getSize().trim().isEmpty()) {
            addCheck(coreContainer, getString(R.string.size), config.showSize, c -> config.showSize = c);
        }
        if (product.getBrand() != null && !product.getBrand().trim().isEmpty()) {
            addCheck(coreContainer, product.getBrand(), config.showBrand, c -> config.showBrand = c);
        }

        EditText etPrev = findViewById(R.id.et_wizard_prev_price);
        etPrev.addTextChangedListener(simpleWatcher(s -> {
            try {
                config.previousPrice = s.isEmpty() ? 0.0 : Double.parseDouble(s);
            } catch (NumberFormatException e) {
                config.previousPrice = 0.0;
            }
            refreshPreview();
        }));

        EditText etHead = findViewById(R.id.et_wizard_headline);
        etHead.addTextChangedListener(simpleWatcher(s -> { config.customHeadline = s; refreshPreview(); }));
        EditText etSub = findViewById(R.id.et_wizard_subtitle);
        etSub.addTextChangedListener(simpleWatcher(s -> { config.customSubtitle = s; refreshPreview(); }));
        EditText etCta = findViewById(R.id.et_wizard_cta);
        etCta.addTextChangedListener(simpleWatcher(s -> { config.customCta = s; refreshPreview(); }));

        LinearLayout optContainer = findViewById(R.id.container_wizard_optional_checks);
        addCheck(optContainer, getString(R.string.poster_promo_special_offer), config.promoSpecialOffer, c -> config.promoSpecialOffer = c);
        addCheck(optContainer, getString(R.string.poster_promo_limited_time), config.promoLimitedTime, c -> config.promoLimitedTime = c);
        addCheck(optContainer, getString(R.string.poster_promo_best_seller), config.promoBestSeller, c -> config.promoBestSeller = c);
        addCheck(optContainer, getString(R.string.poster_promo_new), config.promoNewProduct, c -> config.promoNewProduct = c);
        addCheck(optContainer, getString(R.string.poster_promo_free_gift), config.promoFreeGift, c -> config.promoFreeGift = c);
        addCheck(optContainer, getString(R.string.poster_promo_limited_stock), config.promoLimitedStock, c -> config.promoLimitedStock = c);

        addCheck(optContainer, getString(R.string.poster_service_free_delivery), config.serviceFreeDelivery, c -> config.serviceFreeDelivery = c);
        addCheck(optContainer, getString(R.string.poster_service_fast_delivery), config.serviceFastDelivery, c -> config.serviceFastDelivery = c);
        addCheck(optContainer, getString(R.string.poster_service_easy_returns), config.serviceEasyReturns, c -> config.serviceEasyReturns = c);
        addCheck(optContainer, getString(R.string.poster_service_warranty), config.serviceWarranty, c -> config.serviceWarranty = c);
        addCheck(optContainer, getString(R.string.poster_service_cod), config.serviceCod, c -> config.serviceCod = c);
        addCheck(optContainer, getString(R.string.poster_service_whatsapp), config.serviceWhatsapp, c -> config.serviceWhatsapp = c);

        addCheck(optContainer, storeProfile.getStoreName().isEmpty() ? "Store Name" : storeProfile.getStoreName(),
                config.showStoreName, c -> config.showStoreName = c);
        if (!storeProfile.getPhone().trim().isEmpty()) {
            addCheck(optContainer, storeProfile.getPhone(), config.showStorePhone, c -> config.showStorePhone = c);
        }
        if (!storeProfile.getAddress().trim().isEmpty()) {
            addCheck(optContainer, storeProfile.getAddress(), config.showStoreAddress, c -> config.showStoreAddress = c);
        }
    }

    private void setupStep3() {
        findViewById(R.id.btn_wizard_choose_bg).setOnClickListener(v -> {
            Intent intent = new Intent(this, BackgroundBrowserActivity.class);
            if (config.backgroundAssetId != null) {
                intent.putExtra(BackgroundBrowserActivity.EXTRA_SELECTED_ASSET_ID, config.backgroundAssetId);
            }
            bgPickerLauncher.launch(intent);
        });

        findViewById(R.id.btn_wizard_open_editor).setOnClickListener(v -> {
            Intent intent = new Intent(this, PosterEditorActivity.class);
            if (product != null) intent.putExtra(PosterEditorActivity.EXTRA_PRODUCT_ID, product.getId());
            startActivity(intent);
        });

        ChipGroup cgRatios = findViewById(R.id.cg_wizard_ratios);
        cgRatios.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_ratio_1_1) config.aspectRatio = PosterConfig.RATIO_SQUARE;
            else if (id == R.id.chip_ratio_16_9) config.aspectRatio = PosterConfig.RATIO_LANDSCAPE;
            else config.aspectRatio = PosterConfig.RATIO_PORTRAIT;
            refreshPreview();
        });

        ChipGroup cgStyles = findViewById(R.id.cg_wizard_styles);
        cgStyles.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            config.styleMode = ids.get(0) == R.id.chip_style_dark
                    ? PosterConfig.STYLE_DARK_LUXURY
                    : PosterConfig.STYLE_LIGHT_STUDIO;
            refreshPreview();
        });
    }

    private void setupStep4() {
        findViewById(R.id.btn_wizard_share_final).setOnClickListener(v -> exportAndSharePoster());
    }

    private void showStep(int step) {
        currentStep = step;
        tvStepLabel.setText(getString(R.string.poster_wizard_step_format, step));
        step1View.setVisibility(step == 1 ? View.VISIBLE : View.GONE);
        step2View.setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        step3View.setVisibility(step == 3 ? View.VISIBLE : View.GONE);
        step4View.setVisibility(step == 4 ? View.VISIBLE : View.GONE);
        btnPrev.setEnabled(step > 1);
        btnNext.setVisibility(step < 4 ? View.VISIBLE : View.GONE);
    }

    private void reloadProductBitmapAndRefresh() {
        AppExecutors.getInstance().io().execute(() -> {
            Bitmap bmp = (config.imagePath != null && !config.imagePath.isEmpty())
                    ? ImageUtils.loadBitmap(config.imagePath) : null;
            runOnUiThread(() -> {
                currentProductBitmap = bmp;
                refreshPreview();
            });
        });
    }

    private void loadSelectedBackground(String assetId) {
        AppExecutors.getInstance().io().execute(() -> {
            List<PosterBackground> list = bgManager.getDao().query("ALL", null, false, false, false);
            PosterBackground match = null;
            for (PosterBackground bg : list) {
                if (assetId.equals(bg.getAssetId())) {
                    match = bg;
                    break;
                }
            }
            PosterBackground finalMatch = match;
            runOnUiThread(() -> {
                selectedBgAsset = finalMatch;
                if (finalMatch != null) {
                    config.backgroundAssetId = finalMatch.getAssetId();
                    config.backgroundPath = finalMatch.getImagePath();
                }
                refreshPreview();
            });
        });
    }

    private void refreshPreview() {
        PosterLayoutEngine.LayoutPlan measure = PosterPreviewRenderer.renderPoster(
                this, null, product, config, selectedBgAsset, currentProductBitmap, storeProfile);
        tvOverflowWarn.setVisibility(measure.overflowWarning ? View.VISIBLE : View.GONE);

        int pw = Math.max(360, measure.canvasW / 2);
        int ph = Math.max(240, measure.canvasH / 2);
        Bitmap previewBmp = Bitmap.createBitmap(measure.canvasW, measure.canvasH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(previewBmp);
        PosterPreviewRenderer.renderPoster(
                this, c, product, config, selectedBgAsset, currentProductBitmap, storeProfile);
        Bitmap scaled = Bitmap.createScaledBitmap(previewBmp, pw, ph, true);
        previewBmp.recycle();
        ivLivePreview.setImageBitmap(scaled);
    }

    private void exportAndSharePoster() {
        AppExecutors.getInstance().io().execute(() -> {
            try {
                PosterLayoutEngine.LayoutPlan measure = PosterPreviewRenderer.renderPoster(
                        this, null, product, config, selectedBgAsset, currentProductBitmap, storeProfile);
                Bitmap exportBmp = Bitmap.createBitmap(measure.canvasW, measure.canvasH, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(exportBmp);
                PosterPreviewRenderer.renderPoster(
                        this, c, product, config, selectedBgAsset, currentProductBitmap, storeProfile);

                File dir = new File(getCacheDir(), "shared_images");
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, "poster_" + System.currentTimeMillis() + ".png");
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    exportBmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                }
                exportBmp.recycle();

                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", out);
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("image/png");
                share.putExtra(Intent.EXTRA_STREAM, uri);
                share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> startActivity(Intent.createChooser(share, getString(R.string.poster_wizard_share))));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }

    private interface BoolConsumer { void accept(boolean checked); }
    private interface StrConsumer { void accept(String s); }

    private void addCheck(LinearLayout parent, String label, boolean initial, BoolConsumer onChange) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setChecked(initial);
        cb.setOnCheckedChangeListener((b, checked) -> {
            onChange.accept(checked);
            refreshPreview();
        });
        parent.addView(cb);
    }

    private TextWatcher simpleWatcher(StrConsumer onChange) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                onChange.accept(s != null ? s.toString() : "");
            }
        };
    }
}
