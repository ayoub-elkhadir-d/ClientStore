package com.client.mystore.models;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persistent configuration for the Home Dashboard interactive Sales & Profit statistics chart.
 */
public class ChartSettingsConfig {

    private static final String PREF_NAME = "mystore_dashboard_chart";

    // Date Ranges
    public static final int RANGE_TODAY = 0;
    public static final int RANGE_LAST_7_DAYS = 1;
    public static final int RANGE_THIS_MONTH = 2;
    public static final int RANGE_LAST_MONTH = 3;
    public static final int RANGE_LAST_30_DAYS = 4;
    public static final int RANGE_LAST_3_MONTHS = 5;
    public static final int RANGE_LAST_6_MONTHS = 6;
    public static final int RANGE_THIS_YEAR = 7;
    public static final int RANGE_LAST_YEAR = 8;
    public static final int RANGE_CUSTOM = 9;

    // Chart Types
    public static final int CHART_LINE = 0;
    public static final int CHART_SMOOTH_LINE = 1;
    public static final int CHART_AREA = 2;
    public static final int CHART_BAR = 3;
    public static final int CHART_GROUPED_BAR = 4;
    public static final int CHART_STACKED_BAR = 5;

    public int dateRange = RANGE_LAST_7_DAYS;
    public int chartType = CHART_AREA;
    public long customStartMillis = 0L;
    public long customEndMillis = 0L;

    public boolean showSales = true;
    public boolean showProfit = true;
    public boolean showInvoices = false;
    public boolean showCollected = false;
    public boolean showOutstanding = false;

    public static ChartSettingsConfig load(Context context) {
        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        ChartSettingsConfig c = new ChartSettingsConfig();
        c.dateRange = sp.getInt("date_range", RANGE_LAST_7_DAYS);
        c.chartType = sp.getInt("chart_type", CHART_AREA);
        c.customStartMillis = sp.getLong("custom_start", 0L);
        c.customEndMillis = sp.getLong("custom_end", 0L);
        c.showSales = sp.getBoolean("show_sales", true);
        c.showProfit = sp.getBoolean("show_profit", true);
        c.showInvoices = sp.getBoolean("show_invoices", false);
        c.showCollected = sp.getBoolean("show_collected", false);
        c.showOutstanding = sp.getBoolean("show_outstanding", false);
        if (!c.hasAnyMetricEnabled()) {
            c.showSales = true;
        }
        return c;
    }

    public void save(Context context) {
        if (!hasAnyMetricEnabled()) {
            showSales = true;
        }
        context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt("date_range", dateRange)
                .putInt("chart_type", chartType)
                .putLong("custom_start", customStartMillis)
                .putLong("custom_end", customEndMillis)
                .putBoolean("show_sales", showSales)
                .putBoolean("show_profit", showProfit)
                .putBoolean("show_invoices", showInvoices)
                .putBoolean("show_collected", showCollected)
                .putBoolean("show_outstanding", showOutstanding)
                .apply();
    }

    public boolean hasAnyMetricEnabled() {
        return showSales || showProfit || showInvoices || showCollected || showOutstanding;
    }

    public boolean hasAnyMonetaryMetricEnabled() {
        return showSales || showProfit || showCollected || showOutstanding;
    }
}
