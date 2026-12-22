package com.client.mystore.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class InvoicePdfGeneratorTest {

    @Test
    public void computePageCount_handlesSingleAndMultiPageInvoices() {
        assertEquals(1, InvoicePdfGenerator.computePageCount(1, 15, 23));
        assertEquals(1, InvoicePdfGenerator.computePageCount(15, 15, 23));
        assertEquals(2, InvoicePdfGenerator.computePageCount(16, 15, 23));
        assertEquals(2, InvoicePdfGenerator.computePageCount(20, 15, 23));
        assertEquals(2, InvoicePdfGenerator.computePageCount(38, 15, 23));
        assertEquals(3, InvoicePdfGenerator.computePageCount(39, 15, 23));
    }
}
