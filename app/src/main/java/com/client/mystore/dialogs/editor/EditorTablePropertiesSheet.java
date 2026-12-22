package com.client.mystore.dialogs.editor;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.client.mystore.models.editor.TableElement;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.Locale;

/**
 * Visual customization sheet for {@link TableElement} without touching calculation logic.
 */
public final class EditorTablePropertiesSheet {

    private EditorTablePropertiesSheet() {
    }

    public static void show(Context context, TableElement te, Runnable onChanged) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        float dp = context.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * dp);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText("خصائص جدول المنتجات");
        title.setTextSize(16f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        root.addView(colSwitch(context, "إظهار عمود الكمية (Qté)", te.isShowColQty(), v -> {
            te.setShowColQty(v);
            onChanged.run();
        }));
        root.addView(colSwitch(context, "إظهار عمود الوحدة (Unité)", te.isShowColUnit(), v -> {
            te.setShowColUnit(v);
            onChanged.run();
        }));
        root.addView(colSwitch(context, "إظهار سعر الوحدة (Prix H.T)", te.isShowColUnitPrice(), v -> {
            te.setShowColUnitPrice(v);
            onChanged.run();
        }));
        root.addView(colSwitch(context, "إظهار الخصم (Remise)", te.isShowColDiscount(), v -> {
            te.setShowColDiscount(v);
            onChanged.run();
        }));
        root.addView(colSwitch(context, "إظهار نسبة TVA", te.isShowColVat(), v -> {
            te.setShowColVat(v);
            onChanged.run();
        }));

        TextView tvFs = new TextView(context);
        tvFs.setText(String.format(Locale.US, "حجم خط الجدول: %.1f pt", te.getFontSizePt()));
        root.addView(tvFs);

        Slider sFs = new Slider(context);
        sFs.setValueFrom(6.5f);
        sFs.setValueTo(14f);
        sFs.setStepSize(0.5f);
        sFs.setValue(Math.max(6.5f, Math.min(14f, te.getFontSizePt())));
        sFs.addOnChangeListener((s, v, u) -> {
            if (!u) return;
            te.setFontSizePt(v);
            tvFs.setText(String.format(Locale.US, "حجم خط الجدول: %.1f pt", v));
            onChanged.run();
        });
        root.addView(sFs);

        MaterialButton btnHeaderBg = new MaterialButton(context);
        btnHeaderBg.setText("لون خلفية رأس الجدول");
        btnHeaderBg.setOnClickListener(v -> EditorColorPickerDialog.show(context, "خلفية الرأس", te.getHeaderBgColor(), c -> {
            te.setHeaderBgColor(c);
            onChanged.run();
        }));
        root.addView(btnHeaderBg);

        MaterialButton btnBorder = new MaterialButton(context);
        btnBorder.setText("لون حدود الجدول");
        btnBorder.setOnClickListener(v -> EditorColorPickerDialog.show(context, "حدود الجدول", te.getBorderColor(), c -> {
            te.setBorderColor(c);
            onChanged.run();
        }));
        root.addView(btnBorder);

        dialog.setContentView(root);
        dialog.show();
    }

    private interface BoolCallback {
        void onToggle(boolean value);
    }

    private static SwitchMaterial colSwitch(Context ctx, String label, boolean checked, BoolCallback cb) {
        SwitchMaterial sw = new SwitchMaterial(ctx);
        sw.setText(label);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((b, v) -> cb.onToggle(v));
        return sw;
    }
}
