package com.client.mystore.adapters;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.database.AnalyticsDao;
import com.client.mystore.models.Product;
import com.client.mystore.utils.ImageUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Horizontal adapter for the "المنتجات الأكثر مبيعاً" (Best-Selling Products) section,
 * backed by real sales invoice quantities.
 */
public class BestSellingProductAdapter extends RecyclerView.Adapter<BestSellingProductAdapter.ViewHolder> {

    public static class Entry {
        public final AnalyticsDao.TopProductStat stat;
        public final Product product;

        public Entry(AnalyticsDao.TopProductStat stat, Product product) {
            this.stat = stat;
            this.product = product;
        }
    }

    public interface OnBestProductClickListener {
        void onBestProductClick(long productId);
    }

    private final Context context;
    private final List<Entry> entries = new ArrayList<>();
    private final OnBestProductClickListener listener;

    public BestSellingProductAdapter(Context context, OnBestProductClickListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<AnalyticsDao.TopProductStat> stats, Map<Long, Product> productMap) {
        entries.clear();
        if (stats != null && productMap != null) {
            for (AnalyticsDao.TopProductStat s : stats) {
                Product p = productMap.get(s.productId);
                if (p != null && s.unitsSold > 0) {
                    entries.add(new Entry(s, p));
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_best_selling_product, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        Entry entry = entries.get(position);
        h.tvRank.setText("#" + (position + 1));
        h.tvName.setText(entry.product.getName());
        h.tvSold.setText(context.getString(R.string.products_sold_units_format, entry.stat.unitsSold));

        String path = entry.product.getImagePath();
        Bitmap bmp = (path != null && !path.trim().isEmpty())
                ? ImageUtils.loadThumbnail(path.trim(), 200, 200)
                : null;
        if (bmp != null) {
            h.ivImg.setImageBitmap(bmp);
            h.ivImg.setVisibility(View.VISIBLE);
            h.ivPlaceholder.setVisibility(View.GONE);
        } else {
            h.ivImg.setImageDrawable(null);
            h.ivImg.setVisibility(View.INVISIBLE);
            h.ivPlaceholder.setVisibility(View.VISIBLE);
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onBestProductClick(entry.product.getId());
            }
        });
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivImg;
        final ImageView ivPlaceholder;
        final TextView tvRank;
        final TextView tvName;
        final TextView tvSold;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImg = itemView.findViewById(R.id.iv_best_prod_img);
            ivPlaceholder = itemView.findViewById(R.id.iv_best_prod_placeholder);
            tvRank = itemView.findViewById(R.id.tv_best_rank_badge);
            tvName = itemView.findViewById(R.id.tv_best_prod_name);
            tvSold = itemView.findViewById(R.id.tv_best_prod_sold);
        }
    }
}
