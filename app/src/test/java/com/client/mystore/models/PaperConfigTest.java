package com.client.mystore.models;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PaperConfigTest {

    @Test
    public void presets_haveExpectedDimensionsAndFlags() {
        PaperConfig a4 = PaperConfig.forPreset(PaperConfig.PRESET_A4);
        assertEquals(210f, a4.getWidthMm(), 0.01f);
        assertEquals(297f, a4.getHeightMm(), 0.01f);
        assertEquals(595, a4.getPageWidthPt());
        assertEquals(842, a4.getPageHeightPt());
        assertFalse(a4.isThermal());

        PaperConfig a5 = PaperConfig.forPreset(PaperConfig.PRESET_A5);
        assertEquals(148f, a5.getWidthMm(), 0.01f);
        assertEquals(210f, a5.getHeightMm(), 0.01f);
        assertEquals(420, a5.getPageWidthPt());
        assertEquals(595, a5.getPageHeightPt());

        PaperConfig a6 = PaperConfig.forPreset(PaperConfig.PRESET_A6);
        assertEquals(105f, a6.getWidthMm(), 0.01f);
        assertEquals(148f, a6.getHeightMm(), 0.01f);

        PaperConfig t80 = PaperConfig.forPreset(PaperConfig.PRESET_THERMAL_80);
        assertTrue(t80.isThermal());
        assertFalse(t80.isThermal58());
        assertTrue(t80.isRollPaper());
        assertEquals(0, t80.getPageHeightPt());

        PaperConfig t58 = PaperConfig.forPreset(PaperConfig.PRESET_THERMAL_58);
        assertTrue(t58.isThermal());
        assertTrue(t58.isThermal58());
        assertTrue(t58.isRollPaper());
    }

    @Test
    public void landscape_swapsEffectiveWidthAndHeight() {
        PaperConfig a5 = PaperConfig.forPreset(PaperConfig.PRESET_A5);
        a5.setLandscape(true);
        assertEquals(595, a5.getPageWidthPt());
        assertEquals(420, a5.getPageHeightPt());
    }

    @Test
    public void validate_rejectsInvalidAndAcceptsValidDimensions() {
        assertNull(PaperConfig.validate(210f, 297f, false, 8f));
        assertNull(PaperConfig.validate(58f, 0f, true, 2.5f));
        assertNotNull(PaperConfig.validate(0f, 200f, false, 5f));
        assertNotNull(PaperConfig.validate(-10f, 200f, false, 5f));
        assertNotNull(PaperConfig.validate(210f, 0f, false, 5f));
        assertNotNull(PaperConfig.validate(600f, 200f, false, 5f));
        assertNotNull(PaperConfig.validate(50f, 100f, false, 20f));
    }
}
