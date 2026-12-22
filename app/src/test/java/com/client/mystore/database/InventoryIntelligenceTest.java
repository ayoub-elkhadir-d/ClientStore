package com.client.mystore.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.client.mystore.models.Product;
import com.client.mystore.utils.ProductQrHelper;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/**
 * Unit tests for batch-aware Inventory Intelligence (distinct product types vs total stock units,
 * historical batch Inventory Capital, Estimated Potential Profit, and unknown-cost handling)
 * and Product QR identifier resolution.
 */
public class InventoryIntelligenceTest {

    @Test
    public void testDistinctTypesVsTotalStockUnits() {
        DashboardDao.ProductInventoryInput sugar = new DashboardDao.ProductInventoryInput(
                30, 10.0, 15.0, Collections.emptyList());
        DashboardDao.ProductInventoryInput oil = new DashboardDao.ProductInventoryInput(
                20, 20.0, 28.0, Collections.emptyList());
        DashboardDao.ProductInventoryInput rice = new DashboardDao.ProductInventoryInput(
                50, 12.0, 16.0, Collections.emptyList());

        DashboardDao.InventoryIntelligence intel = DashboardDao.computeInventoryIntelligence(
                Arrays.asList(sugar, oil, rice), 0, 0);

        assertEquals(3, intel.distinctProductTypes);
        assertEquals(100, intel.totalStockUnits);
        // Capital: 30*10 + 20*20 + 50*12 = 300 + 400 + 600 = 1300
        assertEquals(1300.0, intel.inventoryCapital, 0.001);
        // Potential profit: 30*5 + 20*8 + 50*4 = 150 + 160 + 200 = 510
        assertEquals(510.0, intel.estimatedPotentialProfit, 0.001);
        assertEquals(0, intel.unknownCostUnits);
    }

    @Test
    public void testMultiBatchHistoricalCapitalAndPotentialProfit() {
        // Product with 15 units: 10 from batch @ 40 DH, 5 from batch @ 50 DH; selling price 70 DH
        DashboardDao.ProductInventoryInput p = new DashboardDao.ProductInventoryInput(
                15, 50.0, 70.0, Arrays.asList(
                        new DashboardDao.BatchSlice(10, 40.0),
                        new DashboardDao.BatchSlice(5, 50.0)));

        DashboardDao.InventoryIntelligence intel = DashboardDao.computeInventoryIntelligence(
                Collections.singletonList(p), 0, 0);

        // Capital = 10*40 + 5*50 = 650 (NOT 15*50=750!)
        assertEquals(650.0, intel.inventoryCapital, 0.001);
        // Potential Profit = 10*(70-40) + 5*(70-50) = 300 + 100 = 400
        assertEquals(400.0, intel.estimatedPotentialProfit, 0.001);
    }

    @Test
    public void testUnknownCostUnitsReportedSeparately() {
        DashboardDao.ProductInventoryInput unknown = new DashboardDao.ProductInventoryInput(
                12, 0.0, 25.0, Collections.emptyList());

        DashboardDao.InventoryIntelligence intel = DashboardDao.computeInventoryIntelligence(
                Collections.singletonList(unknown), 0, 0);

        assertEquals(0.0, intel.inventoryCapital, 0.001);
        assertEquals(0.0, intel.estimatedPotentialProfit, 0.001);
        assertEquals(12, intel.unknownCostUnits);
        assertEquals(1, intel.unknownCostProductCount);
    }

    @Test
    public void testProductQrIdentifierResolution() {
        Product p = new Product();
        assertNull(ProductQrHelper.resolveIdentifier(p));

        p.setId(42L);
        assertEquals("PROD-42", ProductQrHelper.resolveIdentifier(p));

        p.setBarcode("6111234567890");
        assertEquals("6111234567890", ProductQrHelper.resolveIdentifier(p));
    }
}
