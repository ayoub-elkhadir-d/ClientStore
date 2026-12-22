package com.client.mystore.models.editor;

import com.client.mystore.models.PaperConfig;
import com.client.mystore.utils.editor.EditorViewportTransform;
import com.client.mystore.utils.editor.FactureDefaultTemplateFactory;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class InvoiceDocumentTest {

    @Test
    public void defaultFactureTemplateBuildsStructuredElementsAndMultiPageWorks() {
        InvoiceDocument doc = FactureDefaultTemplateFactory.createApprovedFacture(
                PaperConfig.forPreset(PaperConfig.PRESET_A4));
        assertEquals(1, doc.getPages().size());
        assertEquals(595f, doc.getPageWidthPt(), 1f);
        assertEquals(842f, doc.getPageHeightPt(), 1f);
        assertTrue(doc.getPage(0).getElements().size() >= 10);
        assertEquals(doc.getPage(0).getElements().size(),
                doc.getPage(0).getElementsSortedByZ().size());

        // Multi-page operations
        doc.addPage();
        assertEquals(2, doc.getPages().size());
        assertTrue(doc.movePage(0, 1));
        assertTrue(doc.removePage(1));
        assertEquals(1, doc.getPages().size());
        assertFalse(doc.removePage(0)); // Cannot remove last remaining page
    }

    @Test
    public void textElementBounds_computeContentWidthWrapsTightly() {
        float wShort = com.client.mystore.utils.editor.TextElementBoundsHelper.computeContentWidth(44f, 2f, 540f);
        assertEquals(52f, wShort, 0.01f);

        float wClamped = com.client.mystore.utils.editor.TextElementBoundsHelper.computeContentWidth(900f, 2f, 540f);
        assertEquals(540f, wClamped, 0.01f);

        TextElement te = new TextElement();
        assertTrue(te.isAutoWidth());
        te.setAutoWidth(false);
        assertFalse(te.isAutoWidth());
        te.setMeasuredTextWidth(62f);
        te.setMeasuredTextHeight(16f);
        assertEquals(62f, te.getMeasuredTextWidth(), 0.01f);
        assertEquals(16f, te.getMeasuredTextHeight(), 0.01f);

        // Verify template marks movable elements autoWidth=true and full-width legalFooter autoWidth=false
        InvoiceDocument doc = FactureDefaultTemplateFactory.createApprovedFacture(
                PaperConfig.forPreset(PaperConfig.PRESET_A4));
        boolean foundStoreName = false;
        boolean foundLegalFooter = false;
        for (InvoiceElement el : doc.getPage(0).getElements()) {
            if (el instanceof DynamicInvoiceElement) {
                String key = ((DynamicInvoiceElement) el).getFieldKey();
                if ("store.name".equals(key)) {
                    foundStoreName = true;
                    assertTrue(((TextElement) el).isAutoWidth());
                } else if ("footer.legal".equals(key)) {
                    foundLegalFooter = true;
                    assertFalse(((TextElement) el).isAutoWidth());
                }
            }
        }
        assertTrue(foundStoreName);
        assertTrue(foundLegalFooter);
    }

    @Test
    public void viewportTransformMapsDocumentAndScreenCoordinatesAccurately() {
        EditorViewportTransform vt = new EditorViewportTransform();
        vt.fitToViewport(1080f, 1920f, 595f, 842f, 40f);
        float docX = 120f;
        float docY = 240f;
        float sx = vt.docToScreenX(docX);
        float sy = vt.docToScreenY(docY);
        assertEquals(docX, vt.screenToDocX(sx), 0.01f);
        assertEquals(docY, vt.screenToDocY(sy), 0.01f);
    }
}
