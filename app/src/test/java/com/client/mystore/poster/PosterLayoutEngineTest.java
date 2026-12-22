package com.client.mystore.poster;

import com.client.mystore.poster.engine.PosterLayoutEngine;
import com.client.mystore.poster.model.PosterConfig;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for PosterLayoutEngine aspect ratios, density scaling, overflow detection,
 * and strict discount calculation.
 */
public class PosterLayoutEngineTest {

    @Test
    public void computesCorrectCanvasDimensionsForAllAspectRatios() {
        PosterConfig cfg = new PosterConfig();

        cfg.aspectRatio = PosterConfig.RATIO_PORTRAIT;
        PosterLayoutEngine.LayoutPlan portrait = PosterLayoutEngine.compute(cfg, 1, 0, 0, 12, 0);
        assertEquals(1080, portrait.canvasW);
        assertEquals(1350, portrait.canvasH);
        assertFalse(portrait.compactMode);
        assertFalse(portrait.overflowWarning);

        cfg.aspectRatio = PosterConfig.RATIO_SQUARE;
        PosterLayoutEngine.LayoutPlan square = PosterLayoutEngine.compute(cfg, 1, 0, 0, 12, 0);
        assertEquals(1080, square.canvasW);
        assertEquals(1080, square.canvasH);

        cfg.aspectRatio = PosterConfig.RATIO_LANDSCAPE;
        PosterLayoutEngine.LayoutPlan landscape = PosterLayoutEngine.compute(cfg, 1, 0, 0, 12, 0);
        assertEquals(1280, landscape.canvasW);
        assertEquals(720, landscape.canvasH);
    }

    @Test
    public void triggersCompactModeAndOverflowWarningOnDenseContent() {
        PosterConfig cfg = new PosterConfig();
        cfg.aspectRatio = PosterConfig.RATIO_PORTRAIT;

        PosterLayoutEngine.LayoutPlan compactPlan = PosterLayoutEngine.compute(cfg, 3, 2, 1, 15, 0);
        assertTrue(compactPlan.compactMode);
        assertTrue(compactPlan.titleScale < 1.0f);
        assertTrue(compactPlan.bodyScale < 1.0f);
        assertFalse(compactPlan.overflowWarning);

        PosterLayoutEngine.LayoutPlan overflowPlan = PosterLayoutEngine.compute(cfg, 5, 4, 3, 35, 80);
        assertTrue(overflowPlan.compactMode);
        assertTrue(overflowPlan.overflowWarning);

        cfg.aspectRatio = PosterConfig.RATIO_LANDSCAPE;
        PosterLayoutEngine.LayoutPlan landscapeOverflow = PosterLayoutEngine.compute(cfg, 3, 3, 2, 20, 0);
        assertTrue(landscapeOverflow.overflowWarning);
    }

    @Test
    public void computeDiscountPercentRejectsFakeOrInvalidDiscounts() {
        assertEquals(0.0, PosterLayoutEngine.computeDiscountPercent(100.0, 0.0), 0.001);
        assertEquals(0.0, PosterLayoutEngine.computeDiscountPercent(100.0, 100.0), 0.001);
        assertEquals(0.0, PosterLayoutEngine.computeDiscountPercent(100.0, 80.0), 0.001);
        assertEquals(0.0, PosterLayoutEngine.computeDiscountPercent(0.0, 100.0), 0.001);

        assertEquals(20.0, PosterLayoutEngine.computeDiscountPercent(80.0, 100.0), 0.001);
        assertEquals(25.0, PosterLayoutEngine.computeDiscountPercent(150.0, 200.0), 0.001);
    }

    @Test
    public void posterConfigDefaultsAreSafeAndNonFabricated() {
        PosterConfig cfg = new PosterConfig();
        assertTrue(cfg.showName);
        assertTrue(cfg.showSellingPrice);
        assertFalse(cfg.showPreviousPrice);
        assertFalse(cfg.showDiscountPercent);
        assertFalse(cfg.promoSpecialOffer);
        assertFalse(cfg.promoBestSeller);
        assertFalse(cfg.serviceFreeDelivery);
        assertFalse(cfg.serviceCod);
        assertEquals(PosterConfig.RATIO_PORTRAIT, cfg.aspectRatio);
        assertEquals(PosterConfig.STYLE_LIGHT_STUDIO, cfg.styleMode);
    }
}
