package com.client.mystore.controllers.editor;

import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.models.editor.TextElement;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class EditorInteractionTest {

    @Test
    public void hitTestingRespectsZOrderVisibilityAndRotation() {
        InvoicePage page = new InvoicePage(0);

        TextElement bottom = new TextElement();
        bottom.setX(50f);
        bottom.setY(50f);
        bottom.setWidth(100f);
        bottom.setHeight(40f);
        page.addElement(bottom);

        TextElement top = new TextElement();
        top.setX(50f);
        top.setY(50f);
        top.setWidth(100f);
        top.setHeight(40f);
        page.addElement(top);

        assertEquals(top.getId(), EditorGestureController.hitTestElement(page, 80f, 70f).getId());

        // Hidden top element is skipped
        top.setVisible(false);
        assertEquals(bottom.getId(), EditorGestureController.hitTestElement(page, 80f, 70f).getId());

        // Rotated 90 deg around center (100, 70): width=100, height=40 -> becomes 40x100 centered at (100, 70)
        bottom.setRotation(90f);
        assertNotNull(EditorGestureController.hitTestElement(page, 100f, 110f));
        assertNull(EditorGestureController.hitTestElement(page, 55f, 70f));
    }

    @Test
    public void snapHelperSnapsElementToPageCenterAndEmitsGuide() {
        InvoiceDocument doc = new InvoiceDocument();
        doc.applyPaperConfig(PaperConfig.forPreset(PaperConfig.PRESET_A4));
        InvoicePage page = doc.getPage(0);

        TextElement el = new TextElement();
        el.setWidth(100f);
        el.setHeight(40f);
        page.addElement(el);

        EditorSnapHelper snap = new EditorSnapHelper();
        float centerTargetX = doc.getPageWidthPt() / 2f - 50f;
        EditorSnapHelper.SnapResult res = snap.computeSnap(doc, page, el, centerTargetX + 3f, 100f, 1.0f);
        assertEquals(centerTargetX, res.snappedX, 0.01f);
        assertNotNull(res.guideX);
    }

    @Test
    public void selectionControllerZOrderAndDeleteWork() {
        InvoicePage page = new InvoicePage(0);
        TextElement a = new TextElement();
        TextElement b = new TextElement();
        TextElement c = new TextElement();
        page.addElement(a);
        page.addElement(b);
        page.addElement(c);

        EditorSelectionController sel = new EditorSelectionController();
        sel.bringToFront(page, a);
        assertEquals(2, a.getZOrder());

        sel.sendToBack(page, a);
        assertEquals(0, a.getZOrder());

        sel.select(page, b);
        assertTrue(sel.deleteElement(page, b));
        assertNull(sel.getSelectedElement(page));
        assertEquals(2, page.getElements().size());
    }

    @Test
    public void directionalMovementRespectsStepBoundsLockAndUndo() {
        InvoiceDocument doc = new InvoiceDocument();
        doc.applyPaperConfig(PaperConfig.forPreset(PaperConfig.PRESET_A4));
        InvoicePage page = doc.getPage(0);

        TextElement el = new TextElement();
        el.setX(100f);
        el.setY(100f);
        el.setWidth(80f);
        el.setHeight(30f);
        page.addElement(el);

        EditorSelectionController sel = new EditorSelectionController();
        sel.select(page, el);
        EditorUndoRedoManager history = new EditorUndoRedoManager(el.getX() + "," + el.getY());

        // Right +15, Down +15, Left -5, Up -5
        assertTrue(sel.moveElementBy(doc, page, el, 15f, 0f));
        history.recordSnapshot(el.getX() + "," + el.getY());
        assertEquals(115f, el.getX(), 0.01f);

        assertTrue(sel.moveElementBy(doc, page, el, 0f, 15f));
        history.recordSnapshot(el.getX() + "," + el.getY());
        assertEquals(115f, el.getY(), 0.01f);

        assertTrue(sel.moveElementBy(doc, page, el, -5f, 0f));
        history.recordSnapshot(el.getX() + "," + el.getY());
        assertEquals(110f, el.getX(), 0.01f);

        assertTrue(sel.moveElementBy(doc, page, el, 0f, -5f));
        history.recordSnapshot(el.getX() + "," + el.getY());
        assertEquals(110f, el.getY(), 0.01f);

        // Size never changes
        assertEquals(80f, el.getWidth(), 0.01f);
        assertEquals(30f, el.getHeight(), 0.01f);

        // Boundary clamping at 0
        assertTrue(sel.moveElementBy(doc, page, el, -500f, -500f));
        assertEquals(0f, el.getX(), 0.01f);
        assertEquals(0f, el.getY(), 0.01f);
        assertFalse(sel.moveElementBy(doc, page, el, -15f, 0f));

        // Locked element cannot move
        el.setLocked(true);
        assertFalse(sel.moveElementBy(doc, page, el, 15f, 15f));

        // Undo & Redo restore previous positions
        assertEquals("110.0,115.0", history.undo());
        assertEquals("110.0,110.0", history.redo());
    }
}
