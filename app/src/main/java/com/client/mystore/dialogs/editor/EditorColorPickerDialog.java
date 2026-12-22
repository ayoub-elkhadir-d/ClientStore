package com.client.mystore.dialogs.editor;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.client.mystore.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable color picker with preset colors, hex input, alpha transparency, and recent colors.
 */
public final class EditorColorPickerDialog {

    private static final String PREF_NAME = "mystore_editor_recent_colors";
    private static final String KEY_RECENTS = "recent_csv";

    private static final int[] PRESETS = {
            0xFF0F172A, 0xFF1E3A8A, 0xFF2563EB, 0xFF0284C7, 0xFF0D9488, 0xFF16A34A,
            0xFFDC2626, 0xFFD97706, 0xFF7C3AED, 0xFF475569, 0xFFCBD5E1, 0xFFFFFFFF,
            0xFFF1F5F9, 0xFFEFF6FF, 0xFFFEF3C7, 0xFFFEE2E2, 0xFF000000, Color.TRANSPARENT
    };

    public interface OnColorSelectedListener {
        void onColorSelected(int color);
    }

    private EditorColorPickerDialog() {
    }

    public static void show(Context context, String title, int initialColor, OnColorSelectedListener listener) {
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_editor_color_picker, null);
        View preview = root.findViewById(R.id.view_color_preview);
        EditText etHex = root.findViewById(R.id.et_color_hex);
        GridLayout grid = root.findViewById(R.id.grid_preset_colors);
        TextView tvAlpha = root.findViewById(R.id.tv_color_alpha_label);
        Slider sliderAlpha = root.findViewById(R.id.slider_color_alpha);
        TextView tvRecent = root.findViewById(R.id.tv_recent_colors_label);
        LinearLayout rowRecent = root.findViewById(R.id.row_recent_colors);

        final int[] current = {initialColor};
        final boolean[] syncing = {false};

        Runnable refreshPreview = () -> {
            syncing[0] = true;
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(16f);
            gd.setStroke(2, 0xFFCBD5E1);
            gd.setColor(current[0]);
            preview.setBackground(gd);

            int alphaPct = Math.round((Color.alpha(current[0]) / 255f) * 100f / 5f) * 5;
            sliderAlpha.setValue(Math.max(0f, Math.min(100f, alphaPct)));
            tvAlpha.setText(String.format(Locale.US, "الشفافية: %d%%", alphaPct));

            if (!etHex.hasFocus()) {
                etHex.setText(String.format(Locale.US, "#%08X", current[0]));
            }
            syncing[0] = false;
        };

        for (int c : PRESETS) {
            grid.addView(createSwatch(context, c, () -> {
                current[0] = c;
                etHex.clearFocus();
                refreshPreview.run();
            }));
        }

        List<Integer> recents = loadRecents(context);
        if (!recents.isEmpty()) {
            tvRecent.setVisibility(View.VISIBLE);
            rowRecent.setVisibility(View.VISIBLE);
            for (int c : recents) {
                rowRecent.addView(createSwatch(context, c, () -> {
                    current[0] = c;
                    etHex.clearFocus();
                    refreshPreview.run();
                }));
            }
        }

        sliderAlpha.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser || syncing[0]) return;
            int alpha = Math.round((value / 100f) * 255f);
            current[0] = Color.argb(alpha, Color.red(current[0]), Color.green(current[0]), Color.blue(current[0]));
            refreshPreview.run();
        });

        etHex.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (syncing[0]) return;
                Integer parsed = parseHexColor(s.toString());
                if (parsed != null) {
                    current[0] = parsed;
                    refreshPreview.run();
                }
            }
        });

        refreshPreview.run();

        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(root)
                .setPositiveButton("تطبيق", (d, w) -> {
                    saveRecent(context, current[0]);
                    if (listener != null) listener.onColorSelected(current[0]);
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    public static Integer parseHexColor(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (!s.startsWith("#")) s = "#" + s;
        if (s.length() != 7 && s.length() != 9) return null;
        try {
            long val = Long.parseLong(s.substring(1), 16);
            if (s.length() == 7) {
                return (int) (0xFF000000L | val);
            }
            return (int) val;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static View createSwatch(Context context, int color, Runnable onClick) {
        float dp = context.getResources().getDisplayMetrics().density;
        int size = Math.round(34 * dp);
        int margin = Math.round(4 * dp);
        View v = new View(context);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.setMargins(margin, margin, margin, margin);
        v.setLayoutParams(lp);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(color);
        gd.setStroke(Math.round(1.5f * dp), 0xFFCBD5E1);
        v.setBackground(gd);
        v.setOnClickListener(view -> onClick.run());
        return v;
    }

    private static List<Integer> loadRecents(Context context) {
        List<Integer> list = new ArrayList<>();
        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String csv = sp.getString(KEY_RECENTS, "");
        if (csv.isEmpty()) return list;
        for (String part : csv.split(",")) {
            try {
                list.add(Integer.parseInt(part.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return list;
    }

    private static void saveRecent(Context context, int color) {
        List<Integer> list = loadRecents(context);
        list.remove((Integer) color);
        list.add(0, color);
        if (list.size() > 6) {
            list = list.subList(0, 6);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(list.get(i));
        }
        context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_RECENTS, sb.toString())
                .apply();
    }
}
