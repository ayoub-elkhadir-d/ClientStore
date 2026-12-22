package com.client.mystore.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.Supplier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * RecyclerView adapter for the redesigned S-05 Suppliers directory.
 */
public class SupplierAdapter extends RecyclerView.Adapter<SupplierAdapter.ViewHolder> {

    public interface OnSupplierActionListener {
        void onSupplierDetails(Supplier supplier);
        void onSupplierCall(Supplier supplier);
        void onSupplierEdit(Supplier supplier);
    }

    private final Context context;
    private final List<Supplier> suppliers = new ArrayList<>();
    private final OnSupplierActionListener listener;

    public SupplierAdapter(Context context, OnSupplierActionListener listener) {
        this.context = context;
        this.listener = listener;
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        return suppliers.get(position).getId();
    }

    public void setSuppliers(List<Supplier> list) {
        final List<Supplier> oldList = new ArrayList<>(suppliers);
        final List<Supplier> newList = list != null ? new ArrayList<>(list) : new ArrayList<>();
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldList.size();
            }

            @Override
            public int getNewListSize() {
                return newList.size();
            }

            @Override
            public boolean areItemsTheSame(int oldPos, int newPos) {
                return oldList.get(oldPos).getId() == newList.get(newPos).getId();
            }

            @Override
            public boolean areContentsTheSame(int oldPos, int newPos) {
                Supplier a = oldList.get(oldPos);
                Supplier b = newList.get(newPos);
                return Objects.equals(a.getFullName(), b.getFullName())
                        && Objects.equals(a.getPhone(), b.getPhone())
                        && Objects.equals(a.getPaymentStatus(), b.getPaymentStatus())
                        && a.isDeferredOnSale() == b.isDeferredOnSale()
                        && a.getLinkedProductsCount() == b.getLinkedProductsCount()
                        && Double.compare(a.getOutstandingBalance(), b.getOutstandingBalance()) == 0
                        && Double.compare(a.getTotalPurchaseValue(), b.getTotalPurchaseValue()) == 0;
            }
        });
        suppliers.clear();
        suppliers.addAll(newList);
        diff.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_supplier, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        Supplier s = suppliers.get(position);
        h.tvAvatar.setText(s.getAvatarInitial());
        h.tvName.setText(s.getFullName().isEmpty() ? s.getCompanyName() : s.getFullName());

        StringBuilder comp = new StringBuilder();
        if (!s.getCompanyName().isEmpty() && !s.getFullName().isEmpty()) comp.append(s.getCompanyName());
        if (!s.getAddress().isEmpty()) {
            if (comp.length() > 0) comp.append(" • ");
            comp.append(s.getAddress());
        }
        if (comp.length() > 0) {
            h.tvCompany.setText(comp.toString());
            h.tvCompany.setVisibility(View.VISIBLE);
        } else {
            h.tvCompany.setVisibility(View.GONE);
        }

        boolean hasPhone = !s.getPhone().trim().isEmpty();
        if (hasPhone) {
            h.tvPhone.setText(s.getPhone());
            h.rowPhone.setVisibility(View.VISIBLE);
        } else {
            h.rowPhone.setVisibility(View.GONE);
        }

        h.tvModePill.setText(s.isDeferredOnSale()
                ? context.getString(R.string.supplier_mode_deferred)
                : context.getString(R.string.supplier_mode_immediate));
        h.tvProductsCount.setText(String.valueOf(s.getLinkedProductsCount()));
        h.tvOwed.setText(s.getFormattedOutstanding("د.م"));
        double totalVal = s.getTotalPurchaseValue();
        h.tvTotalSupplied.setText(Math.abs(totalVal - Math.round(totalVal)) < 0.005
                ? String.format(Locale.US, "%,d د.م", Math.round(totalVal))
                : String.format(Locale.US, "%,.2f د.م", totalVal));

        String status = s.getPaymentStatus();
        if (Supplier.STATUS_PAID.equals(status)) {
            h.tvStatusPill.setText(R.string.supplier_status_paid);
            h.tvStatusPill.setBackgroundResource(R.drawable.bg_status_pill_success);
            h.tvStatusPill.setTextColor(ContextCompat.getColor(context, R.color.stitch_on_secondary_container));
        } else if (Supplier.STATUS_PARTIAL.equals(status)) {
            h.tvStatusPill.setText(R.string.supplier_status_partial);
            h.tvStatusPill.setBackgroundResource(R.drawable.bg_status_pill_warning);
            h.tvStatusPill.setTextColor(ContextCompat.getColor(context, R.color.stitch_on_tertiary_container));
        } else {
            h.tvStatusPill.setText(R.string.supplier_status_unpaid);
            h.tvStatusPill.setBackgroundResource(R.drawable.bg_status_pill_error);
            h.tvStatusPill.setTextColor(ContextCompat.getColor(context, R.color.stitch_on_error_container));
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onSupplierDetails(s);
        });
    }

    @Override
    public int getItemCount() {
        return suppliers.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvAvatar, tvName, tvCompany, tvStatusPill, tvModePill;
        final TextView tvPhone, tvProductsCount, tvOwed, tvTotalSupplied;
        final View rowPhone;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAvatar = itemView.findViewById(R.id.tv_supplier_avatar);
            tvName = itemView.findViewById(R.id.tv_supplier_name);
            tvCompany = itemView.findViewById(R.id.tv_supplier_company);
            tvStatusPill = itemView.findViewById(R.id.tv_supplier_status_pill);
            tvModePill = itemView.findViewById(R.id.tv_supplier_mode_pill);
            tvPhone = itemView.findViewById(R.id.tv_supplier_phone);
            rowPhone = itemView.findViewById(R.id.row_supplier_phone);
            tvProductsCount = itemView.findViewById(R.id.tv_supplier_products_count);
            tvOwed = itemView.findViewById(R.id.tv_supplier_owed);
            tvTotalSupplied = itemView.findViewById(R.id.tv_supplier_total_supplied);
        }
    }
}
