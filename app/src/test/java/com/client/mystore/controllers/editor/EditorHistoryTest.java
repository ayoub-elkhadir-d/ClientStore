package com.client.mystore.controllers.editor;

import com.client.mystore.dialogs.editor.EditorLayersBottomSheet;
import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.client.mystore.models.editor.TableElement;
import com.client.mystore.models.editor.TextElement;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class EditorHistoryTest {

    @Test
    public void undoRedoMaintainsBoundedStackAndClearsRedoOnNewEdit() {
        EditorUndoRedoManager mgr = new EditorUndoRedoManager("s0");
        assertFalse(mgr.canUndo());
        assertFalse(mgr.canRedo());

        mgr.recordSnapshot("s1");
        mgr.recordSnapshot("s2");
        assertTrue(mgr.canUndo());
        assertEquals(2, mgr.getUndoCount());

        assertEquals("s1", mgr.undo());
        assertTrue(mgr.canRedo());
        assertEquals("s2", mgr.redo());
        assertFalse(mgr.canRedo());

        assertEquals("s1", mgr.undo());
        mgr.recordSnapshot("s3"); // New edit after undo clears redo
        assertFalse(mgr.canRedo());
        assertEquals("s1", mgr.undo());
        assertEquals("s0", mgr.undo());
        assertNull(mgr.undo());

        // Enforce max depth
        for (int i = 1; i <= 55; i++) {
            mgr.recordSnapshot("state-" + i);
        }
        assertEquals(EditorUndoRedoManager.MAX_HISTORY, mgr.getUndoCount());
    }

    @Test
    public void criticalFinancialProtectionIdentifiesCoreInvoiceElements() {
        TableElement table = new TableElement();
        assertTrue(EditorLayersBottomSheet.isCriticalFinancialElement(table));

        DynamicInvoiceElement ttc = new DynamicInvoiceElement();
        ttc.setFieldKey("totals.ttc");
        assertTrue(EditorLayersBottomSheet.isCriticalFinancialElement(ttc));

        DynamicInvoiceElement email = new DynamicInvoiceElement();
        email.setFieldKey("store.email");
        assertFalse(EditorLayersBottomSheet.isCriticalFinancialElement(email));

        TextElement custom = new TextElement();
        assertFalse(EditorLayersBottomSheet.isCriticalFinancialElement(custom));
    }
}
