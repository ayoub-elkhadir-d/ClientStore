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
 * Adapter for horizontal Credit category navigation displayed in two horizontal rows
 * integrated inside the blue header.
 * Order: 1. الكل, 2. ⭐ المفضلة, 3. كريدي كنسالو, 4. كريدي عليا, 5. المستحقة قريباً.
 */
public class CreditCategoryAdapter extends RecyclerView.Adapter<CreditCategoryAdapter.ViewHolder> {

    public static final int FILTER_ALL = 0;
    public static final int FILTER_FAVORITES = 1;
    public static final int FILTER_LENT = 2;
    public static final int FILTER_BORROWED = 3;
    public static final int FILTER_DUE = 4;

    public static class FilterItem {
        public final int id;
        public final String name;

        public FilterItem(int id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    public interface OnCreditFilterSelectedListener {
        void onCreditFilterSelected(int filterId);
    }

    private final Context context;
    private final List<FilterItem> filterList = new ArrayList<>();
    private int selectedFilterId = FILTER_ALL;
    private final OnCreditFilterSelectedListener listener;

    public CreditCategoryAdapter(Context context, OnCreditFilterSelectedListener listener) {
        this.context = context;
        this.listener = listener;

        // Populate the 5 credit categories in exact required order
        filterList.add(new FilterItem(FILTER_ALL, context.getString(R.string.filter_all)));
        filterList.add(new FilterItem(FILTER_FAVORITES, context.getString(R.string.filter_favorites)));
        filterList.add(new FilterItem(FILTER_LENT, context.getString(R.string.credit_lent_title)));
        filterList.add(new FilterItem(FILTER_BORROWED, context.getString(R.string.credit_borrowed_title)));
        filterList.add(new FilterItem(FILTER_DUE, context.getString(R.string.tab_due_soon)));
    }

    public void setSelectedFilterId(int filterId) {
        this.selectedFilterId = filterId;
        notifyDataSetChanged();
    }

    public int getSelectedFilterId() {
        return selectedFilterId;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_category_chip, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FilterItem item = filterList.get(position);
        holder.tvCategoryName.setText(item.name);

        boolean isSelected = (item.id == selectedFilterId);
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
            FilterItem clicked = filterList.get(currentPos);
            selectedFilterId = clicked.id;
            notifyDataSetChanged();
            if (listener != null) {
                listener.onCreditFilterSelected(clicked.id);
            }
        });
    }

    @Override
    public int getItemCount() {
        return filterList.size();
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
