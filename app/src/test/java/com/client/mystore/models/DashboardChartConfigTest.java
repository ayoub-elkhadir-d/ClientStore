package com.client.mystore.models;

import com.client.mystore.database.DashboardDao;

import org.junit.Test;

import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DashboardChartConfigTest {

    @Test
    public void chartSettingsConfig_defaultsAndMetricGuardsWork() {
        ChartSettingsConfig cfg = new ChartSettingsConfig();
        assertEquals(ChartSettingsConfig.RANGE_LAST_7_DAYS, cfg.dateRange);
        assertEquals(ChartSettingsConfig.CHART_AREA, cfg.chartType);
        assertTrue(cfg.hasAnyMetricEnabled());
        assertTrue(cfg.hasAnyMonetaryMetricEnabled());

        cfg.showSales = false;
        cfg.showProfit = false;
        cfg.showCollected = false;
        cfg.showOutstanding = false;
        cfg.showInvoices = true;
        assertTrue(cfg.hasAnyMetricEnabled());
        assertFalse(cfg.hasAnyMonetaryMetricEnabled());
    }

    @Test
    public void resolveDateRangeBounds_ordersStartBeforeEndForAllRanges() {
        int[] ranges = {
                ChartSettingsConfig.RANGE_TODAY,
                ChartSettingsConfig.RANGE_LAST_7_DAYS,
                ChartSettingsConfig.RANGE_THIS_MONTH,
                ChartSettingsConfig.RANGE_LAST_MONTH,
                ChartSettingsConfig.RANGE_LAST_30_DAYS,
                ChartSettingsConfig.RANGE_LAST_3_MONTHS,
                ChartSettingsConfig.RANGE_LAST_6_MONTHS,
                ChartSettingsConfig.RANGE_THIS_YEAR,
                ChartSettingsConfig.RANGE_LAST_YEAR
        };
        for (int r : ranges) {
            ChartSettingsConfig cfg = new ChartSettingsConfig();
            cfg.dateRange = r;
            long[] bounds = DashboardDao.resolveDateRangeBounds(cfg);
            assertTrue("Range " + r + " start <= end", bounds[0] <= bounds[1]);
        }

        ChartSettingsConfig custom = new ChartSettingsConfig();
        custom.dateRange = ChartSettingsConfig.RANGE_CUSTOM;
        Calendar c = Calendar.getInstance();
        c.set(2026, Calendar.DECEMBER, 10);
        custom.customStartMillis = c.getTimeInMillis();
        c.set(2026, Calendar.DECEMBER, 20);
        custom.customEndMillis = c.getTimeInMillis();
        long[] customBounds = DashboardDao.resolveDateRangeBounds(custom);
        assertTrue(customBounds[0] < customBounds[1]);
    }
}
