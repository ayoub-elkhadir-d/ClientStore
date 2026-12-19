package com.client.mystore.adapters;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for horizontal invoice category navigation displayed in two horizontal rows
 * integrated inside the blue header.
 * Order: 1. الكل, 2. ⭐ المفضلة, 3. Other categories.
 */
public class InvoiceCategoryAdapter extends RecyclerView.Adapter<InvoiceCategoryAdapter.ViewHolder> {

    public static final int POSITION_ALL = 0;
    public static final int POSITION_FAVORITES = 1;

    public interface OnInvoiceCategorySelectedListener {
        void onInvoiceCategorySelected(int position, String categoryName, boolean isFavorites);
    }

    private final Context context;
    private final List<String> categories = new ArrayList<>();
    private int selectedPosition = POSITION_ALL;
    private final OnInvoiceCategorySelectedListener listener;

    public InvoiceCategoryAdapter(Context context, OnInvoiceCategorySelectedListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setCategories(List<String> list) {
        this.categories.clear();
        // 1. First item: الكل
        this.categories.add(context.getString(R.string.filter_all));
        // 2. Second item: ⭐ المفضلة
        this.categories.add(context.getString(R.string.filter_favorites));
        // 3. Other categories
        if (list != null) {
            for (String cat : list) {
                if (cat != null && !cat.trim().isEmpty() && !this.categories.contains(cat.trim())) {
                    this.categories.add(cat.trim());
                }
            }
        }
        notifyDataSetChanged();
    }

    public void setSelectedPosition(int position) {
        this.selectedPosition = position;
        notifyDataSetChanged();
    }

    public int getSelectedPosition() {
        return selectedPosition;
    }

    public void setSelectedCategory(String categoryName) {
        if (categoryName == null) {
            this.selectedPosition = POSITION_ALL;
        } else {
            int pos = getPositionForCategory(categoryName);
            this.selectedPosition = (pos >= 0) ? pos : POSITION_ALL;
        }
        notifyDataSetChanged();
    }

    public int getPositionForCategory(String categoryName) {
        if (categoryName == null) return POSITION_ALL;
        for (int i = 0; i < categories.size(); i++) {
            if (categoryName.equalsIgnoreCase(categories.get(i))) {
                return i;
            }
        }
        return -1;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_category_chip, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String categoryName = categories.get(position);
        holder.tvCategoryName.setText(categoryName);

        boolean isSelected = (position == selectedPosition);
        float density = context.getResources().getDisplayMetrics().density;

        if (isSelected) {
            holder.cardCategoryPill.setCardBackgroundColor(Color.WHITE);
            holder.cardCategoryPill.setStrokeColor(Color.WHITE);
            holder.cardCategoryPill.setCardElevation(2f * density);
            holder.tvCategoryName.setTextColor(ContextCompat.getColor(context, R.color.header_bg));
            holder.tvCategoryName.setTypeface(null, Typeface.BOLD);
        } else {
            holder.cardCategoryPill.setCardBackgroundColor(Color.parseColor("#26FFFFFF"));
            holder.cardCategoryPill.setStrokeColor(Color.parseColor("#33FFFFFF"));
            holder.cardCategoryPill.setCardElevation(0f);
            holder.tvCategoryName.setTextColor(Color.WHITE);
            holder.tvCategoryName.setTypeface(null, Typeface.NORMAL);
        }

        holder.itemView.setOnClickListener(v -> {
            int currentPos = holder.getAdapterPosition();
            if (currentPos == RecyclerView.NO_POSITION) return;
            selectedPosition = currentPos;
            notifyDataSetChanged();
            if (listener != null) {
                boolean isFavorites = (currentPos == POSITION_FAVORITES);
                String actualCategory = (currentPos > POSITION_FAVORITES && currentPos < categories.size())
                        ? categories.get(currentPos) : null;
                listener.onInvoiceCategorySelected(currentPos, actualCategory, isFavorites);
            }
        });
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView cardCategoryPill;
        TextView tvCategoryName;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardCategoryPill = itemView.findViewById(R.id.card_category_pill);
            tvCategoryName = itemView.findViewById(R.id.tv_category_name);
        }
    }
}
