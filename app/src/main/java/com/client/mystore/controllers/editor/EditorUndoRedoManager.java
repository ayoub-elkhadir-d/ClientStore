package com.client.mystore.controllers.editor;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Lightweight JSON-snapshot Undo/Redo history manager for {@code InvoiceDocument}.
 * Enforces a bounded stack depth and clears redo history on new edits after undo.
 */
public class EditorUndoRedoManager {

    public static final int MAX_HISTORY = 40;

    public interface OnHistoryChangedListener {
        void onHistoryChanged(boolean canUndo, boolean canRedo);
    }

    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Deque<String> redoStack = new ArrayDeque<>();
    private String currentSnapshot;
    private OnHistoryChangedListener listener;

    public EditorUndoRedoManager(String initialSnapshot) {
        this.currentSnapshot = initialSnapshot;
    }

    public void setOnHistoryChangedListener(OnHistoryChangedListener listener) {
        this.listener = listener;
        notifyListener();
    }

    public void recordSnapshot(String newSnapshot) {
        if (newSnapshot == null || newSnapshot.equals(currentSnapshot)) {
            return;
        }
        if (currentSnapshot != null) {
            undoStack.push(currentSnapshot);
            while (undoStack.size() > MAX_HISTORY) {
                undoStack.removeLast();
            }
        }
        currentSnapshot = newSnapshot;
        redoStack.clear();
        notifyListener();
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public String undo() {
        if (!canUndo()) return null;
        if (currentSnapshot != null) {
            redoStack.push(currentSnapshot);
        }
        currentSnapshot = undoStack.pop();
        notifyListener();
        return currentSnapshot;
    }

    public String redo() {
        if (!canRedo()) return null;
        if (currentSnapshot != null) {
            undoStack.push(currentSnapshot);
        }
        currentSnapshot = redoStack.pop();
        notifyListener();
        return currentSnapshot;
    }

    public int getUndoCount() {
        return undoStack.size();
    }

    public int getRedoCount() {
        return redoStack.size();
    }

    private void notifyListener() {
        if (listener != null) {
            listener.onHistoryChanged(canUndo(), canRedo());
        }
    }
}
