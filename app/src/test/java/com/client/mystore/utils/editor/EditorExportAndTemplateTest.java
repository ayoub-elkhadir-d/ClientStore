package com.client.mystore.utils.editor;

import com.client.mystore.models.InvoiceTemplate;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.TextElement;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EditorExportAndTemplateTest {

    @Test
    public void adaptingDocumentAcrossPaperSizesMaintainsReadableMinimumFont() {
        InvoiceDocument doc = FactureDefaultTemplateFactory.createApprovedFacture(
                PaperConfig.forPreset(PaperConfig.PRESET_A4));

        // Adapt A4 -> Thermal 58mm
        PaperConfig thermal58 = PaperConfig.forPreset(PaperConfig.PRESET_THERMAL_58);
        doc.applyPaperConfig(thermal58);

        assertEquals(thermal58.getPageWidthPt(), doc.getPageWidthPt(), 1f);
        for (InvoiceElement el : doc.getPage(0).getElements()) {
            assertTrue(el.getX() >= 0f);
            assertTrue(el.getWidth() >= 12f);
            if (el instanceof TextElement) {
                assertTrue(((TextElement) el).getFontSizePt() >= 6.5f);
            }
        }
    }

    @Test
    public void invoiceTemplateCopyPreservesEditorVersion() {
        InvoiceTemplate tpl = new InvoiceTemplate();
        tpl.setName("Custom Facture");
        tpl.setEditorVersion(1);
        tpl.setBlocksJson("{\"schemaVersion\":1}");

        InvoiceTemplate copy = tpl.copy();
        assertEquals(1, copy.getEditorVersion());
        assertEquals("{\"schemaVersion\":1}", copy.getBlocksJson());
    }
}
