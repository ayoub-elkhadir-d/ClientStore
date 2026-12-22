package com.client.mystore.utils;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.AdapterView;
import android.widget.AutoCompleteTextView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.SpinnerAdapter;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.client.mystore.R;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Replaces default Android {@link Spinner} and {@link AutoCompleteTextView} dropdown popups
 * with {@link CustomSelectPopup} and a unified, RTL/LTR-aware closed-state container featuring
 * balanced padding, a dedicated chevron area, and smooth 180° open/close chevron rotation.
 */
public final class CustomSelectDecorator {

    private static final int TAG_SELECT_DECORATED = 0x5354534C; // "STSL"
    private static final long CHEVRON_ROT_MS = 120L;
    private static final DecelerateInterpolator DECEL = new DecelerateInterpolator();

    private CustomSelectDecorator() {
    }

    public static void applyToRoot(@Nullable View root) {
        if (root == null) return;
        if (root instanceof Spinner) {
            attachToSpinner((Spinner) root);
            return;
        }
        if (root instanceof TextInputLayout) {
            TextInputLayout til = (TextInputLayout) root;
            if (til.getEditText() instanceof AutoCompleteTextView) {
                attachToAutoComplete(til, (AutoCompleteTextView) til.getEditText());
            }
            return;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                applyToRoot(vg.getChildAt(i));
            }
        }
    }

    public static void attachToSpinner(Spinner spinner) {
        if (spinner.getTag(TAG_SELECT_DECORATED) != null) return;
        spinner.setTag(TAG_SELECT_DECORATED, Boolean.TRUE);

        Context ctx = spinner.getContext();
        float dp = ctx.getResources().getDisplayMetrics().density;

        ViewGroup parent = (spinner.getParent() instanceof ViewGroup) ? (ViewGroup) spinner.getParent() : null;
        FrameLayout wrapper = new FrameLayout(ctx);
        wrapper.setBackgroundResource(R.drawable.bg_select_box);
        wrapper.setMinimumHeight(Math.round(48 * dp));

        if (parent != null) {
            int index = parent.indexOfChild(spinner);
            ViewGroup.LayoutParams origLp = spinner.getLayoutParams();
            wrapper.setLayoutParams(origLp);

            parent.removeViewAt(index);
            spinner.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            wrapper.addView(spinner);
            parent.addView(wrapper, index);
        } else {
            spinner.setBackgroundResource(R.drawable.bg_select_box);
        }

        spinner.setBackgroundColor(Color.TRANSPARENT);
        spinner.setPaddingRelative(
                Math.round(12 * dp), 0,
                Math.round(40 * dp), 0);

        ImageView chevron = new ImageView(ctx);
        int iconBox = Math.round(34 * dp);
        FrameLayout.LayoutParams chevLp = new FrameLayout.LayoutParams(iconBox, iconBox);
        chevLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        chevLp.setMarginEnd(Math.round(6 * dp));
        chevron.setLayoutParams(chevLp);
        chevron.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        chevron.setImageResource(R.drawable.ic_select_chevron);
        chevron.setImageTintList(ColorStateList.valueOf(ThemeManager.primary(ctx)));
        wrapper.addView(chevron);

        spinner.setOnTouchListener((v, event) -> {
            if (!spinner.isEnabled()) return false;
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                openPopupForSpinner(spinner, wrapper, chevron);
                return true;
            }
            return event.getActionMasked() == MotionEvent.ACTION_DOWN;
        });
    }

    private static void openPopupForSpinner(Spinner spinner, View container, ImageView chevron) {
        SpinnerAdapter adapter = spinner.getAdapter();
        if (adapter == null || adapter.getCount() == 0) return;

        List<CustomSelectPopup.Option> options = new ArrayList<>(adapter.getCount());
        for (int i = 0; i < adapter.getCount(); i++) {
            Object item = adapter.getItem(i);
            options.add(new CustomSelectPopup.Option(i, item != null ? item.toString() : ""));
        }

        container.setActivated(true);
        rotateChevron(chevron, 180f);

        boolean wide = container.getWidth() > Math.round(170 * spinner.getResources().getDisplayMetrics().density);
        CustomSelectPopup.show(
                container,
                null,
                options,
                spinner.getSelectedItemPosition(),
                wide,
                opt -> spinner.setSelection(opt.index),
                () -> {
                    container.setActivated(false);
                    rotateChevron(chevron, 0f);
                });
    }

    public static void attachToAutoComplete(TextInputLayout til, AutoCompleteTextView actv) {
        if (actv.getTag(TAG_SELECT_DECORATED) != null) return;
        actv.setTag(TAG_SELECT_DECORATED, Boolean.TRUE);

        Context ctx = til.getContext();
        til.setEndIconMode(TextInputLayout.END_ICON_CUSTOM);
        til.setEndIconDrawable(R.drawable.ic_select_chevron);
        til.setEndIconTintList(ColorStateList.valueOf(ThemeManager.primary(ctx)));

        actv.setInputType(InputType.TYPE_NULL);
        actv.setFocusable(false);
        actv.setCursorVisible(false);

        View endIcon = til.findViewById(com.google.android.material.R.id.text_input_end_icon);

        View.OnClickListener open = v -> {
            if (!actv.isEnabled()) return;
            android.widget.ListAdapter adapter = actv.getAdapter();
            if (adapter == null || adapter.getCount() == 0) return;

            String current = actv.getText() != null ? actv.getText().toString() : "";
            int selectedIdx = -1;
            List<CustomSelectPopup.Option> options = new ArrayList<>(adapter.getCount());
            for (int i = 0; i < adapter.getCount(); i++) {
                Object item = adapter.getItem(i);
                String text = item != null ? item.toString() : "";
                if (text.equals(current)) selectedIdx = i;
                options.add(new CustomSelectPopup.Option(i, text));
            }

            rotateChevron(endIcon, 180f);
            boolean wide = til.getWidth() > Math.round(170 * ctx.getResources().getDisplayMetrics().density);
            CustomSelectPopup.show(
                    til,
                    null,
                    options,
                    selectedIdx,
                    wide,
                    opt -> {
                        actv.setText(opt.title, false);
                        AdapterView.OnItemClickListener l = actv.getOnItemClickListener();
                        if (l != null) {
                            l.onItemClick(null, actv, opt.index, opt.index);
                        }
                    },
                    () -> rotateChevron(endIcon, 0f));
        };

        actv.setOnClickListener(open);
        til.setEndIconOnClickListener(open);
    }

    private static void rotateChevron(@Nullable View chevron, float targetDeg) {
        if (chevron == null) return;
        chevron.animate().cancel();
        chevron.animate()
                .rotation(targetDeg)
                .setDuration(CHEVRON_ROT_MS)
                .setInterpolator(DECEL)
                .start();
    }
}
