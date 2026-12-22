package com.client.mystore.poster;

import com.client.mystore.models.Product;
import com.client.mystore.poster.export.PosterExportEngine;
import com.client.mystore.poster.export.PosterShareHelper;
import com.client.mystore.poster.model.PosterDocument;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for Phase 6 export presets, filename sanitization, formats,
 * and optional accompanying WhatsApp message generation.
 */
public class PosterExportTest {

    @Test
    public void preparesCorrectDimensionsForAllExportPresets() {
        PosterDocument base = new PosterDocument();
        base.styleId = "modern_blue";

        PosterDocument sq = PosterExportEngine.prepareForPreset(base, PosterExportEngine.SizePreset.SQUARE_1_1);
        assertEquals(1080, sq.canvasWidth);
        assertEquals(1080, sq.canvasHeight);

        PosterDocument port = PosterExportEngine.prepareForPreset(base, PosterExportEngine.SizePreset.PORTRAIT_4_5);
        assertEquals(1080, port.canvasWidth);
        assertEquals(1350, port.canvasHeight);

        PosterDocument land = PosterExportEngine.prepareForPreset(base, PosterExportEngine.SizePreset.LANDSCAPE_16_9);
        assertEquals(1280, land.canvasWidth);
        assertEquals(720, land.canvasHeight);
    }

    @Test
    public void buildsSafeUniqueFilenamesWithSupportedExtensions() {
        String png = PosterExportEngine.buildFilename("Montre Luxe / Or!", PosterExportEngine.Format.PNG);
        assertTrue(png.startsWith("MyStore_Poster_"));
        assertTrue(png.endsWith(".png"));
        assertFalse(png.contains("/"));

        String jpg = PosterExportEngine.buildFilename("", PosterExportEngine.Format.JPEG);
        assertTrue(jpg.endsWith(".jpg"));

        String webp = PosterExportEngine.buildFilename("قميص", PosterExportEngine.Format.WEBP);
        assertTrue(webp.endsWith(".webp"));
    }

    @Test
    public void buildsEditableDefaultMessageFromProduct() {
        Product p = new Product();
        p.setName("Casque Audio");
        p.setSellingPrice(350.0);
        p.setDescription("Bluetooth 5.3");

        String msg = PosterShareHelper.buildDefaultMessage(p, null);
        assertTrue(msg.contains("Casque Audio"));
        assertTrue(msg.contains("350.00 DH"));
        assertTrue(msg.contains("Bluetooth 5.3"));
    }
}
