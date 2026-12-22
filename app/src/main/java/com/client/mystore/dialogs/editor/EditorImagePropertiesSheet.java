package com.client.mystore.dialogs.editor;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.client.mystore.models.editor.ImageElement;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;

import java.util.Locale;

/**
 * Contextual BottomSheet for {@link ImageElement}: replace image, crop/fit mode, corner radius, opacity.
 */
public final class EditorImagePropertiesSheet {

    private EditorImagePropertiesSheet() {
    }

    public static void show(Context context, ImageElement el, Runnable onReplaceImage, Runnable onChanged) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        float dp = context.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * dp);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText("خصائص الصورة");
        title.setTextSize(16f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        MaterialButton btnReplace = new MaterialButton(context);
        btnReplace.setText("استبدال الصورة");
        btnReplace.setOnClickListener(v -> {
            dialog.dismiss();
            if (onReplaceImage != null) onReplaceImage.run();
        });
        root.addView(btnReplace);

        MaterialButton btnScale = new MaterialButton(context);
        btnScale.setText(ImageElement.SCALE_CENTER_CROP.equals(el.getScaleMode())
                ? "الوضع: قص للامتلاء (Center Crop)" : "الوضع: احتواء كامل (Fit Center)");
        btnScale.setOnClickListener(v -> {
            boolean nextCrop = !ImageElement.SCALE_CENTER_CROP.equals(el.getScaleMode());
            el.setScaleMode(nextCrop ? ImageElement.SCALE_CENTER_CROP : ImageElement.SCALE_FIT_CENTER);
            btnScale.setText(nextCrop ? "الوضع: قص للامتلاء (Center Crop)" : "الوضع: احتواء كامل (Fit Center)");
            onChanged.run();
        });
        root.addView(btnScale);

        TextView tvRad = new TextView(context);
        tvRad.setText(String.format(Locale.US, "تدوير الزوايا: %.0f pt", el.getCornerRadiusPt()));
        root.addView(tvRad);

        Slider sliderRad = new Slider(context);
        sliderRad.setValueFrom(0f);
        sliderRad.setValueTo(32f);
        sliderRad.setStepSize(2f);
        sliderRad.setValue(Math.min(32f, el.getCornerRadiusPt()));
        sliderRad.addOnChangeListener((s, v, u) -> {
            if (!u) return;
            el.setCornerRadiusPt(v);
            tvRad.setText(String.format(Locale.US, "تدوير الزوايا: %.0f pt", v));
            onChanged.run();
        });
        root.addView(sliderRad);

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
