package com.client.mystore.utils;

import android.content.Context;
import android.content.res.ColorStateList;

import androidx.core.content.ContextCompat;

import com.client.mystore.R;
import com.client.mystore.models.TaxInvoice;
import com.google.android.material.button.MaterialButton;

/**
 * Shared visual styling for prominent Paid / Partially Paid / Unpaid segmented controls
 * across both Light and Dark modes.
 */
public final class PaymentStatusUiHelper {

    private PaymentStatusUiHelper() {
    }

    public static void styleStatusButton(Context context,
                                         MaterialButton button,
                                         String statusType,
                                         boolean selected) {
        if (button == null || context == null) return;
        float density = context.getResources().getDisplayMetrics().density;

        if (!selected) {
            int surface = ContextCompat.getColor(context, R.color.surface);
            int stroke = ContextCompat.getColor(context, R.color.card_stroke);
            int muted = ContextCompat.getColor(context, R.color.text_secondary);
            button.setBackgroundTintList(ColorStateList.valueOf(surface));
            button.setStrokeColor(ColorStateList.valueOf(stroke));
            button.setStrokeWidth(Math.round(1.0f * density));
            button.setTextColor(muted);
            button.setIconTint(ColorStateList.valueOf(muted));
            return;
        }

        int bgColor;
        int fgColor;
        int strokeColor;
        if (TaxInvoice.STATUS_PAID.equals(statusType)) {
            bgColor = ContextCompat.getColor(context, R.color.stitch_secondary_container);
            fgColor = ContextCompat.getColor(context, R.color.stitch_on_secondary_container);
            strokeColor = ContextCompat.getColor(context, R.color.stitch_secondary);
        } else if (TaxInvoice.STATUS_PARTIAL.equals(statusType)) {
            bgColor = ContextCompat.getColor(context, R.color.stitch_tertiary_container);
            fgColor = ContextCompat.getColor(context, R.color.stitch_on_tertiary_container);
            strokeColor = ContextCompat.getColor(context, R.color.stitch_tertiary);
        } else {
            bgColor = ContextCompat.getColor(context, R.color.stitch_error_container);
            fgColor = ContextCompat.getColor(context, R.color.stitch_on_error_container);
            strokeColor = ContextCompat.getColor(context, R.color.stitch_error);
        }

        button.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        button.setStrokeColor(ColorStateList.valueOf(strokeColor));
        button.setStrokeWidth(Math.round(2.0f * density));
        button.setTextColor(fgColor);
        button.setIconTint(ColorStateList.valueOf(fgColor));
    }
}
