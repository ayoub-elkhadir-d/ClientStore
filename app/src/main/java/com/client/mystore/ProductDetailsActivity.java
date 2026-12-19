package com.client.mystore;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.imageview.ShapeableImageView;
import com.client.mystore.adapters.ProductGalleryAdapter;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.dialogs.PasswordDialog;
import com.client.mystore.models.Product;
import com.client.mystore.models.ProductImage;
import com.client.mystore.utils.AuthHelper;
import com.client.mystore.utils.BackupManager;
import com.client.mystore.utils.ImageUtils;
import com.client.mystore.utils.SecurityManager;
import com.client.mystore.utils.SettingsManager;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Activity for displaying complete product details, professional 2-column image gallery,
 * full-screen zoom viewer integration, profit margin in Moroccan Dirham, and specifications.
 */
public class ProductDetailsActivity extends BaseActivity implements ProductGalleryAdapter.OnGalleryInteractionListener {

    public static final String EXTRA_PRODUCT_ID = "extra_product_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private DatabaseHelper databaseHelper;
    private long productId = -1;
    private Product product;

    // Price Privacy State (Both hidden by default as required)
    private ImageButton btnToggleSellingPrice;
    private ImageButton btnTogglePurchasePrice;
    private boolean isSellingPriceRevealed = false;
    private boolean isPurchasePriceRevealed = false;

    // Gallery UI Views (ViewPager2 Facebook Marketplace style)
    private androidx.viewpager2.widget.ViewPager2 vpProductGallery;
    private TextView tvGalleryIndicator;
    private android.widget.FrameLayout flCarouselContainer;
    private ProductGalleryAdapter galleryAdapter;
    private MaterialButton btnAddGalleryImage;
    private MaterialButton btnAddCameraImage;
    private LinearLayout layoutGallerySection;

    // Details Views
    private TextView tvDetailCategoryBadge;
    private TextView tvDetailName;
    private TextView tvDetailSellingPrice;
    private TextView tvDetailPurchasePrice;
    private TextView tvDetailProfit;

    // Specifications & Measurements
    private TextView tvDetailCategory;
    private LinearLayout rowDetailColor;
    private TextView tvDetailColor;
    private LinearLayout rowDetailSize;
    private TextView tvDetailSize;
    private LinearLayout rowDetailLength;
    private TextView tvDetailLength;
    private LinearLayout rowDetailWidth;
    private TextView tvDetailWidth;
    private LinearLayout rowDetailHeight;
    private TextView tvDetailHeight;
    private LinearLayout rowDetailWeight;
    private TextView tvDetailWeight;
    private LinearLayout rowDetailVolume;
    private TextView tvDetailVolume;

    // Description & Share Views
    private MaterialCardView cardProductDescription;
    private TextView tvDetailDescription;
    private ImageButton btnShareProduct;
    private MaterialButton btnPromoteProduct;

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
        ImageButton btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());

        ImageButton btnEditTop = findViewById(R.id.btn_edit_top);
        ImageButton btnDeleteTop = findViewById(R.id.btn_delete_top);
        MaterialButton btnEditBottom = findViewById(R.id.btn_edit_product);
        MaterialButton btnDeleteBottom = findViewById(R.id.btn_delete_product);

        layoutGallerySection = findViewById(R.id.layout_gallery_section);
        flCarouselContainer = findViewById(R.id.fl_carousel_container);
        vpProductGallery = findViewById(R.id.vp_product_gallery);
        tvGalleryIndicator = findViewById(R.id.tv_gallery_indicator);
        btnAddGalleryImage = findViewById(R.id.btn_add_gallery_image);
        btnAddCameraImage = findViewById(R.id.btn_add_camera_image);

        btnAddGalleryImage.setOnClickListener(v -> addMoreImagesLauncher.launch("image/*"));
        if (btnAddCameraImage != null) {
            btnAddCameraImage.setOnClickListener(v -> launchCameraCapture());
        }

        tvDetailCategoryBadge = findViewById(R.id.tv_detail_category_badge);
        tvDetailName = findViewById(R.id.tv_detail_name);
        tvDetailSellingPrice = findViewById(R.id.tv_detail_selling_price);
        btnToggleSellingPrice = findViewById(R.id.btn_toggle_selling_price);
        if (btnToggleSellingPrice != null) {
            btnToggleSellingPrice.setOnClickListener(v -> toggleSellingPriceVisibility());
        }

        tvDetailPurchasePrice = findViewById(R.id.tv_detail_purchase_price);
        tvDetailProfit = findViewById(R.id.tv_detail_profit);
        btnTogglePurchasePrice = findViewById(R.id.btn_toggle_purchase_price);
        if (btnTogglePurchasePrice != null) {
            btnTogglePurchasePrice.setOnClickListener(v -> togglePurchasePriceVisibility());
        }

        tvDetailCategory = findViewById(R.id.tv_detail_category);
        rowDetailColor = findViewById(R.id.row_detail_color);
        tvDetailColor = findViewById(R.id.tv_detail_color);
        rowDetailSize = findViewById(R.id.row_detail_size);
        tvDetailSize = findViewById(R.id.tv_detail_size);
        rowDetailLength = findViewById(R.id.row_detail_length);
        tvDetailLength = findViewById(R.id.tv_detail_length);
        rowDetailWidth = findViewById(R.id.row_detail_width);
        tvDetailWidth = findViewById(R.id.tv_detail_width);
        rowDetailHeight = findViewById(R.id.row_detail_height);
        tvDetailHeight = findViewById(R.id.tv_detail_height);
        rowDetailWeight = findViewById(R.id.row_detail_weight);
        tvDetailWeight = findViewById(R.id.tv_detail_weight);
        rowDetailVolume = findViewById(R.id.row_detail_volume);
        tvDetailVolume = findViewById(R.id.tv_detail_volume);

        cardProductDescription = findViewById(R.id.card_product_description);
        tvDetailDescription = findViewById(R.id.tv_detail_description);
        btnShareProduct = findViewById(R.id.btn_share_product);
        btnPromoteProduct = findViewById(R.id.btn_promote_product);

        View.OnClickListener shareListener = v -> showPromotionalCustomizationDialog();
        if (btnShareProduct != null) {
            btnShareProduct.setOnClickListener(shareListener);
        }
        if (btnPromoteProduct != null) {
            btnPromoteProduct.setOnClickListener(shareListener);
        }

        View.OnClickListener editListener = v -> openEditProduct();
        btnEditTop.setOnClickListener(editListener);
        btnEditBottom.setOnClickListener(editListener);

        View.OnClickListener deleteListener = v -> confirmDeleteProduct();
        btnDeleteTop.setOnClickListener(deleteListener);
        btnDeleteBottom.setOnClickListener(deleteListener);
    }

    private void setupGalleryRecyclerView() {
        galleryAdapter = new ProductGalleryAdapter(this, this);
        vpProductGallery.setAdapter(galleryAdapter);
        vpProductGallery.registerOnPageChangeCallback(new androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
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
            tvGalleryIndicator.setVisibility(View.VISIBLE);
            int safePos = Math.max(0, Math.min(position, total - 1));
            tvGalleryIndicator.setText((safePos + 1) + " / " + total);
        } else {
            tvGalleryIndicator.setVisibility(View.GONE);
        }
    }

    private void loadProductDetails() {
        product = databaseHelper.getProductById(productId);
        if (product == null) {
            Toast.makeText(this, "تعذر العثور على المنتج", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvDetailName.setText(product.getName() != null ? product.getName() : "");

        String categoryName = product.getCategoryName();
        if (categoryName == null || categoryName.trim().isEmpty()) {
            categoryName = "عام";
        }
        tvDetailCategoryBadge.setText(categoryName);
        tvDetailCategory.setText(categoryName);

        // Clicking category badge filters main page to this category
        tvDetailCategoryBadge.setOnClickListener(v -> {
            if (product != null && product.getCategoryId() > 0) {
                Intent resultIntent = new Intent();
                resultIntent.putExtra(CategoriesActivity.EXTRA_SELECTED_CATEGORY_ID, product.getCategoryId());
                resultIntent.putExtra(CategoriesActivity.EXTRA_SELECTED_CATEGORY_NAME, product.getCategoryName());
                setResult(RESULT_OK, resultIntent);
                finish();
            }
        });

        // Prices & Profit (Moroccan Dirham / Rial) & Privacy Masking
        updatePriceDisplay();

        // Specifications
        String color = product.getColor();
        if (color != null && !color.trim().isEmpty()) {
            rowDetailColor.setVisibility(View.VISIBLE);
            tvDetailColor.setText(color.trim());
        } else {
            rowDetailColor.setVisibility(View.GONE);
        }

        String size = product.getSize();
        if (size != null && !size.trim().isEmpty()) {
            rowDetailSize.setVisibility(View.VISIBLE);
            tvDetailSize.setText(size.trim());
        } else {
            rowDetailSize.setVisibility(View.GONE);
        }

        if (product.hasLength()) {
            rowDetailLength.setVisibility(View.VISIBLE);
            tvDetailLength.setText(product.getFormattedLength());
        } else {
            rowDetailLength.setVisibility(View.GONE);
        }

        if (product.hasWidth()) {
            rowDetailWidth.setVisibility(View.VISIBLE);
            tvDetailWidth.setText(product.getFormattedWidth());
        } else {
            rowDetailWidth.setVisibility(View.GONE);
        }

        if (product.hasHeight()) {
            rowDetailHeight.setVisibility(View.VISIBLE);
            tvDetailHeight.setText(product.getFormattedHeight());
        } else {
            rowDetailHeight.setVisibility(View.GONE);
        }

        if (product.hasWeight()) {
            rowDetailWeight.setVisibility(View.VISIBLE);
            tvDetailWeight.setText(product.getFormattedWeight());
        } else {
            rowDetailWeight.setVisibility(View.GONE);
        }

        if (product.hasVolume()) {
            rowDetailVolume.setVisibility(View.VISIBLE);
            tvDetailVolume.setText(product.getFormattedVolume());
        } else {
            rowDetailVolume.setVisibility(View.GONE);
        }

        // Product Description
        String desc = product.getDescription();
        if (cardProductDescription != null && tvDetailDescription != null) {
            if (desc != null && !desc.trim().isEmpty()) {
                tvDetailDescription.setText(desc.trim());
                cardProductDescription.setVisibility(View.VISIBLE);
            } else {
                cardProductDescription.setVisibility(View.GONE);
            }
        }

        // Horizontal Side-Scrolling Carousel Gallery Setup
        List<ProductImage> images = product.getImages();
        if ((images == null || images.isEmpty()) && product.getImagePath() != null && !product.getImagePath().trim().isEmpty()) {
            images = new ArrayList<>();
            images.add(new ProductImage(-1, productId, product.getImagePath(), true));
            product.setImages(images);
        }

        if (images != null && !images.isEmpty()) {
            galleryAdapter.setImages(images);
            flCarouselContainer.setVisibility(View.VISIBLE);
            updateGalleryIndicator(vpProductGallery != null ? vpProductGallery.getCurrentItem() : 0);
        } else {
            galleryAdapter.setImages(new ArrayList<>());
            flCarouselContainer.setVisibility(View.GONE);
        }
    }

    /**
     * Tapping any image in the gallery opens the dedicated full-screen zoom viewer.
     */
    @Override
    public void onImageClick(ProductImage image, int position) {
        openFullScreenViewer(position);
    }

    @Override
    public void onImageOptionsClick(ProductImage image, int position) {
        String[] options;
        if (image.isPrimary()) {
            options = new String[]{"تكبير في ملء الشاشة", "حذف هذه الصورة"};
        } else {
            options = new String[]{"تكبير في ملء الشاشة", "تعيين كصورة رئيسية للمنتج", "حذف هذه الصورة"};
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("خيارات الصورة")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        openFullScreenViewer(position);
                    } else if (!image.isPrimary() && which == 1) {
                        // Set as primary
                        databaseHelper.setPrimaryImage(productId, image.getId());
                        BackupManager.onProductEdited(this);
                        Toast.makeText(this, "تم تعيين الصورة كرئيسية", Toast.LENGTH_SHORT).show();
                        loadProductDetails();
                        setResult(RESULT_OK);
                    } else {
                        // Delete image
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

                    // If deleted image was primary, assign primary to first remaining image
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
            BackupManager.onProductEdited(ProductDetailsActivity.this);
            loadProductDetails();
            setResult(RESULT_OK);
            Toast.makeText(ProductDetailsActivity.this, "تمت إضافة " + countAdded + " صورة بنجاح", Toast.LENGTH_SHORT).show();
        }
    }

    private void launchCameraCapture() {
        try {
            File storageDir = new File(getCacheDir(), "camera");
            if (!storageDir.exists()) {
                storageDir.mkdirs();
            }
            String fileName = "IMG_CAM_" + System.currentTimeMillis() + ".jpg";
            currentCameraPhotoFile = new File(storageDir, fileName);
            currentCameraPhotoUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    currentCameraPhotoFile
            );
            takePictureLauncher.launch(currentCameraPhotoUri);
        } catch (Exception e) {
            Toast.makeText(this, "فشل تشغيل الكاميرا: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleSellingPriceVisibility() {
        isSellingPriceRevealed = !isSellingPriceRevealed;
        updatePriceDisplay();
    }

    private void togglePurchasePriceVisibility() {
        isPurchasePriceRevealed = !isPurchasePriceRevealed;
        updatePriceDisplay();
    }

    private void updatePriceDisplay() {
        if (product == null) return;
        String currency = product.getCurrency();

        // Selling Price Privacy (Hidden by default with "••••••")
        if (isSellingPriceRevealed) {
            tvDetailSellingPrice.setText(product.getFormattedSellingPrice(currency));
            if (btnToggleSellingPrice != null) {
                btnToggleSellingPrice.setImageResource(R.drawable.ic_visibility);
            }
        } else {
            tvDetailSellingPrice.setText("••••••");
            if (btnToggleSellingPrice != null) {
                btnToggleSellingPrice.setImageResource(R.drawable.ic_visibility_off);
            }
        }

        // Purchase Price Privacy (Hidden by default with "••••••")
        if (isPurchasePriceRevealed) {
            tvDetailPurchasePrice.setText(product.getFormattedPurchasePrice(currency));
            if (btnTogglePurchasePrice != null) {
                btnTogglePurchasePrice.setImageResource(R.drawable.ic_visibility);
            }
        } else {
            tvDetailPurchasePrice.setText("••••••");
            if (btnTogglePurchasePrice != null) {
                btnTogglePurchasePrice.setImageResource(R.drawable.ic_visibility_off);
            }
        }

        // Profit
        if (isSellingPriceRevealed && isPurchasePriceRevealed) {
            tvDetailProfit.setText(product.getFormattedProfit(currency));
        } else {
            tvDetailProfit.setText("••••••");
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        isSellingPriceRevealed = false;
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
        Runnable proceedWithDelete = () -> AuthHelper.authenticate(ProductDetailsActivity.this, getString(R.string.confirm_password_dialog_msg), this::performDeleteProduct);

        if (confirmEnabled) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.confirm_delete_title)
                    .setMessage(R.string.confirm_delete_message)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.delete, (dialog, which) -> proceedWithDelete.run())
                    .show();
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

        // Pre-fill with existing product data
        etName.setText(product.getName());
        etPrice.setText(String.format(Locale.US, "%.2f", product.getSellingPrice()));
        if (product.getDescription() != null) {
            etDesc.setText(product.getDescription());
        }
        etStoreName.setText("متجرنا");

        String pImg = product.getPrimaryImagePath();
        if (pImg != null && !pImg.trim().isEmpty()) {
            Bitmap thumb = ImageUtils.loadThumbnail(pImg, 160, 160);
            if (thumb != null) {
                ivThumb.setImageBitmap(thumb);
            }
        }

        new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .setPositiveButton("إنشاء ومشاركة", (dialog, which) -> {
                    String promoName = etName.getText() != null ? etName.getText().toString().trim() : "";
                    String promoPrice = etPrice.getText() != null ? etPrice.getText().toString().trim() : "";
                    String promoStoreName = etStoreName.getText() != null ? etStoreName.getText().toString().trim() : "";
                    String promoDesc = etDesc.getText() != null ? etDesc.getText().toString().trim() : "";

                    if (promoName.isEmpty()) {
                        promoName = product.getName();
                    }
                    if (promoPrice.isEmpty()) {
                        promoPrice = String.format(Locale.US, "%.2f", product.getSellingPrice());
                    }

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

            if (promoStoreName != null && !promoStoreName.trim().isEmpty()) {
                tvStoreName.setText(promoStoreName.trim());
            } else {
                tvStoreName.setText("عروض متجرنا");
            }

            tvProductName.setText(promoName);
            tvPrice.setText(promoPrice + " " + product.getCurrency());

            if (promoDesc != null && !promoDesc.trim().isEmpty()) {
                tvPosterDesc.setText(promoDesc.trim());
                tvPosterDesc.setVisibility(View.VISIBLE);
            } else {
                tvPosterDesc.setVisibility(View.GONE);
            }

            String primaryImg = product.getPrimaryImagePath();
            if (primaryImg != null && !primaryImg.trim().isEmpty()) {
                Bitmap bmp = ImageUtils.loadBitmap(primaryImg);
                if (bmp != null) {
                    ivProductImage.setImageBitmap(bmp);
                }
            }

            // Measure & Layout to exact 1080px width
            int widthPx = 1080;
            posterView.measure(
                    View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            );
            int heightPx = posterView.getMeasuredHeight();
            posterView.layout(0, 0, widthPx, heightPx);

            Bitmap posterBitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(posterBitmap);
            posterView.draw(canvas);

            Toast.makeText(this, "جاري تحضير الملصق للمشاركة…", Toast.LENGTH_SHORT).show();

            Executors.newSingleThreadExecutor().execute(() -> {
                try {
                    File shareDir = new File(getCacheDir(), "shared_images");
                    if (!shareDir.exists()) {
                        shareDir.mkdirs();
                    }
                    File shareFile = new File(shareDir, "promo_" + System.currentTimeMillis() + ".jpg");
                    try (FileOutputStream fos = new FileOutputStream(shareFile)) {
                        posterBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos);
                    }

                    Uri uri = FileProvider.getUriForFile(ProductDetailsActivity.this, getPackageName() + ".fileprovider", shareFile);
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType("image/jpeg");
                    shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
                    shareIntent.putExtra(Intent.EXTRA_TEXT, promoName + "\n" + promoPrice + " " + product.getCurrency());
                    shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                    new Handler(Looper.getMainLooper()).post(() ->
                            startActivity(Intent.createChooser(shareIntent, "مشاركة الملصق الترويجي")));
                } catch (Exception ex) {
                    new Handler(Looper.getMainLooper()).post(() ->
                            Toast.makeText(ProductDetailsActivity.this, "فشل حفظ الملصق: " + ex.getMessage(), Toast.LENGTH_SHORT).show());
                }
            });

        } catch (Exception e) {
            Toast.makeText(this, "فشل إنشاء الملصق الترويجي: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
