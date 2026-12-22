package com.client.mystore.adapters;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

/**
 * Reusable single-row horizontal chip adapter for the global blue header.
 * Supports optional leading icons and crisp selected/unselected pill styling.
 */
public class HeaderQuickChipAdapter extends RecyclerView.Adapter<HeaderQuickChipAdapter.ViewHolder> {

    public static class ChipItem {
        public final int id;
        public final String label;
        @DrawableRes
        public final int iconRes;

        public ChipItem(int id, String label) {
            this(id, label, 0);
        }

        public ChipItem(int id, String label, @DrawableRes int iconRes) {
            this.id = id;
            this.label = label;
            this.iconRes = iconRes;
        }
    }

    public interface OnChipSelectedListener {
        void onChipSelected(int chipId);
    }

    private final Context context;
    private final List<ChipItem> items = new ArrayList<>();
    private final OnChipSelectedListener listener;
    private int selectedId = 0;

    public HeaderQuickChipAdapter(Context context, OnChipSelectedListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<ChipItem> newItems, int initialSelectedId) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        selectedId = initialSelectedId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_category_chip, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ChipItem item = items.get(position);
        holder.tvName.setText(item.label);
        boolean isSelected = item.id == selectedId;

        int activeBlue = com.client.mystore.utils.ThemeManager.primaryDark(context);
        int white = ContextCompat.getColor(context, R.color.white);

        if (isSelected) {
            holder.card.setCardBackgroundColor(white);
            holder.card.setStrokeWidth(0);
            holder.card.setCardElevation(3f);
            holder.tvName.setTextColor(activeBlue);
            if (holder.ivIcon != null) {
                holder.ivIcon.setColorFilter(activeBlue);
            }
        } else {
            holder.card.setCardBackgroundColor(Color.parseColor("#2BFFFFFF"));
            holder.card.setStrokeWidth(Math.round(context.getResources().getDisplayMetrics().density));
            holder.card.setStrokeColor(Color.parseColor("#55FFFFFF"));
            holder.card.setCardElevation(0f);
            holder.tvName.setTextColor(white);
            if (holder.ivIcon != null) {
                holder.ivIcon.setColorFilter(white);
            }
        }

        if (holder.ivIcon != null) {
            if (item.iconRes != 0) {
                holder.ivIcon.setVisibility(View.VISIBLE);
                holder.ivIcon.setImageResource(item.iconRes);
            } else {
                holder.ivIcon.setVisibility(View.GONE);
            }
        }

        holder.itemView.setOnClickListener(v -> {
            if (selectedId != item.id) {
                selectedId = item.id;
                notifyDataSetChanged();
            }
            if (listener != null) {
                listener.onChipSelected(item.id);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView tvName;
        final ImageView ivIcon;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card_category_pill);
            tvName = itemView.findViewById(R.id.tv_category_name);
            ivIcon = itemView.findViewById(R.id.iv_chip_icon);
        }
    }
}
