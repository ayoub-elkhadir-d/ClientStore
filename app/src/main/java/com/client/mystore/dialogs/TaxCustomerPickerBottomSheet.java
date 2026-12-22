package com.client.mystore.dialogs;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.CustomerDetailsActivity;
import com.client.mystore.R;
import com.client.mystore.database.TaxInvoiceDao;
import com.client.mystore.models.TaxCustomer;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * BottomSheet for selecting an existing saved Tax Invoice customer.
 */
public final class TaxCustomerPickerBottomSheet {

    public interface OnCustomerSelectedListener {
        void onSelected(TaxCustomer customer);
    }

    private TaxCustomerPickerBottomSheet() {
    }

    public static void show(Context context, OnCustomerSelectedListener listener) {
        show(context, TaxCustomer.DOMAIN_TAX_INVOICE, listener);
    }

    public static void show(Context context, String customerDomain, OnCustomerSelectedListener listener) {
        String safeDomain = (customerDomain != null && !customerDomain.trim().isEmpty())
                ? customerDomain.trim()
                : TaxCustomer.DOMAIN_TAX_INVOICE;
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View root = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_tax_customer_picker, null);
        dialog.setContentView(root);

        EditText etSearch = root.findViewById(R.id.et_customer_picker_search);
        RecyclerView rv = root.findViewById(R.id.rv_tax_customers);
        TextView tvEmpty = root.findViewById(R.id.tv_customer_picker_empty);
        View btnCreate = root.findViewById(R.id.btn_picker_create_customer);
        if (btnCreate != null) {
            btnCreate.setOnClickListener(v -> {
                dialog.dismiss();
                CreateCustomerBottomSheet.show(context, safeDomain, (customer, wasReused) -> {
                    if (listener != null) listener.onSelected(customer);
                });
            });
        }

        List<TaxCustomer> all = new TaxInvoiceDao(context).getCustomersByDomain(safeDomain);
        List<TaxCustomer> filtered = new ArrayList<>(all);

        rv.setLayoutManager(new LinearLayoutManager(context));
        RecyclerView.Adapter<CustomerVH> adapter = new RecyclerView.Adapter<CustomerVH>() {
            @NonNull
            @Override
            public CustomerVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                View v = LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_tax_customer_picker, parent, false);
                return new CustomerVH(v);
            }

            @Override
            public void onBindViewHolder(@NonNull CustomerVH h, int pos) {
                TaxCustomer c = filtered.get(pos);
                h.t1.setText(c.getName());
                StringBuilder sub = new StringBuilder();
                if (!c.getPhone().isEmpty()) sub.append(c.getPhone());
                if (!c.getAddress().isEmpty()) {
                    if (sub.length() > 0) sub.append(" • ");
                    sub.append(c.getAddress());
                }
                if (!c.getEmail().isEmpty()) {
                    if (sub.length() > 0) sub.append(" • ");
                    sub.append(c.getEmail());
                }
                h.t2.setText(sub.toString());
                h.t2.setVisibility(sub.length() > 0 ? View.VISIBLE : View.GONE);
                h.itemView.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (listener != null) listener.onSelected(c);
                });
                h.btnHistory.setOnClickListener(v -> {
                    dialog.dismiss();
                    Intent intent = new Intent(context, CustomerDetailsActivity.class);
                    intent.putExtra(CustomerDetailsActivity.EXTRA_CUSTOMER_ID, c.getId());
                    context.startActivity(intent);
                });
            }

            @Override
            public int getItemCount() {
                return filtered.size();
            }
        };
        rv.setAdapter(adapter);
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                filtered.clear();
                for (TaxCustomer c : all) {
                    if (q.isEmpty()
                            || c.getName().toLowerCase(Locale.ROOT).contains(q)
                            || c.getIce().toLowerCase(Locale.ROOT).contains(q)
                            || c.getCode().toLowerCase(Locale.ROOT).contains(q)
                            || c.getPhone().toLowerCase(Locale.ROOT).contains(q)
                            || c.getAddress().toLowerCase(Locale.ROOT).contains(q)) {
                        filtered.add(c);
                    }
                }
                adapter.notifyDataSetChanged();
                tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });

        dialog.show();
    }

    private static class CustomerVH extends RecyclerView.ViewHolder {
        final TextView t1, t2;
        final ImageButton btnHistory;

        CustomerVH(@NonNull View itemView) {
            super(itemView);
            t1 = itemView.findViewById(R.id.tv_picker_cust_name);
            t2 = itemView.findViewById(R.id.tv_picker_cust_meta);
            btnHistory = itemView.findViewById(R.id.btn_picker_cust_history);
        }
    }
}
