package com.client.mystore.views;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.client.mystore.views.SalesProfitSplineChartView.ChartPoint;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SalesProfitSplineChartViewTest {

    @Test
    public void computeSafeMaxValue_handlesEmptyAndZeroDatasets() {
        assertEquals(100.0, SalesProfitSplineChartView.computeSafeMaxValue(null), 0.001);
        assertEquals(100.0, SalesProfitSplineChartView.computeSafeMaxValue(Collections.emptyList()), 0.001);
        assertEquals(100.0, SalesProfitSplineChartView.computeSafeMaxValue(
                Arrays.asList(new ChartPoint("1", 0.0, 0.0), new ChartPoint("2", Double.NaN, -5.0))), 0.001);
    }

    @Test
    public void computeSafeMaxValue_scalesAbovePeak() {
        double max = SalesProfitSplineChartView.computeSafeMaxValue(
                Arrays.asList(new ChartPoint("1", 1000.0, 300.0), new ChartPoint("2", 2000.0, 700.0)));
        assertTrue(max > 2000.0);
        assertEquals(2300.0, max, 0.01);
    }

    @Test
    public void formatAxisValue_formatsCompactUnits() {
        assertEquals("0", SalesProfitSplineChartView.formatAxisValue(0));
        assertEquals("500", SalesProfitSplineChartView.formatAxisValue(500));
        assertEquals("2.5K", SalesProfitSplineChartView.formatAxisValue(2500));
        assertEquals("1.5M", SalesProfitSplineChartView.formatAxisValue(1_500_000));
    }
}
