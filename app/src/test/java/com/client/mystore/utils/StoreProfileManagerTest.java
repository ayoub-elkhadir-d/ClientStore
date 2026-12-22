package com.client.mystore.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class StoreProfileManagerTest {

    @Test
    public void formatInvoiceNumber_formatsWithPrefixAndZeroPadding() {
        assertEquals("INV-0001", StoreProfileManager.formatInvoiceNumber("INV", 1));
        assertEquals("FAC-0049", StoreProfileManager.formatInvoiceNumber("fac", 49));
        assertEquals("INV-2049", StoreProfileManager.formatInvoiceNumber("", 2049));
        assertEquals("INV-0001", StoreProfileManager.formatInvoiceNumber(null, 0));
    }
}
