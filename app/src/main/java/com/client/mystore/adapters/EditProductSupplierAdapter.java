package com.client.mystore.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.ProductSupplierSummary;

import java.util.List;
import java.util.Locale;

/**
 * Adapter displaying all suppliers associated with a product in Add/Edit Product
 * and in the Smart Supplier Selection Bottom Sheet during stock increases.
 */
public class EditProductSupplierAdapter extends RecyclerView.Adapter<EditProductSupplierAdapter.VH> {

    public interface OnActionListener {
        void onSupplierClicked(ProductSupplierSummary summary);
        void onRemoveClicked(ProductSupplierSummary summary);
    }

    private final Context context;
    private final List<ProductSupplierSummary> items;
    private final boolean allowRemove;
    private final OnActionListener listener;

    public EditProductSupplierAdapter(Context context, List<ProductSupplierSummary> items,
                                      boolean allowRemove, OnActionListener listener) {
        this.context = context;
        this.items = items;
        this.allowRemove = allowRemove;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_edit_product_supplier, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ProductSupplierSummary item = items.get(position);
        h.tvName.setText(item.getSupplierName().isEmpty() ? ("#" + item.getSupplierId()) : item.getSupplierName());
        h.tvMode.setText(item.isDeferredOnSale() ? "دفع بعد البيع" : "دفع فوري");

        StringBuilder meta = new StringBuilder();
        if (!item.getSupplierPhone().isEmpty()) {
            meta.append(item.getSupplierPhone());
        }
        if (item.getLatestUnitCost() > 0) {
            if (meta.length() > 0) meta.append(" • ");
            meta.append(String.format(Locale.US, "سعر الشراء: %.2f د.م", item.getLatestUnitCost()));
        }
        if (meta.length() > 0) meta.append(" • ");
        meta.append(String.format(Locale.US, "المتبقي: %d", item.getTotalRemainingQty()));

        h.tvMeta.setText(meta.toString());

        h.btnRemove.setVisibility(allowRemove ? View.VISIBLE : View.GONE);
        h.btnRemove.setOnClickListener(v -> {
            if (listener != null) listener.onRemoveClicked(item);
        });
        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onSupplierClicked(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvName, tvMode, tvMeta;
        final ImageButton btnRemove;

        VH(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_eps_name);
            tvMode = itemView.findViewById(R.id.tv_eps_mode);
            tvMeta = itemView.findViewById(R.id.tv_eps_meta);
            btnRemove = itemView.findViewById(R.id.btn_eps_remove);
        }
    }
}
