package com.client.mystore.models;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class SalesInvoiceTotalsTest {

    @Test
    public void computeTotals_handlesPricingModesAndScopedPercentDiscount() {
        List<SalesInvoiceItem> items = new ArrayList<>();
        SalesInvoiceItem item1 = new SalesInvoiceItem(1L, "A", 100.0, 100.0, 60.0, 2);
        item1.setDiscountEligible(true);
        SalesInvoiceItem item2 = new SalesInvoiceItem(2L, "B", 200.0, 200.0, 120.0, 1);
        item2.setDiscountEligible(false);
        items.add(item1);
        items.add(item2);

        // Standard mode, 10% discount on SELECTED items only (200 * 10% = 20)
        SalesInvoice.Totals t1 = SalesInvoice.computeTotals(
                items, SalesInvoice.MODE_STANDARD, SalesInvoice.DISCOUNT_PERCENT, 10.0, SalesInvoice.SCOPE_SELECTED, 0.0);
        assertEquals(400.0, t1.subtotalOriginal, 0.001);
        assertEquals(20.0, t1.discountAmount, 0.001);
        assertEquals(380.0, t1.totalNet, 0.001);
        assertEquals(3, t1.totalUnits);

        // Wholesale (-15%), fixed discount 30 on ALL items, 20% TVA
        SalesInvoice.Totals t2 = SalesInvoice.computeTotals(
                items, SalesInvoice.MODE_WHOLESALE, SalesInvoice.DISCOUNT_FIXED, 30.0, SalesInvoice.SCOPE_ALL, 20.0);
        // 85*2 + 170*1 = 340; net before tax = 310; tax = 62; net = 372
        assertEquals(340.0, t2.subtotalOriginal, 0.001);
        assertEquals(30.0, t2.discountAmount, 0.001);
        assertEquals(62.0, t2.taxAmount, 0.001);
        assertEquals(372.0, t2.totalNet, 0.001);
    }
}
