package com.client.mystore;

import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.client.mystore.adapters.SelectedImagesAdapter;

import java.math.BigDecimal;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.SupplierDao;
import com.client.mystore.dialogs.SupplierPickerBottomSheet;
import com.client.mystore.models.Category;
import com.client.mystore.models.Product;
import com.client.mystore.models.ProductImage;
import com.client.mystore.models.StockMovement;
import com.client.mystore.models.Supplier;
import com.client.mystore.utils.BackupManager;
import com.client.mystore.utils.ImageUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Activity for adding a new product or editing an existing product.
 * Supports multiple images (AVIF compressed), expandable measurement sections,
 * and automatic backup notifications.
 */
public class AddProductActivity extends BaseActivity implements SelectedImagesAdapter.OnImageActionListener {

    public static final String EXTRA_PRODUCT_ID = "extra_product_id";

    private DatabaseHelper databaseHelper;
    private long editProductId = -1;
    private Product existingProduct = null;

    // Header & Images
    private TextView tvScreenTitle;
    private View layoutImagePickerButtons;
    private MaterialCardView cardPickGallery;
    private MaterialCardView cardPickCamera;
    private MaterialButton btnAddMoreGallery;
    private MaterialButton btnAddMoreCamera;
    private RecyclerView rvSelectedImages;
    private SelectedImagesAdapter imagesAdapter;
    private final List<SelectedImagesAdapter.ImageEntry> imageEntries = new ArrayList<>();
    private final List<String> removedFilePaths = new ArrayList<>();

    // Section 1: Basic Info
    private LinearLayout bodySectionBasic;
    private ImageView ivArrowBasic;
    private TextInputLayout tilProductName;
    private EditText etProductName;
    private TextInputLayout tilPurchasePrice;
    private EditText etPurchasePrice;
    private TextInputLayout tilSellingPrice;
    private EditText etSellingPrice;
    private AutoCompleteTextView actvProductCurrency;
    private Spinner spinnerCategory;
    private EditText etProductDescription;

    // Section 2: Properties
    private LinearLayout bodySectionProperties;
    private ImageView ivArrowProperties;
    private EditText etColor;
    private Spinner spinnerSize;
    private TextInputLayout tilCustomSize;
    private EditText etCustomSize;

    // Section 3: Dimensions
    private LinearLayout bodySectionDimensions;
    private ImageView ivArrowDimensions;
    private EditText etLength;
    private Spinner spinnerLengthUnit;
    private EditText etWidth;
    private Spinner spinnerWidthUnit;
    private EditText etHeight;
    private Spinner spinnerHeightUnit;

    // Section 4: Weight & Volume
    private LinearLayout bodySectionWeight;
    private ImageView ivArrowWeight;
    private EditText etWeight;
    private Spinner spinnerWeightUnit;
    private EditText etVolume;
    private Spinner spinnerVolumeUnit;

    // Save button & State
    private MaterialButton btnSaveProduct;
    private MaterialButton btnSaveProductFooter;
    private boolean isSaving = false;

    // Extended Stitch S-03 views & state
    private EditText etBarcode;
    private View cardBarcodeWarning;
    private TextView tvBarcodeWarning;
    private TextView tvLiveUnitProfit;
    private TextInputLayout tilStockQuantity;
    private EditText etStockQuantity;
    private EditText etMinStockAlert;

    private com.client.mystore.database.SupplierPurchaseDao purchaseDao;
    private final List<com.client.mystore.models.ProductSupplierSummary> associatedSuppliers = new ArrayList<>();
    private com.client.mystore.adapters.EditProductSupplierAdapter prodSupplierAdapter;
    private RecyclerView rvProdSuppliers;
    private TextView tvProdSuppliersCount;
    private TextView tvProdNoSuppliers;

    private final ActivityResultLauncher<Intent> createSupplierLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    List<Supplier> latest = new SupplierDao(this).getAllSuppliers(null, null);
                    if (!latest.isEmpty()) {
                        addSupplierToProduct(latest.get(0));
                    }
                }
            });

    private EditText etSku, etBrand, etMaterial;
    private Spinner spinnerUnit;
    private LinearLayout bodyAccPricing, bodyAccStorage;
    private ImageView ivArrowAccPricing, ivArrowAccStorage;
    private EditText etWholesalePrice, etInstallmentPrice, etMinSellPrice, etDefaultDiscount;
    private EditText etStorageLocation, etExpiryDate, etLotNumber, etOriginCountry;
    private CheckBox cbAvailableInPos, cbReturnable, cbExpiryAlert;

    private List<Category> categoryList;

    // Standard unit options
    private final String[] lengthUnits = {"سم", "م", "ملم"};
    private final String[] weightUnits = {"غ", "كغ", "ملغ"};
    private final String[] volumeUnits = {"مل", "لتر"};
    private final String[] standardSizes = {"اختر المقاس", "XS", "S", "M", "L", "XL", "XXL", "مخصص"};
    private final String[] productUnits = {"قطعة", "علبة", "كرتون", "كغ", "لتر", "متر"};

    private final ActivityResultLauncher<Intent> barcodeScannerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String scanned = result.getData().getStringExtra(BarcodeScannerActivity.EXTRA_SCANNED_BARCODE);
                    if (scanned != null && etBarcode != null) {
                        etBarcode.setText(scanned.trim());
                        checkDuplicateBarcode(scanned.trim());
                    }
                }
            });

    // Background Removal Launcher
    private final ActivityResultLauncher<Intent> bgRemovalLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> paths = result.getData().getStringArrayListExtra(BackgroundRemovalActivity.EXTRA_RESULT_PATHS);
                    if (paths != null && !paths.isEmpty()) {
                        for (String path : paths) {
                            boolean isFirst = imageEntries.isEmpty();
                            imageEntries.add(new SelectedImagesAdapter.ImageEntry(path, isFirst));
                        }
                        updateImagesUI();
                    }
                }
            });

    // Camera capture
    private Uri currentCameraPhotoUri;
    private File currentCameraPhotoFile;

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && currentCameraPhotoUri != null && currentCameraPhotoFile != null && currentCameraPhotoFile.exists()) {
                    launchBgRemovalForUris(java.util.Collections.singletonList(currentCameraPhotoUri));
                }
            });

    // Multiple image gallery picker
    private final ActivityResultLauncher<String> multipleImagesLauncher =
            registerForActivityResult(new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    launchBgRemovalForUris(uris);
                }
            });

    private void launchBgRemovalForUris(List<Uri> uris) {
        Intent intent = new Intent(this, BackgroundRemovalActivity.class);
        ArrayList<Uri> uriList = new ArrayList<>(uris);
        intent.putParcelableArrayListExtra(BackgroundRemovalActivity.EXTRA_IMAGE_URIS, uriList);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (!uriList.isEmpty()) {
            android.content.ClipData clipData = android.content.ClipData.newRawUri("images", uriList.get(0));
            for (int i = 1; i < uriList.size(); i++) {
                clipData.addItem(new android.content.ClipData.Item(uriList.get(i)));
            }
            intent.setClipData(clipData);
        }
        bgRemovalLauncher.launch(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_product);

        databaseHelper = DatabaseHelper.getInstance(this);

        initViews();
        setupImagesRecyclerView();
        setupSpinners();
        setupExpandableSections();

        if (getIntent().hasExtra(EXTRA_PRODUCT_ID)) {
            editProductId = getIntent().getLongExtra(EXTRA_PRODUCT_ID, -1);
            if (editProductId != -1) {
                loadExistingProductData();
            }
        }
    }

    private void initViews() {
        ImageButton btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> attemptExit());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                attemptExit();
            }
        });

        tvScreenTitle = findViewById(R.id.tv_screen_title);

        // Multiple images views
        layoutImagePickerButtons = findViewById(R.id.layout_image_picker_buttons);
        cardPickGallery = findViewById(R.id.card_pick_gallery);
        cardPickCamera = findViewById(R.id.card_pick_camera);
        btnAddMoreGallery = findViewById(R.id.btn_add_more_gallery);
        btnAddMoreCamera = findViewById(R.id.btn_add_more_camera);
        rvSelectedImages = findViewById(R.id.rv_selected_images);

        View.OnClickListener galleryListener = v -> multipleImagesLauncher.launch("image/*");
        View.OnClickListener cameraListener = v -> launchCameraCapture();

        cardPickGallery.setOnClickListener(galleryListener);
        btnAddMoreGallery.setOnClickListener(galleryListener);

        cardPickCamera.setOnClickListener(cameraListener);
        btnAddMoreCamera.setOnClickListener(cameraListener);

        // Section 1 views
        bodySectionBasic = findViewById(R.id.body_section_basic);
        ivArrowBasic = findViewById(R.id.iv_arrow_basic);
        tilProductName = findViewById(R.id.til_product_name);
        etProductName = findViewById(R.id.et_product_name);
        tilPurchasePrice = findViewById(R.id.til_purchase_price);
        etPurchasePrice = findViewById(R.id.et_purchase_price);
        tilSellingPrice = findViewById(R.id.til_selling_price);
        etSellingPrice = findViewById(R.id.et_selling_price);
        actvProductCurrency = findViewById(R.id.actv_product_currency);
        if (actvProductCurrency != null) {
            String[] currencies = {"درهم", "ريال"};
            ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, currencies);
            actvProductCurrency.setAdapter(adapter);
        }
        spinnerCategory = findViewById(R.id.spinner_category);
        etProductDescription = findViewById(R.id.et_product_description);

        // Section 2 views
        bodySectionProperties = findViewById(R.id.body_section_properties);
        ivArrowProperties = findViewById(R.id.iv_arrow_properties);
        etColor = findViewById(R.id.et_color);
        spinnerSize = findViewById(R.id.spinner_size);
        tilCustomSize = findViewById(R.id.til_custom_size);
        etCustomSize = findViewById(R.id.et_custom_size);

        // Section 3 views
        bodySectionDimensions = findViewById(R.id.body_section_dimensions);
        ivArrowDimensions = findViewById(R.id.iv_arrow_dimensions);
        etLength = findViewById(R.id.et_length);
        spinnerLengthUnit = findViewById(R.id.spinner_length_unit);
        etWidth = findViewById(R.id.et_width);
        spinnerWidthUnit = findViewById(R.id.spinner_width_unit);
        etHeight = findViewById(R.id.et_height);
        spinnerHeightUnit = findViewById(R.id.spinner_height_unit);

        // Section 4 views
        bodySectionWeight = findViewById(R.id.body_section_weight);
        ivArrowWeight = findViewById(R.id.iv_arrow_weight);
        etWeight = findViewById(R.id.et_weight);
        spinnerWeightUnit = findViewById(R.id.spinner_weight_unit);
        etVolume = findViewById(R.id.et_volume);
        spinnerVolumeUnit = findViewById(R.id.spinner_volume_unit);

        btnSaveProduct = findViewById(R.id.btn_save_product);
        btnSaveProduct.setOnClickListener(v -> handleSaveProduct());
        btnSaveProductFooter = findViewById(R.id.btn_save_product_footer);
        if (btnSaveProductFooter != null) {
            btnSaveProductFooter.setOnClickListener(v -> handleSaveProduct());
        }
        View btnCancel = findViewById(R.id.btn_cancel_product);
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> attemptExit());
        }

        // Extended S-03 views
        etBarcode = findViewById(R.id.et_barcode);
        cardBarcodeWarning = findViewById(R.id.card_barcode_warning);
        tvBarcodeWarning = findViewById(R.id.tv_barcode_warning);
        View btnScanBarcode = findViewById(R.id.btn_scan_barcode);
        if (btnScanBarcode != null) {
            btnScanBarcode.setOnClickListener(v ->
                    barcodeScannerLauncher.launch(new Intent(this, BarcodeScannerActivity.class)));
        }
        if (etBarcode != null) {
            etBarcode.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    checkDuplicateBarcode(s.toString().trim());
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        tvLiveUnitProfit = findViewById(R.id.tv_live_unit_profit);
        tilStockQuantity = findViewById(R.id.til_stock_quantity);
        etStockQuantity = findViewById(R.id.et_stock_quantity);
        etMinStockAlert = findViewById(R.id.et_min_stock_alert);

        TextWatcher profitWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { updateLiveProfitBadge(); }
            @Override public void afterTextChanged(Editable s) {}
        };
        if (etPurchasePrice != null) etPurchasePrice.addTextChangedListener(profitWatcher);
        if (etSellingPrice != null) etSellingPrice.addTextChangedListener(profitWatcher);

        purchaseDao = new com.client.mystore.database.SupplierPurchaseDao(this);
        rvProdSuppliers = findViewById(R.id.rv_prod_suppliers);
        tvProdSuppliersCount = findViewById(R.id.tv_prod_suppliers_count);
        tvProdNoSuppliers = findViewById(R.id.tv_prod_no_suppliers);

        if (rvProdSuppliers != null) {
            rvProdSuppliers.setLayoutManager(new LinearLayoutManager(this));
            prodSupplierAdapter = new com.client.mystore.adapters.EditProductSupplierAdapter(
                    this, associatedSuppliers, true,
                    new com.client.mystore.adapters.EditProductSupplierAdapter.OnActionListener() {
                        @Override
                        public void onSupplierClicked(com.client.mystore.models.ProductSupplierSummary summary) {
                            Intent i = new Intent(AddProductActivity.this, SupplierDetailsActivity.class);
                            i.putExtra(SupplierDetailsActivity.EXTRA_SUPPLIER_ID, summary.getSupplierId());
                            startActivity(i);
                        }

                        @Override
                        public void onRemoveClicked(com.client.mystore.models.ProductSupplierSummary summary) {
                            confirmRemoveSupplierFromProduct(summary);
                        }
                    });
            rvProdSuppliers.setAdapter(prodSupplierAdapter);
        }

        View btnPickSupplier = findViewById(R.id.btn_pick_supplier);
        if (btnPickSupplier != null) {
            btnPickSupplier.setOnClickListener(v ->
                    SupplierPickerBottomSheet.show(this, this::addSupplierToProduct));
        }
        View btnCreateNewSupplier = findViewById(R.id.btn_create_new_supplier);
        if (btnCreateNewSupplier != null) {
            btnCreateNewSupplier.setOnClickListener(v ->
                    createSupplierLauncher.launch(new Intent(this, AddSupplierActivity.class)));
        }
        refreshAssociatedSuppliersUI();

        etSku = findViewById(R.id.et_sku);
        etBrand = findViewById(R.id.et_brand);
        etMaterial = findViewById(R.id.et_material);
        spinnerUnit = findViewById(R.id.spinner_unit);

        bodyAccPricing = findViewById(R.id.body_acc_pricing);
        ivArrowAccPricing = findViewById(R.id.iv_arrow_acc_pricing);
        etWholesalePrice = findViewById(R.id.et_wholesale_price);
        etInstallmentPrice = findViewById(R.id.et_installment_price);
        etMinSellPrice = findViewById(R.id.et_min_sell_price);
        etDefaultDiscount = findViewById(R.id.et_default_discount);

        bodyAccStorage = findViewById(R.id.body_acc_storage);
        ivArrowAccStorage = findViewById(R.id.iv_arrow_acc_storage);
        etStorageLocation = findViewById(R.id.et_storage_location);
        etExpiryDate = findViewById(R.id.et_expiry_date);
        etLotNumber = findViewById(R.id.et_lot_number);
        etOriginCountry = findViewById(R.id.et_origin_country);
        cbAvailableInPos = findViewById(R.id.cb_available_in_pos);
        cbReturnable = findViewById(R.id.cb_returnable);
        cbExpiryAlert = findViewById(R.id.cb_expiry_alert);

        updateLiveProfitBadge();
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

    private void setupImagesRecyclerView() {
        rvSelectedImages.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        imagesAdapter = new SelectedImagesAdapter(this, this);
        rvSelectedImages.setAdapter(imagesAdapter);
    }

    private void updateImagesUI() {
        imagesAdapter.setItems(imageEntries);
        if (imageEntries.isEmpty()) {
            rvSelectedImages.setVisibility(View.GONE);
            btnAddMoreGallery.setVisibility(View.GONE);
            btnAddMoreCamera.setVisibility(View.GONE);
            layoutImagePickerButtons.setVisibility(View.VISIBLE);
        } else {
            rvSelectedImages.setVisibility(View.VISIBLE);
            btnAddMoreGallery.setVisibility(View.VISIBLE);
            btnAddMoreCamera.setVisibility(View.VISIBLE);
            layoutImagePickerButtons.setVisibility(View.GONE);
        }
    }

    @Override
    public void onRemove(int position) {
        if (position >= 0 && position < imageEntries.size()) {
            SelectedImagesAdapter.ImageEntry removed = imageEntries.remove(position);
            if (removed.localPath != null) {
                removedFilePaths.add(removed.localPath);
            }
            imagesAdapter.removeEntry(position);
            if (imageEntries.isEmpty()) {
                updateImagesUI();
            }
        }
    }

    @Override
    public void onSetPrimary(int position) {
        for (int i = 0; i < imageEntries.size(); i++) {
            imageEntries.get(i).isPrimary = (i == position);
        }
        imagesAdapter.setPrimaryIndex(position);
    }

    private void setupSpinners() {
        categoryList = databaseHelper.getAllCategories();
        ArrayAdapter<Category> categoryAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                categoryList
        );
        spinnerCategory.setAdapter(categoryAdapter);

        ArrayAdapter<String> sizeAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                standardSizes
        );
        spinnerSize.setAdapter(sizeAdapter);
        spinnerSize.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selected = standardSizes[position];
                if ("مخصص".equals(selected)) {
                    tilCustomSize.setVisibility(View.VISIBLE);
                } else {
                    tilCustomSize.setVisibility(View.GONE);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        ArrayAdapter<String> dimAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                lengthUnits
        );
        spinnerLengthUnit.setAdapter(dimAdapter);
        spinnerWidthUnit.setAdapter(dimAdapter);
        spinnerHeightUnit.setAdapter(dimAdapter);

        ArrayAdapter<String> weightAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                weightUnits
        );
        spinnerWeightUnit.setAdapter(weightAdapter);

        ArrayAdapter<String> volumeAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                volumeUnits
        );
        spinnerVolumeUnit.setAdapter(volumeAdapter);

        if (spinnerUnit != null) {
            ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(
                    this,
                    android.R.layout.simple_spinner_dropdown_item,
                    productUnits
            );
            spinnerUnit.setAdapter(unitAdapter);
        }
    }

    private void setupExpandableSections() {
        findViewById(R.id.header_section_basic).setOnClickListener(v -> toggleSection(bodySectionBasic, ivArrowBasic));
        findViewById(R.id.header_section_properties).setOnClickListener(v -> toggleSection(bodySectionProperties, ivArrowProperties));
        findViewById(R.id.header_section_dimensions).setOnClickListener(v -> toggleSection(bodySectionDimensions, ivArrowDimensions));
        findViewById(R.id.header_section_weight).setOnClickListener(v -> toggleSection(bodySectionWeight, ivArrowWeight));
        View accPricing = findViewById(R.id.header_acc_pricing);
        if (accPricing != null && bodyAccPricing != null && ivArrowAccPricing != null) {
            accPricing.setOnClickListener(v -> toggleSection(bodyAccPricing, ivArrowAccPricing));
        }
        View accStorage = findViewById(R.id.header_acc_storage);
        if (accStorage != null && bodyAccStorage != null && ivArrowAccStorage != null) {
            accStorage.setOnClickListener(v -> toggleSection(bodyAccStorage, ivArrowAccStorage));
        }
    }

    private void updateLiveProfitBadge() {
        if (tvLiveUnitProfit == null) return;
        String buyStr = etPurchasePrice != null ? etPurchasePrice.getText().toString().trim() : "";
        String sellStr = etSellingPrice != null ? etSellingPrice.getText().toString().trim() : "";
        BigDecimal buyDec = parseDecimalStrict(buyStr);
        BigDecimal sellDec = parseDecimalStrict(sellStr);

        if (tilSellingPrice != null) {
            BigDecimal effectiveBuy = buyStr.isEmpty() ? BigDecimal.ZERO : buyDec;
            if (effectiveBuy != null && effectiveBuy.compareTo(BigDecimal.ZERO) >= 0
                    && sellDec != null && sellDec.compareTo(BigDecimal.ZERO) > 0) {
                if (sellDec.compareTo(effectiveBuy) < 0) {
                    tilSellingPrice.setError(getString(R.string.error_selling_below_purchase));
                } else if (getString(R.string.error_selling_below_purchase).contentEquals(
                        tilSellingPrice.getError() != null ? tilSellingPrice.getError() : "")) {
                    tilSellingPrice.setError(null);
                }
            } else if (getString(R.string.error_selling_below_purchase).contentEquals(
                    tilSellingPrice.getError() != null ? tilSellingPrice.getError() : "")) {
                tilSellingPrice.setError(null);
            }
        }

        double buy = buyDec != null ? buyDec.doubleValue() : 0.0;
        double sell = sellDec != null ? sellDec.doubleValue() : 0.0;
        double profit = sell - buy;
        String curr = (actvProductCurrency != null && !actvProductCurrency.getText().toString().trim().isEmpty())
                ? actvProductCurrency.getText().toString().trim() : "د.م";
        tvLiveUnitProfit.setText(getString(R.string.product_live_profit_format, profit, curr));
        if (profit >= 0) {
            tvLiveUnitProfit.setBackgroundResource(R.drawable.bg_status_pill_success);
            tvLiveUnitProfit.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_secondary_container));
        } else {
            tvLiveUnitProfit.setBackgroundResource(R.drawable.bg_status_pill_error);
            tvLiveUnitProfit.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_error_container));
        }
    }

    private void checkDuplicateBarcode(String barcode) {
        if (cardBarcodeWarning == null || tvBarcodeWarning == null) return;
        if (barcode == null || barcode.trim().isEmpty()) {
            cardBarcodeWarning.setVisibility(View.GONE);
            return;
        }
        Product existing = databaseHelper.getProductByBarcode(barcode.trim());
        if (existing != null && existing.getId() != editProductId) {
            tvBarcodeWarning.setText(getString(R.string.warning_duplicate_barcode, existing.getName()));
            cardBarcodeWarning.setVisibility(View.VISIBLE);
        } else {
            cardBarcodeWarning.setVisibility(View.GONE);
        }
    }

    private void addSupplierToProduct(Supplier supplier) {
        if (supplier == null) return;
        for (com.client.mystore.models.ProductSupplierSummary existing : associatedSuppliers) {
            if (existing.getSupplierId() == supplier.getId()) {
                Toast.makeText(this, "هذا المورّد مرتبط بالمنتج بالفعل", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        if (editProductId > 0) {
            purchaseDao.linkProductSupplier(editProductId, supplier.getId());
        }
        com.client.mystore.models.ProductSupplierSummary sum = new com.client.mystore.models.ProductSupplierSummary();
        sum.setSupplierId(supplier.getId());
        sum.setSupplierName(supplier.getFullName().isEmpty() ? supplier.getCompanyName() : supplier.getFullName());
        sum.setSupplierPhone(supplier.getPhone());
        sum.setPaymentMode(supplier.getPaymentMode());
        associatedSuppliers.add(0, sum);
        refreshAssociatedSuppliersUI();
    }

    private void confirmRemoveSupplierFromProduct(com.client.mystore.models.ProductSupplierSummary summary) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("إزالة ارتباط المورّد")
                .setMessage("هل تريد إزالة " + summary.getSupplierName() + " من قائمة مورّدي هذا المنتج؟ سيتم الاحتفاظ بجميع المشتريات والمدفوعات السابقة.")
                .setPositiveButton("إزالة", (d, w) -> {
                    if (editProductId > 0) {
                        purchaseDao.unlinkProductSupplier(editProductId, summary.getSupplierId());
                    }
                    for (int i = 0; i < associatedSuppliers.size(); i++) {
                        if (associatedSuppliers.get(i).getSupplierId() == summary.getSupplierId()) {
                            associatedSuppliers.remove(i);
                            break;
                        }
                    }
                    refreshAssociatedSuppliersUI();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void refreshAssociatedSuppliersUI() {
        if (tvProdSuppliersCount != null) {
            tvProdSuppliersCount.setText(String.valueOf(associatedSuppliers.size()));
        }
        if (prodSupplierAdapter != null) {
            prodSupplierAdapter.notifyDataSetChanged();
        }
        boolean empty = associatedSuppliers.isEmpty();
        if (rvProdSuppliers != null) rvProdSuppliers.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (tvProdNoSuppliers != null) tvProdNoSuppliers.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void showSmartStockSupplierBottomSheet(
            int addedQty,
            java.util.function.Consumer<com.client.mystore.models.ProductSupplierSummary> onSelected,
            Runnable onCancelled) {
        com.google.android.material.bottomsheet.BottomSheetDialog sheet =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText(String.format(Locale.US, "من هو المورد الذي زودك بهذه الكمية؟ (+%d)", addedQty));
        title.setTextSize(16f);
        title.setTextColor(0xFF0F172A);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        RecyclerView rv = new RecyclerView(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setPadding(0, pad / 2, 0, pad / 2);
        final boolean[] picked = {false};
        com.client.mystore.adapters.EditProductSupplierAdapter adapter =
                new com.client.mystore.adapters.EditProductSupplierAdapter(
                        this, associatedSuppliers, false,
                        new com.client.mystore.adapters.EditProductSupplierAdapter.OnActionListener() {
                            @Override
                            public void onSupplierClicked(com.client.mystore.models.ProductSupplierSummary summary) {
                                picked[0] = true;
                                sheet.dismiss();
                                onSelected.accept(summary);
                            }
                            @Override
                            public void onRemoveClicked(com.client.mystore.models.ProductSupplierSummary summary) {}
                        });
        rv.setAdapter(adapter);
        root.addView(rv);

        sheet.setOnDismissListener(d -> {
            if (!picked[0] && onCancelled != null) {
                onCancelled.run();
            }
        });
        sheet.setContentView(root);
        sheet.show();
    }

    private void toggleSection(LinearLayout sectionBody, ImageView arrowIcon) {
        if (sectionBody.getVisibility() == View.VISIBLE) {
            sectionBody.setVisibility(View.GONE);
            arrowIcon.setImageResource(R.drawable.ic_expand_more);
        } else {
            sectionBody.setVisibility(View.VISIBLE);
            arrowIcon.setImageResource(R.drawable.ic_expand_less);
        }
    }

    private void expandSection(LinearLayout sectionBody, ImageView arrowIcon) {
        sectionBody.setVisibility(View.VISIBLE);
        arrowIcon.setImageResource(R.drawable.ic_expand_less);
    }

    private void loadExistingProductData() {
        existingProduct = databaseHelper.getProductById(editProductId);
        if (existingProduct == null) {
            Toast.makeText(this, "المنتج غير موجود", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvScreenTitle.setText(R.string.edit_product);
        btnSaveProduct.setText(R.string.update_product);

        etProductName.setText(existingProduct.getName());
        if (existingProduct.hasPurchasePrice()) {
            etPurchasePrice.setText(String.format(Locale.US, "%.2f", existingProduct.getPurchasePrice()));
        } else {
            etPurchasePrice.setText("");
        }
        if (existingProduct.hasSellingPrice()) {
            etSellingPrice.setText(String.format(Locale.US, "%.2f", existingProduct.getSellingPrice()));
        } else {
            etSellingPrice.setText("");
        }
        if (actvProductCurrency != null && existingProduct.getCurrency() != null) {
            actvProductCurrency.setText(existingProduct.getCurrency(), false);
        }

        if (etProductDescription != null && existingProduct.getDescription() != null) {
            etProductDescription.setText(existingProduct.getDescription());
        }

        if (existingProduct.getColor() != null) {
            etColor.setText(existingProduct.getColor());
        }

        String size = existingProduct.getSize();
        if (size != null && !size.trim().isEmpty()) {
            int sizeIndex = Arrays.asList(standardSizes).indexOf(size);
            if (sizeIndex >= 0) {
                spinnerSize.setSelection(sizeIndex);
            } else {
                spinnerSize.setSelection(standardSizes.length - 1);
                tilCustomSize.setVisibility(View.VISIBLE);
                etCustomSize.setText(size);
            }
        }

        for (int i = 0; i < categoryList.size(); i++) {
            if (categoryList.get(i).getId() == existingProduct.getCategoryId()) {
                spinnerCategory.setSelection(i);
                break;
            }
        }

        // Dimensions
        boolean hasDimensions = false;
        if (existingProduct.hasLength()) {
            etLength.setText(String.valueOf(existingProduct.getLengthValue()));
            selectSpinnerItem(spinnerLengthUnit, existingProduct.getLengthUnit());
            hasDimensions = true;
        }
        if (existingProduct.hasWidth()) {
            etWidth.setText(String.valueOf(existingProduct.getWidthValue()));
            selectSpinnerItem(spinnerWidthUnit, existingProduct.getWidthUnit());
            hasDimensions = true;
        }
        if (existingProduct.hasHeight()) {
            etHeight.setText(String.valueOf(existingProduct.getHeightValue()));
            selectSpinnerItem(spinnerHeightUnit, existingProduct.getHeightUnit());
            hasDimensions = true;
        }
        if (hasDimensions) {
            expandSection(bodySectionDimensions, ivArrowDimensions);
        }

        // Weight & Volume
        boolean hasWeightVolume = false;
        if (existingProduct.hasWeight()) {
            etWeight.setText(String.valueOf(existingProduct.getWeightValue()));
            selectSpinnerItem(spinnerWeightUnit, existingProduct.getWeightUnit());
            hasWeightVolume = true;
        }
        if (existingProduct.hasVolume()) {
            etVolume.setText(String.valueOf(existingProduct.getVolumeValue()));
            selectSpinnerItem(spinnerVolumeUnit, existingProduct.getVolumeUnit());
            hasWeightVolume = true;
        }
        if (hasWeightVolume) {
            expandSection(bodySectionWeight, ivArrowWeight);
        }

        // Existing multiple images
        List<ProductImage> existingImages = databaseHelper.getImagesForProduct(editProductId);
        imageEntries.clear();
        removedFilePaths.clear();
        if (existingImages != null && !existingImages.isEmpty()) {
            for (ProductImage pi : existingImages) {
                imageEntries.add(new SelectedImagesAdapter.ImageEntry(pi.getId(), pi.getImagePath(), pi.isPrimary()));
            }
        } else if (existingProduct.getImagePath() != null && !existingProduct.getImagePath().isEmpty()) {
            imageEntries.add(new SelectedImagesAdapter.ImageEntry(-1, existingProduct.getImagePath(), true));
        }
        updateImagesUI();

        // Extended v7 fields
        if (etBarcode != null) etBarcode.setText(existingProduct.getBarcode());
        if (etStockQuantity != null) etStockQuantity.setText(String.valueOf(existingProduct.getStockQuantity()));
        if (etMinStockAlert != null) etMinStockAlert.setText(String.valueOf(existingProduct.getMinStockAlert()));
        associatedSuppliers.clear();
        List<com.client.mystore.models.ProductSupplierSummary> loadedSups =
                purchaseDao.getSupplierSummariesForProduct(existingProduct.getId());
        if (loadedSups != null && !loadedSups.isEmpty()) {
            associatedSuppliers.addAll(loadedSups);
        } else if (existingProduct.getSupplierId() != null && existingProduct.getSupplierId() > 0) {
            Supplier sup = new SupplierDao(this).getSupplierById(existingProduct.getSupplierId());
            if (sup != null) addSupplierToProduct(sup);
        }
        refreshAssociatedSuppliersUI();
        if (etSku != null) etSku.setText(existingProduct.getSku());
        if (etBrand != null) etBrand.setText(existingProduct.getBrand());
        if (spinnerUnit != null && !existingProduct.getUnit().isEmpty()) {
            selectSpinnerItem(spinnerUnit, existingProduct.getUnit());
        }
        if (etWholesalePrice != null && existingProduct.getWholesalePrice() > 0) {
            etWholesalePrice.setText(String.format(Locale.US, "%.2f", existingProduct.getWholesalePrice()));
        }
        if (etInstallmentPrice != null && existingProduct.getInstallmentPrice() > 0) {
            etInstallmentPrice.setText(String.format(Locale.US, "%.2f", existingProduct.getInstallmentPrice()));
        }
        if (etMinSellPrice != null && existingProduct.getMinSellPrice() > 0) {
            etMinSellPrice.setText(String.format(Locale.US, "%.2f", existingProduct.getMinSellPrice()));
        }
        if (etDefaultDiscount != null && existingProduct.getDefaultDiscount() > 0) {
            etDefaultDiscount.setText(String.format(Locale.US, "%.1f", existingProduct.getDefaultDiscount()));
        }
        if (etStorageLocation != null) etStorageLocation.setText(existingProduct.getStorageLocation());
        if (etExpiryDate != null) etExpiryDate.setText(existingProduct.getExpiryDate());
        if (etLotNumber != null) etLotNumber.setText(existingProduct.getLotNumber());
        if (etOriginCountry != null) etOriginCountry.setText(existingProduct.getOriginCountry());
        if (etMaterial != null) etMaterial.setText(existingProduct.getMaterial());
        if (cbAvailableInPos != null) cbAvailableInPos.setChecked(existingProduct.isAvailableInPos());
        if (cbReturnable != null) cbReturnable.setChecked(existingProduct.isReturnable());
        if (cbExpiryAlert != null) cbExpiryAlert.setChecked(existingProduct.isExpiryAlertEnabled());
        updateLiveProfitBadge();
    }

    private void selectSpinnerItem(Spinner spinner, String value) {
        if (value == null) return;
        for (int i = 0; i < spinner.getCount(); i++) {
            if (value.equals(spinner.getItemAtPosition(i).toString())) {
                spinner.setSelection(i);
                break;
            }
        }
    }

    private void handleSaveProduct() {
        if (isSaving) {
            return;
        }

        String name = etProductName.getText().toString().trim();
        String purchaseStr = etPurchasePrice.getText().toString().trim();
        String sellingStr = etSellingPrice.getText().toString().trim();
        String color = etColor.getText().toString().trim();

        String size = "";
        String selectedSize = (String) spinnerSize.getSelectedItem();
        if ("مخصص".equals(selectedSize)) {
            size = etCustomSize.getText().toString().trim();
        } else if (spinnerSize.getSelectedItemPosition() > 0) {
            size = selectedSize;
        }

        boolean isValid = true;

        if (name.isEmpty()) {
            tilProductName.setError(getString(R.string.error_name_empty));
            isValid = false;
        } else {
            tilProductName.setError(null);
        }

        BigDecimal purchaseDec = null;
        if (!purchaseStr.isEmpty()) {
            purchaseDec = parseDecimalStrict(purchaseStr);
            if (purchaseDec == null || purchaseDec.compareTo(BigDecimal.ZERO) < 0) {
                tilPurchasePrice.setError(getString(R.string.error_invalid_purchase_price));
                isValid = false;
            } else {
                tilPurchasePrice.setError(null);
            }
        } else {
            purchaseDec = BigDecimal.ZERO;
            tilPurchasePrice.setError(null);
        }

        BigDecimal sellingDec = parseDecimalStrict(sellingStr);
        if (sellingDec == null || sellingDec.compareTo(BigDecimal.ZERO) <= 0) {
            tilSellingPrice.setError(getString(R.string.error_invalid_selling_price));
            isValid = false;
        } else if (purchaseDec != null && purchaseDec.compareTo(BigDecimal.ZERO) >= 0
                && sellingDec.compareTo(purchaseDec) < 0) {
            tilSellingPrice.setError(getString(R.string.error_selling_below_purchase));
            isValid = false;
        } else {
            tilSellingPrice.setError(null);
        }

        double purchasePrice = purchaseDec != null ? purchaseDec.doubleValue() : 0.0;
        double sellingPrice = sellingDec != null ? sellingDec.doubleValue() : 0.0;

        int stockQty = 0;
        if (etStockQuantity != null) {
            String stockStr = etStockQuantity.getText().toString().trim();
            if (!stockStr.isEmpty()) {
                try {
                    stockQty = Integer.parseInt(stockStr);
                    if (stockQty < 0) {
                        if (tilStockQuantity != null) tilStockQuantity.setError(getString(R.string.error_invalid_stock));
                        isValid = false;
                    } else if (tilStockQuantity != null) {
                        tilStockQuantity.setError(null);
                    }
                } catch (NumberFormatException e) {
                    if (tilStockQuantity != null) tilStockQuantity.setError(getString(R.string.error_invalid_stock));
                    isValid = false;
                }
            }
        }

        if (categoryList == null || categoryList.isEmpty() || spinnerCategory.getSelectedItem() == null) {
            Toast.makeText(this, R.string.error_select_category, Toast.LENGTH_SHORT).show();
            isValid = false;
        }

        if (!isValid) {
            android.view.View firstErr = tilProductName.getError() != null ? tilProductName
                    : (tilPurchasePrice.getError() != null ? tilPurchasePrice
                    : (tilSellingPrice.getError() != null ? tilSellingPrice : tilStockQuantity));
            if (firstErr != null) {
                android.widget.ScrollView sc = findViewById(R.id.scroll_form_container);
                if (sc != null) {
                    sc.smoothScrollTo(0, Math.max(0, firstErr.getTop() - 32));
                }
                firstErr.requestFocus();
            }
            return;
        }

        final int finalStockQty = stockQty;
        final int finalMinStockAlert = (int) Math.max(0, parseDoubleOrZero(etMinStockAlert != null ? etMinStockAlert.getText().toString() : "0"));
        final String finalBarcode = etBarcode != null ? etBarcode.getText().toString().trim() : "";
        final String finalSku = etSku != null ? etSku.getText().toString().trim() : "";
        final String finalBrand = etBrand != null ? etBrand.getText().toString().trim() : "";
        final String finalUnit = (spinnerUnit != null && spinnerUnit.getSelectedItem() != null)
                ? spinnerUnit.getSelectedItem().toString() : "قطعة";
        final double finalWholesalePrice = parseDoubleOrZero(etWholesalePrice != null ? etWholesalePrice.getText().toString() : "");
        final double finalInstallmentPrice = parseDoubleOrZero(etInstallmentPrice != null ? etInstallmentPrice.getText().toString() : "");
        final double finalMinSellPrice = parseDoubleOrZero(etMinSellPrice != null ? etMinSellPrice.getText().toString() : "");
        final double finalDefaultDiscount = parseDoubleOrZero(etDefaultDiscount != null ? etDefaultDiscount.getText().toString() : "");
        final String finalStorageLocation = etStorageLocation != null ? etStorageLocation.getText().toString().trim() : "";
        final String finalExpiryDate = etExpiryDate != null ? etExpiryDate.getText().toString().trim() : "";
        final String finalLotNumber = etLotNumber != null ? etLotNumber.getText().toString().trim() : "";
        final String finalOriginCountry = etOriginCountry != null ? etOriginCountry.getText().toString().trim() : "";
        final String finalMaterial = etMaterial != null ? etMaterial.getText().toString().trim() : "";
        final boolean finalAvailableInPos = cbAvailableInPos == null || cbAvailableInPos.isChecked();
        final boolean finalReturnable = cbReturnable == null || cbReturnable.isChecked();
        final boolean finalExpiryAlert = cbExpiryAlert != null && cbExpiryAlert.isChecked();

        isSaving = true;
        if (btnSaveProduct != null) {
            btnSaveProduct.setEnabled(false);
        }

        final double finalPurchasePrice = purchasePrice;
        final double finalSellingPrice = sellingPrice;
        final String finalCurrency = (actvProductCurrency != null && !actvProductCurrency.getText().toString().trim().isEmpty())
                ? actvProductCurrency.getText().toString().trim() : "درهم";
        final String finalSize = size;
        final String finalDescription = (etProductDescription != null && etProductDescription.getText() != null)
                ? etProductDescription.getText().toString().trim() : "";

        Category selectedCategory = (Category) spinnerCategory.getSelectedItem();
        long categoryId = selectedCategory.getId();

        // Optional measurements
        double lengthVal = parseDoubleOrZero(etLength.getText().toString());
        String lengthUnit = lengthVal > 0 ? (String) spinnerLengthUnit.getSelectedItem() : null;

        double widthVal = parseDoubleOrZero(etWidth.getText().toString());
        String widthUnit = widthVal > 0 ? (String) spinnerWidthUnit.getSelectedItem() : null;

        double heightVal = parseDoubleOrZero(etHeight.getText().toString());
        String heightUnit = heightVal > 0 ? (String) spinnerHeightUnit.getSelectedItem() : null;

        double weightVal = parseDoubleOrZero(etWeight.getText().toString());
        String weightUnit = weightVal > 0 ? (String) spinnerWeightUnit.getSelectedItem() : null;

        double volumeVal = parseDoubleOrZero(etVolume.getText().toString());
        String volumeUnit = volumeVal > 0 ? (String) spinnerVolumeUnit.getSelectedItem() : null;

        // Check if there are newly picked images to process
        boolean hasNewUris = false;
        for (SelectedImagesAdapter.ImageEntry entry : imageEntries) {
            if (entry.uri != null) {
                hasNewUris = true;
                break;
            }
        }

        final boolean finalHasNewUris = hasNewUris;
        ProgressDialog progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("جاري معالجة الصور وعزل الخلفية…");
        progressDialog.setCancelable(false);
        if (finalHasNewUris) {
            progressDialog.show();
        }

        final List<SelectedImagesAdapter.ImageEntry> entriesSnapshot = new ArrayList<>(imageEntries);

        ExecutorService executor = com.client.mystore.utils.concurrent.AppExecutors.getInstance().dbWrite();
        Handler mainHandler = new Handler(Looper.getMainLooper());

        executor.execute(() -> {
            List<ProductImage> finalImages = new ArrayList<>();
            java.util.Set<String> seenPaths = new java.util.HashSet<>();
            String primaryPath = null;
            String imageError = null;

            for (SelectedImagesAdapter.ImageEntry entry : entriesSnapshot) {
                String savedPath = null;
                if (entry.uri != null) {
                    ImageUtils.ProcessedImageResult res = ImageUtils.processAndSaveProductImage(AddProductActivity.this, entry.uri, true);
                    if (res.success) {
                        savedPath = res.processedPath;
                    } else if (imageError == null) {
                        imageError = res.statusMessage != null ? res.statusMessage : "فشل حفظ الصورة المختارة";
                    }
                } else if (entry.localPath != null) {
                    savedPath = entry.localPath;
                }

                if (savedPath != null && !savedPath.trim().isEmpty() && seenPaths.add(savedPath.trim())) {
                    ProductImage pi = new ProductImage(entry.imageId > 0 ? entry.imageId : 0, savedPath.trim(), entry.isPrimary);
                    finalImages.add(pi);
                    if (entry.isPrimary || primaryPath == null) {
                        primaryPath = savedPath.trim();
                    }
                }
            }

            final String finalPrimaryPath = primaryPath;
            final String finalImageError = imageError;

            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (finalHasNewUris && progressDialog.isShowing()) {
                    progressDialog.dismiss();
                }
                if (finalImageError != null) {
                    isSaving = false;
                    if (btnSaveProduct != null) btnSaveProduct.setEnabled(true);
                    Toast.makeText(AddProductActivity.this, finalImageError, Toast.LENGTH_LONG).show();
                    return;
                }

                if (editProductId != -1 && existingProduct != null) {
                    existingProduct.setName(name);
                    existingProduct.setPurchasePrice(finalPurchasePrice);
                    existingProduct.setSellingPrice(finalSellingPrice);
                    existingProduct.setCurrency(finalCurrency);
                    existingProduct.setColor(color);
                    existingProduct.setSize(finalSize);
                    existingProduct.setDescription(finalDescription);
                    existingProduct.setCategoryId(categoryId);
                    existingProduct.setImagePath(finalPrimaryPath);
                    existingProduct.setImages(finalImages);

                    existingProduct.setLengthValue(lengthVal);
                    existingProduct.setLengthUnit(lengthUnit);
                    existingProduct.setWidthValue(widthVal);
                    existingProduct.setWidthUnit(widthUnit);
                    existingProduct.setHeightValue(heightVal);
                    existingProduct.setHeightUnit(heightUnit);
                    existingProduct.setWeightValue(weightVal);
                    existingProduct.setWeightUnit(weightUnit);
                    existingProduct.setVolumeValue(volumeVal);
                    existingProduct.setVolumeUnit(volumeUnit);

                    int previousStock = existingProduct.getStockQuantity();
                    int stockDelta = finalStockQty - previousStock;

                    existingProduct.setBarcode(finalBarcode);
                    existingProduct.setSku(finalSku);
                    existingProduct.setBrand(finalBrand);
                    existingProduct.setUnit(finalUnit);
                    // Preserve previousStock during updateProduct so stock additions/subtractions
                    // go through atomic batch attribution / adjustment below without double counting
                    existingProduct.setStockQuantity(previousStock);
                    existingProduct.setMinStockAlert(finalMinStockAlert);
                    existingProduct.setSupplierId(associatedSuppliers.isEmpty()
                            ? existingProduct.getSupplierId()
                            : Long.valueOf(associatedSuppliers.get(0).getSupplierId()));
                    existingProduct.setWholesalePrice(finalWholesalePrice);
                    existingProduct.setInstallmentPrice(finalInstallmentPrice);
                    existingProduct.setMinSellPrice(finalMinSellPrice);
                    existingProduct.setTvaRate(0.0);
                    existingProduct.setDefaultDiscount(finalDefaultDiscount);
                    existingProduct.setStorageLocation(finalStorageLocation);
                    existingProduct.setExpiryDate(finalExpiryDate);
                    existingProduct.setLotNumber(finalLotNumber);
                    existingProduct.setOriginCountry(finalOriginCountry);
                    existingProduct.setMaterial(finalMaterial);
                    existingProduct.setAvailableInPos(finalAvailableInPos);
                    existingProduct.setReturnable(finalReturnable);
                    existingProduct.setExpiryAlertEnabled(finalExpiryAlert);

                    Runnable completeUpdate = () -> {
                        boolean success = databaseHelper.updateProduct(existingProduct);
                        if (success) {
                            for (String path : removedFilePaths) {
                                boolean inUse = false;
                                for (ProductImage pi : finalImages) {
                                    if (path.equals(pi.getImagePath())) {
                                        inUse = true;
                                        break;
                                    }
                                }
                                if (!inUse) {
                                    try {
                                        java.io.File f = new java.io.File(path);
                                        if (f.exists()) f.delete();
                                    } catch (Exception ignored) {}
                                }
                            }
                            BackupManager.onProductEdited(AddProductActivity.this);
                            Toast.makeText(AddProductActivity.this, R.string.success_product_updated, Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        } else {
                            isSaving = false;
                            if (btnSaveProduct != null) btnSaveProduct.setEnabled(true);
                            Toast.makeText(AddProductActivity.this, "فشل تحديث المنتج", Toast.LENGTH_SHORT).show();
                        }
                    };

                    if (stockDelta > 0) {
                        if (associatedSuppliers.isEmpty()) {
                            // CASE A: No suppliers -> supplier is optional; allow manual stock addition
                            // without forcing supplier selection or creating a fake supplier batch
                            databaseHelper.adjustStock(
                                    editProductId,
                                    stockDelta,
                                    StockMovement.REASON_GOODS_RECEIVED,
                                    0,
                                    "إضافة مخزون يدوية (بدون مورّد)");
                            existingProduct.setStockQuantity(finalStockQty);
                            completeUpdate.run();
                        } else if (associatedSuppliers.size() == 1) {
                            // CASE B: Exactly one supplier -> assign automatically without dialog
                            long onlySupId = associatedSuppliers.get(0).getSupplierId();
                            purchaseDao.recordStockPurchase(onlySupId, editProductId,
                                    stockDelta, finalPurchasePrice, 0.0,
                                    com.client.mystore.models.SupplierTransaction.METHOD_CASH,
                                    "إضافة مخزون من تعديل المنتج");
                            completeUpdate.run();
                        } else {
                            // CASE C: 2+ suppliers -> ask which supplier provided this new stock
                            showSmartStockSupplierBottomSheet(stockDelta, summary -> {
                                purchaseDao.recordStockPurchase(summary.getSupplierId(), editProductId,
                                        stockDelta, finalPurchasePrice, 0.0,
                                        com.client.mystore.models.SupplierTransaction.METHOD_CASH,
                                        "إضافة مخزون من تعديل المنتج");
                                completeUpdate.run();
                            }, () -> {
                                isSaving = false;
                                if (btnSaveProduct != null) btnSaveProduct.setEnabled(true);
                            });
                            return;
                        }
                    } else if (stockDelta < 0) {
                        purchaseDao.subtractStockAdjustment(editProductId, -stockDelta, "خصم يدوي من تعديل المنتج");
                        completeUpdate.run();
                    } else {
                        completeUpdate.run();
                    }
                } else {
                    Product newProduct = new Product(
                            0,
                            name,
                            finalPurchasePrice,
                            finalSellingPrice,
                            color,
                            finalSize,
                            finalPrimaryPath,
                            categoryId,
                            selectedCategory.getName()
                    );
                    newProduct.setCurrency(finalCurrency);
                    newProduct.setDescription(finalDescription);

                    newProduct.setImages(finalImages);
                    newProduct.setLengthValue(lengthVal);
                    newProduct.setLengthUnit(lengthUnit);
                    newProduct.setWidthValue(widthVal);
                    newProduct.setWidthUnit(widthUnit);
                    newProduct.setHeightValue(heightVal);
                    newProduct.setHeightUnit(heightUnit);
                    newProduct.setWeightValue(weightVal);
                    newProduct.setWeightUnit(weightUnit);
                    newProduct.setVolumeValue(volumeVal);
                    newProduct.setVolumeUnit(volumeUnit);

                    newProduct.setBarcode(finalBarcode);
                    newProduct.setSku(finalSku);
                    newProduct.setBrand(finalBrand);
                    newProduct.setUnit(finalUnit);
                    newProduct.setStockQuantity(finalStockQty);
                    newProduct.setMinStockAlert(finalMinStockAlert);
                    newProduct.setSupplierId(associatedSuppliers.isEmpty()
                            ? null
                            : associatedSuppliers.get(0).getSupplierId());
                    newProduct.setWholesalePrice(finalWholesalePrice);
                    newProduct.setInstallmentPrice(finalInstallmentPrice);
                    newProduct.setMinSellPrice(finalMinSellPrice);
                    newProduct.setTvaRate(0.0);
                    newProduct.setDefaultDiscount(finalDefaultDiscount);
                    newProduct.setStorageLocation(finalStorageLocation);
                    newProduct.setExpiryDate(finalExpiryDate);
                    newProduct.setLotNumber(finalLotNumber);
                    newProduct.setOriginCountry(finalOriginCountry);
                    newProduct.setMaterial(finalMaterial);
                    newProduct.setAvailableInPos(finalAvailableInPos);
                    newProduct.setReturnable(finalReturnable);
                    newProduct.setExpiryAlertEnabled(finalExpiryAlert);

                    long insertedId = databaseHelper.insertProduct(newProduct);
                    if (insertedId != -1) {
                        for (com.client.mystore.models.ProductSupplierSummary s : associatedSuppliers) {
                            purchaseDao.linkProductSupplier(insertedId, s.getSupplierId());
                        }
                        BackupManager.onProductAdded(AddProductActivity.this);
                        Toast.makeText(AddProductActivity.this, R.string.success_product_saved, Toast.LENGTH_SHORT).show();
                        Intent resultData = new Intent();
                        resultData.putExtra(EXTRA_PRODUCT_ID, insertedId);
                        setResult(RESULT_OK, resultData);
                        finish();
                    } else {
                        isSaving = false;
                        if (btnSaveProduct != null) btnSaveProduct.setEnabled(true);
                        Toast.makeText(AddProductActivity.this, "فشل حفظ المنتج", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });
    }

    private BigDecimal parseDecimalStrict(String str) {
        if (str == null) return null;
        String trimmed = str.trim().replace(',', '.');
        if (trimmed.isEmpty()) return null;
        try {
            return new BigDecimal(trimmed);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private double parseDoubleOrZero(String str) {
        BigDecimal bd = parseDecimalStrict(str);
        return bd != null ? bd.doubleValue() : 0.0;
    }

    private boolean hasUnsavedChanges() {
        String name = etProductName != null ? etProductName.getText().toString().trim() : "";
        String sell = etSellingPrice != null ? etSellingPrice.getText().toString().trim() : "";
        String buy = etPurchasePrice != null ? etPurchasePrice.getText().toString().trim() : "";
        String desc = etProductDescription != null ? etProductDescription.getText().toString().trim() : "";
        if (existingProduct == null) {
            return !name.isEmpty() || !sell.isEmpty() || !buy.isEmpty() || !desc.isEmpty();
        }
        if (!name.equals(existingProduct.getName() != null ? existingProduct.getName().trim() : "")) return true;
        return !desc.equals(existingProduct.getDescription() != null ? existingProduct.getDescription().trim() : "");
    }

    private void attemptExit() {
        if (!hasUnsavedChanges()) {
            finish();
            return;
        }
        com.client.mystore.utils.ConfirmationDialogHelper.showUnsavedChanges(this, this::finish);
    }
}
