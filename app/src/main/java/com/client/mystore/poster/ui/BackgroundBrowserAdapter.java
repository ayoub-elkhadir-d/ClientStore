package com.client.mystore.poster.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.client.mystore.R;
import com.client.mystore.poster.bg.StudioBackgroundRenderer;
import com.client.mystore.poster.model.PosterBackground;
import com.client.mystore.utils.ThemeManager;
import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Responsive grid adapter for Poster Backgrounds.
 * Loads thumbnails via Glide (never decoding full-res images in RecyclerView cells).
 */
public class BackgroundBrowserAdapter extends RecyclerView.Adapter<BackgroundBrowserAdapter.BgViewHolder> {

    public interface OnBackgroundActionListener {
        void onBackgroundClicked(PosterBackground bg);
        void onFavoriteToggled(PosterBackground bg);
    }

    private final Context context;
    private final String lang;
    private final OnBackgroundActionListener listener;
    private final List<PosterBackground> items = new ArrayList<>();
    private String selectedAssetId;

    public BackgroundBrowserAdapter(Context context, String lang, OnBackgroundActionListener listener) {
        this.context = context;
        this.lang = lang;
        this.listener = listener;
    }

    public void submitList(List<PosterBackground> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public void setSelectedAssetId(String assetId) {
        this.selectedAssetId = assetId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BgViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_poster_background, parent, false);
        return new BgViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull BgViewHolder h, int position) {
        PosterBackground bg = items.get(position);
        h.tvTitle.setText(bg.getLocalizedTitle(lang));
        h.tvMeta.setText(String.format(Locale.US, "%d×%d • %s",
                bg.getWidth(), bg.getHeight(), bg.getAspectRatio()));

        boolean downloaded = bg.isDownloaded();
        if (downloaded && bg.getThumbPath() != null && new File(bg.getThumbPath()).exists()) {
            Glide.with(context)
                    .load(new File(bg.getThumbPath()))
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .centerCrop()
                    .into(h.ivThumb);
        } else {
            // Lightweight 160x200 preview thumbnail without decoding full 1080x1350 bitmap
            Bitmap preview = StudioBackgroundRenderer.render(bg, 160, 200);
            h.ivThumb.setImageBitmap(preview);
        }

        h.tvBadge.setText(downloaded ? R.string.poster_bg_status_downloaded : R.string.poster_bg_status_available);
        h.tvBadge.setBackgroundResource(downloaded ? R.drawable.bg_status_pill_success : R.drawable.bg_status_pill_neutral);
        h.tvBadge.setTextColor(ContextCompat.getColor(context,
                downloaded ? R.color.stitch_on_secondary_container : R.color.text_secondary));

        h.btnFav.setImageResource(bg.isFavorite() ? R.drawable.ic_star_filled : R.drawable.ic_star_outline);
        h.btnFav.setColorFilter(bg.isFavorite()
                ? ThemeManager.getThemeColor(context, R.attr.themePrimary)
                : ContextCompat.getColor(context, R.color.text_secondary));

        boolean isSelected = bg.getAssetId() != null && bg.getAssetId().equals(selectedAssetId);
        int borderColor = isSelected
                ? ThemeManager.getThemeColor(context, R.attr.themePrimary)
                : ContextCompat.getColor(context, R.color.stitch_outline_variant);
        h.card.setStrokeColor(borderColor);
        h.card.setStrokeWidth(isSelected ? 4 : 2);

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onBackgroundClicked(bg);
        });
        h.btnFav.setOnClickListener(v -> {
            if (listener != null) listener.onFavoriteToggled(bg);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class BgViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final ImageView ivThumb;
        final TextView tvBadge;
        final ImageButton btnFav;
        final TextView tvTitle;
        final TextView tvMeta;

        BgViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card_bg_item);
            ivThumb = itemView.findViewById(R.id.iv_bg_thumb);
            tvBadge = itemView.findViewById(R.id.tv_bg_download_badge);
            btnFav = itemView.findViewById(R.id.btn_bg_favorite);
            tvTitle = itemView.findViewById(R.id.tv_bg_title);
            tvMeta = itemView.findViewById(R.id.tv_bg_meta);
        }
    }
}
