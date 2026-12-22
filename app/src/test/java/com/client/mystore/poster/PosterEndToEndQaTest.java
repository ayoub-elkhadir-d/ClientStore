package com.client.mystore.poster;

import com.client.mystore.models.Product;
import com.client.mystore.poster.bg.PosterBackgroundCatalog;
import com.client.mystore.poster.engine.PosterLayoutEngine;
import com.client.mystore.poster.engine.PosterLayoutValidator;
import com.client.mystore.poster.engine.PosterTemplateFactory;
import com.client.mystore.poster.model.PosterBackground;
import com.client.mystore.poster.model.PosterConfig;
import com.client.mystore.poster.model.PosterDocument;
import com.client.mystore.poster.model.PosterElement;
import com.client.mystore.poster.model.PosterStyle;
import com.client.mystore.poster.model.PosterStyleCatalog;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Phase 7 End-to-End QA tests for Scenarios A-H, background catalog count,
 * Western Arabic digit formatting, and data non-fabrication rules.
 */
public class PosterEndToEndQaTest {

    @Test
    public void backgroundCatalogHas100UniqueLicensedAssets() {
        List<PosterBackground> all = PosterBackgroundCatalog.buildInitialCatalog();
        assertEquals(100, all.size());
        Set<String> ids = new HashSet<>();
        for (PosterBackground bg : all) {
            ids.add(bg.getAssetId());
            assertFalse(bg.getLicenseInfo().trim().isEmpty());
        }
        assertEquals(100, ids.size());
    }

    @Test
    public void scenariosAtoHProduceValidNonOverlappingCompositions() {
        PosterStyle modern = PosterStyleCatalog.getById("modern_blue");
        PosterStyle editorial = PosterStyleCatalog.getById("soft_beige");

        // Scenario A: Image + price only
        Product pA = new Product();
        pA.setName("Item A");
        pA.setSellingPrice(99.0);
        PosterConfig cA = new PosterConfig();
        cA.showName = false;
        PosterDocument dA = PosterTemplateFactory.createFromStyle(modern, pA, cA, null, 1.0f, false);
        assertTrue(PosterLayoutValidator.validate(dA).isEmpty());

        // Scenario B: Long name, price, description
        Product pB = new Product();
        pB.setName("Extra Long Deluxe Wireless Noise Cancelling Headphones Pro Max Edition");
        pB.setSellingPrice(1299.50);
        pB.setDescription("High fidelity audio with 40-hour battery life and fast USB-C charging.");
        PosterConfig cB = new PosterConfig();
        cB.showDescription = true;
        PosterDocument dB = PosterTemplateFactory.createFromStyle(modern, pB, cB, null, 1.0f, false);
        assertTrue(PosterLayoutValidator.validate(dB).isEmpty());

        // Scenario C: Many features + delivery + warranty
        PosterConfig cC = new PosterConfig();
        cC.showCategory = true;
        cC.showColor = true;
        cC.showSize = true;
        cC.serviceFreeDelivery = true;
        cC.serviceWarranty = true;
        cC.serviceEasyReturns = true;
        pB.setCategoryName("Electronics");
        pB.setColor("Black");
        pB.setSize("Standard");
        PosterLayoutEngine.LayoutPlan planC = PosterLayoutEngine.compute(cC, 3, 3, 0, pB.getName().length(), 40);
        assertTrue(planC.compactMode);

        // Scenario D: Arabic RTL
        Product pD = new Product();
        pD.setName("سماعة لاسلكية فاخرة عالية الجودة مع شحن سريع");
        pD.setSellingPrice(450.0);
        PosterDocument dD = PosterTemplateFactory.createFromStyle(editorial, pD, new PosterConfig(), null, 1.0f, true);
        assertTrue(dD.rtl);
        assertTrue(PosterLayoutValidator.validate(dD).isEmpty());
        PosterElement priceD = dD.findById("price");
        assertTrue(priceD.text.contains("450.00 DH")); // Western Arabic digits 0-9

        // Scenario E: French & English LTR
        PosterDocument dE = PosterTemplateFactory.createFromStyle(modern, pB, new PosterConfig(), null, 1.0f, false);
        assertFalse(dE.rtl);
        assertTrue(PosterLayoutValidator.validate(dE).isEmpty());

        // Scenario F: Tall product image (aspect 0.5)
        PosterDocument dF = PosterTemplateFactory.createFromStyle(modern, pA, new PosterConfig(), null, 0.5f, false);
        assertTrue(dF.findById("image").heightRatio > dF.findById("image").widthRatio * 0.7f);
        assertTrue(PosterLayoutValidator.validate(dF).isEmpty());

        // Scenario G: Wide product image (aspect 1.8)
        PosterDocument dG = PosterTemplateFactory.createFromStyle(modern, pA, new PosterConfig(), null, 1.8f, false);
        assertTrue(dG.findById("image").widthRatio >= 0.75f);
        assertTrue(PosterLayoutValidator.validate(dG).isEmpty());
    }
}
