package com.client.mystore.utils;

import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.TaxCustomer;
import com.client.mystore.models.TaxInvoice;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for customer identity normalization, payment status reconciliation,
 * and incremental payment receipt calculations.
 */
public class CustomerPaymentStatusTest {

    @Test
    public void testPhoneAndWalkInNormalization() {
        assertEquals("0612345678", PaymentStatusHelper.normalizePhone("06 12-34 (56) 78"));
        assertEquals("+212612345678", PaymentStatusHelper.normalizePhone("+212 612-345678"));
        assertTrue(PaymentStatusHelper.isWalkInCustomerName(""));
        assertTrue(PaymentStatusHelper.isWalkInCustomerName("زبون نقدي"));
        assertTrue(PaymentStatusHelper.isWalkInCustomerName("Client comptant"));
        assertTrue(PaymentStatusHelper.isWalkInCustomerName("Cash customer"));
        assertFalse(PaymentStatusHelper.isWalkInCustomerName("Mohamed Alami"));
    }

    @Test
    public void testPaidUnpaidPartialReconciliation() {
        PaymentStatusHelper.PaymentResult paid =
                PaymentStatusHelper.reconcileFromStatus(TaxInvoice.STATUS_PAID, 1000.0, 0.0);
        assertEquals(TaxInvoice.STATUS_PAID, paid.status);
        assertEquals(1000.0, paid.amountPaid, 0.001);
        assertEquals(0.0, paid.remainingAmount, 0.001);

        PaymentStatusHelper.PaymentResult unpaid =
                PaymentStatusHelper.reconcileFromStatus(TaxInvoice.STATUS_UNPAID, 1000.0, 400.0);
        assertEquals(TaxInvoice.STATUS_UNPAID, unpaid.status);
        assertEquals(0.0, unpaid.amountPaid, 0.001);
        assertEquals(1000.0, unpaid.remainingAmount, 0.001);

        PaymentStatusHelper.PaymentResult partial =
                PaymentStatusHelper.reconcileFromStatus(TaxInvoice.STATUS_PARTIAL, 1000.0, 400.0);
        assertEquals(TaxInvoice.STATUS_PARTIAL, partial.status);
        assertEquals(400.0, partial.amountPaid, 0.001);
        assertEquals(600.0, partial.remainingAmount, 0.001);
    }

    @Test
    public void testEnteredAmountAutoReconcilesAndClamps() {
        PaymentStatusHelper.PaymentResult zero =
                PaymentStatusHelper.reconcileFromEnteredAmount(1000.0, -50.0);
        assertEquals(TaxInvoice.STATUS_UNPAID, zero.status);
        assertEquals(0.0, zero.amountPaid, 0.001);
        assertEquals(1000.0, zero.remainingAmount, 0.001);

        PaymentStatusHelper.PaymentResult full =
                PaymentStatusHelper.reconcileFromEnteredAmount(1000.0, 1500.0);
        assertEquals(TaxInvoice.STATUS_PAID, full.status);
        assertEquals(1000.0, full.amountPaid, 0.001);
        assertEquals(0.0, full.remainingAmount, 0.001);

        PaymentStatusHelper.PaymentResult mid =
                PaymentStatusHelper.reconcileFromEnteredAmount(1000.0, 400.0);
        assertEquals(TaxInvoice.STATUS_PARTIAL, mid.status);
        assertEquals(400.0, mid.amountPaid, 0.001);
        assertEquals(600.0, mid.remainingAmount, 0.001);
    }

    @Test
    public void testIncrementalReceiptsNeverPrematurelyMarkPaid() {
        // First partial payment: 400 of 1000 -> PARTIAL, 600 remaining
        PaymentStatusHelper.PaymentResult r1 =
                PaymentStatusHelper.applyIncrementalPayment(1000.0, 0.0, 400.0);
        assertEquals(TaxInvoice.STATUS_PARTIAL, r1.status);
        assertEquals(400.0, r1.amountPaid, 0.001);
        assertEquals(600.0, r1.remainingAmount, 0.001);

        // Second partial payment: +350 -> 750 paid, 250 remaining -> still PARTIAL
        PaymentStatusHelper.PaymentResult r2 =
                PaymentStatusHelper.applyIncrementalPayment(1000.0, r1.amountPaid, 350.0);
        assertEquals(TaxInvoice.STATUS_PARTIAL, r2.status);
        assertEquals(750.0, r2.amountPaid, 0.001);
        assertEquals(250.0, r2.remainingAmount, 0.001);

        // Final payment: +250 -> 1000 paid, 0 remaining -> PAID
        PaymentStatusHelper.PaymentResult r3 =
                PaymentStatusHelper.applyIncrementalPayment(1000.0, r2.amountPaid, 250.0);
        assertEquals(TaxInvoice.STATUS_PAID, r3.status);
        assertEquals(1000.0, r3.amountPaid, 0.001);
        assertEquals(0.0, r3.remainingAmount, 0.001);
    }

    @Test
    public void testCustomerDomainsAreStrictlySeparated() {
        TaxCustomer taxCust = new TaxCustomer();
        taxCust.setName("Acme Corp");
        assertEquals(TaxCustomer.DOMAIN_TAX_INVOICE, taxCust.getCustomerDomain());

        TaxCustomer receiptCust = new TaxCustomer();
        receiptCust.setName("Acme Corp");
        receiptCust.setCustomerDomain(TaxCustomer.DOMAIN_PAYMENT_RECEIPT);
        assertEquals(TaxCustomer.DOMAIN_PAYMENT_RECEIPT, receiptCust.getCustomerDomain());

        // Blank/null domain safely defaults to TAX_INVOICE without throwing
        receiptCust.setCustomerDomain(null);
        assertEquals(TaxCustomer.DOMAIN_TAX_INVOICE, receiptCust.getCustomerDomain());

        // Payment Receipt docType is distinct from Delivery Note docType
        assertFalse(SalesInvoice.DOC_TYPE_PAYMENT_RECEIPT.equals(SalesInvoice.DOC_TYPE_DELIVERY_NOTE));
    }
}
