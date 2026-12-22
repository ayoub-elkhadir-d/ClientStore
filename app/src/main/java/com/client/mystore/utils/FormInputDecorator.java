package com.client.mystore.utils;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.client.mystore.R;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Global Input Design System helper ensuring every standard {@link TextInputLayout} and
 * dynamically generated dialog input shares:
 * - A visible localized label + small 16dp illustrative icon above the field
 * - 12dp rounded #F8FAFC surface with immediate primary-blue focus border & inline error display
 * - Full preservation of existing View IDs, TextWatchers, listeners, and business logic.
 */
public final class FormInputDecorator {

    private static final int TAG_DECORATED = 0x5354494E; // "STIN"

    private FormInputDecorator() {
    }

    /**
     * Traverses {@code root} and applies the unified labeled+icon input style to all
     * {@link TextInputLayout}s that have not already been decorated or opted out via XML
     * ({@code hintEnabled=false}).
     */
    public static void applyToRoot(@Nullable View root) {
        if (root == null) return;
        List<TextInputLayout> targets = new ArrayList<>();
        collectLayouts(root, targets);
        for (TextInputLayout til : targets) {
            decorateExisting(til);
        }
        CustomSelectDecorator.applyToRoot(root);
    }

    private static void collectLayouts(View view, List<TextInputLayout> out) {
        if (view instanceof TextInputLayout) {
            out.add((TextInputLayout) view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                collectLayouts(vg.getChildAt(i), out);
            }
        }
    }

    private static void decorateExisting(TextInputLayout til) {
        if (til.getTag(TAG_DECORATED) != null) return;
        til.setTag(TAG_DECORATED, Boolean.TRUE);

        // If XML already placed a label above (hintEnabled == false), only ensure consistent box styling.
        if (!til.isHintEnabled()) {
            applyBoxAppearance(til);
            return;
        }

        CharSequence hint = til.getHint();
        if (TextUtils.isEmpty(hint)) {
            applyBoxAppearance(til);
            return;
        }

        Context ctx = til.getContext();
        int iconRes = resolveIconForField(til, hint.toString());
        applyBoxAppearance(til);

        til.setHintEnabled(false);
        EditText et = til.getEditText();
        if (et != null && TextUtils.isEmpty(et.getHint())) {
            et.setHint(hint);
        }

        if (!(til.getParent() instanceof ViewGroup)) return;
        ViewGroup parent = (ViewGroup) til.getParent();
        int index = parent.indexOfChild(til);
        if (index < 0) return;

        // If til sits inside a horizontal LinearLayout with layout_weight, wrap til+label in a vertical LinearLayout
        // so the label sits cleanly ABOVE til without breaking horizontal row alignment.
        ViewGroup.LayoutParams origLp = til.getLayoutParams();
        LinearLayout labelRow = buildLabelRow(ctx, iconRes, hint);

        if (parent instanceof LinearLayout && ((LinearLayout) parent).getOrientation() == LinearLayout.HORIZONTAL) {
            LinearLayout wrapper = new LinearLayout(ctx);
            wrapper.setOrientation(LinearLayout.VERTICAL);
            wrapper.setLayoutParams(origLp);

            LinearLayout.LayoutParams childTilLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            til.setLayoutParams(childTilLp);

            parent.removeViewAt(index);
            wrapper.addView(labelRow);
            wrapper.addView(til);
            parent.addView(wrapper, index);
        } else {
            if (origLp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) origLp;
                ViewGroup.MarginLayoutParams lblLp = (ViewGroup.MarginLayoutParams) labelRow.getLayoutParams();
                lblLp.topMargin = mlp.topMargin;
                mlp.topMargin = 0;
                labelRow.setLayoutParams(lblLp);
                til.setLayoutParams(mlp);
            }
            parent.addView(labelRow, index);
        }
    }

    public static void applyBoxAppearance(TextInputLayout til) {
        Context ctx = til.getContext();
        float dp = ctx.getResources().getDisplayMetrics().density;
        float r = 12f * dp;
        til.setBoxCornerRadii(r, r, r, r);
        til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        til.setBoxBackgroundColor(ThemeManager.getPalette(ctx).inputBackground);
        ColorStateList stroke = ContextCompat.getColorStateList(ctx, R.color.selector_input_stroke);
        if (stroke != null) {
            til.setBoxStrokeColorStateList(stroke);
        }
        int primary = ThemeManager.primary(ctx);
        ColorStateList iconTint = ColorStateList.valueOf(primary);
        if (til.getStartIconDrawable() != null) {
            til.setStartIconTintList(iconTint);
        }
        if (til.getEndIconDrawable() != null) {
            til.setEndIconTintList(iconTint);
        }
        til.setBoxStrokeWidth(Math.round(1f * dp));
        til.setBoxStrokeWidthFocused(Math.round(1.8f * dp));
        til.setErrorEnabled(true);
    }

    /**
     * Creates a ready-to-use labeled + icon input container for dynamic Java dialogs.
     */
    public static LabeledInput createLabeledInput(Context ctx,
                                                  @DrawableRes int iconRes,
                                                  CharSequence label,
                                                  CharSequence hint,
                                                  int inputType) {
        float dp = ctx.getResources().getDisplayMetrics().density;
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        int padH = Math.round(16 * dp);
        int padV = Math.round(8 * dp);
        container.setPadding(padH, padV, padH, padV / 2);

        container.addView(buildLabelRow(ctx, iconRes, label));

        TextInputLayout til = new TextInputLayout(ctx, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        til.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        til.setHintEnabled(false);
        applyBoxAppearance(til);

        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        et.setHint(hint);
        if (inputType != 0) {
            et.setInputType(inputType);
        }
        til.addView(et);
        container.addView(til);
        return new LabeledInput(container, til, et);
    }

    public static final class LabeledInput {
        public final LinearLayout container;
        public final TextInputLayout layout;
        public final TextInputEditText editText;

        LabeledInput(LinearLayout container, TextInputLayout layout, TextInputEditText editText) {
            this.container = container;
            this.layout = layout;
            this.editText = editText;
        }
    }

    private static LinearLayout buildLabelRow(Context ctx, @DrawableRes int iconRes, CharSequence label) {
        float dp = ctx.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Math.round(4 * dp);
        row.setLayoutParams(lp);

        ImageView iv = new ImageView(ctx);
        int iconSize = Math.round(16 * dp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
        iv.setImageResource(iconRes);
        iv.setImageTintList(ColorStateList.valueOf(ThemeManager.primary(ctx)));
        row.addView(iv);

        TextView tv = new TextView(ctx);
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvLp.setMarginStart(Math.round(6 * dp));
        tv.setLayoutParams(tvLp);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(androidx.core.content.ContextCompat.getColor(
                ctx, com.client.mystore.R.color.text_primary));
        tv.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        row.addView(tv);

        return row;
    }

    @DrawableRes
    private static int resolveIconForField(TextInputLayout til, String hint) {
        String idName = "";
        if (til.getId() != View.NO_ID) {
            try {
                idName = til.getResources().getResourceEntryName(til.getId()).toLowerCase(Locale.US);
            } catch (Exception ignored) {
            }
        }
        EditText et = til.getEditText();
        if (et != null && et.getId() != View.NO_ID) {
            try {
                idName += " " + et.getResources().getResourceEntryName(et.getId()).toLowerCase(Locale.US);
            } catch (Exception ignored) {
            }
        }
        String combined = (idName + " " + hint).toLowerCase(Locale.ROOT);

        if (combined.contains("pass") || combined.contains("كلمة") || combined.contains("المرور")) {
            return R.drawable.ic_lock;
        }
        if (combined.contains("phone") || combined.contains("tel") || combined.contains("fax")
                || combined.contains("هاتف") || combined.contains("فاكس")) {
            return R.drawable.ic_call;
        }
        if (combined.contains("address") || combined.contains("adresse") || combined.contains("location")
                || combined.contains("عنوان") || combined.contains("مكان") || combined.contains("موقع")) {
            return R.drawable.ic_location_pin;
        }
        if (combined.contains("date") || combined.contains("expiry") || combined.contains("تاريخ") || combined.contains("صلاحية")) {
            return R.drawable.ic_calendar;
        }
        if (combined.contains("supplier") || combined.contains("مورد") || combined.contains("شركة") || combined.contains("company")) {
            return R.drawable.ic_local_shipping;
        }
        if (combined.contains("cust") || combined.contains("person") || combined.contains("client")
                || combined.contains("عميل") || combined.contains("شخص") || combined.contains("زبون")) {
            return R.drawable.ic_person;
        }
        if (combined.contains("store") || combined.contains("متجر") || combined.contains("بنك")
                || combined.contains("banque") || combined.contains("agence")) {
            return R.drawable.ic_store;
        }
        if (combined.contains("barcode") || combined.contains("sku") || combined.contains("code")
                || combined.contains("باركود") || combined.contains("رمز")) {
            return R.drawable.ic_qr_code_scanner;
        }
        if (combined.contains("price") || combined.contains("amount") || combined.contains("discount")
                || combined.contains("capital") || combined.contains("rib") || combined.contains("tva")
                || combined.contains("سعر") || combined.contains("ثمن") || combined.contains("مبلغ")
                || combined.contains("خصم") || combined.contains("رأس") || combined.contains("دفعة")) {
            return R.drawable.ic_payments;
        }
        if (combined.contains("invoice") || combined.contains("ice") || combined.contains("rc")
                || combined.contains("tp") || combined.contains("cnss") || combined.contains("ref")
                || combined.contains("فاتورة") || combined.contains("رقم") || combined.contains("ضريب")) {
            return R.drawable.ic_receipt;
        }
        if (combined.contains("cat") || combined.contains("type") || combined.contains("currency")
                || combined.contains("قسم") || combined.contains("عملة") || combined.contains("نوع")) {
            return R.drawable.ic_category;
        }
        if (combined.contains("width") || combined.contains("height") || combined.contains("margin")
                || combined.contains("عرض") || combined.contains("ارتفاع") || combined.contains("هامش")) {
            return R.drawable.ic_tune;
        }
        if (combined.contains("qty") || combined.contains("stock") || combined.contains("product")
                || combined.contains("كمية") || combined.contains("مخزون") || combined.contains("منتج")) {
            return R.drawable.ic_inventory_2;
        }
        return R.drawable.ic_edit;
    }
}
