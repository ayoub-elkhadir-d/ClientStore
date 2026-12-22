package com.client.mystore.adapters;

import android.graphics.Bitmap;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.SalesInvoiceItem;
import com.client.mystore.utils.ImageUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Editable line-item adapter for CreateSalesInvoiceActivity.
 * Supports thumbnail display, invoice-only name/price editing, editable numeric quantity, and deletion.
 */
public class InvoiceLineAdapter extends RecyclerView.Adapter<InvoiceLineAdapter.ViewHolder> {

    public interface OnLineChangedListener {
        void onLinesUpdated();
        void onTotalsChangedOnly();
        void onEditLine(int position, SalesInvoiceItem item);
    }

    private final List<SalesInvoiceItem> items;
    private final OnLineChangedListener listener;
    private final Map<Long, String> productImageMap = new HashMap<>();
    private final Map<Long, Integer> productStockMap = new HashMap<>();

    public InvoiceLineAdapter(List<SalesInvoiceItem> items, OnLineChangedListener listener) {
        this.items = items;
        this.listener = listener;
    }

    public void setProductMeta(long productId, String imagePath, int availableStock) {
        if (imagePath != null && !imagePath.trim().isEmpty()) {
            productImageMap.put(productId, imagePath.trim());
        }
        productStockMap.put(productId, availableStock);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_invoice_line, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        SalesInvoiceItem item = items.get(position);
        h.tvName.setText(item.getProductNameSnapshot());
        h.tvUnitPrice.setText(String.format(Locale.US, "%.2f د.م", item.getUnitPriceApplied()));

        String imagePath = item.getProductId() != null ? productImageMap.get(item.getProductId()) : null;
        Bitmap thumb = (imagePath != null) ? ImageUtils.loadThumbnail(imagePath, 160, 160) : null;
        if (thumb != null) {
            h.ivImage.setImageBitmap(thumb);
            h.ivImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        } else {
            h.ivImage.setImageResource(R.drawable.ic_image);
            h.ivImage.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        }

        h.bindingQty = true;
        h.etQty.setText(String.valueOf(item.getQuantity()));
        h.bindingQty = false;

        View.OnClickListener editClick = v -> {
            int pos = h.getAdapterPosition();
            if (pos >= 0 && pos < items.size() && listener != null) {
                listener.onEditLine(pos, items.get(pos));
            }
        };
        h.layoutEditTrigger.setOnClickListener(editClick);
        h.tvUnitPrice.setOnClickListener(editClick);

        h.btnMinus.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (pos < 0 || pos >= items.size()) return;
            SalesInvoiceItem current = items.get(pos);
            if (current.getQuantity() > 1) {
                current.setQuantity(current.getQuantity() - 1);
                h.bindingQty = true;
                h.etQty.setText(String.valueOf(current.getQuantity()));
                h.bindingQty = false;
                if (listener != null) listener.onTotalsChangedOnly();
            }
        });

        h.btnPlus.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (pos < 0 || pos >= items.size()) return;
            SalesInvoiceItem current = items.get(pos);
            int nextQty = current.getQuantity() + 1;
            Integer maxStock = current.getProductId() != null ? productStockMap.get(current.getProductId()) : null;
            if (maxStock != null && maxStock > 0 && nextQty > maxStock) {
                Toast.makeText(v.getContext(),
                        "الحد الأقصى للمخزون المتوفر هو " + maxStock, Toast.LENGTH_SHORT).show();
                return;
            }
            current.setQuantity(nextQty);
            h.bindingQty = true;
            h.etQty.setText(String.valueOf(current.getQuantity()));
            h.bindingQty = false;
            if (listener != null) listener.onTotalsChangedOnly();
        });

        h.btnRemove.setOnClickListener(v -> {
            int idx = h.getAdapterPosition();
            if (idx >= 0 && idx < items.size()) {
                items.remove(idx);
                notifyItemRemoved(idx);
                if (listener != null) listener.onLinesUpdated();
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivImage;
        final View layoutEditTrigger;
        final TextView tvName, tvUnitPrice;
        final EditText etQty;
        final View btnMinus, btnPlus, btnRemove;
        boolean bindingQty = false;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.iv_line_image);
            layoutEditTrigger = itemView.findViewById(R.id.layout_line_edit_trigger);
            tvName = itemView.findViewById(R.id.tv_line_name);
            tvUnitPrice = itemView.findViewById(R.id.tv_line_unit_price);
            etQty = itemView.findViewById(R.id.et_line_qty);
            btnMinus = itemView.findViewById(R.id.btn_line_minus);
            btnPlus = itemView.findViewById(R.id.btn_line_plus);
            btnRemove = itemView.findViewById(R.id.btn_line_remove);

            etQty.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    if (bindingQty) return;
                    int pos = getAdapterPosition();
                    if (pos < 0 || pos >= items.size()) return;
                    String raw = s.toString().trim();
                    if (raw.isEmpty()) return;
                    int parsed;
                    try {
                        parsed = Integer.parseInt(raw);
                    } catch (NumberFormatException e) {
                        return;
                    }
                    if (parsed <= 0) {
                        bindingQty = true;
                        etQty.setText("1");
                        etQty.setSelection(1);
                        bindingQty = false;
                        parsed = 1;
                    }
                    SalesInvoiceItem current = items.get(pos);
                    Integer maxStock = current.getProductId() != null ? productStockMap.get(current.getProductId()) : null;
                    if (maxStock != null && maxStock > 0 && parsed > maxStock) {
                        parsed = maxStock;
                        String clamped = String.valueOf(parsed);
                        bindingQty = true;
                        etQty.setText(clamped);
                        etQty.setSelection(clamped.length());
                        bindingQty = false;
                        Toast.makeText(itemView.getContext(),
                                "الحد الأقصى للمخزون المتوفر هو " + maxStock, Toast.LENGTH_SHORT).show();
                    }
                    if (current.getQuantity() != parsed) {
                        current.setQuantity(parsed);
                        if (listener != null) listener.onTotalsChangedOnly();
                    }
                }
            });

            etQty.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus) {
                    int pos = getAdapterPosition();
                    if (pos < 0 || pos >= items.size()) return;
                    SalesInvoiceItem current = items.get(pos);
                    String raw = etQty.getText().toString().trim();
                    if (raw.isEmpty() || "0".equals(raw)) {
                        bindingQty = true;
                        etQty.setText(String.valueOf(current.getQuantity()));
                        bindingQty = false;
                    }
                }
            });
        }
    }
}
