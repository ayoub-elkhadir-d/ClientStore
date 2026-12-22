package com.client.mystore.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.SupplierTransaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adapter for supplier financial ledger transactions (goods received, payments, linked sale notes).
 */
public class SupplierTransactionAdapter extends RecyclerView.Adapter<SupplierTransactionAdapter.ViewHolder> {

    public interface OnReceiptClickListener {
        void onReceiptClick(SupplierTransaction tx);
    }

    private final Context context;
    private final List<SupplierTransaction> items = new ArrayList<>();
    private final OnReceiptClickListener receiptListener;

    public SupplierTransactionAdapter(Context context, OnReceiptClickListener receiptListener) {
        this.context = context;
        this.receiptListener = receiptListener;
    }

    public void setTransactions(List<SupplierTransaction> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_supplier_transaction, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        SupplierTransaction tx = items.get(position);
        h.tvDate.setText(tx.getTransactionDate().isEmpty() ? "—" : tx.getTransactionDate());
        h.tvRunningBalance.setText(context.getString(R.string.supplier_running_balance_format, tx.getRunningBalance()));

        String type = tx.getType();
        if (SupplierTransaction.TYPE_GOODS_RECEIVED.equals(type)) {
            h.tvTypeBadge.setText(R.string.supplier_tx_goods);
            h.tvTypeBadge.setBackgroundResource(R.drawable.bg_status_pill_primary);
            h.tvTypeBadge.setTextColor(com.client.mystore.utils.ThemeManager.primaryDeep(context));
            h.tvAmount.setText(String.format(Locale.US, "+ %.2f د.م", tx.getAmount()));
            h.tvAmount.setTextColor(com.client.mystore.utils.ThemeManager.primary(context));
        } else if (SupplierTransaction.TYPE_PAYMENT.equals(type)) {
            h.tvTypeBadge.setText(R.string.supplier_tx_payment);
            h.tvTypeBadge.setBackgroundResource(R.drawable.bg_status_pill_success);
            h.tvTypeBadge.setTextColor(ContextCompat.getColor(context, R.color.stitch_on_secondary_container));
            h.tvAmount.setText(String.format(Locale.US, "- %.2f د.م", tx.getAmount()));
            h.tvAmount.setTextColor(ContextCompat.getColor(context, R.color.stitch_secondary));
        } else {
            h.tvTypeBadge.setText(R.string.supplier_tx_sale_info);
            h.tvTypeBadge.setBackgroundResource(R.drawable.bg_status_pill_neutral);
            h.tvTypeBadge.setTextColor(ContextCompat.getColor(context, R.color.stitch_on_surface_variant));
            h.tvAmount.setText(String.format(Locale.US, "%.2f د.م", tx.getAmount()));
            h.tvAmount.setTextColor(ContextCompat.getColor(context, R.color.stitch_on_surface_variant));
        }

        String note = tx.getNote();
        if (SupplierTransaction.TYPE_PAYMENT.equals(type)) {
            String method = tx.getPaymentMethod();
            note = note.isEmpty() ? method : (method + " • " + note);
        }
        h.tvNote.setText(note.isEmpty() ? "—" : note);

        if (tx.hasReceiptImage()) {
            h.ivReceipt.setVisibility(View.VISIBLE);
            h.itemView.setOnClickListener(v -> {
                if (receiptListener != null) receiptListener.onReceiptClick(tx);
            });
        } else {
            h.ivReceipt.setVisibility(View.GONE);
            h.itemView.setOnClickListener(null);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTypeBadge, tvDate, tvAmount, tvNote, tvRunningBalance;
        final ImageView ivReceipt;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTypeBadge = itemView.findViewById(R.id.tv_tx_type_badge);
            tvDate = itemView.findViewById(R.id.tv_tx_date);
            tvAmount = itemView.findViewById(R.id.tv_tx_amount);
            tvNote = itemView.findViewById(R.id.tv_tx_note);
            tvRunningBalance = itemView.findViewById(R.id.tv_tx_running_balance);
            ivReceipt = itemView.findViewById(R.id.iv_tx_receipt);
        }
    }
}
