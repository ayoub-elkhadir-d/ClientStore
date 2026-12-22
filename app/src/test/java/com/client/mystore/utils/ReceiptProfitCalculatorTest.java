package com.client.mystore.utils;

import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.SalesInvoiceItem;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ReceiptProfitCalculatorTest {

    @Test
    public void calculatesStandardSaleProfitAccurately() {
        SalesInvoice inv = new SalesInvoice();
        inv.setId(1L);
        inv.setStatus(SalesInvoice.STATUS_PAID);
        inv.setTotalNet(500.0);

        SalesInvoiceItem item = new SalesInvoiceItem();
        item.setId(10L);
        item.setQuantity(5);
        item.setUnitPriceApplied(100.0);
        item.setUnitCostSnapshot(70.0);
        item.setLineTotal(500.0);
        inv.setItems(Collections.singletonList(item));

        ReceiptProfitCalculator.ProfitSummary res1 =
                ReceiptProfitCalculator.calculate(inv, Collections.emptyList());
        assertTrue(res1.available);
        assertEquals(500.00, res1.salesAmount, 0.001);
        assertEquals(350.00, res1.purchaseCost, 0.001);
        assertEquals(150.00, res1.realizedProfit, 0.001);
        assertFalse(res1.isPartialOrUnpaidSale);

        item.setUnitCostSnapshot(80.0);
        ReceiptProfitCalculator.ProfitSummary res2 =
                ReceiptProfitCalculator.calculate(inv, Collections.emptyList());
        assertEquals(400.00, res2.purchaseCost, 0.001);
        assertEquals(100.00, res2.realizedProfit, 0.001);
    }

    @Test
    public void calculatesMultiProductAndMultiBatchFifoAllocations() {
        SalesInvoice inv = new SalesInvoice();
        inv.setId(2L);
        inv.setStatus(SalesInvoice.STATUS_PAID);
        // 2 * 100 + 3 * 100 = 500 - 30 discount = 470
        inv.setTotalNet(470.0);

        SalesInvoiceItem itemA = new SalesInvoiceItem();
        itemA.setId(20L);
        itemA.setQuantity(4);
        itemA.setUnitCostSnapshot(99.0); // historical snapshot ignored when exact batches exist

        SalesInvoiceItem itemB = new SalesInvoiceItem();
        itemB.setId(21L);
        itemB.setQuantity(2);
        itemB.setUnitCostSnapshot(50.0); // fallback when no batch row

        inv.setItems(Arrays.asList(itemA, itemB));

        // Product A sourced from 2 supplier batches: 2 @ 60.0 + 2 @ 75.0 = 270.0
        // Product B fallback: 2 @ 50.0 = 100.0 -> Total Cost = 370.0 -> Profit = 100.0
        ReceiptProfitCalculator.ProfitSummary res = ReceiptProfitCalculator.calculate(
                inv,
                Arrays.asList(
                        new ReceiptProfitCalculator.BatchAllocation(20L, 2, 60.0),
                        new ReceiptProfitCalculator.BatchAllocation(20L, 2, 75.0)
                ));

        assertTrue(res.available);
        assertEquals(470.00, res.salesAmount, 0.001);
        assertEquals(370.00, res.purchaseCost, 0.001);
        assertEquals(100.00, res.realizedProfit, 0.001);
    }

    @Test
    public void handlesPartialPaymentWithoutDuplicatingOrUsingCollectedCashAsProfit() {
        SalesInvoice inv = new SalesInvoice();
        inv.setId(3L);
        inv.setStatus(SalesInvoice.STATUS_PARTIAL);
        inv.setTotalNet(500.0);
        inv.setAmountPaid(200.0);
        inv.setRemainingAmount(300.0);

        SalesInvoiceItem item = new SalesInvoiceItem();
        item.setId(30L);
        item.setQuantity(5);
        item.setUnitCostSnapshot(70.0);
        inv.setItems(Collections.singletonList(item));

        ReceiptProfitCalculator.ProfitSummary res =
                ReceiptProfitCalculator.calculate(inv, Collections.emptyList());

        assertTrue(res.available);
        assertTrue(res.isPartialOrUnpaidSale);
        assertEquals(500.00, res.salesAmount, 0.001);
        assertEquals(350.00, res.purchaseCost, 0.001);
        assertEquals(150.00, res.realizedProfit, 0.001);
    }

    @Test
    public void standaloneReceiptWithoutItemsReturnsUnavailable() {
        SalesInvoice standalone = new SalesInvoice();
        standalone.setId(4L);
        standalone.setStatus(SalesInvoice.STATUS_PAID);
        standalone.setTotalNet(0.0);
        standalone.setAmountPaid(250.0);
        standalone.setItems(Collections.emptyList());

        ReceiptProfitCalculator.ProfitSummary res =
                ReceiptProfitCalculator.calculate(standalone, Collections.emptyList());
        assertFalse(res.available);
    }
}
