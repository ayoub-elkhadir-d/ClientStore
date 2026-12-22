package com.client.mystore.dialogs;

import android.content.Context;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import com.client.mystore.R;
import com.client.mystore.database.TaxInvoiceDao;
import com.client.mystore.models.TaxCustomer;
import com.client.mystore.utils.PaymentStatusHelper;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Reusable BottomSheet for creating a new customer with validation and duplicate prevention.
 */
public final class CreateCustomerBottomSheet {

    public interface OnCustomerSavedListener {
        void onCustomerSaved(TaxCustomer customer, boolean wasReused);
    }

    private CreateCustomerBottomSheet() {
    }

    public static void show(Context context, OnCustomerSavedListener listener) {
        show(context, TaxCustomer.DOMAIN_TAX_INVOICE, listener);
    }

    public static void show(Context context, String customerDomain, OnCustomerSavedListener listener) {
        String safeDomain = (customerDomain != null && !customerDomain.trim().isEmpty())
                ? customerDomain.trim()
                : TaxCustomer.DOMAIN_TAX_INVOICE;
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View root = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_create_customer, null);
        dialog.setContentView(root);

        TextInputLayout tilName = root.findViewById(R.id.til_new_cust_name);
        TextInputLayout tilPhone = root.findViewById(R.id.til_new_cust_phone);
        TextInputLayout tilEmail = root.findViewById(R.id.til_new_cust_email);
        EditText etName = root.findViewById(R.id.et_new_cust_name);
        EditText etPhone = root.findViewById(R.id.et_new_cust_phone);
        EditText etAddress = root.findViewById(R.id.et_new_cust_address);
        EditText etEmail = root.findViewById(R.id.et_new_cust_email);

        root.findViewById(R.id.btn_save_new_customer).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            if (name.isEmpty()) {
                tilName.setError(context.getString(R.string.cust_err_name_required));
                etName.requestFocus();
                return;
            }
            tilName.setError(null);

            String phone = etPhone.getText().toString().trim();
            if (!phone.isEmpty() && PaymentStatusHelper.normalizePhone(phone).length() < 6) {
                if (tilPhone != null) tilPhone.setError(context.getString(R.string.tax_form_customer_phone_hint));
                etPhone.requestFocus();
                return;
            }
            if (tilPhone != null) tilPhone.setError(null);

            String address = etAddress.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            if (!email.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                if (tilEmail != null) tilEmail.setError(context.getString(R.string.tax_form_customer_email_hint));
                etEmail.requestFocus();
                return;
            }
            if (tilEmail != null) tilEmail.setError(null);

            TaxInvoiceDao dao = new TaxInvoiceDao(context);
            TaxCustomer existing = dao.findExistingCustomer(safeDomain, phone, "", "", email);
            boolean reused = existing != null;

            TaxCustomer cust = new TaxCustomer();
            cust.setCustomerDomain(safeDomain);
            cust.setName(name);
            cust.setPhone(phone);
            cust.setAddress(address);
            cust.setEmail(email);

            long id = dao.saveCustomer(cust);
            TaxCustomer finalCustomer = dao.getCustomerById(id);
            if (finalCustomer == null) finalCustomer = cust;

            Toast.makeText(context,
                    reused ? R.string.cust_duplicate_reused : R.string.cust_created_success,
                    Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            if (listener != null) {
                listener.onCustomerSaved(finalCustomer, reused);
            }
        });

        dialog.show();
    }
}
