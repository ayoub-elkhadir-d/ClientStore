package com.client.mystore;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.adapters.InvoiceLineAdapter;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.SalesInvoiceDao;
import com.client.mystore.dialogs.CreateCustomerBottomSheet;
import com.client.mystore.dialogs.TaxCustomerPickerBottomSheet;
import com.client.mystore.models.Product;
import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.SalesInvoiceItem;
import com.client.mystore.models.TaxCustomer;
import com.client.mystore.utils.ConfirmationDialogHelper;
import com.client.mystore.utils.ImageUtils;
import com.client.mystore.utils.InvoicePdfGenerator;
import com.client.mystore.utils.PaymentStatusHelper;
import com.client.mystore.utils.PaymentStatusUiHelper;
import com.client.mystore.utils.StoreProfileManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Create Sales Invoice / Quick POS Activity.
 * Features 3 horizontal customer cards, live name/barcode product search popup, QR scanner,
 * flexible selected products card with inline editable quantity & invoice-only name/price edit,
 * always-visible invoice summary with fixed/percentage discount, and dynamic profit/loss warnings.
 */
public class CreateSalesInvoiceActivity extends BaseActivity implements InvoiceLineAdapter.OnLineChangedListener {

    private DatabaseHelper databaseHelper;
    private SalesInvoiceDao salesInvoiceDao;
    private StoreProfileManager profileManager;

    private final List<SalesInvoiceItem> lines = new ArrayList<>();
    private final List<Product> suggestions = new ArrayList<>();
    private InvoiceLineAdapter lineAdapter;
    private SuggestionAdapter suggestionAdapter;

    private EditText etClientName, etClientPhone, etClientAddress, etProductSearch, etDiscount, etPosAmountPaid;
    private View layoutCustomerInfo, btnClearSearch, cardSuggestions, viewSuggestionsScrim;
    private View bodySelectedProducts, cardSelectedProducts, cardInvoiceSummary, btnPosSave, layoutPosPaymentSection, layoutPosAmountRow;
    private ImageView ivSelectedArrow;
    private TextView tvSelectedTitle, tvEmptyLines, tvSummarySubtotal, tvSummaryDiscount, tvFooterNet, tvPosRemainingAmount;
    private TextView btnDiscFixed, btnDiscPercent, tvDiscountUnit, tvProfitWarning;
    private MaterialButton btnPosPillPaid, btnPosPillPartial, btnPosPillUnpaid;

    private final String pricingMode = SalesInvoice.MODE_STANDARD;
    private String discountType = SalesInvoice.DISCOUNT_FIXED;
    private final String discountScope = SalesInvoice.SCOPE_ALL;
    private final String selectedDocType = SalesInvoice.DOC_TYPE_PAYMENT_RECEIPT;
    private String selectedPaymentStatus = SalesInvoice.STATUS_PAID;
    private long selectedCustomerId = 0;
    private final String pendingIdempotencyKey = UUID.randomUUID().toString();
    private boolean isUpdatingPosPaid = false;
    private String previewInvoiceNumber;
    private String dateLabel;
    private boolean isProductsExpanded = true;
    private boolean isKeyboardOpen = false;
    private boolean isSaving = false;
    private boolean isSaved = false;

    private final ActivityResultLauncher<Intent> barcodeLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String barcode = result.getData().getStringExtra(BarcodeScannerActivity.EXTRA_SCANNED_BARCODE);
                    if (barcode != null && !barcode.trim().isEmpty()) {
                        String code = barcode.trim();
                        Product found = databaseHelper.getProductByBarcode(code);
                        if (found != null) {
                            addProductToLines(found);
                        } else {
                            Toast.makeText(this,
                                    "لم يتم العثور على منتج بالباركود: " + code,
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_create_sales_invoice);
        databaseHelper = DatabaseHelper.getInstance(this);
        salesInvoiceDao = new SalesInvoiceDao(this);
        profileManager = StoreProfileManager.getInstance(this);

        previewInvoiceNumber = profileManager.peekNextInvoiceNumber();
        dateLabel = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());

        layoutCustomerInfo = findViewById(R.id.layout_customer_info);
        etClientName = findViewById(R.id.et_pos_client_name);
        etClientPhone = findViewById(R.id.et_pos_client_phone);
        etClientAddress = findViewById(R.id.et_pos_client_address);
        etProductSearch = findViewById(R.id.et_pos_product_search);
        etDiscount = findViewById(R.id.et_pos_discount);
        btnClearSearch = findViewById(R.id.btn_pos_clear_search);
        cardSuggestions = findViewById(R.id.card_pos_suggestions);
        viewSuggestionsScrim = findViewById(R.id.view_suggestions_scrim);
        cardSelectedProducts = findViewById(R.id.card_selected_products);
        bodySelectedProducts = findViewById(R.id.body_selected_products);
        cardInvoiceSummary = findViewById(R.id.card_invoice_summary);
        btnPosSave = findViewById(R.id.btn_pos_save);
        ivSelectedArrow = findViewById(R.id.iv_selected_products_arrow);
        tvSelectedTitle = findViewById(R.id.tv_selected_products_title);
        tvEmptyLines = findViewById(R.id.tv_pos_empty_lines);
        tvSummarySubtotal = findViewById(R.id.tv_summary_subtotal);
        tvSummaryDiscount = findViewById(R.id.tv_summary_discount);
        tvFooterNet = findViewById(R.id.tv_pos_footer_net);
        btnDiscFixed = findViewById(R.id.btn_disc_fixed);
        btnDiscPercent = findViewById(R.id.btn_disc_percent);
        tvDiscountUnit = findViewById(R.id.tv_discount_unit);
        tvProfitWarning = findViewById(R.id.tv_profit_warning);

        findViewById(R.id.btn_back).setOnClickListener(v -> attemptExit());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                attemptExit();
            }
        });
        findViewById(R.id.btn_pos_preview).setOnClickListener(v -> previewBonPdf());
        findViewById(R.id.btn_pos_scan_barcode).setOnClickListener(v ->
                barcodeLauncher.launch(new Intent(this, BarcodeScannerActivity.class)));
        btnPosSave.setOnClickListener(v -> saveInvoice());

        layoutPosPaymentSection = findViewById(R.id.layout_pos_payment_section);
        layoutPosAmountRow = findViewById(R.id.layout_pos_amount_row);
        etPosAmountPaid = findViewById(R.id.et_pos_amount_paid);
        tvPosRemainingAmount = findViewById(R.id.tv_pos_remaining_amount);
        btnPosPillPaid = findViewById(R.id.btn_pos_pill_paid);
        btnPosPillPartial = findViewById(R.id.btn_pos_pill_partial);
        btnPosPillUnpaid = findViewById(R.id.btn_pos_pill_unpaid);

        findViewById(R.id.btn_pos_pick_customer).setOnClickListener(v ->
                TaxCustomerPickerBottomSheet.show(this, TaxCustomer.DOMAIN_PAYMENT_RECEIPT, this::applyPickedCustomer));
        findViewById(R.id.btn_pos_new_customer).setOnClickListener(v ->
                CreateCustomerBottomSheet.show(this, TaxCustomer.DOMAIN_PAYMENT_RECEIPT, (c, reused) -> applyPickedCustomer(c)));

        btnPosPillPaid.setOnClickListener(v -> setPosPaymentStatus(SalesInvoice.STATUS_PAID));
        btnPosPillPartial.setOnClickListener(v -> setPosPaymentStatus(SalesInvoice.STATUS_PARTIAL));
        btnPosPillUnpaid.setOnClickListener(v -> setPosPaymentStatus(SalesInvoice.STATUS_UNPAID));

        etPosAmountPaid.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (isUpdatingPosPaid) return;
                String raw = s != null ? s.toString().trim() : "";
                if (raw.isEmpty() && SalesInvoice.STATUS_PARTIAL.equals(selectedPaymentStatus)) {
                    // Keep Partially Paid selected during temporary empty editing state
                    etPosAmountPaid.setError(null);
                    updatePosRemainingUi();
                    return;
                }
                updatePosRemainingUi();
            }
        });
        setPosPaymentStatus(SalesInvoice.STATUS_PAID);

        btnClearSearch.setOnClickListener(v -> {
            etProductSearch.setText("");
            hideSuggestions();
        });
        viewSuggestionsScrim.setOnClickListener(v -> {
            hideSuggestions();
            dismissKeyboardAndFocus();
        });

        View rootContent = findViewById(android.R.id.content);
        rootContent.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            Rect r = new Rect();
            rootContent.getWindowVisibleDisplayFrame(r);
            int screenHeight = rootContent.getRootView().getHeight();
            int keypadHeight = screenHeight - r.bottom;
            boolean imeVisible = keypadHeight > screenHeight * 0.15f;
            if (isKeyboardOpen != imeVisible) {
                isKeyboardOpen = imeVisible;
                updateResponsiveLayoutForKeyboard();
            }
        });

        View.OnFocusChangeListener focusUpdater = (v, hasFocus) -> updateResponsiveLayoutForKeyboard();
        etProductSearch.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                hideSuggestions();
            } else {
                String q = etProductSearch.getText().toString().trim();
                if (!q.isEmpty()) updateSuggestions(q);
            }
            updateResponsiveLayoutForKeyboard();
        });
        etDiscount.setOnFocusChangeListener(focusUpdater);
        etClientName.setOnFocusChangeListener(focusUpdater);
        etClientPhone.setOnFocusChangeListener(focusUpdater);
        etClientAddress.setOnFocusChangeListener(focusUpdater);

        RecyclerView rvLines = findViewById(R.id.rv_pos_lines);
        rvLines.setLayoutManager(new LinearLayoutManager(this));
        rvLines.addItemDecoration(new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));
        lineAdapter = new InvoiceLineAdapter(lines, this);
        rvLines.setAdapter(lineAdapter);

        RecyclerView rvSuggestions = findViewById(R.id.rv_pos_suggestions);
        rvSuggestions.setLayoutManager(new LinearLayoutManager(this));
        rvSuggestions.addItemDecoration(new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));
        suggestionAdapter = new SuggestionAdapter();
        rvSuggestions.setAdapter(suggestionAdapter);

        etProductSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().trim();
                btnClearSearch.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                updateSuggestions(q);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.header_selected_products).setOnClickListener(v -> toggleSelectedProductsCard());

        btnDiscFixed.setOnClickListener(v -> selectDiscountType(SalesInvoice.DISCOUNT_FIXED));
        btnDiscPercent.setOnClickListener(v -> selectDiscountType(SalesInvoice.DISCOUNT_PERCENT));
        selectDiscountType(SalesInvoice.DISCOUNT_FIXED);

        etDiscount.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                onTotalsChangedOnly();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        onLinesUpdated();
    }

    private void toggleSelectedProductsCard() {
        isProductsExpanded = !isProductsExpanded;
        bodySelectedProducts.setVisibility(isProductsExpanded ? View.VISIBLE : View.GONE);
        ivSelectedArrow.setImageResource(isProductsExpanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cardSelectedProducts.getLayoutParams();
        if (isProductsExpanded) {
            lp.height = 0;
            lp.weight = 1f;
        } else {
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.weight = 0f;
        }
        cardSelectedProducts.setLayoutParams(lp);
    }

    private void selectDiscountType(String type) {
        discountType = type;
        boolean isPercent = SalesInvoice.DISCOUNT_PERCENT.equals(type);
        if (isPercent) {
            btnDiscPercent.setBackgroundResource(R.drawable.bg_btn_gradient_blue);
            btnDiscPercent.setTextColor(Color.WHITE);
            btnDiscFixed.setBackground(null);
            btnDiscFixed.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_surface));
            tvDiscountUnit.setText("%");
        } else {
            btnDiscFixed.setBackgroundResource(R.drawable.bg_btn_gradient_blue);
            btnDiscFixed.setTextColor(Color.WHITE);
            btnDiscPercent.setBackground(null);
            btnDiscPercent.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_surface));
            tvDiscountUnit.setText("د.م");
        }
        onTotalsChangedOnly();
    }

    private void updateResponsiveLayoutForKeyboard() {
        if (!isKeyboardOpen) {
            layoutCustomerInfo.setVisibility(View.VISIBLE);
            cardInvoiceSummary.setVisibility(View.VISIBLE);
            btnPosSave.setVisibility(View.VISIBLE);
            return;
        }
        boolean searching = etProductSearch.hasFocus();
        boolean editingCustomer = etClientName.hasFocus()
                || etClientPhone.hasFocus()
                || etClientAddress.hasFocus();
        if (searching) {
            layoutCustomerInfo.setVisibility(View.GONE);
            cardInvoiceSummary.setVisibility(View.GONE);
            btnPosSave.setVisibility(View.GONE);
        } else if (editingCustomer) {
            layoutCustomerInfo.setVisibility(View.VISIBLE);
            cardInvoiceSummary.setVisibility(View.VISIBLE);
            btnPosSave.setVisibility(View.VISIBLE);
        } else {
            // Editing quantity or discount: free vertical space from customer cards
            layoutCustomerInfo.setVisibility(View.GONE);
            cardInvoiceSummary.setVisibility(View.VISIBLE);
            btnPosSave.setVisibility(View.VISIBLE);
        }
    }

    private void updateSuggestions(String query) {
        suggestions.clear();
        if (!query.isEmpty()) {
            List<Product> matches = databaseHelper.searchProductsByNameOrBarcode(query);
            for (int i = 0; i < Math.min(8, matches.size()); i++) {
                suggestions.add(matches.get(i));
            }
        }
        suggestionAdapter.notifyDataSetChanged();
        boolean show = !suggestions.isEmpty();
        cardSuggestions.setVisibility(show ? View.VISIBLE : View.GONE);
        viewSuggestionsScrim.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            ViewGroup.LayoutParams lp = cardSuggestions.getLayoutParams();
            int maxPx = Math.round(210 * getResources().getDisplayMetrics().density);
            lp.height = suggestions.size() > 3 ? maxPx : ViewGroup.LayoutParams.WRAP_CONTENT;
            cardSuggestions.setLayoutParams(lp);
        }
    }

    private void hideSuggestions() {
        suggestions.clear();
        suggestionAdapter.notifyDataSetChanged();
        cardSuggestions.setVisibility(View.GONE);
        viewSuggestionsScrim.setVisibility(View.GONE);
    }

    private void dismissKeyboardAndFocus() {
        etProductSearch.clearFocus();
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(etProductSearch.getWindowToken(), 0);
        }
    }

    private void addProductToLines(Product p) {
        if (p == null) return;
        lineAdapter.setProductMeta(p.getId(), p.getImagePath(), p.getStockQuantity());

        for (SalesInvoiceItem item : lines) {
            if (item.getProductId() != null && item.getProductId() == p.getId()) {
                int nextQty = item.getQuantity() + 1;
                if (p.getStockQuantity() > 0 && nextQty > p.getStockQuantity()) {
                    Toast.makeText(this,
                            "الحد الأقصى للمخزون المتوفر هو " + p.getStockQuantity(),
                            Toast.LENGTH_SHORT).show();
                } else {
                    item.setQuantity(nextQty);
                }
                lineAdapter.notifyDataSetChanged();
                onLinesUpdated();
                etProductSearch.setText("");
                hideSuggestions();
                dismissKeyboardAndFocus();
                return;
            }
        }

        double std = p.getSellingPrice();
        double applied = SalesInvoice.applyPricingMode(std, pricingMode);
        lines.add(new SalesInvoiceItem(p.getId(), p.getName(), std, applied, p.getPurchasePrice(), 1));
        lineAdapter.notifyDataSetChanged();
        etProductSearch.setText("");
        hideSuggestions();
        dismissKeyboardAndFocus();
        if (!isProductsExpanded) {
            toggleSelectedProductsCard();
        }
        onLinesUpdated();
    }

    @Override
    public void onEditLine(int position, SalesInvoiceItem item) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(18 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        com.client.mystore.utils.FormInputDecorator.LabeledInput nameField =
                com.client.mystore.utils.FormInputDecorator.createLabeledInput(
                        this,
                        R.drawable.ic_inventory_2,
                        "اسم المنتج في الفاتورة",
                        "أدخل اسم المنتج...",
                        InputType.TYPE_CLASS_TEXT);
        nameField.editText.setText(item.getProductNameSnapshot());
        container.addView(nameField.container);

        com.client.mystore.utils.FormInputDecorator.LabeledInput priceField =
                com.client.mystore.utils.FormInputDecorator.createLabeledInput(
                        this,
                        R.drawable.ic_payments,
                        "سعر البيع (د.م)",
                        "0.00",
                        InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        priceField.editText.setText(String.format(Locale.US, "%.2f", item.getUnitPriceStandard()));
        priceField.editText.setSelectAllOnFocus(true);
        container.addView(priceField.container);

        new MaterialAlertDialogBuilder(this)
                .setTitle("تعديل بيانات الصنف في الفاتورة")
                .setView(container)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("حفظ", (dialog, which) -> {
                    String newName = nameField.editText.getText().toString().trim();
                    if (newName.isEmpty()) {
                        Toast.makeText(this, "اسم الصنف لا يمكن أن يكون فارغاً", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    double newPrice;
                    try {
                        newPrice = Double.parseDouble(priceField.editText.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "يرجى إدخال سعر صحيح", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (newPrice < 0.0) {
                        Toast.makeText(this, "السعر لا يمكن أن يكون سالباً", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    item.setProductNameSnapshot(newName);
                    item.setUnitPriceStandard(newPrice);
                    item.setUnitPriceApplied(SalesInvoice.applyPricingMode(newPrice, pricingMode));
                    lineAdapter.notifyItemChanged(position);
                    onTotalsChangedOnly();
                })
                .show();
    }

    @Override
    public void onLinesUpdated() {
        tvEmptyLines.setVisibility(lines.isEmpty() ? View.VISIBLE : View.GONE);
        tvSelectedTitle.setText(getString(R.string.invoice_form_selected_products_format, lines.size()));
        onTotalsChangedOnly();
    }

    @Override
    public void onTotalsChangedOnly() {
        SalesInvoice.Totals totals = computeCurrentTotals();
        String subStr = com.client.mystore.utils.LocaleManager.formatCurrency(this, totals.subtotalOriginal, null);
        tvSummarySubtotal.setText(getString(R.string.invoice_form_subtotal_format, subStr));
        if (totals.discountAmount > 0.001) {
            tvSummaryDiscount.setVisibility(View.VISIBLE);
            String discStr = com.client.mystore.utils.LocaleManager.formatCurrency(this, totals.discountAmount, null);
            tvSummaryDiscount.setText(getString(R.string.invoice_form_discount_format, discStr));
        } else {
            tvSummaryDiscount.setVisibility(View.GONE);
        }
        tvFooterNet.setText(com.client.mystore.utils.LocaleManager.formatCurrency(this, totals.totalNet, null));
        updateProfitWarning(totals);
        if (btnPosPillPaid != null) {
            if (SalesInvoice.STATUS_PAID.equals(selectedPaymentStatus)) {
                setPosPaymentStatus(SalesInvoice.STATUS_PAID);
            } else {
                updatePosRemainingUi();
            }
        }
    }

    private void updateProfitWarning(SalesInvoice.Totals totals) {
        if (lines.isEmpty() || totals.discountAmount <= 0.001) {
            tvProfitWarning.setVisibility(View.GONE);
            return;
        }

        double totalPurchaseCost = 0.0;
        for (SalesInvoiceItem item : lines) {
            totalPurchaseCost += Math.max(0.0, item.getUnitCostSnapshot()) * item.getQuantity();
        }
        if (totalPurchaseCost <= 0.001) {
            tvProfitWarning.setVisibility(View.GONE);
            return;
        }

        double profitBeforeDiscount = totals.subtotalOriginal - totalPurchaseCost;
        double profitAfterDiscount = totals.totalNet - totalPurchaseCost;

        if (totals.totalNet + 0.001 < totalPurchaseCost) {
            double loss = totalPurchaseCost - totals.totalNet;
            tvProfitWarning.setBackgroundResource(R.drawable.bg_status_pill_error);
            tvProfitWarning.setTextColor(Color.parseColor("#DC2626"));
            tvProfitWarning.setText(String.format(Locale.US,
                    "تنبيه: هذا الخصم سيؤدي إلى خسارة قدرها %,.2f د.م.", loss));
            tvProfitWarning.setVisibility(View.VISIBLE);
        } else if (Math.abs(totals.totalNet - totalPurchaseCost) <= 0.01) {
            tvProfitWarning.setBackgroundResource(R.drawable.bg_status_pill_warning);
            tvProfitWarning.setTextColor(Color.parseColor("#B45309"));
            tvProfitWarning.setText("تنبيه: هذا الخصم سيجعل ربحك يساوي صفر.");
            tvProfitWarning.setVisibility(View.VISIBLE);
        } else if (profitAfterDiscount + 0.001 < profitBeforeDiscount) {
            tvProfitWarning.setBackgroundResource(R.drawable.bg_status_pill_warning);
            tvProfitWarning.setTextColor(Color.parseColor("#B45309"));
            tvProfitWarning.setText(String.format(Locale.US,
                    "تنبيه: هذا الخصم يقلل الربح المتوقع من %,.2f د.م إلى %,.2f د.م.",
                    profitBeforeDiscount, profitAfterDiscount));
            tvProfitWarning.setVisibility(View.VISIBLE);
        } else {
            tvProfitWarning.setVisibility(View.GONE);
        }
    }

    private double parseDiscountValue() {
        String raw = etDiscount.getText().toString().trim();
        if (raw.isEmpty()) return 0.0;
        try {
            return Math.max(0.0, Double.parseDouble(raw));
        } catch (NumberFormatException ignored) {
            return 0.0;
        }
    }

    private SalesInvoice.Totals computeCurrentTotals() {
        double discVal = parseDiscountValue();
        return SalesInvoice.computeTotals(lines, pricingMode, discountType, discVal, discountScope, 0.0);
    }

    private SalesInvoice buildInvoiceObject(String invoiceNumber) {
        SalesInvoice.Totals totals = computeCurrentTotals();
        double discVal = parseDiscountValue();
        if (SalesInvoice.DISCOUNT_PERCENT.equals(discountType)) {
            discVal = Math.min(100.0, discVal);
        }

        SalesInvoice inv = new SalesInvoice();
        inv.setInvoiceNumber(invoiceNumber);
        inv.setCustomerId(selectedCustomerId);
        inv.setLinkedTaxInvoiceId(0);
        inv.setCustomerName(etClientName.getText().toString().trim());
        inv.setCustomerPhone(etClientPhone.getText().toString().trim());
        inv.setCustomerAddress(etClientAddress.getText().toString().trim());
        inv.setPricingMode(pricingMode);
        inv.setSubtotalOriginal(totals.subtotalOriginal);
        inv.setDiscountType(discountType);
        inv.setDiscountValue(discVal);
        inv.setDiscountAmount(totals.discountAmount);
        inv.setDiscountScope(discountScope);
        inv.setTaxRate(0.0);
        inv.setTaxAmount(totals.taxAmount);
        inv.setTotalNet(totals.totalNet);
        inv.setCreatedAtMillis(System.currentTimeMillis());
        inv.setCreatedAtLabel(dateLabel);
        inv.setDocType(selectedDocType);
        inv.setIdempotencyKey(pendingIdempotencyKey);

        double enteredPaid = parsePosPaidAmount();
        if (lines.isEmpty()) {
            // Standalone receipt without line items: record actual received amount without inventing a total
            inv.setTotalNet(0.0);
            inv.setStatus(SalesInvoice.STATUS_PAID);
            inv.setAmountPaid(PaymentStatusHelper.round2(enteredPaid));
            inv.setRemainingAmount(0.0);
        } else {
            PaymentStatusHelper.PaymentResult res = PaymentStatusHelper.reconcileFromStatus(
                    selectedPaymentStatus, totals.totalNet, enteredPaid);
            inv.setStatus(res.status);
            inv.setAmountPaid(res.amountPaid);
            inv.setRemainingAmount(res.remainingAmount);
        }
        inv.setItems(new ArrayList<>(lines));
        return inv;
    }

    private void applyPickedCustomer(TaxCustomer c) {
        selectedCustomerId = c.getId();
        isUpdatingPosPaid = true;
        etClientName.setText(c.getName());
        etClientPhone.setText(c.getPhone());
        etClientAddress.setText(c.getAddress());
        isUpdatingPosPaid = false;
    }

    private void setPosPaymentStatus(String status) {
        selectedPaymentStatus = status;
        SalesInvoice.Totals totals = computeCurrentTotals();
        if (SalesInvoice.STATUS_PAID.equals(status)) {
            isUpdatingPosPaid = true;
            etPosAmountPaid.setText(String.format(Locale.US, "%.2f", totals.totalNet));
            isUpdatingPosPaid = false;
            etPosAmountPaid.setEnabled(lines.isEmpty());
        } else if (SalesInvoice.STATUS_UNPAID.equals(status)) {
            isUpdatingPosPaid = true;
            etPosAmountPaid.setText("0");
            isUpdatingPosPaid = false;
            etPosAmountPaid.setEnabled(false);
        } else {
            etPosAmountPaid.setEnabled(true);
            etPosAmountPaid.requestFocus();
        }
        refreshPosPaymentStatusButtons();
        updatePosRemainingUi();
    }

    private void refreshPosPaymentStatusButtons() {
        PaymentStatusUiHelper.styleStatusButton(this, btnPosPillPaid,
                SalesInvoice.STATUS_PAID, SalesInvoice.STATUS_PAID.equals(selectedPaymentStatus));
        PaymentStatusUiHelper.styleStatusButton(this, btnPosPillPartial,
                SalesInvoice.STATUS_PARTIAL, SalesInvoice.STATUS_PARTIAL.equals(selectedPaymentStatus));
        PaymentStatusUiHelper.styleStatusButton(this, btnPosPillUnpaid,
                SalesInvoice.STATUS_UNPAID, SalesInvoice.STATUS_UNPAID.equals(selectedPaymentStatus));
    }

    private void updatePosRemainingUi() {
        SalesInvoice.Totals totals = computeCurrentTotals();
        double entered = parsePosPaidAmount();
        boolean isPaid = SalesInvoice.STATUS_PAID.equals(selectedPaymentStatus);
        if (isPaid) {
            if (layoutPosAmountRow != null) layoutPosAmountRow.setVisibility(View.GONE);
            etPosAmountPaid.setVisibility(View.GONE);
            tvPosRemainingAmount.setVisibility(View.GONE);
            tvPosRemainingAmount.setText("");
            return;
        }
        if (layoutPosAmountRow != null) layoutPosAmountRow.setVisibility(View.VISIBLE);
        etPosAmountPaid.setVisibility(View.VISIBLE);
        if (totals.totalNet <= 0) {
            tvPosRemainingAmount.setVisibility(View.GONE);
            tvPosRemainingAmount.setText("");
            return;
        }
        PaymentStatusHelper.PaymentResult res = SalesInvoice.STATUS_PARTIAL.equals(selectedPaymentStatus)
                ? PaymentStatusHelper.reconcileFromEnteredAmount(totals.totalNet, entered)
                : PaymentStatusHelper.reconcileFromStatus(selectedPaymentStatus, totals.totalNet, entered);
        tvPosRemainingAmount.setVisibility(View.VISIBLE);
        tvPosRemainingAmount.setText(getString(R.string.pay_remaining_amount_label) + ": "
                + String.format(Locale.US, "%.2f", res.remainingAmount));
    }

    private double parsePosPaidAmount() {
        if (etPosAmountPaid == null) return 0.0;
        String raw = etPosAmountPaid.getText().toString().trim();
        if (raw.isEmpty()) return 0.0;
        try {
            return Math.max(0.0, Double.parseDouble(raw));
        } catch (NumberFormatException ignored) {
            return 0.0;
        }
    }

    private void previewBonPdf() {
        boolean isReceipt = SalesInvoice.DOC_TYPE_PAYMENT_RECEIPT.equals(selectedDocType);
        if (lines.isEmpty() && (!isReceipt || parsePosPaidAmount() <= 0)) {
            Toast.makeText(this, isReceipt ? R.string.pay_err_zero_receipt : R.string.pos_error_empty_items, Toast.LENGTH_SHORT).show();
            return;
        }
        if (isReceipt && !lines.isEmpty()) {
            double total = computeCurrentTotals().totalNet;
            String rawPaid = etPosAmountPaid != null && etPosAmountPaid.getText() != null
                    ? etPosAmountPaid.getText().toString().trim() : "";
            if (SalesInvoice.STATUS_PARTIAL.equals(selectedPaymentStatus)) {
                if (rawPaid.isEmpty()) {
                    etPosAmountPaid.setError(getString(R.string.pay_err_partial_empty));
                    etPosAmountPaid.requestFocus();
                    Toast.makeText(this, R.string.pay_err_partial_empty, Toast.LENGTH_SHORT).show();
                    return;
                }
                double entered = parsePosPaidAmount();
                if (entered <= 0.0 || (total > 0.0 && entered >= total - 0.005)) {
                    etPosAmountPaid.setError(getString(R.string.pay_err_partial_range));
                    etPosAmountPaid.requestFocus();
                    Toast.makeText(this, R.string.pay_err_partial_range, Toast.LENGTH_SHORT).show();
                    return;
                }
            } else {
                double entered = parsePosPaidAmount();
                if (entered < 0 || entered > total + 0.005) {
                    Toast.makeText(this, R.string.pay_err_invalid_amount, Toast.LENGTH_SHORT).show();
                    return;
                }
            }
        }
        try {
            File pdf = InvoicePdfGenerator.generateBonDeCommandePdf(
                    this, buildInvoiceObject(previewInvoiceNumber), profileManager);
            InvoicePdfGenerator.sharePdf(this, pdf);
        } catch (Exception e) {
            Toast.makeText(this, "تعذر إنشاء معاينة PDF", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveInvoice() {
        if (isSaving) return;
        boolean isReceipt = SalesInvoice.DOC_TYPE_PAYMENT_RECEIPT.equals(selectedDocType);
        if (lines.isEmpty() && (!isReceipt || parsePosPaidAmount() <= 0)) {
            Toast.makeText(this, isReceipt ? R.string.pay_err_zero_receipt : R.string.pos_error_empty_items, Toast.LENGTH_SHORT).show();
            return;
        }
        if (isReceipt && !lines.isEmpty()) {
            double total = computeCurrentTotals().totalNet;
            String rawPaid = etPosAmountPaid != null && etPosAmountPaid.getText() != null
                    ? etPosAmountPaid.getText().toString().trim() : "";
            if (SalesInvoice.STATUS_PARTIAL.equals(selectedPaymentStatus)) {
                if (rawPaid.isEmpty()) {
                    etPosAmountPaid.setError(getString(R.string.pay_err_partial_empty));
                    etPosAmountPaid.requestFocus();
                    Toast.makeText(this, R.string.pay_err_partial_empty, Toast.LENGTH_SHORT).show();
                    return;
                }
                double entered = parsePosPaidAmount();
                if (entered <= 0.0 || (total > 0.0 && entered >= total - 0.005)) {
                    etPosAmountPaid.setError(getString(R.string.pay_err_partial_range));
                    etPosAmountPaid.requestFocus();
                    Toast.makeText(this, R.string.pay_err_partial_range, Toast.LENGTH_SHORT).show();
                    return;
                }
            } else {
                double entered = parsePosPaidAmount();
                if (entered < 0 || entered > total + 0.005) {
                    Toast.makeText(this, R.string.pay_err_invalid_amount, Toast.LENGTH_SHORT).show();
                    return;
                }
            }
        }
        String rawDisc = etDiscount.getText().toString().trim();
        if (!rawDisc.isEmpty()) {
            try {
                double val = Double.parseDouble(rawDisc);
                if (val < 0) {
                    Toast.makeText(this, "قيمة الخصم لا يمكن أن تكون سالبة", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (SalesInvoice.DISCOUNT_PERCENT.equals(discountType) && val > 100.0) {
                    Toast.makeText(this, "نسبة الخصم يجب أن تكون بين 0 و 100%", Toast.LENGTH_SHORT).show();
                    return;
                }
            } catch (NumberFormatException e) {
                Toast.makeText(this, "يرجى إدخال قيمة خصم صحيحة", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        for (SalesInvoiceItem item : lines) {
            if (item.getQuantity() <= 0) {
                Toast.makeText(this, "الكمية يجب أن تكون أكبر من صفر", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        isSaving = true;
        String committedNumber = profileManager.getAndIncrementInvoiceNumber();
        SalesInvoice invoice = buildInvoiceObject(committedNumber);
        long id = salesInvoiceDao.createSalesInvoice(invoice);
        if (id > 0) {
            isSaved = true;
            if (invoice.getCustomerId() > 0 && !PaymentStatusHelper.isWalkInCustomerName(invoice.getCustomerName())) {
                Toast.makeText(this, R.string.cust_registered_from_receipt, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, R.string.pos_invoice_saved_success, Toast.LENGTH_SHORT).show();
            }
            setResult(RESULT_OK);
            Intent previewIntent = new Intent(this, InvoicePreviewActivity.class);
            previewIntent.putExtra(InvoicePreviewActivity.EXTRA_SALES_INVOICE_ID, id);
            startActivity(previewIntent);
            finish();
        } else {
            isSaving = false;
            Toast.makeText(this, "تعذر حفظ الفاتورة", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean hasUnsavedChanges() {
        if (isSaved) return false;
        if (!lines.isEmpty()) return true;
        if (etClientName != null && !etClientName.getText().toString().trim().isEmpty()) return true;
        if (etClientPhone != null && !etClientPhone.getText().toString().trim().isEmpty()) return true;
        if (etClientAddress != null && !etClientAddress.getText().toString().trim().isEmpty()) return true;
        if (parsePosPaidAmount() > 0.005) return true;
        return parseDiscountValue() > 0.005;
    }

    private void attemptExit() {
        if (!hasUnsavedChanges()) {
            finish();
            return;
        }
        ConfirmationDialogHelper.showUnsavedChanges(this, this::finish);
    }

    private class SuggestionAdapter extends RecyclerView.Adapter<SuggestionAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_invoice_product_suggestion, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Product p = suggestions.get(position);
            h.tvName.setText(p.getName());
            h.tvPrice.setText(com.client.mystore.utils.LocaleManager.formatCurrency(
                    h.itemView.getContext(), p.getSellingPrice(), null));
            int stock = p.getStockQuantity();
            if (stock <= 0) {
                h.tvStock.setText(R.string.stock_pill_out);
                h.tvStock.setBackgroundResource(R.drawable.bg_status_pill_error);
                h.tvStock.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.stitch_on_error_container));
            } else if (p.isLowStock()) {
                h.tvStock.setText(h.itemView.getContext().getString(R.string.stock_pill_low) + " (" + stock + ")");
                h.tvStock.setBackgroundResource(R.drawable.bg_status_pill_warning);
                h.tvStock.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.stitch_on_tertiary_container));
            } else {
                h.tvStock.setText(h.itemView.getContext().getString(R.string.stock_pill_available) + " (" + stock + ")");
                h.tvStock.setBackgroundResource(R.drawable.bg_status_pill_success);
                h.tvStock.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.stitch_on_secondary_container));
            }

            Bitmap thumb = (p.getImagePath() != null && !p.getImagePath().trim().isEmpty())
                    ? ImageUtils.loadThumbnail(p.getImagePath(), 140, 140)
                    : null;
            if (thumb != null) {
                h.ivImage.setImageBitmap(thumb);
                h.ivImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
            } else {
                h.ivImage.setImageResource(R.drawable.ic_image);
                h.ivImage.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            }
            h.itemView.setOnClickListener(v -> addProductToLines(p));
        }

        @Override
        public int getItemCount() {
            return suggestions.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ImageView ivImage;
            final TextView tvName, tvPrice, tvStock;

            VH(@NonNull View itemView) {
                super(itemView);
                ivImage = itemView.findViewById(R.id.iv_suggestion_image);
                tvName = itemView.findViewById(R.id.tv_suggestion_name);
                tvPrice = itemView.findViewById(R.id.tv_suggestion_price);
                tvStock = itemView.findViewById(R.id.tv_suggestion_stock);
            }
        }
    }
}
