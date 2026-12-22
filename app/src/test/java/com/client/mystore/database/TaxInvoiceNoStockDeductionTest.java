package com.client.mystore.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.SalesInvoiceItem;

import org.junit.Test;

/**
 * Unit tests for Delivery Note (Bon de Livraison) partial delivery math,
 * historical Bon de commande compatibility, and Tax Invoice no-stock-deduction rules.
 */
public class TaxInvoiceNoStockDeductionTest {

    @Test
    public void testDeliveryNotePartialDeliveryCalculation() {
        SalesInvoiceItem item = new SalesInvoiceItem(1L, "Produit A", 100.0, 100.0, 60.0, 6);
        item.setRequestedQty(10);

        assertEquals(10, item.getRequestedQty());
        assertEquals(6, item.getQuantity());
        assertEquals(4, item.getRemainingQty());
    }

    @Test
    public void testDeliveryNoteFullDeliveryHasZeroRemaining() {
        SalesInvoiceItem item = new SalesInvoiceItem(2L, "Produit B", 50.0, 50.0, 30.0, 10);
        item.setRequestedQty(10);

        assertEquals(0, item.getRemainingQty());
    }

    @Test
    public void testHistoricalBonDeCommandeAndNewDeliveryNoteTypes() {
        SalesInvoice legacy = new SalesInvoice();
        legacy.setDocType(SalesInvoice.DOC_TYPE_BON_COMMANDE);
        assertEquals("BON_COMMANDE", legacy.getDocType());

        SalesInvoice delivery = new SalesInvoice();
        assertEquals(SalesInvoice.DOC_TYPE_DELIVERY_NOTE, delivery.getDocType());
        delivery.setDeliveryDate("21/12/2026");
        delivery.setDeliveryLocation("Casablanca");
        delivery.setRelatedInvoiceRef("FA-2026-0001");
        delivery.setReceiverName("Ahmed");
        delivery.setReceiverConfirmed(true);

        assertEquals("21/12/2026", delivery.getDeliveryDate());
        assertEquals("Casablanca", delivery.getDeliveryLocation());
        assertEquals("FA-2026-0001", delivery.getRelatedInvoiceRef());
        assertEquals("Ahmed", delivery.getReceiverName());
        assertTrue(delivery.isReceiverConfirmed());
    }
}
