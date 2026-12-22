package com.client.mystore;

import android.os.Bundle;
import androidx.activity.OnBackPressedCallback;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import com.client.mystore.database.SupplierDao;
import com.client.mystore.models.Supplier;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Create or Edit Supplier Activity (Stitch S-06).
 */
public class AddSupplierActivity extends BaseActivity {

    public static final String EXTRA_SUPPLIER_ID = "extra_supplier_id";

    private SupplierDao supplierDao;
    private long editSupplierId = -1;
    private Supplier existingSupplier;

    private TextInputLayout tilName, tilPhone;
    private EditText etName, etPhone, etCompany, etAddress, etExtraContact, etPaymentTerm, etNotes;
    private RadioGroup rgPaymentMode;
    private RadioButton rbImmediate, rbDeferred;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_add_supplier);
        supplierDao = new SupplierDao(this);

        tilName = findViewById(R.id.til_supplier_name);
        tilPhone = findViewById(R.id.til_supplier_phone);
        etName = findViewById(R.id.et_supplier_name);
        etPhone = findViewById(R.id.et_supplier_phone);
        etCompany = findViewById(R.id.et_supplier_company);
        etAddress = findViewById(R.id.et_supplier_address);
        etExtraContact = findViewById(R.id.et_supplier_extra_contact);
        etPaymentTerm = findViewById(R.id.et_supplier_payment_term);
        etNotes = findViewById(R.id.et_supplier_notes);
        rgPaymentMode = findViewById(R.id.rg_supplier_payment_mode);
        rbImmediate = findViewById(R.id.rb_payment_immediate);
        rbDeferred = findViewById(R.id.rb_payment_deferred_sale);

        findViewById(R.id.btn_back).setOnClickListener(v -> attemptExit());
        findViewById(R.id.btn_cancel_supplier).setOnClickListener(v -> attemptExit());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                attemptExit();
            }
        });
        findViewById(R.id.btn_save_supplier).setOnClickListener(v -> saveSupplier());

        if (getIntent() != null) {
            editSupplierId = getIntent().getLongExtra(EXTRA_SUPPLIER_ID, -1);
        }
        if (editSupplierId > 0) {
            existingSupplier = supplierDao.getSupplierById(editSupplierId);
            if (existingSupplier != null) {
                TextView tvTitle = findViewById(R.id.tv_add_supplier_title);
                if (tvTitle != null) tvTitle.setText(R.string.edit_supplier_title);
                etName.setText(existingSupplier.getFullName());
                etPhone.setText(existingSupplier.getPhone());
                etCompany.setText(existingSupplier.getCompanyName());
                etAddress.setText(existingSupplier.getAddress());
                etExtraContact.setText(existingSupplier.getExtraContact());
                etPaymentTerm.setText(existingSupplier.getPaymentTerm());
                etNotes.setText(existingSupplier.getNotes());
                if (existingSupplier.isDeferredOnSale() && rbDeferred != null) {
                    rbDeferred.setChecked(true);
                } else if (rbImmediate != null) {
                    rbImmediate.setChecked(true);
                }
            }
        }
    }

    private boolean hasUnsavedChanges() {
        String name = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String company = etCompany.getText().toString().trim();
        String address = etAddress.getText().toString().trim();
        String notes = etNotes.getText().toString().trim();
        if (existingSupplier == null) {
            return !name.isEmpty() || !phone.isEmpty() || !company.isEmpty() || !address.isEmpty() || !notes.isEmpty();
        }
        return !name.equals(existingSupplier.getFullName().trim())
                || !phone.equals(existingSupplier.getPhone().trim())
                || !company.equals(existingSupplier.getCompanyName().trim())
                || !address.equals(existingSupplier.getAddress().trim())
                || !notes.equals(existingSupplier.getNotes().trim());
    }

    private void attemptExit() {
        if (!hasUnsavedChanges()) {
            finish();
            return;
        }
        com.client.mystore.utils.ConfirmationDialogHelper.showUnsavedChanges(this, this::finish);
    }

    private void saveSupplier() {
        String name = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();

        boolean valid = true;
        if (name.isEmpty()) {
            tilName.setError(getString(R.string.error_supplier_name_empty));
            valid = false;
        } else {
            tilName.setError(null);
        }
        if (phone.isEmpty()) {
            tilPhone.setError(getString(R.string.error_supplier_phone_empty));
            valid = false;
        } else {
            tilPhone.setError(null);
        }
        if (!valid) return;

        Supplier s = existingSupplier != null ? existingSupplier : new Supplier();
        s.setFullName(name);
        s.setPhone(phone);
        s.setCompanyName(etCompany.getText().toString().trim());
        s.setAddress(etAddress.getText().toString().trim());
        s.setExtraContact(etExtraContact.getText().toString().trim());
        String mode = (rgPaymentMode != null && rgPaymentMode.getCheckedRadioButtonId() == R.id.rb_payment_deferred_sale)
                ? Supplier.PAYMENT_MODE_DEFERRED_ON_SALE
                : Supplier.PAYMENT_MODE_IMMEDIATE;
        s.setPaymentMode(mode);
        String termInput = etPaymentTerm.getText().toString().trim();
        if (termInput.isEmpty()) {
            termInput = Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(mode) ? "دفع بعد البيع" : "دفع فوري";
        }
        s.setPaymentTerm(termInput);
        s.setNotes(etNotes.getText().toString().trim());

        boolean ok;
        if (existingSupplier != null) {
            ok = supplierDao.updateSupplier(s);
        } else {
            ok = supplierDao.insertSupplier(s) > 0;
        }

        if (ok) {
            Toast.makeText(this, R.string.supplier_saved_success, Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        } else {
            Toast.makeText(this, "تعذر حفظ المورّد", Toast.LENGTH_SHORT).show();
        }
    }
}
