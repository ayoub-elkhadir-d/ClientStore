package com.client.mystore.utils;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.client.mystore.R;
import com.google.android.material.button.MaterialButton;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Centralized theme-aware confirmation dialog helper for destructive actions,
 * unsaved-form exit warnings, and sensitive operations (Light/Dark & RTL/LTR safe).
 */
public final class ConfirmationDialogHelper {

    public enum Variant {
        DESTRUCTIVE,
        WARNING,
        PRIMARY
    }

    private ConfirmationDialogHelper() {
    }

    public static void showDestructive(@NonNull Context context,
                                       @NonNull String title,
                                       @NonNull String message,
                                       @Nullable String itemBadge,
                                       @NonNull String confirmLabel,
                                       @NonNull Runnable onConfirm) {
        show(context, Variant.DESTRUCTIVE, R.drawable.ic_delete,
                title, message, itemBadge,
                context.getString(R.string.cancel), confirmLabel, onConfirm, null);
    }

    public static void showUnsavedChanges(@NonNull Context context,
                                          @NonNull Runnable onDiscard) {
        show(context, Variant.WARNING, R.drawable.ic_warning,
                context.getString(R.string.confirm_unsaved_title),
                context.getString(R.string.confirm_unsaved_message),
                null,
                context.getString(R.string.confirm_stay_btn),
                context.getString(R.string.confirm_exit_without_saving_btn),
                onDiscard, null);
    }

    public static void show(@NonNull Context context,
                            @NonNull Variant variant,
                            @DrawableRes int iconRes,
                            @NonNull String title,
                            @NonNull String message,
                            @Nullable String itemBadge,
                            @NonNull String cancelLabel,
                            @NonNull String confirmLabel,
                            @NonNull Runnable onConfirm,
                            @Nullable Runnable onCancel) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_confirmation, null);
        dialog.setContentView(root);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        View iconBg = root.findViewById(R.id.fl_confirm_icon_bg);
        ImageView ivIcon = root.findViewById(R.id.iv_confirm_icon);
        TextView tvTitle = root.findViewById(R.id.tv_confirm_title);
        TextView tvBadge = root.findViewById(R.id.tv_confirm_item_badge);
        TextView tvMessage = root.findViewById(R.id.tv_confirm_message);
        MaterialButton btnCancel = root.findViewById(R.id.btn_confirm_cancel);
        MaterialButton btnAction = root.findViewById(R.id.btn_confirm_action);

        ivIcon.setImageResource(iconRes);
        tvTitle.setText(title);
        tvMessage.setText(message);
        btnCancel.setText(cancelLabel);
        btnAction.setText(confirmLabel);

        if (itemBadge != null && !itemBadge.trim().isEmpty()) {
            tvBadge.setVisibility(View.VISIBLE);
            tvBadge.setText(itemBadge.trim());
        } else {
            tvBadge.setVisibility(View.GONE);
        }

        if (variant == Variant.DESTRUCTIVE) {
            iconBg.setBackgroundResource(R.drawable.bg_status_pill_error);
            ivIcon.setColorFilter(ContextCompat.getColor(context, R.color.stitch_on_error_container));
            btnAction.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.stitch_error)));
            btnAction.setTextColor(ContextCompat.getColor(context, R.color.white));
        } else if (variant == Variant.WARNING) {
            iconBg.setBackgroundResource(R.drawable.bg_status_pill_warning);
            ivIcon.setColorFilter(ContextCompat.getColor(context, R.color.stitch_on_tertiary_container));
            btnAction.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.stitch_tertiary)));
            btnAction.setTextColor(ContextCompat.getColor(context, R.color.white));
        } else {
            iconBg.setBackgroundResource(R.drawable.bg_status_pill_primary);
            ivIcon.setColorFilter(ThemeManager.getThemeColor(context, R.attr.themePrimaryText));
            btnAction.setBackgroundResource(R.drawable.bg_btn_gradient_blue);
            btnAction.setBackgroundTintList(null);
            btnAction.setTextColor(ContextCompat.getColor(context, R.color.white));
        }

        AtomicBoolean acted = new AtomicBoolean(false);
        btnCancel.setOnClickListener(v -> {
            dialog.dismiss();
            if (onCancel != null) onCancel.run();
        });
        btnAction.setOnClickListener(v -> {
            if (!acted.compareAndSet(false, true)) return;
            btnAction.setEnabled(false);
            dialog.dismiss();
            onConfirm.run();
        });

        dialog.show();
    }
}
