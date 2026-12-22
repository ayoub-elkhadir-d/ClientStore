package com.client.mystore;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.widget.TooltipCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.viewpager2.widget.ViewPager2;

import com.client.mystore.adapters.ProductGalleryAdapter;
import com.client.mystore.database.AnalyticsDao;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.SupplierDao;
import com.client.mystore.models.Product;
import com.client.mystore.models.ProductImage;
import com.client.mystore.models.Supplier;
import com.client.mystore.utils.AuthHelper;
import com.client.mystore.utils.BackupManager;
import com.client.mystore.utils.ImageUtils;
import com.client.mystore.utils.SettingsManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.imageview.ShapeableImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Activity for displaying complete dynamic product details, multi-image ViewPager2 gallery
 * with dots & full-screen zoom viewer, statistics, visual color swatches, and actions.
 */
public class ProductDetailsActivity extends BaseActivity implements ProductGalleryAdapter.OnGalleryInteractionListener {

    public static final String EXTRA_PRODUCT_ID = "extra_product_id";

    private static final Map<String, Integer> COLOR_MAP = new HashMap<>();
    static {
        COLOR_MAP.put("أحمر", Color.parseColor("#EF4444"));
        COLOR_MAP.put("احمر", Color.parseColor("#EF4444"));
        COLOR_MAP.put("red", Color.parseColor("#EF4444"));
        COLOR_MAP.put("أزرق", Color.parseColor("#2563EB"));
        COLOR_MAP.put("ازرق", Color.parseColor("#2563EB"));
        COLOR_MAP.put("blue", Color.parseColor("#2563EB"));
        COLOR_MAP.put("أخضر", Color.parseColor("#16A34A"));
        COLOR_MAP.put("اخضر", Color.parseColor("#16A34A"));
        COLOR_MAP.put("green", Color.parseColor("#16A34A"));
        COLOR_MAP.put("أسود", Color.parseColor("#0F172A"));
        COLOR_MAP.put("اسود", Color.parseColor("#0F172A"));
        COLOR_MAP.put("black", Color.parseColor("#0F172A"));
        COLOR_MAP.put("أبيض", Color.parseColor("#FFFFFF"));
        COLOR_MAP.put("ابيض", Color.parseColor("#FFFFFF"));
        COLOR_MAP.put("white", Color.parseColor("#FFFFFF"));
        COLOR_MAP.put("أصفر", Color.parseColor("#EAB308"));
        COLOR_MAP.put("اصفر", Color.parseColor("#EAB308"));
        COLOR_MAP.put("yellow", Color.parseColor("#EAB308"));
        COLOR_MAP.put("برتقالي", Color.parseColor("#F97316"));
        COLOR_MAP.put("orange", Color.parseColor("#F97316"));
        COLOR_MAP.put("رمادي", Color.parseColor("#64748B"));
        COLOR_MAP.put("gray", Color.parseColor("#64748B"));
        COLOR_MAP.put("grey", Color.parseColor("#64748B"));
        COLOR_MAP.put("بني", Color.parseColor("#78350F"));
        COLOR_MAP.put("brown", Color.parseColor("#78350F"));
        COLOR_MAP.put("بنفسجي", Color.parseColor("#7C3AED"));
        COLOR_MAP.put("purple", Color.parseColor("#7C3AED"));
        COLOR_MAP.put("وردي", Color.parseColor("#EC4899"));
        COLOR_MAP.put("pink", Color.parseColor("#EC4899"));
        COLOR_MAP.put("ذهبي", Color.parseColor("#D97706"));
        COLOR_MAP.put("gold", Color.parseColor("#D97706"));
        COLOR_MAP.put("فضي", Color.parseColor("#94A3B8"));
        COLOR_MAP.put("silver", Color.parseColor("#94A3B8"));
    }

    private DatabaseHelper databaseHelper;
    private long productId = -1;
    private Product product;

    // Gallery UI Views
    private ViewPager2 vpProductGallery;
    private TextView tvGalleryIndicator;
    private LinearLayout llGalleryDots;
    private FrameLayout flCarouselContainer;
    private ProductGalleryAdapter galleryAdapter;

    // Main Product Info Views
    private TextView tvDetailCategoryBadge;
    private TextView tvDetailBestSeller;
    private ImageButton btnDetailFavorite;
    private TextView tvDetailName;
    private TextView tvDetailSellingPrice;
    private TextView tvDetailStatusPill;

    // Statistics Views
    private TextView tvStatStockQty;
    private TextView tvDetailPurchasePrice;
    private ImageButton btnTogglePurchasePrice;
    private boolean isPurchasePriceRevealed = false;
    private TextView tvStatSellingPrice;
    private TextView tvDetailProfit;
    private TextView tvPricingPurchaseValue;
    private ImageButton btnPricingTogglePurchase;
    private View rowPricingProfit;
    private LinearLayout layoutSalesSummary;
    private TextView tvDetailUnitsSold;
    private TextView tvDetailSalesRevenue;
    private TextView tvDetailSalesProfit;

    // Dynamic Sections
    private View cardSectionBasic;
    private LinearLayout containerBasicSpecs;
    private View cardSectionTech;
    private LinearLayout containerTechSpecs;
    private MaterialCardView cardProductDescription;
    private TextView tvDetailDescription;
    private TextView btnToggleDesc;
    private boolean isDescExpanded = false;
    private View cardSectionPricing;
    private LinearLayout containerPricingSpecs;
    private LinearLayout containerStorageSpecs;
    private TextView tvDetailStockQty;

    private final ActivityResultLauncher<Intent> editProductLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadProductDetails();
                    setResult(RESULT_OK);
                }
            });

    private final ActivityResultLauncher<Intent> bgRemovalLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> paths = result.getData().getStringArrayListExtra(BackgroundRemovalActivity.EXTRA_RESULT_PATHS);
                    if (paths != null && !paths.isEmpty()) {
                        addAcceptedPathsToProduct(paths);
                    }
                }
            });

    private final ActivityResultLauncher<String> addMoreImagesLauncher =
            registerForActivityResult(new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    Intent intent = new Intent(this, BackgroundRemovalActivity.class);
                    intent.putParcelableArrayListExtra(BackgroundRemovalActivity.EXTRA_IMAGE_URIS, new ArrayList<>(uris));
                    bgRemovalLauncher.launch(intent);
                }
            });

    private Uri currentCameraPhotoUri;
    private File currentCameraPhotoFile;

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && currentCameraPhotoUri != null && currentCameraPhotoFile != null && currentCameraPhotoFile.exists()) {
                    Intent intent = new Intent(this, BackgroundRemovalActivity.class);
                    ArrayList<Uri> uris = new ArrayList<>();
                    uris.add(currentCameraPhotoUri);
                    intent.putParcelableArrayListExtra(BackgroundRemovalActivity.EXTRA_IMAGE_URIS, uris);
                    bgRemovalLauncher.launch(intent);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_details);

        databaseHelper = DatabaseHelper.getInstance(this);

        productId = getIntent().getLongExtra(EXTRA_PRODUCT_ID, -1);
        if (productId == -1) {
            Toast.makeText(this, "منتج غير صالح", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupGalleryRecyclerView();
        loadProductDetails();
    }

    private void initViews() {
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_share_product).setOnClickListener(v -> {
            if (product != null) {
                com.client.mystore.poster.PromotionalPosterEntryController.openForProduct(
                        this, product.getId());
            }
        });
        findViewById(R.id.btn_edit_product).setOnClickListener(v -> openEditProduct());
        findViewById(R.id.btn_delete_product).setOnClickListener(v -> confirmDeleteProduct());

        flCarouselContainer = findViewById(R.id.fl_carousel_container);
        vpProductGallery = findViewById(R.id.vp_product_gallery);
        tvGalleryIndicator = findViewById(R.id.tv_gallery_indicator);
        llGalleryDots = findViewById(R.id.ll_gallery_dots);

        tvDetailCategoryBadge = findViewById(R.id.tv_detail_category_badge);
        tvDetailBestSeller = findViewById(R.id.tv_detail_best_seller);
        btnDetailFavorite = findViewById(R.id.btn_detail_favorite);
        tvDetailName = findViewById(R.id.tv_detail_name);
        tvDetailSellingPrice = findViewById(R.id.tv_detail_selling_price);
        tvDetailStatusPill = findViewById(R.id.tv_detail_status_pill);

        tvStatStockQty = findViewById(R.id.tv_stat_stock_qty);
        tvDetailPurchasePrice = findViewById(R.id.tv_detail_purchase_price);
        btnTogglePurchasePrice = findViewById(R.id.btn_toggle_purchase_price);
        if (btnTogglePurchasePrice != null) {
            btnTogglePurchasePrice.setOnClickListener(v -> togglePurchasePriceVisibility());
        }
        tvStatSellingPrice = findViewById(R.id.tv_stat_selling_price);
        tvDetailProfit = findViewById(R.id.tv_detail_profit);

        layoutSalesSummary = findViewById(R.id.layout_sales_summary);
        tvDetailUnitsSold = findViewById(R.id.tv_detail_units_sold);
        tvDetailSalesRevenue = findViewById(R.id.tv_detail_sales_revenue);
        tvDetailSalesProfit = findViewById(R.id.tv_detail_sales_profit);

        cardSectionBasic = findViewById(R.id.card_section_basic);
        containerBasicSpecs = findViewById(R.id.container_basic_specs);
        bindAccordion(R.id.header_section_basic, R.id.container_basic_specs, R.id.iv_arrow_basic);

        cardSectionTech = findViewById(R.id.card_section_tech);
        containerTechSpecs = findViewById(R.id.container_tech_specs);
        bindAccordion(R.id.header_section_tech, R.id.container_tech_specs, R.id.iv_arrow_tech);

        cardProductDescription = findViewById(R.id.card_product_description);
        tvDetailDescription = findViewById(R.id.tv_detail_description);
        btnToggleDesc = findViewById(R.id.btn_toggle_desc);

        cardSectionPricing = findViewById(R.id.card_section_pricing);
        containerPricingSpecs = findViewById(R.id.container_pricing_specs);
        bindAccordion(R.id.header_section_pricing, R.id.container_pricing_specs, R.id.iv_arrow_pricing);

        containerStorageSpecs = findViewById(R.id.container_storage_specs);
        tvDetailStockQty = findViewById(R.id.tv_detail_stock_qty);
        bindAccordion(R.id.header_section_storage, R.id.body_section_storage, R.id.iv_arrow_storage);

        btnDetailFavorite.setOnClickListener(v -> toggleFavorite());
    }

    private void bindAccordion(int headerId, int bodyId, int arrowId) {
        View header = findViewById(headerId);
        View body = findViewById(bodyId);
        ImageView arrow = findViewById(arrowId);
        if (header != null && body != null) {
            header.setOnClickListener(v -> {
                boolean open = body.getVisibility() == View.VISIBLE;
                body.setVisibility(open ? View.GONE : View.VISIBLE);
                if (arrow != null) {
                    arrow.setImageResource(open ? R.drawable.ic_expand_more : R.drawable.ic_expand_less);
                }
            });
        }
    }

    private void setupGalleryRecyclerView() {
        galleryAdapter = new ProductGalleryAdapter(this, this);
        vpProductGallery.setAdapter(galleryAdapter);
        vpProductGallery.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                updateGalleryIndicator(position);
            }
        });
    }

    private void updateGalleryIndicator(int position) {
        if (galleryAdapter == null || tvGalleryIndicator == null) return;
        int total = galleryAdapter.getItemCount();
        if (total > 1) {
            int safePos = Math.max(0, Math.min(position, total - 1));
            tvGalleryIndicator.setVisibility(View.VISIBLE);
            tvGalleryIndicator.setText((safePos + 1) + " / " + total);
            renderGalleryDots(safePos, total);
        } else {
            tvGalleryIndicator.setVisibility(View.GONE);
            if (llGalleryDots != null) llGalleryDots.setVisibility(View.GONE);
        }
    }

    private void renderGalleryDots(int selectedPos, int total) {
        if (llGalleryDots == null) return;
        llGalleryDots.setVisibility(View.VISIBLE);
        llGalleryDots.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int height = Math.round(6 * density);
        int margin = Math.round(3 * density);

        for (int i = 0; i < total; i++) {
            View dot = new View(this);
            boolean active = (i == selectedPos);
            int width = Math.round((active ? 18 : 6) * density);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, height);
            lp.setMargins(margin, 0, margin, 0);
            dot.setLayoutParams(lp);

            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setCornerRadius(height / 2f);
            gd.setColor(active ? com.client.mystore.utils.ThemeManager.primary(this) : Color.parseColor("#CBD5E1"));
            dot.setBackground(gd);
            llGalleryDots.addView(dot);
        }
    }

    private void loadProductDetails() {
        product = databaseHelper.getProductById(productId);
        if (product == null) {
            Toast.makeText(this, "تعذر العثور على المنتج", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Gallery Images
        List<ProductImage> images = product.getImages();
        if ((images == null || images.isEmpty()) && isNotBlank(product.getImagePath())) {
            images = new ArrayList<>();
            images.add(new ProductImage(-1, productId, product.getImagePath(), true));
            product.setImages(images);
        }

        if (images != null && !images.isEmpty()) {
            galleryAdapter.setImages(images);
            flCarouselContainer.setVisibility(View.VISIBLE);
            updateGalleryIndicator(vpProductGallery.getCurrentItem());
        } else {
            galleryAdapter.setImages(new ArrayList<>());
            flCarouselContainer.setVisibility(View.GONE);
            if (llGalleryDots != null) llGalleryDots.setVisibility(View.GONE);
        }

        // Main Info
        tvDetailName.setText(isNotBlank(product.getName()) ? product.getName().trim() : "");
        String categoryName = isNotBlank(product.getCategoryName()) ? product.getCategoryName().trim() : "عام";
        tvDetailCategoryBadge.setText(categoryName);
        tvDetailCategoryBadge.setOnClickListener(v -> {
            if (product != null && product.getCategoryId() > 0) {
                Intent resultIntent = new Intent();
                resultIntent.putExtra(CategoriesActivity.EXTRA_SELECTED_CATEGORY_ID, product.getCategoryId());
                resultIntent.putExtra(CategoriesActivity.EXTRA_SELECTED_CATEGORY_NAME, product.getCategoryName());
                setResult(RESULT_OK, resultIntent);
                finish();
            }
        });

        updateFavoriteIcon();
        updateBestSellerBadge();
        updatePriceDisplay();
        updateStockViews();

        // Dynamic Sections
        populateBasicSpecsSection();
        populateTechnicalSpecsSection();
        populateDescriptionSection();
        populatePricingSection();
        populateStorageSection();
        populateSupplierSection();
        loadProductSalesSummary();
    }

    private void updateBestSellerBadge() {
        if (tvDetailBestSeller == null) return;
        boolean isBestSeller = false;
        List<AnalyticsDao.TopProductStat> topSales = new AnalyticsDao(databaseHelper)
                .getTopSellingProducts(0L, System.currentTimeMillis() + 86400000L, 3);
        for (AnalyticsDao.TopProductStat stat : topSales) {
            if (stat.productId == productId && stat.unitsSold > 0) {
                isBestSeller = true;
                break;
            }
        }
        tvDetailBestSeller.setVisibility(isBestSeller ? View.VISIBLE : View.GONE);
    }

    private void toggleFavorite() {
        if (product == null) return;
        boolean next = !product.isFavorite();
        product.setFavorite(next);
        databaseHelper.setProductFavorite(product.getId(), next);
        updateFavoriteIcon();
        setResult(RESULT_OK);
        Toast.makeText(this, next ? R.string.added_to_favorites : R.string.removed_from_favorites, Toast.LENGTH_SHORT).show();
    }

    private void updateFavoriteIcon() {
        if (btnDetailFavorite == null || product == null) return;
        if (product.isFavorite()) {
            btnDetailFavorite.setImageResource(R.drawable.ic_star_filled);
            btnDetailFavorite.setColorFilter(Color.parseColor("#F59E0B"));
        } else {
            btnDetailFavorite.setImageResource(R.drawable.ic_star_outline);
            btnDetailFavorite.setColorFilter(com.client.mystore.utils.ThemeManager.primaryDark(this));
        }
    }

    private void populateBasicSpecsSection() {
        List<View> cards = new ArrayList<>();
        addCardIfNotBlank(cards, R.drawable.ic_inventory_2, "رمز المنتج (SKU)", product.getSku(), false);
        addCardIfNotBlank(cards, R.drawable.ic_qr_code_scanner, "الباركود", product.getBarcode(), true);
        addCardIfNotBlank(cards, R.drawable.ic_store, "العلامة التجارية", product.getBrand(), false);
        addCardIfNotBlank(cards, R.drawable.ic_location_pin, "بلد المنشأ", product.getOriginCountry(), false);
        layoutAsTwoColumnGrid(containerBasicSpecs, cards);
        cardSectionBasic.setVisibility(cards.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void populateTechnicalSpecsSection() {
        List<View> cards = new ArrayList<>();
        if (isNotBlank(product.getColor())) {
            cards.add(createColorSwatchesCard(containerTechSpecs, product.getColor().trim()));
        }
        if (isNotBlank(product.getSize())) {
            cards.add(createSizeBadgeCard(containerTechSpecs, product.getSize().trim()));
        }
        addCardIfNotBlank(cards, R.drawable.ic_category, "المادة", product.getMaterial(), false);
        addCardIfNotBlank(cards, R.drawable.ic_tune, "الأبعاد", buildDimensionsText(), false);
        if (product.hasWeight()) {
            addCardIfNotBlank(cards, R.drawable.ic_inventory_2, "الوزن", product.getFormattedWeight(), false);
        }
        if (product.hasVolume()) {
            addCardIfNotBlank(cards, R.drawable.ic_inventory_2, "الحجم", product.getFormattedVolume(), false);
        }
        layoutAsTwoColumnGrid(containerTechSpecs, cards);
        cardSectionTech.setVisibility(cards.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private String buildDimensionsText() {
        List<String> parts = new ArrayList<>();
        if (product.hasLength()) parts.add("الطول " + product.getFormattedLength());
        if (product.hasWidth()) parts.add("العرض " + product.getFormattedWidth());
        if (product.hasHeight()) parts.add("الارتفاع " + product.getFormattedHeight());
        return parts.isEmpty() ? null : android.text.TextUtils.join(" × ", parts);
    }

    private void populateDescriptionSection() {
        String desc = product.getDescription();
        if (!isNotBlank(desc)) {
            cardProductDescription.setVisibility(View.GONE);
            return;
        }
        cardProductDescription.setVisibility(View.VISIBLE);
        isDescExpanded = false;
        tvDetailDescription.setMaxLines(4);
        tvDetailDescription.setText(desc.trim());
        btnToggleDesc.setVisibility(View.GONE);
        tvDetailDescription.post(() -> {
            if (tvDetailDescription.getLineCount() > 4) {
                btnToggleDesc.setVisibility(View.VISIBLE);
                btnToggleDesc.setText(R.string.details_show_more);
                btnToggleDesc.setOnClickListener(v -> {
                    isDescExpanded = !isDescExpanded;
                    tvDetailDescription.setMaxLines(isDescExpanded ? Integer.MAX_VALUE : 4);
                    btnToggleDesc.setText(isDescExpanded ? R.string.details_show_less : R.string.details_show_more);
                });
            }
        });
    }

    private void populatePricingSection() {
        tvPricingPurchaseValue = null;
        btnPricingTogglePurchase = null;
        rowPricingProfit = null;
        List<View> cards = new ArrayList<>();
        String currency = product.getCurrency();

        if (product.getSellingPrice() > 0) {
            addCardIfNotBlank(cards, R.drawable.ic_point_of_sale,
                    getString(R.string.selling_price_label), product.getFormattedSellingPrice(currency), false);
        }
        if (product.getWholesalePrice() > 0) {
            addCardIfNotBlank(cards, R.drawable.ic_payments,
                    getString(R.string.details_wholesale_sell_price),
                    String.format(Locale.US, "%.2f %s", product.getWholesalePrice(), currency), false);
        }
        if (product.getInstallmentPrice() > 0) {
            addCardIfNotBlank(cards, R.drawable.ic_payments,
                    getString(R.string.details_installment_sell_price),
                    String.format(Locale.US, "%.2f %s", product.getInstallmentPrice(), currency), false);
        }
        cards.add(createProtectedPurchasePriceCard(containerPricingSpecs));
        if (product.getSellingPrice() > 0 || product.getPurchasePrice() > 0) {
            rowPricingProfit = createSpecCard(containerPricingSpecs, R.drawable.ic_receipt,
                    getString(R.string.profit_label), product.getFormattedProfit(currency), false);
            if (rowPricingProfit != null) cards.add(rowPricingProfit);
        }
        layoutAsTwoColumnGrid(containerPricingSpecs, cards);
        cardSectionPricing.setVisibility(cards.isEmpty() ? View.GONE : View.VISIBLE);
        updatePriceDisplay();
    }

    private void populateStorageSection() {
        List<View> cards = new ArrayList<>();
        if (product.getMinStockAlert() > 0) {
            addCardIfNotBlank(cards, R.drawable.ic_warning, "الحد الأدنى للتنبيه",
                    String.valueOf(product.getMinStockAlert()), false);
        }
        addCardIfNotBlank(cards, R.drawable.ic_calendar, "تاريخ الصلاحية", product.getExpiryDate(), false);
        addCardIfNotBlank(cards, R.drawable.ic_location_pin, "موقع التخزين", product.getStorageLocation(), false);
        addCardIfNotBlank(cards, R.drawable.ic_receipt, "رقم الدفعة", product.getLotNumber(), false);
        layoutAsTwoColumnGrid(containerStorageSpecs, cards);
    }

    private void layoutAsTwoColumnGrid(LinearLayout container, List<View> cards) {
        container.removeAllViews();
        if (cards == null || cards.isEmpty()) return;

        float density = getResources().getDisplayMetrics().density;
        int gap = Math.round(4 * density);
        int spanCount = getResources().getConfiguration().screenWidthDp >= 600 ? 3 : 2;

        List<View> pendingRow = new ArrayList<>();
        for (View card : cards) {
            boolean fullWidth = Boolean.TRUE.equals(card.getTag());
            if (fullWidth) {
                if (!pendingRow.isEmpty()) {
                    appendGridRow(container, pendingRow, gap);
                    pendingRow.clear();
                }
                container.addView(card);
            } else {
                pendingRow.add(card);
                if (pendingRow.size() == spanCount) {
                    appendGridRow(container, pendingRow, gap);
                    pendingRow.clear();
                }
            }
        }
        if (!pendingRow.isEmpty()) {
            appendGridRow(container, pendingRow, gap);
        }
    }

    private void appendGridRow(LinearLayout container, List<View> rowCards, int gapPx) {
        if (rowCards.size() == 1) {
            container.addView(rowCards.get(0));
            return;
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        row.setLayoutParams(rowLp);

        for (int i = 0; i < rowCards.size(); i++) {
            View card = rowCards.get(i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(i > 0 ? gapPx : 0, 0, i < rowCards.size() - 1 ? gapPx : 0, Math.round(8 * getResources().getDisplayMetrics().density));
            card.setLayoutParams(lp);
            row.addView(card);
        }
        container.addView(row);
    }

    private void addCardIfNotBlank(List<View> target, int iconRes, String label, String value, boolean copyable) {
        View card = createSpecCard(containerBasicSpecs, iconRes, label, value, copyable);
        if (card != null) target.add(card);
    }

    private View createProtectedPurchasePriceCard(LinearLayout parent) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_product_spec_card, parent, false);
        ImageView ivIcon = row.findViewById(R.id.iv_spec_icon);
        TextView tvLabel = row.findViewById(R.id.tv_spec_label);
        TextView tvValue = row.findViewById(R.id.tv_spec_value);
        LinearLayout customBox = row.findViewById(R.id.ll_spec_custom_container);

        ivIcon.setImageResource(R.drawable.ic_payments);
        tvLabel.setText(getString(R.string.purchase_price_label));
        tvValue.setVisibility(View.GONE);
        customBox.setVisibility(View.VISIBLE);

        float density = getResources().getDisplayMetrics().density;
        tvPricingPurchaseValue = new TextView(this);
        tvPricingPurchaseValue.setTextSize(13f);
        tvPricingPurchaseValue.setTypeface(null, android.graphics.Typeface.BOLD);
        tvPricingPurchaseValue.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_surface));
        customBox.addView(tvPricingPurchaseValue);

        btnPricingTogglePurchase = new ImageButton(this);
        int iconSize = Math.round(24 * density);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(iconSize, iconSize);
        lp.setMarginStart(Math.round(6 * density));
        btnPricingTogglePurchase.setLayoutParams(lp);
        btnPricingTogglePurchase.setBackgroundResource(android.R.color.transparent);
        btnPricingTogglePurchase.setContentDescription(getString(R.string.purchase_price_label));
        btnPricingTogglePurchase.setColorFilter(ContextCompat.getColor(this, R.color.stitch_on_surface_variant));
        btnPricingTogglePurchase.setOnClickListener(v -> togglePurchasePriceVisibility());
        customBox.addView(btnPricingTogglePurchase);
        return row;
    }

    private View createSpecCard(LinearLayout parent, int iconRes, String label, String value, boolean copyable) {
        if (!isNotBlank(value)) return null;
        String trimmed = value.trim();
        View row = LayoutInflater.from(this).inflate(R.layout.item_product_spec_card, parent, false);
        ImageView ivIcon = row.findViewById(R.id.iv_spec_icon);
        TextView tvLabel = row.findViewById(R.id.tv_spec_label);
        TextView tvValue = row.findViewById(R.id.tv_spec_value);

        ivIcon.setImageResource(iconRes);
        tvLabel.setText(label);
        tvValue.setText(trimmed);
        if (trimmed.length() > 22) {
            row.setTag(Boolean.TRUE);
        }

        if (copyable) {
            row.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText(label, trimmed));
                    Toast.makeText(this, "تم نسخ " + label, Toast.LENGTH_SHORT).show();
                }
            });
        }
        return row;
    }

    private View createColorSwatchesCard(LinearLayout container, String rawColors) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_product_spec_card, container, false);
        ImageView ivIcon = row.findViewById(R.id.iv_spec_icon);
        TextView tvLabel = row.findViewById(R.id.tv_spec_label);
        TextView tvValue = row.findViewById(R.id.tv_spec_value);
        LinearLayout customBox = row.findViewById(R.id.ll_spec_custom_container);

        ivIcon.setImageResource(R.drawable.ic_tune);
        tvLabel.setText("الألوان المتوفرة");
        tvValue.setVisibility(View.GONE);
        customBox.setVisibility(View.VISIBLE);

        float density = getResources().getDisplayMetrics().density;
        int swatchSize = Math.round(22 * density);
        int margin = Math.round(5 * density);

        String[] parts = rawColors.split("[,،/|]+");
        for (String part : parts) {
            String colorName = part.trim();
            if (colorName.isEmpty()) continue;

            Integer parsedColor = resolveColor(colorName);
            if (parsedColor != null) {
                View swatch = new View(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(swatchSize, swatchSize);
                lp.setMargins(0, 0, margin, 0);
                swatch.setLayoutParams(lp);
                swatch.setContentDescription(colorName);
                TooltipCompat.setTooltipText(swatch, colorName);

                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(parsedColor);
                circle.setStroke(Math.round(1.5f * density), Color.parseColor("#CBD5E1"));
                swatch.setBackground(circle);
                swatch.setOnClickListener(v -> Toast.makeText(this, colorName, Toast.LENGTH_SHORT).show());
                customBox.addView(swatch);
            } else {
                TextView pill = new TextView(this);
                pill.setText(colorName);
                pill.setTextSize(11f);
                pill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_surface));
                pill.setBackgroundResource(R.drawable.bg_status_pill_neutral);
                int px = Math.round(8 * density);
                int py = Math.round(3 * density);
                pill.setPadding(px, py, px, py);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, margin, 0);
                pill.setLayoutParams(lp);
                customBox.addView(pill);
            }
        }
        return row;
    }

    private View createSizeBadgeCard(LinearLayout container, String sizeText) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_product_spec_card, container, false);
        ImageView ivIcon = row.findViewById(R.id.iv_spec_icon);
        TextView tvLabel = row.findViewById(R.id.tv_spec_label);
        TextView tvValue = row.findViewById(R.id.tv_spec_value);
        LinearLayout customBox = row.findViewById(R.id.ll_spec_custom_container);

        ivIcon.setImageResource(R.drawable.ic_tune);
        tvLabel.setText("المقاس");
        tvValue.setVisibility(View.GONE);
        customBox.setVisibility(View.VISIBLE);

        float density = getResources().getDisplayMetrics().density;
        TextView badge = new TextView(this);
        badge.setText(sizeText);
        badge.setTextSize(11.5f);
        badge.setTextColor(com.client.mystore.utils.ThemeManager.primary(this));
        badge.setBackgroundResource(R.drawable.bg_status_pill_primary);
        int px = Math.round(10 * density);
        int py = Math.round(3 * density);
        badge.setPadding(px, py, px, py);
        customBox.addView(badge);
        return row;
    }

    private void populateSupplierSection() {
        // Supplier stock management section removed from Product Details;
        // supplier associations and stock updates are managed via Edit Product and Supplier Details.
    }

    private Integer resolveColor(String name) {
        if (name.startsWith("#")) {
            try {
                return Color.parseColor(name);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return COLOR_MAP.get(name.toLowerCase(Locale.ROOT));
    }

    private boolean isNotBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private void updateStockViews() {
        if (product == null) return;
        if (tvStatStockQty != null) {
            tvStatStockQty.setText(String.valueOf(product.getStockQuantity()));
        }
        if (tvDetailStockQty != null) {
            tvDetailStockQty.setText(getString(R.string.product_stock_format, product.getStockQuantity()));
        }
        if (tvDetailStatusPill != null) {
            if (product.isOutOfStock()) {
                tvDetailStatusPill.setText(R.string.stock_pill_out);
                tvDetailStatusPill.setBackgroundResource(R.drawable.bg_status_pill_error);
                tvDetailStatusPill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_error_container));
            } else if (product.isLowStock()) {
                tvDetailStatusPill.setText(R.string.stock_pill_low);
                tvDetailStatusPill.setBackgroundResource(R.drawable.bg_status_pill_warning);
                tvDetailStatusPill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_tertiary_container));
            } else {
                tvDetailStatusPill.setText(R.string.stock_pill_available);
                tvDetailStatusPill.setBackgroundResource(R.drawable.bg_status_pill_success);
                tvDetailStatusPill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_secondary_container));
            }
        }
    }

    private void loadProductSalesSummary() {
        if (layoutSalesSummary == null) return;
        int units = 0;
        double revenue = 0.0;
        double cogs = 0.0;
        android.database.Cursor c = databaseHelper.getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(" + DatabaseHelper.COL_SII_QTY + "), 0), "
                        + "COALESCE(SUM(" + DatabaseHelper.COL_SII_LINE_TOTAL + "), 0), "
                        + "COALESCE(SUM(" + DatabaseHelper.COL_SII_UNIT_COST + " * " + DatabaseHelper.COL_SII_QTY + "), 0) "
                        + "FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS
                        + " WHERE " + DatabaseHelper.COL_SII_PRODUCT_ID + " = ?",
                new String[]{String.valueOf(productId)});
        if (c != null) {
            if (c.moveToFirst()) {
                units = c.getInt(0);
                revenue = c.getDouble(1);
                cogs = c.getDouble(2);
            }
            c.close();
        }
        if (units > 0) {
            layoutSalesSummary.setVisibility(View.VISIBLE);
            tvDetailUnitsSold.setText("المبيعات: " + units);
            tvDetailSalesRevenue.setText(String.format(Locale.US, "الإيراد: %.2f د.م", revenue));
            tvDetailSalesProfit.setText(String.format(Locale.US, "الربح: %.2f د.م", revenue - cogs));
        } else {
            layoutSalesSummary.setVisibility(View.GONE);
        }
    }

    @Override
    public void onImageClick(ProductImage image, int position) {
        openFullScreenViewer(position);
    }

    @Override
    public void onImageOptionsClick(ProductImage image, int position) {
        String[] options = image.isPrimary()
                ? new String[]{"تكبير في ملء الشاشة", "حذف هذه الصورة"}
                : new String[]{"تكبير في ملء الشاشة", "تعيين كصورة رئيسية للمنتج", "حذف هذه الصورة"};

        new MaterialAlertDialogBuilder(this)
                .setTitle("خيارات الصورة")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        openFullScreenViewer(position);
                    } else if (!image.isPrimary() && which == 1) {
                        databaseHelper.setPrimaryImage(productId, image.getId());
                        BackupManager.onProductEdited(this);
                        Toast.makeText(this, "تم تعيين الصورة كرئيسية", Toast.LENGTH_SHORT).show();
                        loadProductDetails();
                        setResult(RESULT_OK);
                    } else {
                        confirmDeleteImage(image);
                    }
                })
                .show();
    }

    private void openFullScreenViewer(int position) {
        List<ProductImage> images = galleryAdapter.getImages();
        if (images.isEmpty()) return;

        ArrayList<String> paths = new ArrayList<>();
        for (ProductImage img : images) {
            paths.add(img.getImagePath());
        }

        Intent intent = new Intent(this, ImageViewerActivity.class);
        intent.putStringArrayListExtra(ImageViewerActivity.EXTRA_IMAGE_PATHS, paths);
        intent.putExtra(ImageViewerActivity.EXTRA_INITIAL_POSITION, position);
        if (product != null) {
            intent.putExtra(ImageViewerActivity.EXTRA_PRIMARY_PATH, product.getPrimaryImagePath());
        }
        startActivity(intent);
    }

    private void confirmDeleteImage(ProductImage image) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_product)
                .setMessage("هل ترغب في حذف هذه الصورة نهائياً؟")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    databaseHelper.deleteSingleProductImage(image.getId());
                    ImageUtils.deleteImageFile(image.getImagePath());

                    List<ProductImage> remaining = databaseHelper.getProductImages(productId);
                    if (!remaining.isEmpty()) {
                        boolean hasPrimary = false;
                        for (ProductImage pi : remaining) {
                            if (pi.isPrimary()) {
                                hasPrimary = true;
                                break;
                            }
                        }
                        if (!hasPrimary) {
                            databaseHelper.setPrimaryImage(productId, remaining.get(0).getId());
                        }
                    } else {
                        databaseHelper.updateProductPrimaryImagePath(productId, null);
                    }

                    BackupManager.onProductEdited(this);
                    Toast.makeText(this, "تم حذف الصورة", Toast.LENGTH_SHORT).show();
                    loadProductDetails();
                    setResult(RESULT_OK);
                })
                .show();
    }

    private void addAcceptedPathsToProduct(List<String> paths) {
        List<ProductImage> existing = databaseHelper.getProductImages(productId);
        boolean hadNoImages = existing == null || existing.isEmpty();
        int countAdded = 0;

        for (String path : paths) {
            boolean isPrimary = hadNoImages && countAdded == 0;
            long imgId = databaseHelper.insertProductImage(productId, path, isPrimary);
            if (isPrimary && imgId != -1) {
                databaseHelper.updateProductPrimaryImagePath(productId, path);
            }
            countAdded++;
        }

        if (countAdded > 0) {
            BackupManager.onProductEdited(this);
            loadProductDetails();
            setResult(RESULT_OK);
            Toast.makeText(this, "تمت إضافة " + countAdded + " صورة بنجاح", Toast.LENGTH_SHORT).show();
        }
    }

    private void launchCameraCapture() {
        try {
            File storageDir = new File(getCacheDir(), "camera");
            if (!storageDir.exists()) storageDir.mkdirs();
            String fileName = "IMG_CAM_" + System.currentTimeMillis() + ".jpg";
            currentCameraPhotoFile = new File(storageDir, fileName);
            currentCameraPhotoUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", currentCameraPhotoFile);
            takePictureLauncher.launch(currentCameraPhotoUri);
        } catch (Exception e) {
            Toast.makeText(this, "فشل تشغيل الكاميرا: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void togglePurchasePriceVisibility() {
        isPurchasePriceRevealed = !isPurchasePriceRevealed;
        updatePriceDisplay();
    }

    private void updatePriceDisplay() {
        if (product == null) return;
        String currency = product.getCurrency();
        String sellingFormatted = product.getFormattedSellingPrice(currency);
        String purchaseFormatted = product.getFormattedPurchasePrice(currency);
        String profitFormatted = product.getFormattedProfit(currency);

        tvDetailSellingPrice.setText(sellingFormatted);
        if (tvStatSellingPrice != null) tvStatSellingPrice.setText(sellingFormatted);

        String maskedOrRealPurchase = isPurchasePriceRevealed ? purchaseFormatted : "••••••";
        int eyeIcon = isPurchasePriceRevealed ? R.drawable.ic_visibility : R.drawable.ic_visibility_off;
        tvDetailPurchasePrice.setText(maskedOrRealPurchase);
        if (btnTogglePurchasePrice != null) btnTogglePurchasePrice.setImageResource(eyeIcon);
        if (tvPricingPurchaseValue != null) tvPricingPurchaseValue.setText(maskedOrRealPurchase);
        if (btnPricingTogglePurchase != null) btnPricingTogglePurchase.setImageResource(eyeIcon);

        if (isPurchasePriceRevealed) {
            tvDetailProfit.setText(profitFormatted);
            tvDetailProfit.setVisibility(View.VISIBLE);
            if (rowPricingProfit != null) rowPricingProfit.setVisibility(View.VISIBLE);
        } else {
            tvDetailProfit.setVisibility(View.INVISIBLE);
            if (rowPricingProfit != null) rowPricingProfit.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        isPurchasePriceRevealed = false;
        updatePriceDisplay();
    }

    private void openEditProduct() {
        Intent intent = new Intent(this, AddProductActivity.class);
        intent.putExtra(AddProductActivity.EXTRA_PRODUCT_ID, productId);
        editProductLauncher.launch(intent);
    }

    private void confirmDeleteProduct() {
        boolean confirmEnabled = SettingsManager.getInstance(this).isConfirmOnDelete();
        Runnable proceedWithDelete = () -> AuthHelper.authenticate(
                this, getString(R.string.confirm_password_dialog_msg), this::performDeleteProduct);

        if (confirmEnabled) {
            String prodName = null;
            com.client.mystore.utils.ConfirmationDialogHelper.showDestructive(
                    this,
                    getString(R.string.confirm_delete_product_title),
                    getString(R.string.confirm_delete_product_msg),
                    prodName,
                    getString(R.string.delete),
                    proceedWithDelete);
        } else {
            proceedWithDelete.run();
        }
    }

    private void performDeleteProduct() {
        boolean deleted = databaseHelper.deleteProduct(productId);
        if (deleted) {
            BackupManager.onProductDeleted(this);
            Toast.makeText(this, R.string.success_product_deleted, Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        } else {
            Toast.makeText(this, "فشل حذف المنتج", Toast.LENGTH_SHORT).show();
        }
    }

    private void showPromotionalCustomizationDialog() {
        if (product == null) return;
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_promotional_customization, null);

        ShapeableImageView ivThumb = dialogView.findViewById(R.id.iv_promo_thumb);
        EditText etName = dialogView.findViewById(R.id.et_promo_name);
        EditText etPrice = dialogView.findViewById(R.id.et_promo_price);
        EditText etStoreName = dialogView.findViewById(R.id.et_promo_store_name);
        EditText etDesc = dialogView.findViewById(R.id.et_promo_description);

        etName.setText(product.getName());
        etPrice.setText(String.format(Locale.US, "%.2f", product.getSellingPrice()));
        if (product.getDescription() != null) {
            etDesc.setText(product.getDescription());
        }
        etStoreName.setText("متجرنا");

        String pImg = product.getPrimaryImagePath();
        if (isNotBlank(pImg)) {
            Bitmap thumb = ImageUtils.loadThumbnail(pImg, 160, 160);
            if (thumb != null) ivThumb.setImageBitmap(thumb);
        }

        new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .setPositiveButton("إنشاء ومشاركة", (dialog, which) -> {
                    String promoName = etName.getText() != null ? etName.getText().toString().trim() : "";
                    String promoPrice = etPrice.getText() != null ? etPrice.getText().toString().trim() : "";
                    String promoStoreName = etStoreName.getText() != null ? etStoreName.getText().toString().trim() : "";
                    String promoDesc = etDesc.getText() != null ? etDesc.getText().toString().trim() : "";

                    if (promoName.isEmpty()) promoName = product.getName();
                    if (promoPrice.isEmpty()) promoPrice = String.format(Locale.US, "%.2f", product.getSellingPrice());
                    generateAndSharePromotionalPoster(promoName, promoPrice, promoStoreName, promoDesc);
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void generateAndSharePromotionalPoster(String promoName, String promoPrice, String promoStoreName, String promoDesc) {
        try {
            View posterView = LayoutInflater.from(this).inflate(R.layout.layout_promotional_poster, null, false);

            TextView tvStoreName = posterView.findViewById(R.id.tv_poster_store_name);
            TextView tvPrice = posterView.findViewById(R.id.tv_poster_price);
            TextView tvProductName = posterView.findViewById(R.id.tv_poster_product_name);
            TextView tvPosterDesc = posterView.findViewById(R.id.tv_poster_description);
            ImageView ivProductImage = posterView.findViewById(R.id.iv_poster_product_image);

            tvStoreName.setText(isNotBlank(promoStoreName) ? promoStoreName.trim() : "عروض متجرنا");
            tvProductName.setText(promoName);
            tvPrice.setText(promoPrice + " " + product.getCurrency());

            if (isNotBlank(promoDesc)) {
                tvPosterDesc.setText(promoDesc.trim());
                tvPosterDesc.setVisibility(View.VISIBLE);
            } else {
                tvPosterDesc.setVisibility(View.GONE);
            }

            String primaryImg = product.getPrimaryImagePath();
            if (isNotBlank(primaryImg)) {
                Bitmap bmp = ImageUtils.loadBitmap(primaryImg);
                if (bmp != null) ivProductImage.setImageBitmap(bmp);
            }

            int widthPx = 1080;
            posterView.measure(
                    View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int heightPx = posterView.getMeasuredHeight();
            posterView.layout(0, 0, widthPx, heightPx);

            Bitmap posterBitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
            posterView.draw(new Canvas(posterBitmap));

            Toast.makeText(this, "جاري تحضير الملصق للمشاركة…", Toast.LENGTH_SHORT).show();

            com.client.mystore.utils.concurrent.AppExecutors.getInstance().io().execute(() -> {
                try {
                    File shareDir = new File(getCacheDir(), "shared_images");
                    if (!shareDir.exists()) shareDir.mkdirs();
                    File shareFile = new File(shareDir, "promo_" + System.currentTimeMillis() + ".jpg");
                    try (FileOutputStream fos = new FileOutputStream(shareFile)) {
                        posterBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos);
                    }

                    Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", shareFile);
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType("image/jpeg");
                    shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
                    shareIntent.putExtra(Intent.EXTRA_TEXT, promoName + "\n" + promoPrice + " " + product.getCurrency());
                    shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                    new Handler(Looper.getMainLooper()).post(() ->
                            startActivity(Intent.createChooser(shareIntent, "مشاركة الملصق الترويجي")));
                } catch (Exception ex) {
                    new Handler(Looper.getMainLooper()).post(() ->
                            Toast.makeText(this, "فشل حفظ الملصق: " + ex.getMessage(), Toast.LENGTH_SHORT).show());
                }
            });
        } catch (Exception e) {
            Toast.makeText(this, "فشل إنشاء الملصق الترويجي: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
