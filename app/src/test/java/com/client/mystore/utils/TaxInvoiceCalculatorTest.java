package com.client.mystore.utils;

import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceItem;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class TaxInvoiceCalculatorTest {

    @Test
    public void recalculatesMultiRateVatAndExemptLines() {
        TaxInvoice invoice = new TaxInvoice();
        invoice.setPaymentStatus(TaxInvoice.STATUS_PAID);

        TaxInvoiceItem item1 = new TaxInvoiceItem(1L, "Verres", 6.0, "وحدة", 120.0, 20.0, false);
        TaxInvoiceItem item2 = new TaxInvoiceItem(2L, "Transport", 1.0, "خدمة", 100.0, 14.0, false);
        TaxInvoiceItem item3 = new TaxInvoiceItem(3L, "Produit exonéré", 2.0, "وحدة", 50.0, 20.0, true);

        invoice.getItems().add(item1);
        invoice.getItems().add(item2);
        invoice.getItems().add(item3);

        TaxInvoiceCalculator.recalculate(invoice);

        assertEquals(920.00, invoice.getTotalHt(), 0.001);
        assertEquals(0.00, invoice.getTotalDiscount(), 0.001);
        assertEquals(920.00, invoice.getTaxableBase(), 0.001);
        // 720 * 20% = 144.00, 100 * 14% = 14.00, exempt = 0.00 -> 158.00
        assertEquals(158.00, invoice.getTotalTva(), 0.001);
        assertEquals(1078.00, invoice.getTotalTtc(), 0.001);
        assertEquals(144.00, invoice.getVatBreakdown().get(20.0), 0.001);
        assertEquals(14.00, invoice.getVatBreakdown().get(14.0), 0.001);
        assertFalse(invoice.getVatBreakdown().containsKey(0.0));
        assertEquals(1078.00, invoice.getAmountPaid(), 0.001);
        assertEquals(0.00, invoice.getRemainingAmount(), 0.001);
    }

    @Test
    public void recalculatesItemAndInvoiceDiscountsWithPartialPayment() {
        TaxInvoice invoice = new TaxInvoice();
        invoice.setDiscountType(TaxInvoice.DISCOUNT_PERCENT);
        invoice.setDiscountValue(10.0);
        invoice.setPaymentStatus(TaxInvoice.STATUS_PARTIAL);
        invoice.setAmountPaid(500.0);

        TaxInvoiceItem item = new TaxInvoiceItem(0L, "Service", 2.0, "ساعة", 500.0, 20.0, false);
        item.setDiscountType(TaxInvoiceItem.DISCOUNT_FIXED);
        item.setDiscountValue(100.0);
        invoice.getItems().add(item);

        TaxInvoiceCalculator.recalculate(invoice);

        // Gross = 1000, itemDisc = 100 -> lineNetHt = 900
        // Invoice 10% disc = 90 -> totalDiscount = 190, taxableBase = 810
        // TVA 20% of 810 = 162 -> TTC = 972
        assertEquals(1000.00, invoice.getTotalHt(), 0.001);
        assertEquals(190.00, invoice.getTotalDiscount(), 0.001);
        assertEquals(810.00, invoice.getTaxableBase(), 0.001);
        assertEquals(162.00, invoice.getTotalTva(), 0.001);
        assertEquals(972.00, invoice.getTotalTtc(), 0.001);
        assertEquals(500.00, invoice.getAmountPaid(), 0.001);
        assertEquals(472.00, invoice.getRemainingAmount(), 0.001);
    }

    @Test
    public void formatsCapitalWithCurrencyWithoutDuplicatingDh() {
        String formatted = TaxInvoiceCalculator.formatCapital("100000");
        org.junit.Assert.assertTrue(formatted.endsWith("DH"));
        org.junit.Assert.assertTrue(formatted.contains("100"));
        assertEquals("100,000.00 DH", TaxInvoiceCalculator.formatCapital("100,000.00 DH"));
        assertEquals("", TaxInvoiceCalculator.formatCapital("   "));
    }

    @Test
    public void partialAndUnpaidAndCumulativePaymentsReconcileAccurately() {
        // Invoice total: 1000.00 DH (1000 / 1.00 with 0% VAT)
        TaxInvoice invoice = new TaxInvoice();
        TaxInvoiceItem item = new TaxInvoiceItem(1L, "Test Item", 1.0, "u", 1000.0, 0.0, true);
        invoice.getItems().add(item);

        // Unpaid
        invoice.setPaymentStatus(TaxInvoice.STATUS_UNPAID);
        TaxInvoiceCalculator.recalculate(invoice);
        assertEquals(0.00, invoice.getAmountPaid(), 0.001);
        assertEquals(1000.00, invoice.getRemainingAmount(), 0.001);
        assertEquals("", com.client.mystore.utils.editor.DynamicFieldResolver.resolveRawValue("totals.paid", invoice, null));
        org.junit.Assert.assertFalse(com.client.mystore.utils.editor.DynamicFieldResolver.resolveRawValue("totals.remaining", invoice, null).isEmpty());

        // First payment: 400 -> Paid 400, Remaining 600
        invoice.setPaymentStatus(TaxInvoice.STATUS_PARTIAL);
        invoice.setAmountPaid(400.0);
        TaxInvoiceCalculator.recalculate(invoice);
        assertEquals(400.00, invoice.getAmountPaid(), 0.001);
        assertEquals(600.00, invoice.getRemainingAmount(), 0.001);
        org.junit.Assert.assertFalse(com.client.mystore.utils.editor.DynamicFieldResolver.resolveRawValue("totals.paid", invoice, null).isEmpty());
        org.junit.Assert.assertFalse(com.client.mystore.utils.editor.DynamicFieldResolver.resolveRawValue("totals.remaining", invoice, null).isEmpty());

        // Second payment: +200 -> Paid 600, Remaining 400
        PaymentStatusHelper.PaymentResult r2 = PaymentStatusHelper.reconcileFromEnteredAmount(
                invoice.getTotalTtc(), invoice.getAmountPaid() + 200.0);
        assertEquals(TaxInvoice.STATUS_PARTIAL, r2.status);
        assertEquals(600.00, r2.amountPaid, 0.001);
        assertEquals(400.00, r2.remainingAmount, 0.001);

        // Final payment: +400 -> Paid 1000, Remaining 0, Status PAID
        PaymentStatusHelper.PaymentResult r3 = PaymentStatusHelper.reconcileFromEnteredAmount(
                invoice.getTotalTtc(), r2.amountPaid + 400.0);
        assertEquals(TaxInvoice.STATUS_PAID, r3.status);
        assertEquals(1000.00, r3.amountPaid, 0.001);
        assertEquals(0.00, r3.remainingAmount, 0.001);

        invoice.setPaymentStatus(r3.status);
        invoice.setAmountPaid(r3.amountPaid);
        TaxInvoiceCalculator.recalculate(invoice);
        assertEquals("", com.client.mystore.utils.editor.DynamicFieldResolver.resolveRawValue("totals.paid", invoice, null));
        assertEquals("", com.client.mystore.utils.editor.DynamicFieldResolver.resolveRawValue("totals.remaining", invoice, null));
    }
}
