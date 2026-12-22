package com.client.mystore.database;

import com.client.mystore.models.SupplierTransaction;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DaoCalculationsTest {

    @Test
    public void supplierBalanceCalculation_handlesGoodsAndPayments() {
        double balance = 0.0;
        balance = SupplierDao.computeNextRunningBalance(balance, SupplierTransaction.TYPE_GOODS_RECEIVED, 1500.0);
        assertEquals(1500.0, balance, 0.001);

        balance = SupplierDao.computeNextRunningBalance(balance, SupplierTransaction.TYPE_PAYMENT, 600.0);
        assertEquals(900.0, balance, 0.001);

        // Overpayment clamps at 0
        balance = SupplierDao.computeNextRunningBalance(balance, SupplierTransaction.TYPE_PAYMENT, 1200.0);
        assertEquals(0.0, balance, 0.001);

        // Linked sale info does not alter balance
        balance = SupplierDao.computeNextRunningBalance(balance, SupplierTransaction.TYPE_LINKED_SALE_INFO, 500.0);
        assertEquals(0.0, balance, 0.001);
    }

    @Test
    public void stockDeduction_clampsAtZeroAndIgnoresNegativeSales() {
        assertEquals(7, SalesInvoiceDao.computeDeductedStock(10, 3));
        assertEquals(0, SalesInvoiceDao.computeDeductedStock(2, 5));
        assertEquals(10, SalesInvoiceDao.computeDeductedStock(10, -2));
    }

    @Test
    public void analyticsAggregation_protectsDivideByZeroAndBucketsCorrectly() {
        assertEquals(0.0, AnalyticsDao.computeAverageTicket(500.0, 0), 0.001);
        assertEquals(250.0, AnalyticsDao.computeAverageTicket(500.0, 2), 0.001);

        assertEquals(0.0, AnalyticsDao.computeMarginPercent(100.0, 0.0), 0.001);
        assertEquals(25.0, AnalyticsDao.computeMarginPercent(250.0, 1000.0), 0.001);

        assertEquals(0, AnalyticsDao.bucketIndexForTimestamp(100L, 100L, 1000L, 7));
        assertEquals(6, AnalyticsDao.bucketIndexForTimestamp(1000L, 100L, 1000L, 7));
        assertEquals(0, AnalyticsDao.bucketIndexForTimestamp(500L, 500L, 500L, 7));
    }
}
