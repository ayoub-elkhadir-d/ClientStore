package com.client.mystore.dialogs;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.database.SupplierDao;
import com.client.mystore.models.Supplier;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;

/**
 * Reusable bottom sheet modal for selecting or clearing a product's linked supplier.
 */
public class SupplierPickerBottomSheet {

    public interface OnSupplierSelectedListener {
        void onSupplierSelected(Supplier supplier);
    }

    public static void show(Context context, OnSupplierSelectedListener listener) {
        show(context, listener, null);
    }

    public static void show(Context context, OnSupplierSelectedListener listener, Runnable onCancel) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_supplier_picker, null);
        dialog.setContentView(view);

        SupplierDao supplierDao = new SupplierDao(context);
        RecyclerView rv = view.findViewById(R.id.rv_supplier_picker);
        TextView tvEmpty = view.findViewById(R.id.tv_supplier_picker_empty);
        EditText etSearch = view.findViewById(R.id.et_supplier_picker_search);
        View btnClear = view.findViewById(R.id.btn_clear_supplier_pick);

        final boolean[] picked = {false};
        List<Supplier> items = new ArrayList<>();
        PickerAdapter adapter = new PickerAdapter(items, supplier -> {
            picked[0] = true;
            if (listener != null) listener.onSupplierSelected(supplier);
            dialog.dismiss();
        });
        rv.setLayoutManager(new LinearLayoutManager(context));
        rv.setAdapter(adapter);

        Runnable reload = () -> {
            String q = etSearch.getText().toString().trim();
            items.clear();
            items.addAll(supplierDao.getAllSuppliers(q, "ALL"));
            adapter.notifyDataSetChanged();
            tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            rv.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
        };

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                reload.run();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnClear.setOnClickListener(v -> {
            picked[0] = true;
            if (listener != null) listener.onSupplierSelected(null);
            dialog.dismiss();
        });

        dialog.setOnDismissListener(d -> {
            if (!picked[0] && onCancel != null) {
                onCancel.run();
            }
        });

        reload.run();
        dialog.show();
    }

    private static class PickerAdapter extends RecyclerView.Adapter<PickerAdapter.VH> {
        private final List<Supplier> data;
        private final OnSupplierSelectedListener clickListener;

        PickerAdapter(List<Supplier> data, OnSupplierSelectedListener clickListener) {
            this.data = data;
            this.clickListener = clickListener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_supplier_picker, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Supplier s = data.get(position);
            holder.tvName.setText(s.getFullName().isEmpty() ? s.getCompanyName() : s.getFullName());
            StringBuilder meta = new StringBuilder();
            if (!s.getPhone().isEmpty()) meta.append(s.getPhone());
            if (!s.getCompanyName().isEmpty() && !s.getFullName().isEmpty()) {
                if (meta.length() > 0) meta.append(" • ");
                meta.append(s.getCompanyName());
            }
            holder.tvMeta.setText(meta.length() > 0 ? meta.toString() : s.getAddress());
            holder.tvBalance.setText(s.getFormattedOutstanding("د.م"));
            holder.itemView.setOnClickListener(v -> clickListener.onSupplierSelected(s));
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvName;
            final TextView tvMeta;
            final TextView tvBalance;

            VH(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_picker_supplier_name);
                tvMeta = itemView.findViewById(R.id.tv_picker_supplier_meta);
                tvBalance = itemView.findViewById(R.id.tv_picker_supplier_balance);
            }
        }
    }
}
