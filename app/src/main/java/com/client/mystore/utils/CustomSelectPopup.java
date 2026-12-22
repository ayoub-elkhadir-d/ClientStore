package com.client.mystore.utils;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable custom-designed MyStore dropdown popup replacing default Android Spinner/PopupMenu popups.
 * Supports icons, subtitles, active blue highlight + checkmark, optional search for long lists,
 * intelligent width/height positioning, and full RTL/LTR support.
 */
public final class CustomSelectPopup {

    public static final class Option {
        public final int index;
        public final String title;
        public final String subtitle;
        @DrawableRes
        public final int iconRes;

        public Option(int index, String title) {
            this(index, title, "", 0);
        }

        public Option(int index, String title, String subtitle, @DrawableRes int iconRes) {
            this.index = index;
            this.title = title != null ? title : "";
            this.subtitle = subtitle != null ? subtitle : "";
            this.iconRes = iconRes;
        }
    }

    public interface OnOptionSelectedListener {
        void onOptionSelected(Option option);
    }

    private CustomSelectPopup() {
    }

    public static void show(@NonNull View anchor,
                            @Nullable String title,
                            @NonNull List<Option> options,
                            int selectedIndex,
                            boolean matchAnchorWidth,
                            @NonNull OnOptionSelectedListener listener) {
        show(anchor, title, options, selectedIndex, matchAnchorWidth, listener, null);
    }

    public static void show(@NonNull View anchor,
                            @Nullable String title,
                            @NonNull List<Option> options,
                            int selectedIndex,
                            boolean matchAnchorWidth,
                            @NonNull OnOptionSelectedListener listener,
                            @Nullable Runnable onDismiss) {
        if (options.isEmpty()) return;
        Context ctx = anchor.getContext();
        float dp = ctx.getResources().getDisplayMetrics().density;

        View content = LayoutInflater.from(ctx).inflate(R.layout.popup_custom_select, null);
        ButtonPressAnimator.attachToPopupRoot(content);

        TextView tvTitle = content.findViewById(R.id.tv_select_popup_title);
        if (title != null && !title.trim().isEmpty()) {
            tvTitle.setText(title.trim());
            tvTitle.setVisibility(View.VISIBLE);
        }

        EditText etSearch = content.findViewById(R.id.et_select_popup_search);
        TextView tvEmpty = content.findViewById(R.id.tv_select_popup_empty);
        RecyclerView rv = content.findViewById(R.id.rv_select_popup_options);
        rv.setLayoutManager(new LinearLayoutManager(ctx));

        final List<Option> filtered = new ArrayList<>(options);
        final PopupWindow[] popupHolder = new PopupWindow[1];

        OptionAdapter adapter = new OptionAdapter(ctx, filtered, selectedIndex, opt -> {
            if (popupHolder[0] != null) popupHolder[0].dismiss();
            listener.onOptionSelected(opt);
        });
        rv.setAdapter(adapter);

        boolean enableSearch = options.size() >= 8;
        if (enableSearch) {
            etSearch.setVisibility(View.VISIBLE);
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override
                public void afterTextChanged(Editable s) {
                    String q = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                    filtered.clear();
                    for (Option o : options) {
                        if (q.isEmpty()
                                || o.title.toLowerCase(Locale.ROOT).contains(q)
                                || o.subtitle.toLowerCase(Locale.ROOT).contains(q)) {
                            filtered.add(o);
                        }
                    }
                    adapter.notifyDataSetChanged();
                    tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
                    rv.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
                }
            });
        }

        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
        int marginPx = Math.round(14 * dp);
        int minW = Math.round(192 * dp);
        int maxW = screenW - marginPx * 2;
        int popupW = matchAnchorWidth
                ? Math.max(minW, Math.min(maxW, anchor.getWidth()))
                : Math.min(maxW, Math.max(minW, Math.round(236 * dp)));

        int maxListH = Math.round(260 * dp);
        ViewGroup.LayoutParams rvLp = rv.getLayoutParams();
        if (options.size() > 5) {
            rvLp.height = maxListH;
            rv.setLayoutParams(rvLp);
        }

        content.measure(
                View.MeasureSpec.makeMeasureSpec(popupW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(Math.round(screenH * 0.65f), View.MeasureSpec.AT_MOST));
        int popH = content.getMeasuredHeight();

        PopupWindow popup = new PopupWindow(content, popupW, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popupHolder[0] = popup;
        popup.setOutsideTouchable(true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setElevation(12f);
        if (onDismiss != null) {
            popup.setOnDismissListener(onDismiss::run);
        }

        int[] loc = new int[2];
        anchor.getLocationInWindow(loc);
        int anchorBottom = loc[1] + anchor.getHeight();
        int spaceBelow = screenH - anchorBottom - Math.round(24 * dp);
        int y = (spaceBelow >= popH || spaceBelow >= loc[1])
                ? anchorBottom + Math.round(4 * dp)
                : Math.max(marginPx, loc[1] - popH - Math.round(4 * dp));

        boolean isRtl = anchor.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int x = isRtl ? (loc[0] + anchor.getWidth() - popupW) : loc[0];
        x = Math.max(marginPx, Math.min(screenW - popupW - marginPx, x));

        popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y);
    }

    private static final class OptionAdapter extends RecyclerView.Adapter<OptionAdapter.VH> {
        private final Context ctx;
        private final List<Option> items;
        private final int selectedIndex;
        private final OnOptionSelectedListener listener;
        private final GradientDrawable selectedBg;

        OptionAdapter(Context ctx, List<Option> items, int selectedIndex, OnOptionSelectedListener listener) {
            this.ctx = ctx;
            this.items = items;
            this.selectedIndex = selectedIndex;
            this.listener = listener;
            float dp = ctx.getResources().getDisplayMetrics().density;
            this.selectedBg = new GradientDrawable();
            this.selectedBg.setColor(ThemeManager.primarySoft(ctx));
            this.selectedBg.setCornerRadius(12f * dp);
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_custom_select_option, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Option opt = items.get(position);
            boolean selected = opt.index == selectedIndex;

            h.tvTitle.setText(opt.title);
            h.tvTitle.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
            int primary = ThemeManager.primary(ctx);
            int normalText = ContextCompat.getColor(ctx, R.color.stitch_on_surface);
            int muted = ContextCompat.getColor(ctx, R.color.stitch_on_surface_variant);
            h.tvTitle.setTextColor(selected ? primary : normalText);

            if (!opt.subtitle.isEmpty()) {
                h.tvSubtitle.setText(opt.subtitle);
                h.tvSubtitle.setVisibility(View.VISIBLE);
            } else {
                h.tvSubtitle.setVisibility(View.GONE);
            }

            if (opt.iconRes != 0) {
                h.ivIcon.setImageResource(opt.iconRes);
                h.ivIcon.setImageTintList(ColorStateList.valueOf(selected ? primary : muted));
                h.ivIcon.setVisibility(View.VISIBLE);
            } else {
                h.ivIcon.setVisibility(View.GONE);
            }

            h.ivCheck.setVisibility(selected ? View.VISIBLE : View.GONE);
            if (selected) {
                h.row.setBackground(selectedBg);
            } else {
                android.util.TypedValue outValue = new android.util.TypedValue();
                ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
                h.row.setBackgroundResource(outValue.resourceId);
            }

            h.itemView.setOnClickListener(v -> listener.onOptionSelected(opt));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static final class VH extends RecyclerView.ViewHolder {
            final View row;
            final ImageView ivIcon, ivCheck;
            final TextView tvTitle, tvSubtitle;

            VH(@NonNull View itemView) {
                super(itemView);
                row = itemView.findViewById(R.id.row_select_option);
                ivIcon = itemView.findViewById(R.id.iv_select_option_icon);
                ivCheck = itemView.findViewById(R.id.iv_select_option_check);
                tvTitle = itemView.findViewById(R.id.tv_select_option_title);
                tvSubtitle = itemView.findViewById(R.id.tv_select_option_subtitle);
            }
        }
    }
}
