package com.client.mystore;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.client.mystore.adapters.TaxInvoiceItemAdapter;
import com.client.mystore.adapters.TaxProductSuggestionAdapter;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.TaxInvoiceDao;
import com.client.mystore.dialogs.CreateCustomerBottomSheet;
import com.client.mystore.dialogs.PaperConfigBottomSheet;
import com.client.mystore.dialogs.TaxCustomerPickerBottomSheet;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.Product;
import com.client.mystore.models.TaxCustomer;
import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceItem;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.utils.ConfirmationDialogHelper;
import com.client.mystore.utils.PaymentStatusHelper;
import com.client.mystore.utils.PaymentStatusUiHelper;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.utils.TaxInvoiceCalculator;
import com.client.mystore.utils.TaxInvoiceDocumentGenerator;
import com.client.mystore.utils.editor.InvoiceCanvasRenderer;
import com.client.mystore.utils.editor.InvoiceEditorExporter;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Complete Tax Invoice Creation workflow (Facture avec TVA).
 * Uses a mobile-first ViewPager2 switching between Form (View A) and FACTURE Preview (View B).
 */
public class CreateTaxInvoiceActivity extends BaseActivity {

    private DatabaseHelper dbHelper;
    private TaxInvoiceDao taxInvoiceDao;
    private StoreProfileManager profileManager;
    private PaperConfig paperConfig;

    private final TaxInvoice invoice = new TaxInvoice();
    private TaxInvoiceStoreProfile storeProfile;
    private boolean isSaved = false;
    private boolean isSaving = false;
    private boolean isUpdatingAmountPaid = false;

    // Shell views
    private ViewPager2 viewPager;
    private TextView tabForm, tabPreview;
    private MaterialButton btnHeaderPreview, btnSave;

    // Form views (Page 0)
    private ImageView ivStoreLogo;
    private TextView tvStoreName, tvStoreSub;
    private EditText etNumber, etDate, etPaymentMethod, etOrderRef, etDeliveryDate;
    private EditText etCustName, etCustPhone, etCustAddress, etCustEmail;
    private EditText etProductSearch;
    private View btnClearSearch;
    private RecyclerView rvSuggestions, rvItems;
    private TextView tvItemsTitle, tvItemsEmpty;
    private EditText etInvDiscount, etAmountPaid, etPaymentStatus, etPaymentDate, etDueDate, etPaymentRef;
    private View cardSelectedCustomer, llTaxPayRemainingCol;
    private TextView tvSelectedCustName, tvSelectedCustMeta;
    private TextView tvTaxPayTotal, tvTaxPayPaid, tvTaxPayRemaining;
    private MaterialButton btnTaxPillPaid, btnTaxPillPartial, btnTaxPillUnpaid;
    private MaterialButton btnDiscDh, btnDiscPct;
    private SwitchMaterial swBankOnTransfer;
    private LinearLayout containerSummary, containerStoreToggles;

    // Preview views (Page 1)
    private TextView tvPreviewPaperInfo;
    private LinearLayout containerPreviewPages;

    private final List<Product> suggestions = new ArrayList<>();
    private TaxProductSuggestionAdapter suggestionAdapter;
    private TaxInvoiceItemAdapter itemAdapter;

    private final ActivityResultLauncher<Intent> designEditorLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String tplJson = result.getData().getStringExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_JSON);
                    if (tplJson != null && !tplJson.trim().isEmpty()) {
                        invoice.setTemplateJsonSnapshot(tplJson);
                        if (viewPager != null && viewPager.getCurrentItem() == 1) {
                            renderPreview();
                        }
                    }
                }
            });

    private final ActivityResultLauncher<Intent> storeProfileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (storeProfile != null) {
                    storeProfile.refreshSnapshotFrom(profileManager);
                    bindStoreHeaderCard();
                    buildStoreFieldToggles();
                    if (viewPager != null && viewPager.getCurrentItem() == 1) {
                        renderPreview();
                    }
                }
            });

    private final ActivityResultLauncher<Intent> barcodeLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String barcode = result.getData().getStringExtra(BarcodeScannerActivity.EXTRA_SCANNED_BARCODE);
                    if (barcode != null && !barcode.trim().isEmpty()) {
                        Product found = dbHelper.getProductByBarcode(barcode.trim());
                        if (found != null) {
                            addOrIncrementProduct(found);
                        } else {
                            Toast.makeText(this, R.string.tax_form_err_barcode_not_found, Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_create_tax_invoice);

        dbHelper = new DatabaseHelper(this);
        taxInvoiceDao = new TaxInvoiceDao(this);
        profileManager = StoreProfileManager.getInstance(this);
        paperConfig = PaperConfig.load(this);
        storeProfile = TaxInvoiceStoreProfile.fromStoreProfile(profileManager, true);

        initDefaults();
        if (savedInstanceState != null) {
            currentFormStep = savedInstanceState.getInt("current_form_step", 1);
        }
        initShellViews();
        initViewPager();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("current_form_step", currentFormStep);
    }

    private int currentFormStep = 1;
    private View layoutStep1, layoutStep2, layoutStep3, scrollForm;
    private TextView tvStep1Badge, tvStep2Badge, tvStep3Badge;
    private TextView tvStep1Label, tvStep2Label, tvStep3Label;
    private View lineStep12, lineStep23;
    private com.google.android.material.button.MaterialButton btnPrevStep, btnNextStep;

    private boolean hasUnsavedChanges() {
        if (isSaved) return false;
        if (invoice != null && !invoice.getItems().isEmpty()) return true;
        if (etCustName != null && !etCustName.getText().toString().trim().isEmpty()) return true;
        if (etCustPhone != null && !etCustPhone.getText().toString().trim().isEmpty()) return true;
        if (etCustAddress != null && !etCustAddress.getText().toString().trim().isEmpty()) return true;
        if (etCustEmail != null && !etCustEmail.getText().toString().trim().isEmpty()) return true;
        return etOrderRef != null && !etOrderRef.getText().toString().trim().isEmpty();
    }

    private void attemptExit() {
        if (!hasUnsavedChanges()) {
            finish();
            return;
        }
        ConfirmationDialogHelper.showUnsavedChanges(this, this::finish);
    }

    private void initDefaults() {
        String today = new SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Calendar.getInstance().getTime());
        invoice.setInvoiceNumber(profileManager.peekNextTaxInvoiceNumber());
        invoice.setInvoiceDate(today);
        invoice.setInvoiceDateMillis(System.currentTimeMillis());
        invoice.setPaymentMethod("Virement");
        invoice.setPaymentStatus(TaxInvoice.STATUS_PAID);
        invoice.setIncludeBankOnTransfer(true);

        com.client.mystore.models.InvoiceTemplate defTpl =
                new com.client.mystore.database.TemplateDao(this).getDefaultTemplate();
        if (defTpl != null && defTpl.getEditorVersion() >= 1
                && defTpl.getBlocksJson() != null && !defTpl.getBlocksJson().trim().isEmpty()) {
            invoice.setTemplateJsonSnapshot(defTpl.getBlocksJson());
        }
    }

    private void initShellViews() {
        findViewById(R.id.btn_back).setOnClickListener(v -> attemptExit());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                attemptExit();
            }
        });
        tabForm = findViewById(R.id.tab_tax_form);
        tabPreview = findViewById(R.id.tab_tax_preview);
        btnHeaderPreview = findViewById(R.id.btn_header_preview);
        viewPager = findViewById(R.id.vp_tax_invoice);
        btnSave = findViewById(R.id.btn_tax_save);
        btnPrevStep = findViewById(R.id.btn_tax_prev);
        btnNextStep = findViewById(R.id.btn_tax_next);

        if (btnPrevStep != null) {
            btnPrevStep.setOnClickListener(v -> {
                if (currentFormStep > 1) showFormStep(currentFormStep - 1);
            });
        }
        if (btnNextStep != null) {
            btnNextStep.setOnClickListener(v -> {
                if (validateCurrentStep()) {
                    showFormStep(currentFormStep + 1);
                }
            });
        }

        tabForm.setOnClickListener(v -> viewPager.setCurrentItem(0, true));
        tabPreview.setOnClickListener(v -> viewPager.setCurrentItem(1, true));
        btnHeaderPreview.setOnClickListener(v -> {
            int next = viewPager.getCurrentItem() == 0 ? 1 : 0;
            viewPager.setCurrentItem(next, true);
        });

        btnSave.setOnClickListener(v -> saveTaxInvoice());
        findViewById(R.id.btn_tax_print).setOnClickListener(v -> {
            syncFormToModel();
            InvoiceDocument customDoc = getCustomEditorDocument();
            if (customDoc != null) {
                InvoiceEditorExporter.printDocument(this, customDoc, invoice, storeProfile, paperConfig);
            } else {
                TaxInvoiceDocumentGenerator.printInvoice(this, invoice, paperConfig);
            }
        });
        findViewById(R.id.btn_tax_pdf).setOnClickListener(v -> exportPdf());
        findViewById(R.id.btn_tax_image).setOnClickListener(v -> exportImage());
        findViewById(R.id.btn_tax_share).setOnClickListener(v -> showShareChooser());
    }

    private void initViewPager() {
        View formView = LayoutInflater.from(this).inflate(R.layout.view_tax_invoice_form, null, false);
        com.client.mystore.utils.FormInputDecorator.applyToRoot(formView);
        View previewView = LayoutInflater.from(this).inflate(R.layout.view_tax_invoice_preview, null, false);

        bindFormViews(formView);
        bindPreviewViews(previewView);

        viewPager.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull
            @Override
            public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                View page = viewType == 0 ? formView : previewView;
                page.setLayoutParams(new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                return new RecyclerView.ViewHolder(page) {};
            }

            @Override
            public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            }

            @Override
            public int getItemViewType(int position) {
                return position;
            }

            @Override
            public int getItemCount() {
                return 2;
            }
        });

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateTabIndicator(position);
                if (position == 1) {
                    renderPreview();
                }
            }
        });
        updateTabIndicator(0);
    }

    private void updateTabIndicator(int position) {
        int primary = com.client.mystore.utils.ThemeManager.getThemeColor(
                this, R.attr.themePrimaryText);
        int muted = ContextCompat.getColor(this, R.color.stitch_on_surface_variant);
        boolean isPreview = position == 1;

        tabForm.setBackgroundResource(isPreview ? 0 : R.drawable.bg_drawer_item_active);
        tabForm.setTextColor(isPreview ? muted : primary);
        tabForm.setTypeface(null, isPreview ? Typeface.NORMAL : Typeface.BOLD);

        tabPreview.setBackgroundResource(isPreview ? R.drawable.bg_drawer_item_active : 0);
        tabPreview.setTextColor(isPreview ? primary : muted);
        tabPreview.setTypeface(null, isPreview ? Typeface.BOLD : Typeface.NORMAL);

        btnHeaderPreview.setText(isPreview ? R.string.tax_invoice_info_tab : R.string.tax_invoice_preview_tab);
        updateBottomBarForState(isPreview);
    }

    private void updateBottomBarForState(boolean isPreview) {
        View btnPrint = findViewById(R.id.btn_tax_print);
        View btnPdf = findViewById(R.id.btn_tax_pdf);
        View btnImg = findViewById(R.id.btn_tax_image);
        View btnShare = findViewById(R.id.btn_tax_share);

        if (isPreview) {
            if (btnPrevStep != null) btnPrevStep.setVisibility(View.GONE);
            if (btnNextStep != null) btnNextStep.setVisibility(View.GONE);
            if (btnSave != null) btnSave.setVisibility(View.VISIBLE);
            if (btnPrint != null) btnPrint.setVisibility(View.VISIBLE);
            if (btnPdf != null) btnPdf.setVisibility(View.VISIBLE);
            if (btnImg != null) btnImg.setVisibility(View.VISIBLE);
            if (btnShare != null) btnShare.setVisibility(View.VISIBLE);
            return;
        }

        if (btnPrevStep != null) btnPrevStep.setVisibility(currentFormStep > 1 ? View.VISIBLE : View.GONE);
        if (btnNextStep != null) btnNextStep.setVisibility(currentFormStep < 3 ? View.VISIBLE : View.GONE);
        if (btnSave != null) btnSave.setVisibility(currentFormStep == 3 ? View.VISIBLE : View.GONE);
        int exportVis = currentFormStep == 3 ? View.VISIBLE : View.GONE;
        if (btnPrint != null) btnPrint.setVisibility(exportVis);
        if (btnPdf != null) btnPdf.setVisibility(exportVis);
        if (btnImg != null) btnImg.setVisibility(exportVis);
        if (btnShare != null) btnShare.setVisibility(exportVis);
    }

    private void showFormStep(int step) {
        currentFormStep = Math.max(1, Math.min(3, step));
        if (layoutStep1 != null) layoutStep1.setVisibility(currentFormStep == 1 ? View.VISIBLE : View.GONE);
        if (layoutStep2 != null) layoutStep2.setVisibility(currentFormStep == 2 ? View.VISIBLE : View.GONE);
        if (layoutStep3 != null) layoutStep3.setVisibility(currentFormStep == 3 ? View.VISIBLE : View.GONE);

        int primaryText = com.client.mystore.utils.ThemeManager.getThemeColor(this, R.attr.themePrimaryText);
        int primary = com.client.mystore.utils.ThemeManager.primary(this);
        int muted = ContextCompat.getColor(this, R.color.text_secondary);
        int stroke = ContextCompat.getColor(this, R.color.card_stroke);
        int white = ContextCompat.getColor(this, R.color.white);

        applyStepBadge(tvStep1Badge, tvStep1Label, 1, primaryText, muted, white);
        applyStepBadge(tvStep2Badge, tvStep2Label, 2, primaryText, muted, white);
        applyStepBadge(tvStep3Badge, tvStep3Label, 3, primaryText, muted, white);

        if (lineStep12 != null) lineStep12.setBackgroundColor(currentFormStep >= 2 ? primary : stroke);
        if (lineStep23 != null) lineStep23.setBackgroundColor(currentFormStep >= 3 ? primary : stroke);

        if (currentFormStep == 3) {
            syncFormToModel();
            recalculateAndRefresh();
        }
        if (scrollForm != null) {
            scrollForm.scrollTo(0, 0);
        }
        boolean isPreview = viewPager != null && viewPager.getCurrentItem() == 1;
        updateBottomBarForState(isPreview);
    }

    private void applyStepBadge(TextView badge, TextView label, int stepNum,
                                int activeText, int mutedText, int white) {
        if (badge == null || label == null) return;
        boolean completed = stepNum < currentFormStep;
        boolean active = stepNum == currentFormStep;
        if (completed) {
            badge.setText("✓");
            badge.setBackgroundResource(R.drawable.bg_doc_blue_pill_solid);
            badge.setTextColor(white);
            label.setTextColor(activeText);
            label.setTypeface(null, Typeface.BOLD);
        } else if (active) {
            badge.setText(String.valueOf(stepNum));
            badge.setBackgroundResource(R.drawable.bg_doc_blue_pill_solid);
            badge.setTextColor(white);
            label.setTextColor(activeText);
            label.setTypeface(null, Typeface.BOLD);
        } else {
            badge.setText(String.valueOf(stepNum));
            badge.setBackgroundResource(R.drawable.bg_status_pill_neutral);
            badge.setTextColor(mutedText);
            label.setTextColor(mutedText);
            label.setTypeface(null, Typeface.NORMAL);
        }
    }

    private boolean validateCurrentStep() {
        syncFormToModel();
        if (currentFormStep == 1) {
            if (invoice.getInvoiceNumber().isEmpty()) {
                Toast.makeText(this, R.string.tax_form_err_invoice_num_required, Toast.LENGTH_SHORT).show();
                return false;
            }
            if (!isSaved && taxInvoiceDao.isInvoiceNumberExists(invoice.getInvoiceNumber())) {
                Toast.makeText(this, R.string.tax_form_err_invoice_num_exists, Toast.LENGTH_SHORT).show();
                return false;
            }
            if (invoice.getCustomerName().trim().isEmpty()) {
                Toast.makeText(this, R.string.tax_step_err_customer_required, Toast.LENGTH_SHORT).show();
                return false;
            }
            return true;
        } else if (currentFormStep == 2) {
            if (invoice.getItems().isEmpty()) {
                Toast.makeText(this, R.string.tax_form_err_empty_lines, Toast.LENGTH_SHORT).show();
                return false;
            }
            for (TaxInvoiceItem item : invoice.getItems()) {
                if (item.getDesignation().isEmpty()) {
                    Toast.makeText(this, R.string.tax_form_err_line_name_required, Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
            return true;
        } else if (currentFormStep == 3) {
            return validatePaymentInput();
        }
        return true;
    }

    private boolean validatePaymentInput() {
        String st = invoice.getPaymentStatus();
        if (TaxInvoice.STATUS_PARTIAL.equals(st)) {
            String raw = etAmountPaid != null && etAmountPaid.getText() != null
                    ? etAmountPaid.getText().toString().trim() : "";
            if (raw.isEmpty()) {
                if (etAmountPaid != null) {
                    etAmountPaid.setError(getString(R.string.pay_err_partial_empty));
                    etAmountPaid.requestFocus();
                }
                Toast.makeText(this, R.string.pay_err_partial_empty, Toast.LENGTH_SHORT).show();
                return false;
            }
            double entered = parseDouble(raw);
            double total = invoice.getTotalTtc();
            if (entered <= 0.0 || (total > 0.0 && entered >= total - 0.005)) {
                if (etAmountPaid != null) {
                    etAmountPaid.setError(getString(R.string.pay_err_partial_range));
                    etAmountPaid.requestFocus();
                }
                Toast.makeText(this, R.string.pay_err_partial_range, Toast.LENGTH_SHORT).show();
                return false;
            }
            if (etAmountPaid != null) etAmountPaid.setError(null);
            invoice.setAmountPaid(entered);
            TaxInvoiceCalculator.recalculate(invoice);
            return true;
        }
        if (invoice.getAmountPaid() < 0 || invoice.getAmountPaid() > invoice.getTotalTtc() + 0.01) {
            Toast.makeText(this, R.string.tax_step_err_payment_invalid, Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    private void bindFormViews(View v) {
        scrollForm = v.findViewById(R.id.scroll_tax_form);
        layoutStep1 = v.findViewById(R.id.layout_tax_step_1);
        layoutStep2 = v.findViewById(R.id.layout_tax_step_2);
        layoutStep3 = v.findViewById(R.id.layout_tax_step_3);
        tvStep1Badge = v.findViewById(R.id.tv_step_1_badge);
        tvStep2Badge = v.findViewById(R.id.tv_step_2_badge);
        tvStep3Badge = v.findViewById(R.id.tv_step_3_badge);
        tvStep1Label = v.findViewById(R.id.tv_step_1_label);
        tvStep2Label = v.findViewById(R.id.tv_step_2_label);
        tvStep3Label = v.findViewById(R.id.tv_step_3_label);
        lineStep12 = v.findViewById(R.id.view_step_1_2_line);
        lineStep23 = v.findViewById(R.id.view_step_2_3_line);

        View ind1 = v.findViewById(R.id.step_indicator_1);
        View ind2 = v.findViewById(R.id.step_indicator_2);
        View ind3 = v.findViewById(R.id.step_indicator_3);
        if (ind1 != null) ind1.setOnClickListener(x -> showFormStep(1));
        if (ind2 != null) ind2.setOnClickListener(x -> {
            if (currentFormStep >= 2 || validateCurrentStep()) showFormStep(2);
        });
        if (ind3 != null) ind3.setOnClickListener(x -> {
            if (currentFormStep == 3) return;
            if (currentFormStep == 1 && !validateCurrentStep()) return;
            if (currentFormStep == 2 && !validateCurrentStep()) return;
            showFormStep(3);
        });
        showFormStep(currentFormStep);

        ivStoreLogo = v.findViewById(R.id.iv_tax_store_logo);
        tvStoreName = v.findViewById(R.id.tv_tax_store_name);
        tvStoreSub = v.findViewById(R.id.tv_tax_store_sub);
        v.findViewById(R.id.btn_tax_edit_store).setOnClickListener(btn ->
                storeProfileLauncher.launch(new Intent(this, StoreProfileActivity.class)));
        bindStoreHeaderCard();

        etNumber = v.findViewById(R.id.et_tax_number);
        etDate = v.findViewById(R.id.et_tax_date);
        etPaymentMethod = v.findViewById(R.id.et_tax_payment_method);
        etOrderRef = v.findViewById(R.id.et_tax_order_ref);
        etDeliveryDate = v.findViewById(R.id.et_tax_delivery_date);

        etNumber.setText(invoice.getInvoiceNumber());
        etDate.setText(invoice.getInvoiceDate());
        etPaymentMethod.setText(invoice.getPaymentMethod());
        etDate.setOnClickListener(btn -> pickDate(etDate, null));
        etDeliveryDate.setOnClickListener(btn -> pickDate(etDeliveryDate, null));
        etPaymentMethod.setOnClickListener(this::showPaymentMethodMenu);

        // Customer
        etCustName = v.findViewById(R.id.et_tax_cust_name);
        etCustPhone = v.findViewById(R.id.et_tax_cust_phone);
        etCustAddress = v.findViewById(R.id.et_tax_cust_address);
        etCustEmail = v.findViewById(R.id.et_tax_cust_email);

        cardSelectedCustomer = v.findViewById(R.id.card_tax_selected_customer);
        tvSelectedCustName = v.findViewById(R.id.tv_tax_selected_cust_name);
        tvSelectedCustMeta = v.findViewById(R.id.tv_tax_selected_cust_meta);

        v.findViewById(R.id.btn_tax_pick_customer).setOnClickListener(btn ->
                TaxCustomerPickerBottomSheet.show(this, this::applyCustomer));
        v.findViewById(R.id.btn_tax_new_customer).setOnClickListener(btn ->
                CreateCustomerBottomSheet.show(this, (c, reused) -> applyCustomer(c)));
        v.findViewById(R.id.btn_tax_cust_change).setOnClickListener(btn ->
                TaxCustomerPickerBottomSheet.show(this, this::applyCustomer));
        v.findViewById(R.id.btn_tax_cust_remove).setOnClickListener(btn -> clearForNewCustomer());

        // Product search (name only) + QR
        etProductSearch = v.findViewById(R.id.et_tax_product_search);
        btnClearSearch = v.findViewById(R.id.btn_tax_clear_search);
        rvSuggestions = v.findViewById(R.id.rv_tax_product_suggestions);
        rvSuggestions.setLayoutManager(new LinearLayoutManager(this));
        suggestionAdapter = new TaxProductSuggestionAdapter(suggestions, product -> {
            addOrIncrementProduct(product);
            etProductSearch.setText("");
            suggestions.clear();
            suggestionAdapter.notifyDataSetChanged();
            rvSuggestions.setVisibility(View.GONE);
        });
        rvSuggestions.setAdapter(suggestionAdapter);

        etProductSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString().trim();
                btnClearSearch.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                suggestions.clear();
                if (!q.isEmpty()) {
                    suggestions.addAll(dbHelper.searchProductsByNameOnly(q));
                }
                suggestionAdapter.notifyDataSetChanged();
                rvSuggestions.setVisibility(suggestions.isEmpty() ? View.GONE : View.VISIBLE);
            }
        });
        btnClearSearch.setOnClickListener(btn -> etProductSearch.setText(""));
        v.findViewById(R.id.btn_tax_scan_barcode).setOnClickListener(btn ->
                barcodeLauncher.launch(new Intent(this, BarcodeScannerActivity.class)));

        // Selected items
        rvItems = v.findViewById(R.id.rv_tax_invoice_items);
        tvItemsTitle = v.findViewById(R.id.tv_tax_items_title);
        tvItemsEmpty = v.findViewById(R.id.tv_tax_items_empty);
        rvItems.setLayoutManager(new LinearLayoutManager(this));
        itemAdapter = new TaxInvoiceItemAdapter(invoice.getItems(), this::recalculateAndRefresh);
        rvItems.setAdapter(itemAdapter);

        v.findViewById(R.id.btn_tax_add_custom_line).setOnClickListener(btn -> {
            TaxInvoiceItem custom = new TaxInvoiceItem(0L, "", 1.0, getString(R.string.tax_form_service_default), 0.0,
                    profileManager.getDefaultTvaRate(), false);
            invoice.getItems().add(custom);
            itemAdapter.notifyItemInserted(invoice.getItems().size() - 1);
            recalculateAndRefresh();
        });

        // Discounts
        etInvDiscount = v.findViewById(R.id.et_tax_invoice_discount);
        btnDiscDh = v.findViewById(R.id.btn_tax_disc_dh);
        btnDiscPct = v.findViewById(R.id.btn_tax_disc_pct);
        btnDiscDh.setOnClickListener(btn -> {
            invoice.setDiscountType(TaxInvoice.DISCOUNT_FIXED);
            updateDiscountTypeButtons();
            recalculateAndRefresh();
        });
        btnDiscPct.setOnClickListener(btn -> {
            invoice.setDiscountType(TaxInvoice.DISCOUNT_PERCENT);
            updateDiscountTypeButtons();
            recalculateAndRefresh();
        });
        etInvDiscount.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                invoice.setDiscountValue(parseDouble(s.toString()));
                recalculateAndRefresh();
            }
        });
        updateDiscountTypeButtons();

        // Payment
        etPaymentStatus = v.findViewById(R.id.et_tax_payment_status);
        etAmountPaid = v.findViewById(R.id.et_tax_amount_paid);
        etPaymentDate = v.findViewById(R.id.et_tax_payment_date);
        etDueDate = v.findViewById(R.id.et_tax_due_date);
        etPaymentRef = v.findViewById(R.id.et_tax_payment_ref);
        swBankOnTransfer = v.findViewById(R.id.sw_tax_bank_on_transfer);
        tvTaxPayTotal = v.findViewById(R.id.tv_tax_pay_total);
        tvTaxPayPaid = v.findViewById(R.id.tv_tax_pay_paid);
        tvTaxPayRemaining = v.findViewById(R.id.tv_tax_pay_remaining);
        llTaxPayRemainingCol = v.findViewById(R.id.ll_tax_pay_remaining_col);
        btnTaxPillPaid = v.findViewById(R.id.btn_tax_pill_paid);
        btnTaxPillPartial = v.findViewById(R.id.btn_tax_pill_partial);
        btnTaxPillUnpaid = v.findViewById(R.id.btn_tax_pill_unpaid);

        btnTaxPillPaid.setOnClickListener(btn -> setPaymentStatusMode(TaxInvoice.STATUS_PAID));
        btnTaxPillPartial.setOnClickListener(btn -> setPaymentStatusMode(TaxInvoice.STATUS_PARTIAL));
        btnTaxPillUnpaid.setOnClickListener(btn -> setPaymentStatusMode(TaxInvoice.STATUS_UNPAID));

        etPaymentStatus.setOnClickListener(this::showPaymentStatusMenu);
        etPaymentDate.setOnClickListener(btn -> pickDate(etPaymentDate, null));
        etDueDate.setOnClickListener(btn -> pickDate(etDueDate, null));
        etAmountPaid.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (isUpdatingAmountPaid) return;
                String raw = s != null ? s.toString().trim() : "";
                if (raw.isEmpty()) {
                    // Incomplete editing state: preserve selected payment status and keep input visible/focused
                    etAmountPaid.setError(null);
                    if (TaxInvoice.STATUS_PARTIAL.equals(invoice.getPaymentStatus())) {
                        invoice.setAmountPaid(0.0);
                        recalculateAndRefresh();
                    }
                    return;
                }
                double entered = parseDouble(raw);
                if (entered < 0) entered = 0.0;
                double total = invoice.getTotalTtc();
                if (TaxInvoice.STATUS_PARTIAL.equals(invoice.getPaymentStatus())
                        && (entered <= 0.0 || (total > 0.0 && entered >= total - 0.005))) {
                    etAmountPaid.setError(getString(R.string.pay_err_partial_range));
                    invoice.setAmountPaid(Math.min(entered, total));
                    recalculateAndRefresh();
                    return;
                }
                if (total > 0.0 && entered > total + 0.005) {
                    etAmountPaid.setError(getString(R.string.pay_err_invalid_amount));
                    return;
                }
                etAmountPaid.setError(null);
                invoice.setAmountPaid(entered);
                recalculateAndRefresh();
            }
        });
        swBankOnTransfer.setOnCheckedChangeListener((btn, checked) -> invoice.setIncludeBankOnTransfer(checked));

        // Summary & Optional Store Toggles
        containerSummary = v.findViewById(R.id.container_tax_summary_rows);
        containerStoreToggles = v.findViewById(R.id.container_tax_store_toggles);
        v.findViewById(R.id.btn_tax_toggle_store_fields).setOnClickListener(btn ->
                containerStoreToggles.setVisibility(
                        containerStoreToggles.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        buildStoreFieldToggles();
        recalculateAndRefresh();
    }

    private void bindPreviewViews(View v) {
        tvPreviewPaperInfo = v.findViewById(R.id.tv_preview_paper_info);
        containerPreviewPages = v.findViewById(R.id.container_preview_pages);
        v.findViewById(R.id.btn_preview_back_to_form).setOnClickListener(btn -> viewPager.setCurrentItem(0, true));
        v.findViewById(R.id.btn_preview_open_editor).setOnClickListener(btn -> openDesignEditorForCurrentInvoice());
        v.findViewById(R.id.btn_preview_paper_size).setOnClickListener(btn ->
                PaperConfigBottomSheet.newInstance(paperConfig, updated -> {
                    paperConfig = updated;
                    paperConfig.save(this);
                    renderPreview();
                }).show(getSupportFragmentManager(), PaperConfigBottomSheet.TAG));
    }

    private void openDesignEditorForCurrentInvoice() {
        syncFormToModel();
        Intent intent = new Intent(this, InvoiceDesignEditorActivity.class);
        if (invoice.getId() > 0) {
            intent.putExtra(InvoiceDesignEditorActivity.EXTRA_TAX_INVOICE_ID, invoice.getId());
        }
        String tplJson = invoice.getTemplateJsonSnapshot();
        if (tplJson.isEmpty()) {
            com.client.mystore.models.InvoiceTemplate def =
                    new com.client.mystore.database.TemplateDao(this).getDefaultTemplate();
            if (def != null && def.getEditorVersion() >= 1 && def.getBlocksJson() != null) {
                tplJson = def.getBlocksJson();
                intent.putExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_ID, def.getId());
                intent.putExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_NAME, def.getName());
            }
        }
        if (!tplJson.isEmpty()) {
            intent.putExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_JSON, tplJson);
        }
        designEditorLauncher.launch(intent);
    }

    private void bindStoreHeaderCard() {
        if (tvStoreName == null) return;
        tvStoreName.setText(storeProfile.storeName.isEmpty() ? "MyStore" : storeProfile.storeName);
        if (!storeProfile.ice.isEmpty()) {
            tvStoreSub.setText("ICE: " + storeProfile.ice);
        } else {
            tvStoreSub.setText(R.string.tax_form_store_auto_sub);
        }
        if (!storeProfile.logoPath.isEmpty() && new File(storeProfile.logoPath).exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(storeProfile.logoPath);
            if (bmp != null) {
                ivStoreLogo.setImageBitmap(bmp);
                ivStoreLogo.setScaleType(ImageView.ScaleType.CENTER_CROP);
                return;
            }
        }
        ivStoreLogo.setImageResource(R.drawable.ic_store);
        ivStoreLogo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
    }

    private void addOrIncrementProduct(Product p) {
        for (int i = 0; i < invoice.getItems().size(); i++) {
            TaxInvoiceItem existing = invoice.getItems().get(i);
            if (existing.getProductId() > 0 && existing.getProductId() == p.getId()) {
                existing.setQuantity(existing.getQuantity() + 1.0);
                itemAdapter.notifyItemChanged(i);
                recalculateAndRefresh();
                return;
            }
        }
        double vat = p.getTvaRate() > 0 ? p.getTvaRate() : profileManager.getDefaultTvaRate();
        String unit = p.getUnit() != null && !p.getUnit().trim().isEmpty() ? p.getUnit() : getString(R.string.tax_form_unit_default);
        TaxInvoiceItem item = new TaxInvoiceItem(
                p.getId(), p.getName(), 1.0, unit, p.getSellingPrice(), vat, false);
        invoice.getItems().add(item);
        itemAdapter.notifyItemInserted(invoice.getItems().size() - 1);
        recalculateAndRefresh();
    }

    private void applyCustomer(TaxCustomer c) {
        invoice.setCustomerId(c.getId());
        etCustName.setText(c.getName());
        etCustPhone.setText(c.getPhone());
        etCustAddress.setText(c.getAddress());
        etCustEmail.setText(c.getEmail());

        if (cardSelectedCustomer != null) {
            cardSelectedCustomer.setVisibility(View.VISIBLE);
            tvSelectedCustName.setText(c.getName());
            StringBuilder meta = new StringBuilder();
            if (!c.getPhone().isEmpty()) meta.append(c.getPhone());
            if (!c.getAddress().isEmpty()) {
                if (meta.length() > 0) meta.append(" • ");
                meta.append(c.getAddress());
            }
            if (!c.getEmail().isEmpty()) {
                if (meta.length() > 0) meta.append(" • ");
                meta.append(c.getEmail());
            }
            tvSelectedCustMeta.setText(meta.toString());
            tvSelectedCustMeta.setVisibility(meta.length() > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void clearForNewCustomer() {
        invoice.setCustomerId(0);
        etCustName.setText("");
        etCustPhone.setText("");
        etCustAddress.setText("");
        etCustEmail.setText("");
        if (cardSelectedCustomer != null) {
            cardSelectedCustomer.setVisibility(View.GONE);
        }
        etCustName.requestFocus();
    }

    private void showPaymentMethodMenu(View anchor) {
        String[] methods = {"Virement", "Espèces", "Chèque", "Carte bancaire", "Effet"};
        String cur = etPaymentMethod.getText() != null ? etPaymentMethod.getText().toString() : "";
        int selectedIdx = -1;
        java.util.List<com.client.mystore.utils.CustomSelectPopup.Option> opts = new java.util.ArrayList<>();
        for (int i = 0; i < methods.length; i++) {
            if (methods[i].equalsIgnoreCase(cur)) selectedIdx = i;
            opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(
                    i, methods[i], "", R.drawable.ic_payments));
        }
        com.client.mystore.utils.CustomSelectPopup.show(
                anchor, getString(R.string.tax_form_payment_method_hint), opts, selectedIdx, false, opt -> {
                    String selected = methods[opt.index];
                    etPaymentMethod.setText(selected);
                    invoice.setPaymentMethod(selected);
                    boolean isVirement = "Virement".equalsIgnoreCase(selected);
                    swBankOnTransfer.setVisibility(isVirement ? View.VISIBLE : View.GONE);
                });
    }

    private void showPaymentStatusMenu(View anchor) {
        java.util.List<com.client.mystore.utils.CustomSelectPopup.Option> opts = new java.util.ArrayList<>();
        opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(0, getString(R.string.tax_form_status_paid_full), "", R.drawable.ic_check_circle));
        opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(1, getString(R.string.tax_form_status_paid_partial), "", R.drawable.ic_payments));
        opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(2, getString(R.string.tax_form_status_unpaid), "", R.drawable.ic_warning));

        int selectedIdx = TaxInvoice.STATUS_PARTIAL.equals(invoice.getPaymentStatus()) ? 1
                : (TaxInvoice.STATUS_UNPAID.equals(invoice.getPaymentStatus()) ? 2 : 0);

        com.client.mystore.utils.CustomSelectPopup.show(
                anchor, getString(R.string.tax_form_payment_status_hint), opts, selectedIdx, false, opt -> {
                    if (opt.index == 0) {
                        setPaymentStatusMode(TaxInvoice.STATUS_PAID);
                    } else if (opt.index == 1) {
                        setPaymentStatusMode(TaxInvoice.STATUS_PARTIAL);
                    } else {
                        setPaymentStatusMode(TaxInvoice.STATUS_UNPAID);
                    }
                });
    }

    private void setPaymentStatusMode(String status) {
        PaymentStatusHelper.PaymentResult res = PaymentStatusHelper.reconcileFromStatus(
                status, invoice.getTotalTtc(), invoice.getAmountPaid());
        invoice.setPaymentStatus(status);
        if (TaxInvoice.STATUS_PAID.equals(status)) {
            invoice.setAmountPaid(res.amountPaid);
            invoice.setRemainingAmount(0.0);
            etAmountPaid.setEnabled(false);
        } else if (TaxInvoice.STATUS_UNPAID.equals(status)) {
            invoice.setAmountPaid(0.0);
            invoice.setRemainingAmount(res.remainingAmount);
            isUpdatingAmountPaid = true;
            etAmountPaid.setText("0");
            isUpdatingAmountPaid = false;
            etAmountPaid.setEnabled(false);
        } else {
            etAmountPaid.setEnabled(true);
            etAmountPaid.requestFocus();
        }
        updatePaymentStatusUiOnly();
        recalculateAndRefresh();
    }

    private void updatePaymentStatusUiOnly() {
        String st = invoice.getPaymentStatus();
        if (TaxInvoice.STATUS_PARTIAL.equals(st)) {
            etPaymentStatus.setText(R.string.pay_status_partial);
        } else if (TaxInvoice.STATUS_UNPAID.equals(st)) {
            etPaymentStatus.setText(R.string.pay_status_unpaid);
        } else {
            etPaymentStatus.setText(R.string.pay_status_paid);
        }
        if (btnTaxPillPaid != null) {
            PaymentStatusUiHelper.styleStatusButton(this, btnTaxPillPaid,
                    TaxInvoice.STATUS_PAID, TaxInvoice.STATUS_PAID.equals(st));
            PaymentStatusUiHelper.styleStatusButton(this, btnTaxPillPartial,
                    TaxInvoice.STATUS_PARTIAL, TaxInvoice.STATUS_PARTIAL.equals(st));
            PaymentStatusUiHelper.styleStatusButton(this, btnTaxPillUnpaid,
                    TaxInvoice.STATUS_UNPAID, TaxInvoice.STATUS_UNPAID.equals(st));
        }
        if (llTaxPayRemainingCol != null) {
            boolean showRemaining = TaxInvoice.STATUS_PARTIAL.equals(st) || TaxInvoice.STATUS_UNPAID.equals(st);
            llTaxPayRemainingCol.setVisibility(showRemaining ? View.VISIBLE : View.GONE);
        }
    }

    private void pickDate(EditText target, Runnable onPicked) {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(this, (view, y, m, d) -> {
            target.setText(String.format(Locale.US, "%02d/%02d/%04d", d, m + 1, y));
            if (onPicked != null) onPicked.run();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateDiscountTypeButtons() {
        boolean isPct = TaxInvoice.DISCOUNT_PERCENT.equals(invoice.getDiscountType());
        int primary = com.client.mystore.utils.ThemeManager.getThemeColor(
                this, R.attr.themePrimaryText);
        int white = ContextCompat.getColor(this, R.color.white);
        int muted = ContextCompat.getColor(this, R.color.stitch_on_surface);

        btnDiscDh.setBackgroundColor(isPct ? white : primary);
        btnDiscDh.setTextColor(isPct ? muted : white);
        btnDiscPct.setBackgroundColor(isPct ? primary : white);
        btnDiscPct.setTextColor(isPct ? white : muted);
    }

    private void recalculateAndRefresh() {
        TaxInvoiceCalculator.recalculate(invoice);

        int count = invoice.getItems().size();
        tvItemsTitle.setText(getString(R.string.tax_form_selected_items_format, count));
        tvItemsEmpty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);

        if (TaxInvoice.STATUS_PAID.equals(invoice.getPaymentStatus())) {
            etAmountPaid.setEnabled(false);
            String targetPaid = String.format(Locale.US, "%.2f", invoice.getTotalTtc());
            if (!targetPaid.equals(etAmountPaid.getText().toString())) {
                isUpdatingAmountPaid = true;
                etAmountPaid.setText(targetPaid);
                isUpdatingAmountPaid = false;
            }
        }
        updatePaymentStatusUiOnly();
        if (tvTaxPayTotal != null) {
            tvTaxPayTotal.setText(formatMoney(invoice.getTotalTtc()) + " DH");
            tvTaxPayPaid.setText(formatMoney(invoice.getAmountPaid()) + " DH");
            tvTaxPayRemaining.setText(formatMoney(invoice.getRemainingAmount()) + " DH");
        }

        containerSummary.removeAllViews();
        addSummaryRow(getString(R.string.tax_doc_subtotal_ht), formatMoney(invoice.getTotalHt()) + " DH", false);
        if (invoice.getTotalDiscount() > 0.001) {
            addSummaryRow(getString(R.string.tax_form_summary_discount), "-" + formatMoney(invoice.getTotalDiscount()) + " DH", false);
            addSummaryRow(getString(R.string.tax_doc_taxable_base), formatMoney(invoice.getTaxableBase()) + " DH", false);
        }
        for (Map.Entry<Double, Double> e : invoice.getVatBreakdown().entrySet()) {
            addSummaryRow(String.format(Locale.US, "TVA (%.0f%%)", e.getKey()),
                    formatMoney(e.getValue()) + " DH", false);
        }
        addSummaryRow(getString(R.string.tax_form_summary_total_tva), formatMoney(invoice.getTotalTva()) + " DH", false);
        addSummaryRow(getString(R.string.tax_doc_total_ttc), formatMoney(invoice.getTotalTtc()) + " DH", true);
        if (invoice.getRemainingAmount() > 0.001) {
            addSummaryRow(getString(R.string.tax_form_summary_amount_paid), formatMoney(invoice.getAmountPaid()) + " DH", false);
            addSummaryRow(getString(R.string.tax_form_summary_remaining), formatMoney(invoice.getRemainingAmount()) + " DH", false);
        }
    }

    private void addSummaryRow(String label, String value, boolean highlight) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(highlight ? 16 : 4, highlight ? 14 : 6, highlight ? 16 : 4, highlight ? 14 : 6);
        if (highlight) {
            row.setBackgroundResource(R.drawable.bg_drawer_item_active);
        }

        TextView tvL = new TextView(this);
        tvL.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvL.setText(label);
        tvL.setTextSize(highlight ? 14.5f : 13f);
        tvL.setTextColor(highlight ? com.client.mystore.utils.ThemeManager.primary(this)
                : ContextCompat.getColor(this, R.color.stitch_on_surface_variant));
        tvL.setTypeface(null, highlight ? Typeface.BOLD : Typeface.NORMAL);

        TextView tvV = new TextView(this);
        tvV.setText(value);
        tvV.setTextSize(highlight ? 15.5f : 13f);
        tvV.setTextColor(highlight ? com.client.mystore.utils.ThemeManager.primary(this)
                : ContextCompat.getColor(this, R.color.stitch_on_surface));
        tvV.setTypeface(null, highlight ? Typeface.BOLD : Typeface.NORMAL);

        row.addView(tvL);
        row.addView(tvV);
        containerSummary.addView(row);
    }

    private void buildStoreFieldToggles() {
        containerStoreToggles.removeAllViews();
        int cols = getResources().getConfiguration().screenWidthDp >= 600 ? 3 : 2;

        addToggleGroup(getString(R.string.tax_form_group_legal), cols, new ToggleSpec[]{
                new ToggleSpec("ICE", storeProfile.ice, storeProfile.showIce, v -> storeProfile.showIce = v),
                new ToggleSpec("RC", storeProfile.rc, storeProfile.showRc, v -> storeProfile.showRc = v),
                new ToggleSpec("IF", storeProfile.ifNumber, storeProfile.showIf, v -> storeProfile.showIf = v),
                new ToggleSpec("TP", storeProfile.tpNumber, storeProfile.showTp, v -> storeProfile.showTp = v),
                new ToggleSpec("CNSS", storeProfile.cnss, storeProfile.showCnss, v -> storeProfile.showCnss = v),
                new ToggleSpec("Capital", com.client.mystore.utils.TaxInvoiceCalculator.formatCapital(storeProfile.capital),
                        storeProfile.showCapital, v -> storeProfile.showCapital = v)
        });

        addToggleGroup(getString(R.string.tax_form_group_bank), cols, new ToggleSpec[]{
                new ToggleSpec("RIB", storeProfile.rib, storeProfile.showRib, v -> storeProfile.showRib = v),
                new ToggleSpec("Banque", storeProfile.banque, storeProfile.showBanque, v -> storeProfile.showBanque = v),
                new ToggleSpec("Agence", storeProfile.agence, storeProfile.showAgence, v -> storeProfile.showAgence = v)
        });

        addToggleGroup(getString(R.string.tax_form_group_contact), cols, new ToggleSpec[]{
                new ToggleSpec("Tél", storeProfile.tel, storeProfile.showTel, v -> storeProfile.showTel = v),
                new ToggleSpec("Fax", storeProfile.fax, storeProfile.showFax, v -> storeProfile.showFax = v),
                new ToggleSpec("E-mail", storeProfile.email, storeProfile.showEmail, v -> storeProfile.showEmail = v),
                new ToggleSpec("Adresse", storeProfile.adresse, storeProfile.showAdresse, v -> storeProfile.showAdresse = v)
        });
    }

    private static class ToggleSpec {
        final String label;
        final String value;
        final boolean checked;
        final BoolSetter setter;

        ToggleSpec(String label, String value, boolean checked, BoolSetter setter) {
            this.label = label;
            this.value = value;
            this.checked = checked;
            this.setter = setter;
        }
    }

    private interface BoolSetter {
        void set(boolean value);
    }

    private void addToggleGroup(String groupTitle, int cols, ToggleSpec[] specs) {
        TextView tvGroup = new TextView(this);
        tvGroup.setText(groupTitle);
        tvGroup.setTextSize(12f);
        tvGroup.setTypeface(null, Typeface.BOLD);
        tvGroup.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_surface_variant));
        tvGroup.setPadding(4, 12, 4, 6);
        containerStoreToggles.addView(tvGroup);

        android.widget.GridLayout grid = new android.widget.GridLayout(this);
        grid.setColumnCount(cols);
        grid.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        for (ToggleSpec spec : specs) {
            grid.addView(createCompactToggleTile(spec));
        }
        containerStoreToggles.addView(grid);
    }

    private View createCompactToggleTile(ToggleSpec spec) {
        boolean hasValue = spec.value != null && !spec.value.trim().isEmpty();
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setBackgroundResource(R.drawable.bg_input_rounded_white);
        tile.setPadding(16, 10, 16, 10);

        android.widget.GridLayout.LayoutParams gp = new android.widget.GridLayout.LayoutParams();
        gp.width = 0;
        gp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        gp.columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f);
        gp.setMargins(6, 6, 6, 6);
        tile.setLayoutParams(gp);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView tvLabel = new TextView(this);
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvLabel.setText(spec.label);
        tvLabel.setTextSize(12.5f);
        tvLabel.setTypeface(null, Typeface.BOLD);
        tvLabel.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_surface));

        SwitchMaterial sw = new SwitchMaterial(this);
        sw.setChecked(hasValue && spec.checked);
        sw.setEnabled(hasValue);
        sw.setOnCheckedChangeListener((b, isChecked) -> spec.setter.set(isChecked));

        topRow.addView(tvLabel);
        topRow.addView(sw);

        TextView tvVal = new TextView(this);
        tvVal.setText(hasValue ? spec.value : getString(R.string.tax_form_unset_complete));
        tvVal.setTextSize(11f);
        tvVal.setMaxLines(1);
        tvVal.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tvVal.setTextColor(ContextCompat.getColor(this,
                hasValue ? R.color.stitch_on_surface_variant : R.color.stitch_primary));
        if (!hasValue) {
            tile.setOnClickListener(v ->
                    storeProfileLauncher.launch(new Intent(this, StoreProfileActivity.class)));
        }

        tile.addView(topRow);
        tile.addView(tvVal);
        return tile;
    }

    private void syncFormToModel() {
        invoice.setInvoiceNumber(etNumber.getText().toString().trim());
        invoice.setInvoiceDate(etDate.getText().toString().trim());
        invoice.setPaymentMethod(etPaymentMethod.getText().toString().trim());
        invoice.setOrderReference(etOrderRef.getText().toString().trim());
        invoice.setDeliveryDate(etDeliveryDate.getText().toString().trim());

        invoice.setCustomerName(etCustName.getText().toString().trim());
        invoice.setCustomerPhone(etCustPhone.getText().toString().trim());
        invoice.setCustomerAddress(etCustAddress.getText().toString().trim());
        invoice.setCustomerEmail(etCustEmail.getText().toString().trim());

        invoice.setPaymentDate(etPaymentDate.getText().toString().trim());
        invoice.setDueDate(etDueDate.getText().toString().trim());
        invoice.setPaymentReference(etPaymentRef.getText().toString().trim());
        invoice.setIncludeBankOnTransfer(swBankOnTransfer.isChecked());

        invoice.setStoreSnapshotJson(storeProfile.toSnapshotJson());
        invoice.setStoreVisibilityJson(storeProfile.toVisibilityJson());
        TaxInvoiceCalculator.recalculate(invoice);
    }

    private InvoiceDocument getCustomEditorDocument() {
        String snap = invoice != null ? invoice.getTemplateJsonSnapshot() : null;
        if (snap == null || snap.trim().isEmpty()) {
            return null;
        }
        try {
            return InvoiceDocument.fromJsonString(snap);
        } catch (Exception e) {
            return null;
        }
    }

    private void renderPreview() {
        syncFormToModel();
        tvPreviewPaperInfo.setText(paperConfig.getDisplayLabel());
        containerPreviewPages.removeAllViews();

        List<Bitmap> pages;
        InvoiceDocument customDoc = getCustomEditorDocument();
        if (customDoc != null) {
            customDoc.applyPaperConfig(paperConfig);
            pages = new ArrayList<>();
            InvoiceCanvasRenderer renderer = new InvoiceCanvasRenderer();
            float scale = (paperConfig != null && paperConfig.isThermal()) ? 2.4f : 1.8f;
            int w = Math.max(120, Math.round(customDoc.getPageWidthPt() * scale));
            int h = Math.max(160, Math.round(customDoc.getPageHeightPt() * scale));
            try {
                for (InvoicePage page : customDoc.getPages()) {
                    Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(bmp);
                    c.drawColor(Color.WHITE);
                    c.scale(scale, scale);
                    renderer.drawPage(c, customDoc, page, invoice, storeProfile, false);
                    pages.add(bmp);
                }
            } finally {
                renderer.clearCache();
            }
        } else {
            pages = TaxInvoiceDocumentGenerator.renderPreviewPages(this, invoice, paperConfig);
        }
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
            containerPreviewPages.addView(card);
        }
    }

    private void saveTaxInvoice() {
        if (isSaving) return;
        syncFormToModel();
        if (invoice.getInvoiceNumber().isEmpty()) {
            Toast.makeText(this, R.string.tax_form_err_invoice_num_required, Toast.LENGTH_SHORT).show();
            return;
        }
        if (invoice.getItems().isEmpty()) {
            Toast.makeText(this, R.string.tax_form_err_empty_lines, Toast.LENGTH_SHORT).show();
            return;
        }
        for (TaxInvoiceItem item : invoice.getItems()) {
            if (item.getDesignation().isEmpty()) {
                Toast.makeText(this, R.string.tax_form_err_line_name_required, Toast.LENGTH_SHORT).show();
                return;
            }
        }
        if (!isSaved && taxInvoiceDao.isInvoiceNumberExists(invoice.getInvoiceNumber())) {
            Toast.makeText(this, R.string.tax_form_err_invoice_num_exists, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!validatePaymentInput()) {
            return;
        }

        isSaving = true;
        btnSave.setEnabled(false);
        try {
            if (invoice.getCustomerId() == 0 && !invoice.getCustomerName().isEmpty()) {
                TaxCustomer cust = new TaxCustomer();
                cust.setName(invoice.getCustomerName());
                cust.setIce(invoice.getCustomerIce());
                cust.setIfNumber(invoice.getCustomerIf());
                cust.setCode(invoice.getCustomerCode());
                cust.setPhone(invoice.getCustomerPhone());
                cust.setAddress(invoice.getCustomerAddress());
                cust.setEmail(invoice.getCustomerEmail());
                long cid = taxInvoiceDao.saveCustomer(cust);
                invoice.setCustomerId(cid);
            }
            if (!isSaved) {
                taxInvoiceDao.insertTaxInvoice(invoice);
                profileManager.getAndIncrementTaxInvoiceNumber();
                isSaved = true;
                Toast.makeText(this, R.string.tax_form_saved_toast, Toast.LENGTH_SHORT).show();
                btnSave.setText(R.string.tax_form_saved_btn);
            } else {
                Toast.makeText(this, R.string.tax_form_already_saved, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.tax_form_save_failed, e.getMessage()), Toast.LENGTH_SHORT).show();
        } finally {
            isSaving = false;
            btnSave.setEnabled(true);
        }
    }

    private void exportPdf() {
        syncFormToModel();
        try {
            InvoiceDocument customDoc = getCustomEditorDocument();
            if (customDoc != null) {
                File pdf = InvoiceEditorExporter.exportPdf(this, customDoc, invoice, storeProfile, paperConfig);
                Toast.makeText(this, getString(R.string.tax_form_pdf_created, pdf.getName()), Toast.LENGTH_SHORT).show();
                InvoiceEditorExporter.sharePdf(this, customDoc, invoice, storeProfile, paperConfig);
            } else {
                File pdf = TaxInvoiceDocumentGenerator.exportPdf(this, invoice, paperConfig);
                Toast.makeText(this, getString(R.string.tax_form_pdf_created, pdf.getName()), Toast.LENGTH_SHORT).show();
                TaxInvoiceDocumentGenerator.sharePdf(this, invoice, paperConfig);
            }
        } catch (Exception e) {
            Toast.makeText(this, R.string.error_export_pdf, Toast.LENGTH_SHORT).show();
        }
    }

    private void exportImage() {
        syncFormToModel();
        try {
            InvoiceDocument customDoc = getCustomEditorDocument();
            if (customDoc != null) {
                List<File> pngs = InvoiceEditorExporter.exportImages(this, customDoc, invoice, storeProfile, paperConfig, true);
                String name = pngs.isEmpty() ? "invoice.png" : pngs.get(0).getName();
                Toast.makeText(this, getString(R.string.tax_form_png_created, name), Toast.LENGTH_SHORT).show();
                InvoiceEditorExporter.shareImages(this, customDoc, invoice, storeProfile, paperConfig, true);
            } else {
                File png = TaxInvoiceDocumentGenerator.exportPng(this, invoice, paperConfig);
                Toast.makeText(this, getString(R.string.tax_form_png_created, png.getName()), Toast.LENGTH_SHORT).show();
                TaxInvoiceDocumentGenerator.shareImage(this, invoice, paperConfig);
            }
        } catch (Exception e) {
            Toast.makeText(this, R.string.error_export_image, Toast.LENGTH_SHORT).show();
        }
    }

    private void showShareChooser() {
        syncFormToModel();
        InvoiceDocument customDoc = getCustomEditorDocument();
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.tax_form_share_title)
                .setItems(new String[]{getString(R.string.tax_form_share_pdf), getString(R.string.tax_form_share_png)}, (d, which) -> {
                    if (which == 0) {
                        if (customDoc != null) {
                            InvoiceEditorExporter.sharePdf(this, customDoc, invoice, storeProfile, paperConfig);
                        } else {
                            TaxInvoiceDocumentGenerator.sharePdf(this, invoice, paperConfig);
                        }
                    } else {
                        if (customDoc != null) {
                            InvoiceEditorExporter.shareImages(this, customDoc, invoice, storeProfile, paperConfig, true);
                        } else {
                            TaxInvoiceDocumentGenerator.shareImage(this, invoice, paperConfig);
                        }
                    }
                })
                .show();
    }

    private static double parseDouble(String s) {
        try {
            if (s == null || s.trim().isEmpty()) return 0.0;
            return Double.parseDouble(s.trim().replace(",", "."));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private static String formatMoney(double amount) {
        return String.format(Locale.FRANCE, "%,.2f", amount);
    }
}
