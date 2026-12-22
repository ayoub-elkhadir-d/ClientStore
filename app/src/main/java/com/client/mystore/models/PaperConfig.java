package com.client.mystore.models;

import android.content.Context;
import android.content.SharedPreferences;
import android.print.PrintAttributes;

import java.util.Locale;

/**
 * Paper configuration model and SharedPreferences persistence for invoice printing & PDF export.
 */
public class PaperConfig {

    public static final String PRESET_A4 = "A4";
    public static final String PRESET_A5 = "A5";
    public static final String PRESET_A6 = "A6";
    public static final String PRESET_THERMAL_80 = "THERMAL_80";
    public static final String PRESET_THERMAL_58 = "THERMAL_58";
    public static final String PRESET_CUSTOM = "CUSTOM";

    private static final String PREF_NAME = "mystore_paper_config";
    private static final String KEY_PRESET = "preset";
    private static final String KEY_WIDTH_MM = "width_mm";
    private static final String KEY_HEIGHT_MM = "height_mm";
    private static final String KEY_LANDSCAPE = "landscape";
    private static final String KEY_ROLL_PAPER = "roll_paper";
    private static final String KEY_MARGIN_MM = "margin_mm";

    private String preset = PRESET_A4;
    private float widthMm = 210f;
    private float heightMm = 297f;
    private boolean landscape = false;
    private boolean rollPaper = false;
    private float marginMm = 8f;

    public PaperConfig() {
    }

    public PaperConfig(String preset, float widthMm, float heightMm,
                       boolean landscape, boolean rollPaper, float marginMm) {
        this.preset = preset;
        this.widthMm = widthMm;
        this.heightMm = heightMm;
        this.landscape = landscape;
        this.rollPaper = rollPaper;
        this.marginMm = marginMm;
    }

    public static PaperConfig forPreset(String preset) {
        if (PRESET_A5.equals(preset)) {
            return new PaperConfig(PRESET_A5, 148f, 210f, false, false, 7f);
        } else if (PRESET_A6.equals(preset)) {
            return new PaperConfig(PRESET_A6, 105f, 148f, false, false, 5f);
        } else if (PRESET_THERMAL_80.equals(preset)) {
            return new PaperConfig(PRESET_THERMAL_80, 80f, 0f, false, true, 3f);
        } else if (PRESET_THERMAL_58.equals(preset)) {
            return new PaperConfig(PRESET_THERMAL_58, 58f, 0f, false, true, 2.5f);
        } else if (PRESET_CUSTOM.equals(preset)) {
            return new PaperConfig(PRESET_CUSTOM, 210f, 297f, false, false, 8f);
        }
        return new PaperConfig(PRESET_A4, 210f, 297f, false, false, 8f);
    }

    public static PaperConfig load(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String preset = prefs.getString(KEY_PRESET, PRESET_A4);
        PaperConfig def = forPreset(preset);
        float w = prefs.getFloat(KEY_WIDTH_MM, def.widthMm);
        float h = prefs.getFloat(KEY_HEIGHT_MM, def.heightMm);
        boolean land = prefs.getBoolean(KEY_LANDSCAPE, def.landscape);
        boolean roll = prefs.getBoolean(KEY_ROLL_PAPER, def.rollPaper);
        float margin = prefs.getFloat(KEY_MARGIN_MM, def.marginMm);
        return new PaperConfig(preset, w, h, land, roll, margin);
    }

    public void save(Context context) {
        context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PRESET, preset)
                .putFloat(KEY_WIDTH_MM, widthMm)
                .putFloat(KEY_HEIGHT_MM, heightMm)
                .putBoolean(KEY_LANDSCAPE, landscape)
                .putBoolean(KEY_ROLL_PAPER, rollPaper)
                .putFloat(KEY_MARGIN_MM, marginMm)
                .apply();
    }

    public static float mmToPoints(float mm) {
        return mm * 72f / 25.4f;
    }

    public static int mmToMils(float mm) {
        return Math.round(mm * 1000f / 25.4f);
    }

    public boolean isThermal() {
        return PRESET_THERMAL_80.equals(preset)
                || PRESET_THERMAL_58.equals(preset)
                || widthMm <= 88f;
    }

    public boolean isThermal58() {
        return PRESET_THERMAL_58.equals(preset) || widthMm <= 64f;
    }

    public int getPageWidthPt() {
        float wMm = (landscape && !rollPaper && heightMm > 0) ? heightMm : widthMm;
        return Math.max(120, Math.round(mmToPoints(wMm)));
    }

    public int getPageHeightPt() {
        if (rollPaper || heightMm <= 0) {
            return 0; // Variable length determined by measured content
        }
        float hMm = (landscape) ? widthMm : heightMm;
        return Math.max(160, Math.round(mmToPoints(hMm)));
    }

    public float getMarginPt() {
        return Math.max(4f, mmToPoints(marginMm));
    }

    public String getDisplayLabel() {
        if (PRESET_THERMAL_80.equals(preset)) return "حراري 80 مم (رول)";
        if (PRESET_THERMAL_58.equals(preset)) return "حراري 58 مم (رول)";
        float effW = (landscape && !rollPaper && heightMm > 0) ? heightMm : widthMm;
        float effH = (landscape && !rollPaper && heightMm > 0) ? widthMm : heightMm;
        String base = PRESET_CUSTOM.equals(preset) ? "مخصص" : preset;
        if (rollPaper || effH <= 0) {
            return String.format(Locale.US, "%s (%.0f مم • رول)", base, effW);
        }
        return String.format(Locale.US, "%s (%.0f×%.0f مم)", base, effW, effH);
    }

    public PrintAttributes.MediaSize toMediaSize() {
        if (PRESET_A4.equals(preset)) {
            return landscape ? PrintAttributes.MediaSize.ISO_A4.asLandscape()
                    : PrintAttributes.MediaSize.ISO_A4;
        }
        if (PRESET_A5.equals(preset)) {
            return landscape ? PrintAttributes.MediaSize.ISO_A5.asLandscape()
                    : PrintAttributes.MediaSize.ISO_A5;
        }
        if (PRESET_A6.equals(preset)) {
            return landscape ? PrintAttributes.MediaSize.ISO_A6.asLandscape()
                    : PrintAttributes.MediaSize.ISO_A6;
        }
        float effH = rollPaper || heightMm <= 0 ? 297f : heightMm;
        PrintAttributes.MediaSize ms = new PrintAttributes.MediaSize(
                "MYSTORE_" + preset,
                getDisplayLabel(),
                mmToMils(widthMm),
                mmToMils(effH)
        );
        return (landscape && !rollPaper) ? ms.asLandscape() : ms;
    }

    public static String validate(float widthMm, float heightMm, boolean rollPaper, float marginMm) {
        if (widthMm < 40f || widthMm > 500f) {
            return "العرض يجب أن يكون بين 40 و 500 مم";
        }
        if (!rollPaper && (heightMm < 40f || heightMm > 1000f)) {
            return "الارتفاع يجب أن يكون بين 40 و 1000 مم";
        }
        if (marginMm < 0f || marginMm > 30f || marginMm * 2f >= widthMm - 20f) {
            return "قيمة الهوامش غير مناسبة لعرض الورق";
        }
        return null;
    }

    public String getPreset() { return preset; }
    public void setPreset(String preset) { this.preset = preset; }

    public float getWidthMm() { return widthMm; }
    public void setWidthMm(float widthMm) { this.widthMm = widthMm; }

    public float getHeightMm() { return heightMm; }
    public void setHeightMm(float heightMm) { this.heightMm = heightMm; }

    public boolean isLandscape() { return landscape; }
    public void setLandscape(boolean landscape) { this.landscape = landscape; }

    public boolean isRollPaper() { return rollPaper; }
    public void setRollPaper(boolean rollPaper) { this.rollPaper = rollPaper; }

    public float getMarginMm() { return marginMm; }
    public void setMarginMm(float marginMm) { this.marginMm = marginMm; }
}
