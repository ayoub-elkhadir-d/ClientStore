package com.client.mystore.models;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persistent visual layout customization options for the Tax Invoice (FACTURE) document.
 * Enforces safe bounds so elements never overlap or become unreadable.
 */
public class TaxInvoiceLayoutConfig {

    public static final String SIZE_SMALL = "SMALL";
    public static final String SIZE_MEDIUM = "MEDIUM";
    public static final String SIZE_LARGE = "LARGE";

    public static final String ALIGN_LEFT = "LEFT";
    public static final String ALIGN_CENTER = "CENTER";
    public static final String ALIGN_RIGHT = "RIGHT";
    public static final String ALIGN_START = "START";

    public static final String STORE_POS_BESIDE = "BESIDE_LOGO";
    public static final String STORE_POS_BELOW = "BELOW_LOGO";

    public static final String CUST_GRID = "GRID_2COL";
    public static final String CUST_STACKED = "STACKED";

    public static final String SPACING_COMPACT = "COMPACT";
    public static final String SPACING_NORMAL = "NORMAL";
    public static final String SPACING_RELAXED = "RELAXED";

    public static final String COLS_BALANCED = "BALANCED";
    public static final String COLS_WIDE_DESC = "WIDE_DESC";
    public static final String COLS_COMPACT_DESC = "COMPACT_DESC";

    private static final String PREF_NAME = "mystore_tax_layout_config";

    public String logoSize = SIZE_MEDIUM;
    public String logoAlignment = ALIGN_RIGHT;
    public String storeAlignment = ALIGN_LEFT;
    public String storePosition = STORE_POS_BESIDE;
    public boolean showStoreInHeader = true;

    public String customerAlignment = ALIGN_START;
    public String customerArrangement = CUST_GRID;
    public String customerSpacing = SPACING_NORMAL;

    public String fontSize = SIZE_MEDIUM;
    public String sectionSpacing = SPACING_NORMAL;
    public String tableColumns = COLS_BALANCED;
    public float marginMm = 10f;

    public static TaxInvoiceLayoutConfig load(Context context) {
        SharedPreferences p = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        TaxInvoiceLayoutConfig c = new TaxInvoiceLayoutConfig();
        c.logoSize = p.getString("logo_size", SIZE_MEDIUM);
        c.logoAlignment = p.getString("logo_align", ALIGN_RIGHT);
        c.storeAlignment = p.getString("store_align", ALIGN_LEFT);
        c.storePosition = p.getString("store_pos", STORE_POS_BESIDE);
        c.showStoreInHeader = p.getBoolean("show_store_header", true);

        c.customerAlignment = p.getString("cust_align", ALIGN_START);
        c.customerArrangement = p.getString("cust_arr", CUST_GRID);
        c.customerSpacing = p.getString("cust_spacing", SPACING_NORMAL);

        c.fontSize = p.getString("font_size", SIZE_MEDIUM);
        c.sectionSpacing = p.getString("sec_spacing", SPACING_NORMAL);
        c.tableColumns = p.getString("table_cols", COLS_BALANCED);
        c.marginMm = clampMargin(p.getFloat("margin_mm", 10f));
        return c;
    }

    public void save(Context context) {
        context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("logo_size", logoSize)
                .putString("logo_align", logoAlignment)
                .putString("store_align", storeAlignment)
                .putString("store_pos", storePosition)
                .putBoolean("show_store_header", showStoreInHeader)
                .putString("cust_align", customerAlignment)
                .putString("cust_arr", customerArrangement)
                .putString("cust_spacing", customerSpacing)
                .putString("font_size", fontSize)
                .putString("sec_spacing", sectionSpacing)
                .putString("table_cols", tableColumns)
                .putFloat("margin_mm", clampMargin(marginMm))
                .apply();
    }

    public void resetToDefaults() {
        logoSize = SIZE_MEDIUM;
        logoAlignment = ALIGN_RIGHT;
        storeAlignment = ALIGN_LEFT;
        storePosition = STORE_POS_BESIDE;
        showStoreInHeader = true;
        customerAlignment = ALIGN_START;
        customerArrangement = CUST_GRID;
        customerSpacing = SPACING_NORMAL;
        fontSize = SIZE_MEDIUM;
        sectionSpacing = SPACING_NORMAL;
        tableColumns = COLS_BALANCED;
        marginMm = 10f;
    }

    public float getFontMultiplier() {
        if (SIZE_SMALL.equals(fontSize)) return 0.90f;
        if (SIZE_LARGE.equals(fontSize)) return 1.14f;
        return 1.0f;
    }

    public float getSectionSpacingMultiplier() {
        if (SPACING_COMPACT.equals(sectionSpacing)) return 0.72f;
        if (SPACING_RELAXED.equals(sectionSpacing)) return 1.35f;
        return 1.0f;
    }

    public float getCustomerSpacingMultiplier() {
        if (SPACING_COMPACT.equals(customerSpacing)) return 0.70f;
        if (SPACING_RELAXED.equals(customerSpacing)) return 1.35f;
        return 1.0f;
    }

    public float getLogoBaseSizePt() {
        if (SIZE_SMALL.equals(logoSize)) return 40f;
        if (SIZE_LARGE.equals(logoSize)) return 78f;
        return 58f;
    }

    public static float clampMargin(float mm) {
        return Math.max(4f, Math.min(20f, mm));
    }
}
