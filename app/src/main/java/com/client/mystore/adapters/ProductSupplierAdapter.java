package com.client.mystore.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.ProductSupplierSummary;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adapter showing all suppliers who supplied a product, with their quantities and unit cost.
 */
public class ProductSupplierAdapter extends RecyclerView.Adapter<ProductSupplierAdapter.VH> {

    public interface OnSupplierClickListener {
        void onSupplierClick(ProductSupplierSummary summary);
    }

    private final Context context;
    private final OnSupplierClickListener listener;
    private final List<ProductSupplierSummary> items = new ArrayList<>();

    public ProductSupplierAdapter(Context context, OnSupplierClickListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<ProductSupplierSummary> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_product_supplier, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ProductSupplierSummary item = items.get(position);
        h.tvName.setText(item.getSupplierName().isEmpty() ? ("#" + item.getSupplierId()) : item.getSupplierName());
        h.tvMode.setText(item.isDeferredOnSale() ? "دفع بعد البيع" : "دفع فوري");
        h.tvQuantities.setText(String.format(Locale.US, "مورّد: %d • مباع: %d • متبقي: %d",
                item.getTotalSuppliedQty(), item.getTotalSoldQty(), item.getTotalRemainingQty()));
        double outstanding = Math.max(0.0, item.getTotalPayable() - item.getTotalPaid());
        if (outstanding > 0.004) {
            h.tvPrice.setText(String.format(Locale.US, "سعر الشراء: %.2f د.م • مستحق: %.2f د.م",
                    item.getLatestUnitCost(), outstanding));
        } else {
            h.tvPrice.setText(String.format(Locale.US, "سعر الشراء: %.2f د.م", item.getLatestUnitCost()));
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onSupplierClick(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvName, tvMode, tvQuantities, tvPrice;

        VH(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_ps_supplier_name);
            tvMode = itemView.findViewById(R.id.tv_ps_payment_mode);
            tvQuantities = itemView.findViewById(R.id.tv_ps_quantities);
            tvPrice = itemView.findViewById(R.id.tv_ps_price);
        }
    }
}
