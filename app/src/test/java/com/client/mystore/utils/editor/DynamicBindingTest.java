package com.client.mystore.utils.editor;

import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceItem;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.client.mystore.utils.TaxInvoiceCalculator;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DynamicBindingTest {

    @Test
    public void dynamicBindingsResolveRealDataAndHideEmptyFieldsCleanly() {
        TaxInvoiceStoreProfile store = new TaxInvoiceStoreProfile();
        store.storeName = "Maison Atlas";
        store.ice = "001234567890123";
        store.showIce = true;
        store.capital = "100000";
        store.showCapital = true;
        store.fax = "";
        store.showFax = false;

        TaxInvoice inv = new TaxInvoice();
        inv.setInvoiceNumber("FA-2026-0042");
        inv.setCustomerName("Epicerie du Quartier");
        inv.setCustomerIce("");
        inv.getItems().add(new TaxInvoiceItem(1L, "Verres", 2.0, "وحدة", 100.0, 20.0, false));
        TaxInvoiceCalculator.recalculate(inv);

        DynamicInvoiceElement elNum = new DynamicInvoiceElement();
        elNum.setFieldKey("invoice.number");
        elNum.setPrefix("N° ");
        assertEquals("N° FA-2026-0042", DynamicFieldResolver.resolve(elNum, inv, store));

        DynamicInvoiceElement elCustIce = new DynamicInvoiceElement();
        elCustIce.setFieldKey("customer.ice");
        elCustIce.setPrefix("ICE : ");
        // Empty value must NOT render orphan prefix
        assertEquals("", DynamicFieldResolver.resolve(elCustIce, inv, store));

        DynamicInvoiceElement elCap = new DynamicInvoiceElement();
        elCap.setFieldKey("store.capital");
        elCap.setPrefix("Capital : ");
        String cap = DynamicFieldResolver.resolve(elCap, inv, store);
        assertTrue(cap.startsWith("Capital : ") && cap.endsWith("DH"));

        DynamicInvoiceElement elTtc = new DynamicInvoiceElement();
        elTtc.setFieldKey("totals.ttc");
        assertTrue(DynamicFieldResolver.resolve(elTtc, inv, store).contains("240"));
    }
}
