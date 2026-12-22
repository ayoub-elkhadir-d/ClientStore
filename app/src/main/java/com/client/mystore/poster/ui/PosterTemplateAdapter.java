package com.client.mystore.poster.ui;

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
import com.client.mystore.models.Product;
import com.client.mystore.poster.engine.PosterDocumentRenderer;
import com.client.mystore.poster.engine.PosterTemplateFactory;
import com.client.mystore.poster.model.PosterConfig;
import com.client.mystore.poster.model.PosterDocument;
import com.client.mystore.poster.model.PosterStyle;
import com.client.mystore.utils.LocaleManager;
import com.client.mystore.utils.StoreProfileManager;

import java.util.List;

/**
 * Displays the 15+ distinct poster styles with live rendered previews.
 */
public class PosterTemplateAdapter extends RecyclerView.Adapter<PosterTemplateAdapter.Holder> {

    public interface OnStyleClickListener {
        void onStyleClick(PosterStyle style);
    }

    private final Context context;
    private final List<PosterStyle> styles;
    private final Product product;
    private final StoreProfileManager store;
    private final OnStyleClickListener listener;
    private final String langCode;
    private final boolean rtl;

    public PosterTemplateAdapter(Context context, List<PosterStyle> styles,
                                 Product product, OnStyleClickListener listener) {
        this.context = context;
        this.styles = styles;
        this.product = product;
        this.store = StoreProfileManager.getInstance(context);
        this.listener = listener;
        this.langCode = LocaleManager.normalizeLanguageCode(
                context.getResources().getConfiguration().getLocales().get(0).getLanguage());
        this.rtl = LocaleManager.isRtl(context);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_poster_template, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        PosterStyle s = styles.get(position);
        h.tvName.setText(s.getLocalizedName(langCode));
        h.tvCategories.setText(s.suitableCategories);
        h.tvRatio.setText(s.defaultAspectRatio);
        h.tvChar.setText(s.darkCharacter ? R.string.poster_char_dark : R.string.poster_char_light);

        PosterConfig cfg = new PosterConfig();
        cfg.aspectRatio = s.defaultAspectRatio;
        PosterDocument previewDoc = PosterTemplateFactory.createFromStyle(s, product, cfg, store, 1.0f, rtl);
        Bitmap bmp = PosterDocumentRenderer.render(context, previewDoc, 360, null, false);
        h.ivPreview.setImageBitmap(bmp);

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onStyleClick(s);
        });
    }

    @Override
    public int getItemCount() {
        return styles.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView ivPreview;
        final TextView tvName;
        final TextView tvCategories;
        final TextView tvRatio;
        final TextView tvChar;

        Holder(@NonNull View itemView) {
            super(itemView);
            ivPreview = itemView.findViewById(R.id.iv_template_preview);
            tvName = itemView.findViewById(R.id.tv_template_name);
            tvCategories = itemView.findViewById(R.id.tv_template_categories);
            tvRatio = itemView.findViewById(R.id.tv_template_ratio);
            tvChar = itemView.findViewById(R.id.tv_template_character);
        }
    }
}
