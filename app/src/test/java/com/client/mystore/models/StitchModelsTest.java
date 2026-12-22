package com.client.mystore.models;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StitchModelsTest {

    @Test
    public void product_stockStatus_evaluatesCorrectly() {
        Product p = new Product();
        p.setMinStockAlert(5);

        p.setStockQuantity(0);
        assertTrue(p.isOutOfStock());
        assertFalse(p.isLowStock());
        assertEquals(Product.STOCK_OUT, p.getStockStatus());

        p.setStockQuantity(5);
        assertFalse(p.isOutOfStock());
        assertTrue(p.isLowStock());
        assertEquals(Product.STOCK_LOW, p.getStockStatus());

        p.setStockQuantity(12);
        assertFalse(p.isOutOfStock());
        assertFalse(p.isLowStock());
        assertEquals(Product.STOCK_AVAILABLE, p.getStockStatus());
    }

    @Test
    public void supplier_balanceAndStatus_evaluatesCorrectly() {
        Supplier s = new Supplier();
        s.setFullName("الحاج محمد");
        assertEquals("ا", s.getAvatarInitial());

        s.setTotalGoodsReceived(10000);
        s.setTotalPaid(0);
        assertEquals(10000, s.getOutstandingBalance(), 0.001);
        assertEquals(Supplier.STATUS_UNPAID, s.getPaymentStatus());

        s.setTotalPaid(4000);
        assertEquals(6000, s.getOutstandingBalance(), 0.001);
        assertEquals(Supplier.STATUS_PARTIAL, s.getPaymentStatus());

        s.setTotalPaid(10000);
        assertEquals(0, s.getOutstandingBalance(), 0.001);
        assertEquals(Supplier.STATUS_PAID, s.getPaymentStatus());
    }

    @Test
    public void salesInvoice_pricingModeAndDiscount_evaluatesCorrectly() {
        assertEquals(100.0, SalesInvoice.applyPricingMode(100.0, SalesInvoice.MODE_STANDARD), 0.001);
        assertEquals(95.0, SalesInvoice.applyPricingMode(100.0, SalesInvoice.MODE_RETAIL), 0.001);
        assertEquals(85.0, SalesInvoice.applyPricingMode(100.0, SalesInvoice.MODE_WHOLESALE), 0.001);

        assertEquals(50.0, SalesInvoice.computeDiscountAmount(500.0, SalesInvoice.DISCOUNT_FIXED, 50.0), 0.001);
        assertEquals(500.0, SalesInvoice.computeDiscountAmount(500.0, SalesInvoice.DISCOUNT_FIXED, 900.0), 0.001);
        assertEquals(75.0, SalesInvoice.computeDiscountAmount(500.0, SalesInvoice.DISCOUNT_PERCENT, 15.0), 0.001);
        assertEquals(500.0, SalesInvoice.computeDiscountAmount(500.0, SalesInvoice.DISCOUNT_PERCENT, 150.0), 0.001);
    }
}
