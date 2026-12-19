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
import com.client.mystore.models.Category;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for clean text-only category navigation displayed in two horizontal rows
 * integrated inside the blue header.
 * Order: 1. الكل, 2. ⭐ المفضلة, 3. Other categories.
 */
public class CategoryChipAdapter extends RecyclerView.Adapter<CategoryChipAdapter.ViewHolder> {

    public static final long ID_ALL = -1;
    public static final long ID_FAVORITES = -2;

    public interface OnCategorySelectedListener {
        void onCategorySelected(Category category);
    }

    private final Context context;
    private final List<Category> categories = new ArrayList<>();
    private long selectedCategoryId = ID_ALL;
    private final OnCategorySelectedListener listener;

    public CategoryChipAdapter(Context context, OnCategorySelectedListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setCategories(List<Category> newCategories) {
        this.categories.clear();
        // 1. First item: الكل
        this.categories.add(new Category(ID_ALL, context.getString(R.string.filter_all)));
        // 2. Second item: ⭐ المفضلة
        this.categories.add(new Category(ID_FAVORITES, context.getString(R.string.filter_favorites)));
        // 3. Other categories
        if (newCategories != null) {
            this.categories.addAll(newCategories);
        }
        notifyDataSetChanged();
    }

    public void setSelectedCategoryId(long categoryId) {
        this.selectedCategoryId = categoryId;
        notifyDataSetChanged();
    }

    public long getSelectedCategoryId() {
        return selectedCategoryId;
    }

    public int getPositionForCategoryId(long categoryId) {
        for (int i = 0; i < categories.size(); i++) {
            if (categories.get(i).getId() == categoryId) {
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
        Category category = categories.get(position);
        holder.tvCategoryName.setText(category.getName());

        boolean isSelected = (category.getId() == selectedCategoryId);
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
            selectedCategoryId = category.getId();
            notifyDataSetChanged();
            if (listener != null) {
                listener.onCategorySelected(category);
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
