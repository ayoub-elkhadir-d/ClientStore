package com.client.mystore.adapters;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.utils.ThemeManager;
import com.google.android.material.card.MaterialCardView;

import java.util.List;

/**
 * Adapter for displaying the 3 official MyStore theme preview cards
 * (Ocean Blue, Emerald Green, Royal Violet).
 */
public class ThemeAdapter extends RecyclerView.Adapter<ThemeAdapter.ViewHolder> {

    public interface OnThemeSelectedListener {
        void onThemeSelected(ThemeManager.ThemeItem theme);
    }

    private final Context context;
    private final List<ThemeManager.ThemeItem> themes;
    private String selectedThemeId;
    private final OnThemeSelectedListener listener;

    public ThemeAdapter(Context context, String selectedThemeId, OnThemeSelectedListener listener) {
        this.context = context;
        this.themes = ThemeManager.getThemes();
        this.selectedThemeId = ThemeManager.normalizeThemeId(selectedThemeId);
        this.listener = listener;
    }

    public void setSelectedThemeId(String themeId) {
        this.selectedThemeId = ThemeManager.normalizeThemeId(themeId);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_theme_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ThemeManager.ThemeItem theme = themes.get(position);
        ThemeManager.ThemePalette pal = theme.palette;
        float density = context.getResources().getDisplayMetrics().density;

        holder.tvThemeName.setText(theme.nameResId);

        // Mini header gradient preview
        GradientDrawable headerBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{pal.headerGradientStart, pal.headerGradientEnd});
        float topRadius = 14f * density;
        headerBg.setCornerRadii(new float[]{topRadius, topRadius, topRadius, topRadius, 0f, 0f, 0f, 0f});
        holder.viewHeaderPreview.setBackground(headerBg);

        // Palette circles: Main, Dark, Light
        setCircleColor(holder.viewPrimary, pal.primary);
        setCircleColor(holder.viewSecondary, pal.primaryDark);
        setCircleColor(holder.viewBg, pal.primaryLight);

        // Mini button preview
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setShape(GradientDrawable.RECTANGLE);
        btnBg.setCornerRadius(12f * density);
        btnBg.setColor(pal.primary);
        holder.tvBtnPreview.setBackground(btnBg);

        boolean isSelected = theme.key.equals(selectedThemeId);
        if (isSelected) {
            holder.cardTheme.setStrokeColor(pal.primary);
            holder.cardTheme.setStrokeWidth(Math.round(2.5f * density));
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setShape(GradientDrawable.RECTANGLE);
            badgeBg.setCornerRadius(999f);
            badgeBg.setColor(pal.primaryLight);
            holder.tvSelectedBadge.setBackground(badgeBg);
            holder.tvSelectedBadge.setTextColor(pal.primaryDark);
            holder.tvSelectedBadge.setVisibility(View.VISIBLE);
        } else {
            holder.cardTheme.setStrokeColor(ContextCompat.getColor(context, R.color.card_stroke));
            holder.cardTheme.setStrokeWidth(Math.round(1.0f * density));
            holder.tvSelectedBadge.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (!theme.key.equals(selectedThemeId)) {
                selectedThemeId = theme.key;
                notifyDataSetChanged();
            }
            if (listener != null) {
                listener.onThemeSelected(theme);
            }
        });
    }

    private void setCircleColor(View view, int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        drawable.setStroke(1, Color.parseColor("#33000000"));
        view.setBackground(drawable);
    }

    @Override
    public int getItemCount() {
        return themes.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView cardTheme;
        View viewHeaderPreview;
        View viewPrimary;
        View viewSecondary;
        View viewBg;
        TextView tvBtnPreview;
        TextView tvThemeName;
        TextView tvSelectedBadge;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardTheme = itemView.findViewById(R.id.card_theme);
            viewHeaderPreview = itemView.findViewById(R.id.view_theme_header_preview);
            viewPrimary = itemView.findViewById(R.id.view_color_primary);
            viewSecondary = itemView.findViewById(R.id.view_color_secondary);
            viewBg = itemView.findViewById(R.id.view_color_bg);
            tvBtnPreview = itemView.findViewById(R.id.tv_theme_btn_preview);
            tvThemeName = itemView.findViewById(R.id.tv_theme_name);
            tvSelectedBadge = itemView.findViewById(R.id.tv_theme_selected);
        }
    }
}
