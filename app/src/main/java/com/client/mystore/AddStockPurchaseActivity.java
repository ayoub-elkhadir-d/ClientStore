package com.client.mystore;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.SupplierDao;
import com.client.mystore.database.SupplierPurchaseDao;
import com.client.mystore.dialogs.SupplierPickerBottomSheet;
import com.client.mystore.models.Product;
import com.client.mystore.models.ProductSupplierSummary;
import com.client.mystore.models.Supplier;
import com.client.mystore.models.SupplierPurchase;
import com.client.mystore.models.SupplierTransaction;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Guided stock adjustment and purchase workflow:
 * - Add stock from an existing product supplier, another supplier, or a newly created supplier.
 * - Subtract stock manually with an adjustment reason without creating false supplier payables.
 */
public class AddStockPurchaseActivity extends BaseActivity {

    public static final String EXTRA_PRODUCT_ID = "extra_product_id";
    public static final String EXTRA_SUPPLIER_ID = "extra_supplier_id";

    private DatabaseHelper databaseHelper;
    private SupplierDao supplierDao;
    private SupplierPurchaseDao purchaseDao;

    private Product selectedProduct;
    private Supplier selectedSupplier;
    private boolean isSubtractMode = false;

    private TextView tvProductName, tvProductStock;
    private TextView tvSupplierName, tvSupplierModeBadge, tvPrevPurchaseInfo;
    private TextView tvDeferredNote, tvSubtractNote, tvSummaryTotal, tvSummaryPaymentStatus;
    private TextInputLayout tilQty, tilUnitCost, tilImmediatePaid;
    private EditText etQty, etUnitCost, etImmediatePaid, etNote;
    private View cardSupplierSection, layoutImmediatePayment, layoutExistingSuppliers;
    private ChipGroup cgStockOp, cgExistingSuppliers, cgPayMethod;
    private MaterialButton btnConfirm;
    private boolean userEditedImmediatePaid = false;

    private final ActivityResultLauncher<Intent> addSupplierLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    List<Supplier> latest = supplierDao.getAllSuppliers(null, null);
                    if (!latest.isEmpty()) {
                        applySupplier(latest.get(0));
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_add_stock_purchase);
        databaseHelper = DatabaseHelper.getInstance(this);
        supplierDao = new SupplierDao(this);
        purchaseDao = new SupplierPurchaseDao(this);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        tvProductName = findViewById(R.id.tv_selected_product_name);
        tvProductStock = findViewById(R.id.tv_selected_product_stock);
        tvSupplierName = findViewById(R.id.tv_selected_supplier_name);
        tvSupplierModeBadge = findViewById(R.id.tv_supplier_mode_badge);
        tvPrevPurchaseInfo = findViewById(R.id.tv_previous_purchase_info);
        tvDeferredNote = findViewById(R.id.tv_deferred_note);
        tvSubtractNote = findViewById(R.id.tv_subtract_note);
        tvSummaryTotal = findViewById(R.id.tv_summary_total);
        tvSummaryPaymentStatus = findViewById(R.id.tv_summary_payment_status);

        tilQty = findViewById(R.id.til_purchase_qty);
        tilUnitCost = findViewById(R.id.til_purchase_unit_cost);
        tilImmediatePaid = findViewById(R.id.til_immediate_paid);
        etQty = findViewById(R.id.et_purchase_qty);
        etUnitCost = findViewById(R.id.et_purchase_unit_cost);
        etImmediatePaid = findViewById(R.id.et_immediate_paid);
        etNote = findViewById(R.id.et_purchase_note);

        cardSupplierSection = findViewById(R.id.card_supplier_section);
        layoutExistingSuppliers = findViewById(R.id.layout_existing_product_suppliers);
        layoutImmediatePayment = findViewById(R.id.layout_immediate_payment);
        cgStockOp = findViewById(R.id.cg_stock_operation);
        cgExistingSuppliers = findViewById(R.id.cg_existing_suppliers);
        cgPayMethod = findViewById(R.id.cg_purchase_pay_method);
        btnConfirm = findViewById(R.id.btn_confirm_purchase);

        cgStockOp.setOnCheckedStateChangeListener((group, checkedIds) -> {
            isSubtractMode = checkedIds.contains(R.id.chip_op_subtract);
            applyOperationModeUi();
        });

        findViewById(R.id.btn_pick_product).setOnClickListener(v -> showProductPickerDialog());
        findViewById(R.id.btn_pick_supplier).setOnClickListener(v ->
                SupplierPickerBottomSheet.show(this, this::applySupplier));
        findViewById(R.id.btn_inline_add_supplier).setOnClickListener(v ->
                addSupplierLauncher.launch(new Intent(this, AddSupplierActivity.class)));
        btnConfirm.setOnClickListener(v -> confirmAction());

        TextWatcher recalcWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!isSubtractMode && !userEditedImmediatePaid
                        && selectedSupplier != null && !selectedSupplier.isDeferredOnSale()) {
                    double total = computeTotal();
                    etImmediatePaid.setText(total > 0 ? String.format(Locale.US, "%.2f", total) : "");
                }
                updateSummary();
            }
            @Override public void afterTextChanged(Editable s) {}
        };
        etQty.addTextChangedListener(recalcWatcher);
        etUnitCost.addTextChangedListener(recalcWatcher);

        etImmediatePaid.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (etImmediatePaid.hasFocus()) {
                    userEditedImmediatePaid = true;
                }
                updateSummary();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        long initProdId = getIntent() != null ? getIntent().getLongExtra(EXTRA_PRODUCT_ID, -1) : -1;
        long initSupId = getIntent() != null ? getIntent().getLongExtra(EXTRA_SUPPLIER_ID, -1) : -1;

        if (initProdId > 0) {
            applyProduct(databaseHelper.getProductById(initProdId));
        }
        if (initSupId > 0) {
            applySupplier(supplierDao.getSupplierById(initSupId));
        }
        applyOperationModeUi();
    }

    private void applyOperationModeUi() {
        if (cardSupplierSection != null) {
            cardSupplierSection.setVisibility(isSubtractMode ? View.GONE : View.VISIBLE);
        }
        if (tilUnitCost != null) {
            tilUnitCost.setVisibility(isSubtractMode ? View.GONE : View.VISIBLE);
        }
        if (tvSubtractNote != null) {
            tvSubtractNote.setVisibility(isSubtractMode ? View.VISIBLE : View.GONE);
        }
        if (isSubtractMode) {
            layoutImmediatePayment.setVisibility(View.GONE);
            tvDeferredNote.setVisibility(View.GONE);
            tilQty.setHint("الكمية المخصومة");
            btnConfirm.setText(R.string.stock_confirm_btn);
        } else {
            tilQty.setHint(getString(R.string.purchase_qty_hint));
            btnConfirm.setText(R.string.confirm_stock_purchase_btn);
            if (selectedSupplier != null) {
                boolean deferred = selectedSupplier.isDeferredOnSale();
                layoutImmediatePayment.setVisibility(deferred ? View.GONE : View.VISIBLE);
                tvDeferredNote.setVisibility(deferred ? View.VISIBLE : View.GONE);
            }
        }
        updateSummary();
    }

    private void showProductPickerDialog() {
        List<Product> all = databaseHelper.searchProducts(null, 0, false);
        if (all.isEmpty()) {
            Toast.makeText(this, "لا توجد منتجات بعد", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> names = new ArrayList<>();
        for (Product p : all) {
            names.add(p.getName() + " (" + p.getStockQuantity() + ")");
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.select_product_hint)
                .setItems(names.toArray(new String[0]), (d, which) -> applyProduct(all.get(which)))
                .show();
    }

    private void applyProduct(Product product) {
        selectedProduct = product;
        if (product == null) return;
        tvProductName.setText(product.getName());
        tvProductStock.setText(getString(R.string.product_stock_format, product.getStockQuantity()));
        if (etUnitCost.getText().toString().trim().isEmpty() && product.getPurchasePrice() > 0) {
            etUnitCost.setText(String.format(Locale.US, "%.2f", product.getPurchasePrice()));
        }
        populateExistingProductSuppliers(product.getId());
        refreshPreviousPurchaseHint();
        updateSummary();
    }

    private void populateExistingProductSuppliers(long productId) {
        cgExistingSuppliers.removeAllViews();
        List<ProductSupplierSummary> summaries = purchaseDao.getSupplierSummariesForProduct(productId);
        if (summaries == null || summaries.isEmpty()) {
            layoutExistingSuppliers.setVisibility(View.GONE);
            return;
        }
        layoutExistingSuppliers.setVisibility(View.VISIBLE);
        for (ProductSupplierSummary sum : summaries) {
            Chip chip = new Chip(this);
            chip.setCheckable(true);
            String label = sum.getSupplierName() + " (" + sum.getTotalRemainingQty() + " • "
                    + String.format(Locale.US, "%.0f د.م", sum.getLatestUnitCost()) + ")";
            chip.setText(label);
            chip.setOnClickListener(v -> {
                Supplier s = supplierDao.getSupplierById(sum.getSupplierId());
                if (s != null) {
                    if (sum.getLatestUnitCost() > 0) {
                        etUnitCost.setText(String.format(Locale.US, "%.2f", sum.getLatestUnitCost()));
                    }
                    applySupplier(s);
                }
            });
            cgExistingSuppliers.addView(chip);
        }
    }

    private void applySupplier(Supplier supplier) {
        selectedSupplier = supplier;
        if (supplier == null) {
            tvSupplierName.setText(R.string.product_no_supplier_selected);
            tvSupplierModeBadge.setVisibility(View.GONE);
            layoutImmediatePayment.setVisibility(View.GONE);
            tvDeferredNote.setVisibility(View.GONE);
            tvPrevPurchaseInfo.setVisibility(View.GONE);
            return;
        }
        tvSupplierName.setText(supplier.getFullName().isEmpty() ? supplier.getCompanyName() : supplier.getFullName());
        tvSupplierModeBadge.setVisibility(View.VISIBLE);
        boolean deferred = supplier.isDeferredOnSale();
        tvSupplierModeBadge.setText(deferred ? "دفع بعد البيع" : "دفع فوري");
        if (!isSubtractMode) {
            layoutImmediatePayment.setVisibility(deferred ? View.GONE : View.VISIBLE);
            tvDeferredNote.setVisibility(deferred ? View.VISIBLE : View.GONE);
        }
        if (!deferred && !userEditedImmediatePaid) {
            double total = computeTotal();
            etImmediatePaid.setText(total > 0 ? String.format(Locale.US, "%.2f", total) : "");
        }
        refreshPreviousPurchaseHint();
        updateSummary();
    }

    private void refreshPreviousPurchaseHint() {
        if (selectedProduct == null || selectedSupplier == null) {
            tvPrevPurchaseInfo.setVisibility(View.GONE);
            return;
        }
        SupplierPurchase prev = purchaseDao.getLatestPurchaseForSupplierAndProduct(
                selectedSupplier.getId(), selectedProduct.getId());
        if (prev != null) {
            tvPrevPurchaseInfo.setVisibility(View.VISIBLE);
            tvPrevPurchaseInfo.setText(String.format(Locale.US,
                    "آخر توريد من هذا المورّد: %d وحدة بسعر %.2f د.م (متبقي: %d)",
                    prev.getSuppliedQty(), prev.getUnitCost(), prev.getRemainingQty()));
            if (etUnitCost.getText().toString().trim().isEmpty() && prev.getUnitCost() > 0) {
                etUnitCost.setText(String.format(Locale.US, "%.2f", prev.getUnitCost()));
            }
        } else {
            tvPrevPurchaseInfo.setVisibility(View.GONE);
        }
    }

    private int parseQty() {
        try {
            String raw = etQty.getText().toString().trim();
            return raw.isEmpty() ? 0 : Math.max(0, Integer.parseInt(raw));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private double parseDouble(EditText et) {
        try {
            String raw = et.getText().toString().trim();
            return raw.isEmpty() ? 0.0 : Math.max(0.0, Double.parseDouble(raw));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private double computeTotal() {
        return SupplierPurchaseDao.mul2(parseDouble(etUnitCost), parseQty());
    }

    private void updateSummary() {
        int qty = parseQty();
        if (isSubtractMode) {
            int current = selectedProduct != null ? selectedProduct.getStockQuantity() : 0;
            int next = Math.max(0, current - qty);
            tvSummaryTotal.setText(String.format(Locale.US, "خصم يدوي: -%d وحدة (المخزون بعد التعديل: %d)", qty, next));
            tvSummaryPaymentStatus.setText("لا ينتج عنه أي مستحق مالي على المورّدين");
            return;
        }
        double total = computeTotal();
        tvSummaryTotal.setText(String.format(Locale.US, "إجمالي الشراء: %.2f د.م", total));
        if (selectedSupplier == null) {
            tvSummaryPaymentStatus.setText("اختر المورّد لعرض طريقة الدفع");
        } else if (selectedSupplier.isDeferredOnSale()) {
            tvSummaryPaymentStatus.setText("طريقة الدفع: بعد البيع — المستحق حالياً: 0.00 د.م");
        } else {
            double paidNow = Math.min(total, parseDouble(etImmediatePaid));
            double remaining = Math.max(0.0, total - paidNow);
            tvSummaryPaymentStatus.setText(String.format(Locale.US,
                    "دفع فوري: %.2f د.م • المتبقي: %.2f د.م", paidNow, remaining));
        }
    }

    private void confirmAction() {
        if (selectedProduct == null) {
            Toast.makeText(this, R.string.select_product_hint, Toast.LENGTH_SHORT).show();
            return;
        }
        int qty = parseQty();
        if (qty <= 0) {
            tilQty.setError("أدخل كمية صحيحة");
            return;
        }
        tilQty.setError(null);

        if (isSubtractMode) {
            if (qty > selectedProduct.getStockQuantity()) {
                tilQty.setError("الكمية المطلوبة أكبر من المخزون المتاح");
                return;
            }
            boolean ok = purchaseDao.subtractStockAdjustment(
                    selectedProduct.getId(), qty, etNote.getText().toString().trim());
            if (ok) {
                Toast.makeText(this, "تم خصم الكمية وتحديث المخزون", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            } else {
                Toast.makeText(this, "تعذر خصم الكمية", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        if (selectedSupplier == null) {
            Toast.makeText(this, R.string.select_supplier_hint, Toast.LENGTH_SHORT).show();
            return;
        }
        double unitCost = parseDouble(etUnitCost);
        if (unitCost < 0) {
            tilUnitCost.setError("أدخل سعر شراء صحيح");
            return;
        }
        tilUnitCost.setError(null);

        double paidNow = selectedSupplier.isDeferredOnSale() ? 0.0 : parseDouble(etImmediatePaid);
        String method = SupplierTransaction.METHOD_CASH;
        int checkedId = cgPayMethod.getCheckedChipId();
        if (checkedId == R.id.chip_pm_bank) {
            method = SupplierTransaction.METHOD_BANK_TRANSFER;
        } else if (checkedId == R.id.chip_pm_check) {
            method = SupplierTransaction.METHOD_CHECK;
        }

        long id = purchaseDao.recordStockPurchase(
                selectedSupplier.getId(),
                selectedProduct.getId(),
                qty,
                unitCost,
                paidNow,
                method,
                etNote.getText().toString().trim());

        if (id > 0) {
            Toast.makeText(this, R.string.stock_purchase_saved, Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        } else {
            Toast.makeText(this, "تعذر تسجيل عملية الشراء", Toast.LENGTH_SHORT).show();
        }
    }
}
