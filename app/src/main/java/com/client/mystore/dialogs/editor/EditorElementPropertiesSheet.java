package com.client.mystore.dialogs.editor;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.client.mystore.R;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.LineElement;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.Locale;

/**
 * Reusable numeric Properties & Page-Alignment BottomSheet for any {@link InvoiceElement}.
 */
public final class EditorElementPropertiesSheet {

    private EditorElementPropertiesSheet() {
    }

    public static void show(Context context, InvoiceDocument doc, InvoiceElement el, Runnable onChanged) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        float dp = context.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * dp);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText("الأبعاد والمحاذاة: " + el.getLabel());
        title.setTextSize(16f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        boolean locked = el.isLocked();
        final boolean[] syncing = {false};

        EditText etX = createNumField(context, "X", el.getX(), !locked);
        EditText etY = createNumField(context, "Y", el.getY(), !locked);
        EditText etW = createNumField(context, "العرض", el.getWidth(), !locked);
        EditText etH = createNumField(context, "الارتفاع", el.getHeight(), !locked);
        EditText etRot = createNumField(context, "الدوران °", el.getRotation(), !locked);
        EditText etOp = createNumField(context, "الشفافية %", el.getOpacity() * 100f, true);

        root.addView(pairRow(context, "X (pt)", etX, "Y (pt)", etY));
        root.addView(pairRow(context, "العرض (pt)", etW, "الارتفاع (pt)", etH));
        root.addView(pairRow(context, "الدوران (°)", etRot, "الشفافية (%)", etOp));

        etX.addTextChangedListener(watcher(() -> {
            if (syncing[0]) return;
            el.setX(parse(etX, el.getX()));
            onChanged.run();
        }));
        etY.addTextChangedListener(watcher(() -> {
            if (syncing[0]) return;
            el.setY(parse(etY, el.getY()));
            onChanged.run();
        }));
        etW.addTextChangedListener(watcher(() -> {
            if (syncing[0]) return;
            el.setWidth(Math.max(4f, parse(etW, el.getWidth())));
            onChanged.run();
        }));
        etH.addTextChangedListener(watcher(() -> {
            if (syncing[0]) return;
            float minH = (el instanceof LineElement) ? 2f : 6f;
            el.setHeight(Math.max(minH, parse(etH, el.getHeight())));
            onChanged.run();
        }));
        etRot.addTextChangedListener(watcher(() -> {
            if (syncing[0]) return;
            el.setRotation(parse(etRot, el.getRotation()));
            onChanged.run();
        }));
        etOp.addTextChangedListener(watcher(() -> {
            if (syncing[0]) return;
            float pct = Math.max(0f, Math.min(100f, parse(etOp, el.getOpacity() * 100f)));
            el.setOpacity(pct / 100f);
            onChanged.run();
        }));

        // Switches: Lock & Visibility
        SwitchMaterial swLock = new SwitchMaterial(context);
        swLock.setText("قفل العنصر (منع التحريك وتغيير الحجم)");
        swLock.setChecked(el.isLocked());
        swLock.setOnCheckedChangeListener((b, isChecked) -> {
            el.setLocked(isChecked);
            etX.setEnabled(!isChecked);
            etY.setEnabled(!isChecked);
            etW.setEnabled(!isChecked);
            etH.setEnabled(!isChecked);
            etRot.setEnabled(!isChecked);
            onChanged.run();
        });
        root.addView(swLock);

        SwitchMaterial swVis = new SwitchMaterial(context);
        swVis.setText("ظاهر في الفاتورة");
        swVis.setChecked(el.isVisible());
        swVis.setOnCheckedChangeListener((b, isChecked) -> {
            if (!isChecked && EditorLayersBottomSheet.isCriticalFinancialElement(el)) {
                new MaterialAlertDialogBuilder(context)
                        .setTitle("تحذير")
                        .setMessage("هذا العنصر أساسي في الفاتورة الضريبية. هل تريد إخفاءه فعلاً؟")
                        .setPositiveButton("إخفاء", (d, w) -> {
                            el.setVisible(false);
                            onChanged.run();
                        })
                        .setNegativeButton("إلغاء", (d, w) -> swVis.setChecked(true))
                        .show();
            } else {
                el.setVisible(isChecked);
                onChanged.run();
            }
        });
        root.addView(swVis);

        // Page Alignment Tools
        TextView alignTitle = new TextView(context);
        alignTitle.setText("محاذاة على الصفحة");
        alignTitle.setTextSize(13f);
        alignTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        alignTitle.setPadding(0, Math.round(8 * dp), 0, Math.round(4 * dp));
        root.addView(alignTitle);

        float pw = doc.getPageWidthPt();
        float ph = doc.getPageHeightPt();
        float m = doc.getMarginPt();

        Runnable syncFields = () -> {
            syncing[0] = true;
            etX.setText(String.format(Locale.US, "%.1f", el.getX()));
            etY.setText(String.format(Locale.US, "%.1f", el.getY()));
            syncing[0] = false;
        };

        LinearLayout hRow = new LinearLayout(context);
        hRow.setOrientation(LinearLayout.HORIZONTAL);
        hRow.addView(alignBtn(context, "يسار", () -> {
            if (checkLocked(context, el)) return;
            el.setX(m);
            syncFields.run();
            onChanged.run();
        }));
        hRow.addView(alignBtn(context, "وسط أفقي", () -> {
            if (checkLocked(context, el)) return;
            el.setX((pw - el.getWidth()) / 2f);
            syncFields.run();
            onChanged.run();
        }));
        hRow.addView(alignBtn(context, "يمين", () -> {
            if (checkLocked(context, el)) return;
            el.setX(pw - m - el.getWidth());
            syncFields.run();
            onChanged.run();
        }));
        root.addView(hRow);

        LinearLayout vRow = new LinearLayout(context);
        vRow.setOrientation(LinearLayout.HORIZONTAL);
        vRow.addView(alignBtn(context, "أعلى", () -> {
            if (checkLocked(context, el)) return;
            el.setY(m);
            syncFields.run();
            onChanged.run();
        }));
        vRow.addView(alignBtn(context, "وسط عمودي", () -> {
            if (checkLocked(context, el)) return;
            el.setY((ph - el.getHeight()) / 2f);
            syncFields.run();
            onChanged.run();
        }));
        vRow.addView(alignBtn(context, "أسفل", () -> {
            if (checkLocked(context, el)) return;
            el.setY(ph - m - el.getHeight());
            syncFields.run();
            onChanged.run();
        }));
        root.addView(vRow);

        dialog.setContentView(root);
        dialog.show();
    }

    private static boolean checkLocked(Context ctx, InvoiceElement el) {
        if (el.isLocked()) {
            Toast.makeText(ctx, "العنصر مقفل — قم بإلغاء القفل أولاً", Toast.LENGTH_SHORT).show();
            return true;
        }
        return false;
    }

    private static MaterialButton alignBtn(Context ctx, String text, Runnable action) {
        MaterialButton b = new MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(4, 4, 4, 4);
        b.setLayoutParams(lp);
        b.setText(text);
        b.setTextSize(11.5f);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private static EditText createNumField(Context ctx, String hint, float val, boolean enabled) {
        EditText et = new EditText(ctx);
        et.setBackgroundResource(R.drawable.bg_input_rounded_white);
        int p = Math.round(8 * ctx.getResources().getDisplayMetrics().density);
        et.setPadding(p, p, p, p);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        et.setHint(hint);
        et.setText(String.format(Locale.US, "%.1f", val));
        et.setEnabled(enabled);
        et.setTextSize(13f);
        return et;
    }

    private static LinearLayout pairRow(Context ctx, String l1, EditText e1, String l2, EditText e2) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 6, 0, 6);
        row.addView(labeled(ctx, l1, e1));
        row.addView(labeled(ctx, l2, e2));
        return row;
    }

    private static LinearLayout labeled(Context ctx, String label, EditText et) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(6, 0, 6, 0);
        col.setLayoutParams(lp);
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(11f);
        col.addView(tv);
        col.addView(et);
        return col;
    }

    private static TextWatcher watcher(Runnable r) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { r.run(); }
        };
    }

    private static float parse(EditText et, float fallback) {
        try {
            return Float.parseFloat(et.getText().toString().trim().replace(",", "."));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
