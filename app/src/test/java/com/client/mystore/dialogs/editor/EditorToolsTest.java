package com.client.mystore.dialogs.editor;

import com.client.mystore.models.editor.LineElement;
import com.client.mystore.models.editor.TextElement;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class EditorToolsTest {

    @Test
    public void colorPickerParsesRgbAndArgbHexStrings() {
        assertEquals(Integer.valueOf(0xFF1E3A8A), EditorColorPickerDialog.parseHexColor("#1E3A8A"));
        assertEquals(Integer.valueOf(0x802563EB), EditorColorPickerDialog.parseHexColor("802563EB"));
        assertNull(EditorColorPickerDialog.parseHexColor("invalid"));
        assertNull(EditorColorPickerDialog.parseHexColor("#123"));
    }

    @Test
    public void textAndLineElementsValidateBoundsAndDirections() {
        TextElement te = new TextElement();
        te.setFontSizePt(120f);
        assertEquals(72f, te.getFontSizePt(), 0.01f);
        te.setFontSizePt(2f);
        assertEquals(6f, te.getFontSizePt(), 0.01f);
        te.setTextDirection(TextElement.DIR_RTL);
        assertEquals(TextElement.DIR_RTL, te.getTextDirection());
        te.setLineSpacingMult(5.0f);
        assertEquals(2.5f, te.getLineSpacingMult(), 0.01f);
        te.setStrikethrough(true);
        assertTrue(te.isStrikethrough());

        LineElement le = new LineElement();
        le.setOrientation(LineElement.ORIENT_VERTICAL);
        assertEquals(LineElement.ORIENT_VERTICAL, le.getOrientation());
    }

    @Test
    public void fontSizeSnapAndClampPreventSliderCrash() {
        // Fractional footer font size 7.8f must snap cleanly to step 1 without crashing Slider
        assertEquals(8f, EditorTextPropertiesSheet.snapToStep(7.8f, 6f, 72f, 1f), 0.001f);
        assertEquals(9f, EditorTextPropertiesSheet.snapToStep(9.2f, 6f, 72f, 1f), 0.001f);
        assertEquals(6f, EditorTextPropertiesSheet.snapToStep(Float.NaN, 6f, 72f, 1f), 0.001f);
        assertEquals(72f, EditorTextPropertiesSheet.clampFont(200f), 0.001f);
        assertEquals(6f, EditorTextPropertiesSheet.clampFont(-5f), 0.001f);
    }
}
