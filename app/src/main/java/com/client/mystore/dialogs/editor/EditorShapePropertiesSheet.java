package com.client.mystore.dialogs.editor;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.LineElement;
import com.client.mystore.models.editor.ShapeElement;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;

import java.util.Locale;

/**
 * Contextual BottomSheet for {@link ShapeElement} and {@link LineElement}.
 */
public final class EditorShapePropertiesSheet {

    private EditorShapePropertiesSheet() {
    }

    public static void show(Context context, InvoiceElement el, Runnable onChanged) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        float dp = context.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * dp);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText(el instanceof LineElement ? "خصائص الخط" : "خصائص الشكل");
        title.setTextSize(16f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        if (el instanceof ShapeElement) {
            ShapeElement se = (ShapeElement) el;
            MaterialButton btnFill = new MaterialButton(context);
            btnFill.setText("لون التعبئة");
            btnFill.setOnClickListener(v -> EditorColorPickerDialog.show(context, "لون التعبئة", se.getFillColor(), c -> {
                se.setFillColor(c);
                onChanged.run();
            }));
            root.addView(btnFill);

            MaterialButton btnStroke = new MaterialButton(context);
            btnStroke.setText("لون الحدود");
            btnStroke.setOnClickListener(v -> EditorColorPickerDialog.show(context, "لون الحدود", se.getStrokeColor(), c -> {
                se.setStrokeColor(c);
                onChanged.run();
            }));
            root.addView(btnStroke);

            TextView tvRad = new TextView(context);
            tvRad.setText(String.format(Locale.US, "استدارة الحواف: %.0f pt", se.getCornerRadiusPt()));
            root.addView(tvRad);

            Slider sliderRad = new Slider(context);
            sliderRad.setValueFrom(0f);
            sliderRad.setValueTo(36f);
            sliderRad.setStepSize(2f);
            sliderRad.setValue(Math.min(36f, se.getCornerRadiusPt()));
            sliderRad.addOnChangeListener((s, v, u) -> {
                if (!u) return;
                se.setCornerRadiusPt(v);
                tvRad.setText(String.format(Locale.US, "استدارة الحواف: %.0f pt", v));
                onChanged.run();
            });
            root.addView(sliderRad);

            TextView tvSw = new TextView(context);
            tvSw.setText(String.format(Locale.US, "سمك الحدود: %.1f pt", se.getStrokeWidthPt()));
            root.addView(tvSw);

            Slider sliderSw = new Slider(context);
            sliderSw.setValueFrom(0f);
            sliderSw.setValueTo(8f);
            sliderSw.setStepSize(0.5f);
            sliderSw.setValue(Math.min(8f, se.getStrokeWidthPt()));
            sliderSw.addOnChangeListener((s, v, u) -> {
                if (!u) return;
                se.setStrokeWidthPt(v);
                tvSw.setText(String.format(Locale.US, "سمك الحدود: %.1f pt", v));
                onChanged.run();
            });
            root.addView(sliderSw);
        } else if (el instanceof LineElement) {
            LineElement le = (LineElement) el;
            MaterialButton btnColor = new MaterialButton(context);
            btnColor.setText("لون الخط");
            btnColor.setOnClickListener(v -> EditorColorPickerDialog.show(context, "لون الخط", le.getStrokeColor(), c -> {
                le.setStrokeColor(c);
                onChanged.run();
            }));
            root.addView(btnColor);

            MaterialButton btnDash = new MaterialButton(context);
            btnDash.setText(le.isDashed() ? "النمط: متقطع" : "النمط: متصل");
            btnDash.setOnClickListener(v -> {
                le.setDashed(!le.isDashed());
                btnDash.setText(le.isDashed() ? "النمط: متقطع" : "النمط: متصل");
                onChanged.run();
            });
            root.addView(btnDash);

            TextView tvSw = new TextView(context);
            tvSw.setText(String.format(Locale.US, "سمك الخط: %.1f pt", le.getStrokeWidthPt()));
            root.addView(tvSw);

            Slider sliderSw = new Slider(context);
            sliderSw.setValueFrom(0.5f);
            sliderSw.setValueTo(8f);
            sliderSw.setStepSize(0.5f);
            sliderSw.setValue(Math.max(0.5f, Math.min(8f, le.getStrokeWidthPt())));
            sliderSw.addOnChangeListener((s, v, u) -> {
                if (!u) return;
                le.setStrokeWidthPt(v);
                tvSw.setText(String.format(Locale.US, "سمك الخط: %.1f pt", v));
                onChanged.run();
            });
            root.addView(sliderSw);
        }

        TextView tvOp = new TextView(context);
        int opPct = Math.round(el.getOpacity() * 100f / 5f) * 5;
        tvOp.setText(String.format(Locale.US, "الشفافية: %d%%", opPct));
        root.addView(tvOp);

        Slider sliderOp = new Slider(context);
        sliderOp.setValueFrom(10f);
        sliderOp.setValueTo(100f);
        sliderOp.setStepSize(5f);
        sliderOp.setValue(Math.max(10f, Math.min(100f, opPct)));
        sliderOp.addOnChangeListener((s, v, u) -> {
            if (!u) return;
            el.setOpacity(v / 100f);
            tvOp.setText(String.format(Locale.US, "الشفافية: %.0f%%", v));
            onChanged.run();
        });
        root.addView(sliderOp);

        dialog.setContentView(root);
        dialog.show();
    }
}
