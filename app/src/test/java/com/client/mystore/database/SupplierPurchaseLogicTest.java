package com.client.mystore.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.client.mystore.models.Supplier;
import com.client.mystore.models.SupplierPurchase;

import org.junit.Test;

/**
 * Unit tests for supplier payment modes, batch status computation,
 * deferred-on-sale payable calculations, and multi-supplier FIFO scenarios.
 */
public class SupplierPurchaseLogicTest {

    @Test
    public void testDecimalHelpers() {
        assertEquals(250.0, SupplierPurchaseDao.mul2(50.0, 5), 0.001);
        assertEquals(150.0, SupplierPurchaseDao.mul2(50.0, 3), 0.001);
        assertEquals(123.46, SupplierPurchaseDao.round2(123.456), 0.001);
        assertEquals(0.0, SupplierPurchaseDao.mul2(50.0, 0), 0.001);
    }

    @Test
    public void testBatchStatusTransitions() {
        assertEquals(SupplierPurchase.STATUS_UNPAID, SupplierPurchaseDao.computeBatchStatus(0.0, 0.0));
        assertEquals(SupplierPurchase.STATUS_UNPAID, SupplierPurchaseDao.computeBatchStatus(250.0, 0.0));
        assertEquals(SupplierPurchase.STATUS_PARTIAL, SupplierPurchaseDao.computeBatchStatus(250.0, 100.0));
        assertEquals(SupplierPurchase.STATUS_PAID, SupplierPurchaseDao.computeBatchStatus(250.0, 250.0));
    }

    @Test
    public void testSingleDeferredSupplierTwoConsecutiveSales() {
        // Scenario: 10 units @ 50 DH (Paiement après vente)
        int supplied = 10;
        double unitCost = 50.0;
        int remaining = supplied;
        int sold = 0;
        double payable = 0.0;

        // First invoice sale: 3 units
        int sale1 = 3;
        int alloc1 = Math.min(sale1, remaining);
        remaining -= alloc1;
        sold += alloc1;
        payable = SupplierPurchaseDao.round2(payable + SupplierPurchaseDao.mul2(unitCost, alloc1));

        assertEquals(10, supplied);
        assertEquals(3, sold);
        assertEquals(7, remaining);
        assertEquals(150.0, payable, 0.001);
        assertEquals(7, SalesInvoiceDao.computeDeductedStock(10, sale1));

        // Second invoice sale: 2 units -> payable becomes 250 DH (not 400 DH)
        int sale2 = 2;
        int alloc2 = Math.min(sale2, remaining);
        remaining -= alloc2;
        sold += alloc2;
        payable = SupplierPurchaseDao.round2(payable + SupplierPurchaseDao.mul2(unitCost, alloc2));

        assertEquals(5, sold);
        assertEquals(5, remaining);
        assertEquals(250.0, payable, 0.001);
    }

    @Test
    public void testMultiSupplierFifoSaleAllocation() {
        // Supplier 1: 10 units @ 50 DH (deferred)
        // Supplier 2: 15 units @ 40 DH (deferred)
        int sup1Rem = 10;
        int sup2Rem = 15;
        int saleQty = 12;

        int alloc1 = Math.min(saleQty, sup1Rem);
        sup1Rem -= alloc1;
        double payable1 = SupplierPurchaseDao.mul2(50.0, alloc1);

        int remainingToAlloc = saleQty - alloc1;
        int alloc2 = Math.min(remainingToAlloc, sup2Rem);
        sup2Rem -= alloc2;
        double payable2 = SupplierPurchaseDao.mul2(40.0, alloc2);

        assertEquals(10, alloc1);
        assertEquals(0, sup1Rem);
        assertEquals(500.0, payable1, 0.001);

        assertEquals(2, alloc2);
        assertEquals(13, sup2Rem);
        assertEquals(80.0, payable2, 0.001);
    }

    @Test
    public void testDeferredOnSaleLifecycleExample() {
        Supplier s = new Supplier();
        s.setPaymentMode(Supplier.PAYMENT_MODE_DEFERRED_ON_SALE);
        assertTrue(s.isDeferredOnSale());

        s.setTotalSuppliedQty(20);
        s.setTotalSoldQty(0);
        s.setTotalUnsoldQty(20);
        s.setTotalPurchaseValue(1000.0);
        s.setTotalPayable(0.0);
        s.setTotalPaid(0.0);
        assertEquals(0.0, s.getOutstandingBalance(), 0.001);

        s.setTotalSoldQty(5);
        s.setTotalUnsoldQty(15);
        s.setTotalPayable(250.0);
        assertEquals(250.0, s.getOutstandingBalance(), 0.001);
        assertEquals(Supplier.STATUS_UNPAID, s.getPaymentStatus());

        s.setTotalPaid(250.0);
        assertEquals(0.0, s.getOutstandingBalance(), 0.001);
        assertEquals(Supplier.STATUS_PAID, s.getPaymentStatus());

        s.setTotalSoldQty(8);
        s.setTotalUnsoldQty(12);
        s.setTotalPayable(400.0);
        assertEquals(150.0, s.getOutstandingBalance(), 0.001);
        assertEquals(Supplier.STATUS_PARTIAL, s.getPaymentStatus());
    }

    @Test
    public void testImmediatePaymentSupplierMode() {
        Supplier s = new Supplier();
        s.setPaymentMode(Supplier.PAYMENT_MODE_IMMEDIATE);
        assertFalse(s.isDeferredOnSale());

        s.setTotalSuppliedQty(10);
        s.setTotalPurchaseValue(500.0);
        s.setTotalPayable(500.0);
        s.setTotalPaid(300.0);
        assertEquals(200.0, s.getOutstandingBalance(), 0.001);
        assertEquals(Supplier.STATUS_PARTIAL, s.getPaymentStatus());
    }
}
