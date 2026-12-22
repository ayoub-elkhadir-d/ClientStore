package com.client.mystore.dialogs.editor;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.client.mystore.R;
import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.TextElement;
import com.client.mystore.utils.editor.DynamicFieldResolver;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;

import java.util.Locale;

/**
 * Contextual BottomSheet for editing {@link TextElement} typography, alignment, direction, and colors.
 * Includes safe font-size clamping, Slider step alignment, automatic text-box height recalculation,
 * and Undo/Redo commit support.
 */
public final class EditorTextPropertiesSheet {

    public static final float MIN_FONT_PT = 6f;
    public static final float MAX_FONT_PT = 72f;

    private EditorTextPropertiesSheet() {
    }

    public static void show(Context context, TextElement el, Runnable onChanged) {
        show(context, null, el, null, null, onChanged, onChanged);
    }

    public static void show(Context context,
                            InvoiceDocument document,
                            TextElement el,
                            TaxInvoice invoice,
                            TaxInvoiceStoreProfile storeProfile,
                            Runnable onLiveInvalidate,
                            Runnable onCommit) {
        if (context == null || el == null) return;

        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View root = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_editor_text_props, null);
        dialog.setContentView(root);

        ChipGroup cgFont = root.findViewById(R.id.cg_text_font);
        MaterialButton btnB = root.findViewById(R.id.btn_prop_bold);
        MaterialButton btnI = root.findViewById(R.id.btn_prop_italic);
        MaterialButton btnU = root.findViewById(R.id.btn_prop_underline);
        MaterialButton btnS = root.findViewById(R.id.btn_prop_strike);
        ChipGroup cgAlign = root.findViewById(R.id.cg_text_align);
        ChipGroup cgDir = root.findViewById(R.id.cg_text_dir);
        TextView tvSize = root.findViewById(R.id.tv_prop_font_size);
        Slider sliderSize = root.findViewById(R.id.slider_prop_font_size);
        EditText etFontSize = root.findViewById(R.id.et_prop_font_size);
        View btnFontDec = root.findViewById(R.id.btn_prop_font_dec);
        View btnFontInc = root.findViewById(R.id.btn_prop_font_inc);
        TextView tvLine = root.findViewById(R.id.tv_prop_line_spacing);
        Slider sliderLine = root.findViewById(R.id.slider_prop_line_spacing);
        TextView tvOp = root.findViewById(R.id.tv_prop_text_opacity);
        Slider sliderOp = root.findViewById(R.id.slider_prop_text_opacity);

        if (TextElement.FONT_SANS.equals(el.getFontFamily())) cgFont.check(R.id.chip_font_sans);
        else if (TextElement.FONT_SERIF.equals(el.getFontFamily())) cgFont.check(R.id.chip_font_serif);
        else if (TextElement.FONT_MONO.equals(el.getFontFamily())) cgFont.check(R.id.chip_font_mono);
        else cgFont.check(R.id.chip_font_def);

        if (TextElement.ALIGN_RIGHT.equals(el.getAlignment())) cgAlign.check(R.id.chip_align_right);
        else if (TextElement.ALIGN_CENTER.equals(el.getAlignment())) cgAlign.check(R.id.chip_align_center);
        else if (TextElement.ALIGN_LEFT.equals(el.getAlignment())) cgAlign.check(R.id.chip_align_left);
        else cgAlign.check(R.id.chip_align_start);

        if (TextElement.DIR_RTL.equals(el.getTextDirection())) cgDir.check(R.id.chip_dir_rtl);
        else if (TextElement.DIR_LTR.equals(el.getTextDirection())) cgDir.check(R.id.chip_dir_ltr);
        else cgDir.check(R.id.chip_dir_auto);

        final boolean[] syncingSize = {false};
        final boolean[] dirty = {false};

        float initFont = clampFont(el.getFontSizePt());
        sliderSize.setValue(snapToStep(initFont, MIN_FONT_PT, MAX_FONT_PT, 1f));
        tvSize.setText(String.format(Locale.US, "حجم الخط: %.1f pt", initFont));
        if (etFontSize != null) {
            etFontSize.setText(formatFontInput(initFont));
        }

        float initLine = snapToStep(el.getLineSpacingMult(), 0.8f, 2.2f, 0.1f);
        sliderLine.setValue(initLine);
        tvLine.setText(String.format(Locale.US, "تباعد الأسطر: %.1fx", el.getLineSpacingMult()));

        float initOp = snapToStep(el.getOpacity() * 100f, 10f, 100f, 5f);
        sliderOp.setValue(initOp);
        tvOp.setText(String.format(Locale.US, "الشفافية: %.0f%%", initOp));

        Runnable refreshToggleButtons = () -> {
            styleToggle(context, btnB, el.isBold());
            styleToggle(context, btnI, el.isItalic());
            styleToggle(context, btnU, el.isUnderline());
            styleToggle(context, btnS, el.isStrikethrough());
        };
        refreshToggleButtons.run();

        Runnable applySizeAndBounds = () -> {
            recalculateTextBounds(el, document, invoice, storeProfile);
            dirty[0] = true;
            if (onLiveInvalidate != null) onLiveInvalidate.run();
        };

        cgFont.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_font_sans) el.setFontFamily(TextElement.FONT_SANS);
            else if (id == R.id.chip_font_serif) el.setFontFamily(TextElement.FONT_SERIF);
            else if (id == R.id.chip_font_mono) el.setFontFamily(TextElement.FONT_MONO);
            else el.setFontFamily(TextElement.FONT_DEFAULT);
            applySizeAndBounds.run();
        });

        btnB.setOnClickListener(v -> { el.setBold(!el.isBold()); refreshToggleButtons.run(); applySizeAndBounds.run(); });
        btnI.setOnClickListener(v -> { el.setItalic(!el.isItalic()); refreshToggleButtons.run(); applySizeAndBounds.run(); });
        btnU.setOnClickListener(v -> { el.setUnderline(!el.isUnderline()); refreshToggleButtons.run(); applySizeAndBounds.run(); });
        btnS.setOnClickListener(v -> { el.setStrikethrough(!el.isStrikethrough()); refreshToggleButtons.run(); applySizeAndBounds.run(); });

        cgAlign.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_align_right) el.setAlignment(TextElement.ALIGN_RIGHT);
            else if (id == R.id.chip_align_center) el.setAlignment(TextElement.ALIGN_CENTER);
            else if (id == R.id.chip_align_left) el.setAlignment(TextElement.ALIGN_LEFT);
            else el.setAlignment(TextElement.ALIGN_START);
            dirty[0] = true;
            if (onLiveInvalidate != null) onLiveInvalidate.run();
        });

        cgDir.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_dir_rtl) el.setTextDirection(TextElement.DIR_RTL);
            else if (id == R.id.chip_dir_ltr) el.setTextDirection(TextElement.DIR_LTR);
            else el.setTextDirection(TextElement.DIR_AUTO);
            dirty[0] = true;
            if (onLiveInvalidate != null) onLiveInvalidate.run();
        });

        Runnable updateFontUi = () -> {
            float cur = clampFont(el.getFontSizePt());
            syncingSize[0] = true;
            sliderSize.setValue(snapToStep(cur, MIN_FONT_PT, MAX_FONT_PT, 1f));
            tvSize.setText(String.format(Locale.US, "حجم الخط: %.1f pt", cur));
            if (etFontSize != null && !etFontSize.hasFocus()) {
                etFontSize.setText(formatFontInput(cur));
            }
            syncingSize[0] = false;
        };

        if (btnFontDec != null) {
            btnFontDec.setOnClickListener(v -> {
                float next = clampFont(el.getFontSizePt() - 1f);
                el.setFontSizePt(next);
                if (etFontSize != null) etFontSize.clearFocus();
                updateFontUi.run();
                applySizeAndBounds.run();
            });
        }

        if (btnFontInc != null) {
            btnFontInc.setOnClickListener(v -> {
                float next = clampFont(el.getFontSizePt() + 1f);
                el.setFontSizePt(next);
                if (etFontSize != null) etFontSize.clearFocus();
                updateFontUi.run();
                applySizeAndBounds.run();
            });
        }

        if (etFontSize != null) {
            etFontSize.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override
                public void afterTextChanged(Editable s) {
                    if (syncingSize[0]) return;
                    String raw = s != null ? s.toString().trim().replace(",", ".") : "";
                    if (raw.isEmpty()) return;
                    try {
                        float parsed = Float.parseFloat(raw);
                        if (parsed >= MIN_FONT_PT && parsed <= MAX_FONT_PT) {
                            el.setFontSizePt(parsed);
                            syncingSize[0] = true;
                            sliderSize.setValue(snapToStep(parsed, MIN_FONT_PT, MAX_FONT_PT, 1f));
                            tvSize.setText(String.format(Locale.US, "حجم الخط: %.1f pt", parsed));
                            syncingSize[0] = false;
                            applySizeAndBounds.run();
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            });
            etFontSize.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus) {
                    String raw = etFontSize.getText().toString().trim().replace(",", ".");
                    float parsed = el.getFontSizePt();
                    try {
                        if (!raw.isEmpty()) parsed = Float.parseFloat(raw);
                    } catch (NumberFormatException ignored) {
                    }
                    if (parsed < MIN_FONT_PT || parsed > MAX_FONT_PT) {
                        Toast.makeText(context,
                                String.format(Locale.US, "حجم الخط المسموح من %.0f إلى %.0f pt", MIN_FONT_PT, MAX_FONT_PT),
                                Toast.LENGTH_SHORT).show();
                    }
                    float clamped = clampFont(parsed);
                    el.setFontSizePt(clamped);
                    syncingSize[0] = true;
                    etFontSize.setText(formatFontInput(clamped));
                    sliderSize.setValue(snapToStep(clamped, MIN_FONT_PT, MAX_FONT_PT, 1f));
                    tvSize.setText(String.format(Locale.US, "حجم الخط: %.1f pt", clamped));
                    syncingSize[0] = false;
                    applySizeAndBounds.run();
                }
            });
        }

        sliderSize.addOnChangeListener((s, v, fromUser) -> {
            if (!fromUser || syncingSize[0]) return;
            el.setFontSizePt(clampFont(v));
            tvSize.setText(String.format(Locale.US, "حجم الخط: %.1f pt", el.getFontSizePt()));
            if (etFontSize != null) {
                syncingSize[0] = true;
                etFontSize.setText(formatFontInput(el.getFontSizePt()));
                syncingSize[0] = false;
            }
            applySizeAndBounds.run();
        });

        sliderLine.addOnChangeListener((s, v, fromUser) -> {
            if (!fromUser) return;
            el.setLineSpacingMult(v);
            tvLine.setText(String.format(Locale.US, "تباعد الأسطر: %.1fx", v));
            applySizeAndBounds.run();
        });

        sliderOp.addOnChangeListener((s, v, fromUser) -> {
            if (!fromUser) return;
            el.setOpacity(v / 100f);
            tvOp.setText(String.format(Locale.US, "الشفافية: %.0f%%", v));
            dirty[0] = true;
            if (onLiveInvalidate != null) onLiveInvalidate.run();
        });

        root.findViewById(R.id.btn_prop_text_color).setOnClickListener(v ->
                EditorColorPickerDialog.show(context, "لون النص", el.getTextColor(), c -> {
                    el.setTextColor(c);
                    dirty[0] = true;
                    if (onLiveInvalidate != null) onLiveInvalidate.run();
                }));

        root.findViewById(R.id.btn_prop_text_bg).setOnClickListener(v ->
                EditorColorPickerDialog.show(context, "لون خلفية النص", el.getBackgroundColor(), c -> {
                    el.setBackgroundColor(c);
                    dirty[0] = true;
                    if (onLiveInvalidate != null) onLiveInvalidate.run();
                }));

        dialog.setOnDismissListener(d -> {
            if (dirty[0] && onCommit != null) {
                onCommit.run();
            }
        });

        dialog.show();
    }

    /**
     * Recalculates the element's required height using {@link StaticLayout} so larger font sizes
     * never clip or overlap vertically, and keeps the box inside page boundaries when possible.
     */
    public static void recalculateTextBounds(TextElement el,
                                             InvoiceDocument document,
                                             TaxInvoice invoice,
                                             TaxInvoiceStoreProfile store) {
        if (el == null) return;
        com.client.mystore.utils.editor.TextElementBoundsHelper.recalculateBounds(
                el, document, invoice, store);
        if (document != null && !el.isLocked()) {
            float pageH = document.getPageHeightPt();
            if (el.getY() + el.getHeight() > pageH) {
                el.setY(Math.max(0f, pageH - el.getHeight()));
            }
        }
    }

    public static float clampFont(float sizePt) {
        if (Float.isNaN(sizePt) || Float.isInfinite(sizePt)) return 10f;
        return Math.max(MIN_FONT_PT, Math.min(MAX_FONT_PT, sizePt));
    }

    public static float snapToStep(float value, float min, float max, float step) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return min;
        float clamped = Math.max(min, Math.min(max, value));
        if (step <= 0f) return clamped;
        float steps = Math.round((clamped - min) / step);
        float snapped = min + steps * step;
        return Math.max(min, Math.min(max, snapped));
    }

    private static String formatFontInput(float val) {
        if (Math.abs(val - Math.round(val)) < 0.05f) {
            return String.format(Locale.US, "%d", Math.round(val));
        }
        return String.format(Locale.US, "%.1f", val);
    }

    private static void styleToggle(Context ctx, MaterialButton btn, boolean active) {
        int primary = ContextCompat.getColor(ctx, R.color.stitch_primary);
        int white = ContextCompat.getColor(ctx, R.color.white);
        int dark = ContextCompat.getColor(ctx, R.color.stitch_on_surface);
        btn.setBackgroundColor(active ? primary : white);
        btn.setTextColor(active ? white : dark);
    }
}
