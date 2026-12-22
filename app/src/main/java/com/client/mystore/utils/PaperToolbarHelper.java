package com.client.mystore.utils;

import android.content.Intent;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.FragmentActivity;

import com.client.mystore.R;
import com.client.mystore.dialogs.PaperConfigBottomSheet;
import com.client.mystore.models.PaperConfig;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

/**
 * Shared helper for binding the Paper Settings Toolbar across InvoicePreviewActivity
 * and SalesInvoiceDetailsActivity.
 */
public final class PaperToolbarHelper {

    public interface OnPaperUpdatedListener {
        void onPaperUpdated(PaperConfig updatedConfig);
    }

    private PaperToolbarHelper() {
    }

    public static void updateToolbar(View root,
                                     PaperConfig config,
                                     InvoicePdfGenerator.InvoiceRenderResult result) {
        if (root == null || config == null) return;
        TextView tvDims = root.findViewById(R.id.tv_toolbar_paper_dims);
        TextView tvScale = root.findViewById(R.id.tv_toolbar_page_scale);
        MaterialButton btnMargins = root.findViewById(R.id.btn_toolbar_margins);

        if (tvDims != null) {
            tvDims.setText(config.getDisplayLabel());
        }
        if (tvScale != null && result != null) {
            tvScale.setText(String.format(Locale.US, "صفحة %d · %d%%",
                    result.pageCount, Math.round(result.scaleApplied * 100f)));
        }
        if (btnMargins != null) {
            btnMargins.setText(String.format(Locale.US, "الهوامش: %.0f مم", config.getMarginMm()));
        }
    }

    public static void attachListeners(FragmentActivity activity,
                                       View root,
                                       PaperConfigProvider provider,
                                       OnPaperUpdatedListener listener,
                                       Runnable onTemplateClick) {
        View btnChange = root.findViewById(R.id.btn_toolbar_change_paper);
        View btnMargins = root.findViewById(R.id.btn_toolbar_margins);
        View btnTemplate = root.findViewById(R.id.btn_toolbar_change_template);

        if (btnChange != null) {
            btnChange.setOnClickListener(v -> PaperConfigBottomSheet.newInstance(
                    provider.getCurrentConfig(),
                    updated -> {
                        if (listener != null) listener.onPaperUpdated(updated);
                    }
            ).show(activity.getSupportFragmentManager(), PaperConfigBottomSheet.TAG));
        }

        if (btnMargins != null) {
            btnMargins.setOnClickListener(v -> showMarginsDialog(activity, provider.getCurrentConfig(), listener));
        }

        if (btnTemplate != null) {
            btnTemplate.setOnClickListener(v -> {
                if (onTemplateClick != null) {
                    onTemplateClick.run();
                } else {
                    activity.startActivity(new Intent(activity, com.client.mystore.InvoiceTemplateSelectionActivity.class));
                }
            });
        }
    }

    public interface PaperConfigProvider {
        PaperConfig getCurrentConfig();
    }

    private static void showMarginsDialog(FragmentActivity activity,
                                          PaperConfig current,
                                          OnPaperUpdatedListener listener) {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(18 * activity.getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        TextView hint = new TextView(activity);
        hint.setText("أدخل قيمة الهامش القابل للطباعة بالمليمتر (0 إلى 25 مم)");
        hint.setTextSize(12.5f);
        container.addView(hint);

        EditText etMargin = new EditText(activity);
        etMargin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etMargin.setText(String.format(Locale.US, "%.1f", current.getMarginMm()));
        etMargin.setSelectAllOnFocus(true);
        container.addView(etMargin);

        new MaterialAlertDialogBuilder(activity)
                .setTitle("تعديل الهوامش")
                .setView(container)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("تطبيق", (dialog, which) -> {
                    float newMargin;
                    try {
                        newMargin = Float.parseFloat(etMargin.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(activity, "يرجى إدخال قيمة صحيحة", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String err = PaperConfig.validate(
                            current.getWidthMm(), current.getHeightMm(), current.isRollPaper(), newMargin);
                    if (err != null) {
                        Toast.makeText(activity, err, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    current.setMarginMm(newMargin);
                    current.save(activity);
                    if (listener != null) listener.onPaperUpdated(current);
                })
                .show();
    }
}
