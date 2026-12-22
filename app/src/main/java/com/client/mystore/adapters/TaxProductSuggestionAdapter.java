package com.client.mystore.adapters;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.Product;

import java.io.File;
import java.util.List;
import java.util.Locale;

public class TaxProductSuggestionAdapter extends RecyclerView.Adapter<TaxProductSuggestionAdapter.VH> {

    public interface OnProductPickListener {
        void onPick(Product product);
    }

    private final List<Product> items;
    private final OnProductPickListener listener;

    public TaxProductSuggestionAdapter(List<Product> items, OnProductPickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_tax_product_suggestion, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Product p = items.get(position);
        h.tvName.setText(p.getName());
        h.tvPrice.setText(String.format(Locale.US, "%.2f DH", p.getSellingPrice()));
        double tva = p.getTvaRate() > 0 ? p.getTvaRate() : 20.0;
        h.tvMeta.setText(String.format(Locale.US, "المخزون: %d  •  TVA: %.0f%%",
                p.getStockQuantity(), tva));

        String imgPath = p.getImagePath();
        if (imgPath != null && !imgPath.isEmpty()) {
            File f = new File(imgPath);
            if (f.exists()) {
                com.bumptech.glide.Glide.with(h.ivThumb)
                        .load(f)
                        .override(120, 120)
                        .centerCrop()
                        .placeholder(R.drawable.ic_inventory_2)
                        .error(R.drawable.ic_inventory_2)
                        .into(h.ivThumb);
            } else {
                com.bumptech.glide.Glide.with(h.ivThumb).clear(h.ivThumb);
                h.ivThumb.setImageResource(R.drawable.ic_inventory_2);
            }
        } else {
            com.bumptech.glide.Glide.with(h.ivThumb).clear(h.ivThumb);
            h.ivThumb.setImageResource(R.drawable.ic_inventory_2);
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onPick(p);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView ivThumb;
        final TextView tvName;
        final TextView tvMeta;
        final TextView tvPrice;

        VH(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.iv_sug_thumb);
            tvName = itemView.findViewById(R.id.tv_sug_name);
            tvMeta = itemView.findViewById(R.id.tv_sug_meta);
            tvPrice = itemView.findViewById(R.id.tv_sug_price);
        }
    }
}
