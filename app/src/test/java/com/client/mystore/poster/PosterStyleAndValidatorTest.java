package com.client.mystore.poster;

import com.client.mystore.models.Product;
import com.client.mystore.poster.engine.PosterLayoutValidator;
import com.client.mystore.poster.engine.PosterTemplateFactory;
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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for Phase 5: 15+ distinct poster styles, adaptive composition,
 * layout/collision validation, and PosterDocument JSON serialization.
 */
public class PosterStyleAndValidatorTest {

    @Test
    public void catalogProvidesAtLeast15DistinctStylesWithUniqueArchetypes() {
        List<PosterStyle> styles = PosterStyleCatalog.getAll();
        assertTrue(styles.size() >= 15);
        Set<String> ids = new HashSet<>();
        Set<PosterStyle.LayoutArchetype> archetypes = new HashSet<>();
        for (PosterStyle s : styles) {
            ids.add(s.id);
            archetypes.add(s.archetype);
            assertNotNull(s.getLocalizedName("en"));
            assertNotNull(s.getLocalizedName("fr"));
            assertNotNull(s.getLocalizedName("ar"));
        }
        assertEquals(styles.size(), ids.size());
        assertEquals(15, archetypes.size());
    }

    @Test
    public void generatedTemplatesPassLayoutValidationWithoutAccidentalCollisions() {
        Product p = new Product();
        p.setName("Montre Classique");
        p.setPurchasePrice(100.0);
        p.setSellingPrice(250.0);
        p.setCategoryName("Accessories");
        PosterConfig cfg = new PosterConfig();
        cfg.showCategory = true;

        for (PosterStyle s : PosterStyleCatalog.getAll()) {
            PosterDocument doc = PosterTemplateFactory.createFromStyle(s, p, cfg, null, 1.0f, false);
            List<PosterLayoutValidator.ValidationIssue> issues = PosterLayoutValidator.validate(doc);
            assertTrue("Style " + s.id + " had unexpected issues: " + issues.size(), issues.isEmpty());
        }
    }

    @Test
    public void validatorDetectsCollisionOverflowAndMinimumFontSize() {
        PosterDocument doc = new PosterDocument();
        doc.styleId = "minimal_clean"; // intentional overlap NOT allowed

        PosterElement a = new PosterElement("title", PosterElement.Type.TITLE, 0.50f, 0.50f, 0.40f, 0.20f, 1);
        a.fontSizeSp = 9f; // below minimum 11sp
        PosterElement b = new PosterElement("price", PosterElement.Type.PRICE, 0.50f, 0.50f, 0.40f, 0.20f, 2);
        PosterElement c = new PosterElement("footer", PosterElement.Type.FOOTER, 0.99f, 0.99f, 0.40f, 0.10f, 3); // overflows safe margin

        doc.elements.add(a);
        doc.elements.add(b);
        doc.elements.add(c);

        List<PosterLayoutValidator.ValidationIssue> issues = PosterLayoutValidator.validate(doc);
        assertFalse(issues.isEmpty());
        assertTrue(issues.stream().anyMatch(i -> "FONT_BELOW_MINIMUM".equals(i.reason)));
        assertTrue(issues.stream().anyMatch(i -> "CANVAS_OVERFLOW_SAFE_MARGIN".equals(i.reason)));
        assertTrue(issues.stream().anyMatch(i -> i.reason.startsWith("COLLISION_")));
    }

    @Test
    public void documentCopiesElementsPreservesZOrderAndDimensions() {
        PosterDocument doc = new PosterDocument();
        doc.styleId = "luxury_black_gold";
        doc.setCanvasForRatio(PosterDocument.RATIO_WHATSAPP_STORY, 0, 0);
        assertEquals(1080, doc.canvasWidth);
        assertEquals(1920, doc.canvasHeight);

        PosterElement el1 = new PosterElement("title", PosterElement.Type.TITLE, 0.5f, 0.2f, 0.8f, 0.1f, 3);
        el1.text = "Montre Or";
        el1.rotationDeg = 15f;
        PosterElement el2 = new PosterElement("image", PosterElement.Type.IMAGE, 0.5f, 0.5f, 0.6f, 0.4f, 1);
        doc.elements.add(el1);
        doc.elements.add(el2);

        List<PosterElement> sorted = doc.getElementsSortedByZ();
        assertEquals("image", sorted.get(0).id);
        assertEquals("title", sorted.get(1).id);

        PosterDocument copy = doc.copy();
        assertEquals(2, copy.elements.size());
        assertEquals("Montre Or", copy.findById("title").text);
        assertEquals(15f, copy.findById("title").rotationDeg, 0.01f);
    }

    @Test
    public void contrastHelperGuaranteesReadableTextOnLightDarkAndGoldSurfaces() {
        int darkInk = 0xFF0F172A;
        int whiteInk = 0xFFFFFFFF;
        int goldBg = 0xFFD4AF37;
        int navyBg = 0xFF1E40AF;

        // White text on white background -> flips to dark ink
        assertEquals(darkInk, com.client.mystore.poster.engine.PosterDocumentRenderer
                .resolveReadableTextColor(whiteInk, 0xFFF8FAFC, false));
        // Dark text on black background -> flips to white ink
        assertEquals(whiteInk, com.client.mystore.poster.engine.PosterDocumentRenderer
                .resolveReadableTextColor(darkInk, 0xFF0B0B0F, false));
        // Gold pill -> dark ink; Navy pill -> white ink
        assertEquals(darkInk, com.client.mystore.poster.engine.PosterDocumentRenderer.pickInkOnSolid(goldBg));
        assertEquals(whiteInk, com.client.mystore.poster.engine.PosterDocumentRenderer.pickInkOnSolid(navyBg));
    }
}
