package com.client.mystore.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.SupplierPurchase;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adapter for displaying a supplier's stock purchase batches and settlement status.
 */
public class SupplierPurchaseAdapter extends RecyclerView.Adapter<SupplierPurchaseAdapter.VH> {

    private final Context context;
    private final List<SupplierPurchase> items = new ArrayList<>();

    public SupplierPurchaseAdapter(Context context) {
        this.context = context;
    }

    public void setPurchases(List<SupplierPurchase> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_supplier_purchase, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        SupplierPurchase sp = items.get(position);
        h.tvProductName.setText(sp.getProductName().isEmpty() ? ("#" + sp.getProductId()) : sp.getProductName());

        h.tvQtyCost.setText(String.format(Locale.US, "%d × %.2f د.م = %.2f د.م",
                sp.getSuppliedQty(), sp.getUnitCost(), sp.getTotalCost()));

        h.tvSoldRemaining.setText(String.format(Locale.US, "مباع: %d • متبقي: %d",
                sp.getSoldQty(), sp.getRemainingQty()));
        h.tvDate.setText(sp.getPurchaseDate());

        String modeLabel = sp.isDeferredOnSale() ? "بعد البيع" : "فوري";
        h.tvPayableInfo.setText(String.format(Locale.US, "%s | المستحق: %.2f د.م • المدفوع: %.2f د.م",
                modeLabel, sp.getPayableGenerated(), sp.getAmountPaid()));

        String status = sp.getPaymentStatus();
        if (SupplierPurchase.STATUS_PAID.equals(status)) {
            h.tvStatus.setText("مدفوع");
            h.tvStatus.setBackgroundResource(R.drawable.bg_doc_blue_pill_solid);
            h.tvStatus.setTextColor(0xFFFFFFFF);
        } else if (SupplierPurchase.STATUS_PARTIAL.equals(status)) {
            h.tvStatus.setText("جزئي");
            h.tvStatus.setBackgroundResource(R.drawable.bg_doc_blue_pill_soft);
            h.tvStatus.setTextColor(com.client.mystore.utils.ThemeManager.primaryDeep(h.itemView.getContext()));
        } else {
            h.tvStatus.setText(sp.isDeferredOnSale() && sp.getPayableGenerated() <= 0.004 ? "بانتظار البيع" : "غير مدفوع");
            h.tvStatus.setBackgroundResource(R.drawable.bg_doc_blue_pill_outline);
            h.tvStatus.setTextColor(com.client.mystore.utils.ThemeManager.primaryDeep(h.itemView.getContext()));
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvProductName, tvStatus, tvQtyCost, tvSoldRemaining, tvDate, tvPayableInfo;

        VH(@NonNull View itemView) {
            super(itemView);
            tvProductName = itemView.findViewById(R.id.tv_sp_product_name);
            tvStatus = itemView.findViewById(R.id.tv_sp_status);
            tvQtyCost = itemView.findViewById(R.id.tv_sp_qty_cost);
            tvSoldRemaining = itemView.findViewById(R.id.tv_sp_sold_remaining);
            tvDate = itemView.findViewById(R.id.tv_sp_date);
            tvPayableInfo = itemView.findViewById(R.id.tv_sp_payable_info);
        }
    }
}
