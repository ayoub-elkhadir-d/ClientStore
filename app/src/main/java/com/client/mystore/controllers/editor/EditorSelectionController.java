package com.client.mystore.controllers.editor;

import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.InvoicePage;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.UUID;

/**
 * Manages active element selection and layer/context actions on an {@link InvoicePage}.
 */
public class EditorSelectionController {

    public interface OnSelectionChangedListener {
        void onSelectionChanged(InvoiceElement selected);
    }

    private String selectedElementId;
    private OnSelectionChangedListener listener;

    public void setOnSelectionChangedListener(OnSelectionChangedListener listener) {
        this.listener = listener;
    }

    public String getSelectedElementId() {
        return selectedElementId;
    }

    public InvoiceElement getSelectedElement(InvoicePage page) {
        if (page == null || selectedElementId == null) return null;
        for (InvoiceElement el : page.getElements()) {
            if (selectedElementId.equals(el.getId())) {
                return el;
            }
        }
        return null;
    }

    public void select(InvoicePage page, InvoiceElement element) {
        String nextId = element != null ? element.getId() : null;
        if ((nextId == null && selectedElementId == null)
                || (nextId != null && nextId.equals(selectedElementId))) {
            return;
        }
        selectedElementId = nextId;
        if (listener != null) {
            listener.onSelectionChanged(getSelectedElement(page));
        }
    }

    public void clearSelection() {
        if (selectedElementId == null) return;
        selectedElementId = null;
        if (listener != null) {
            listener.onSelectionChanged(null);
        }
    }

    public InvoiceElement duplicateElement(InvoicePage page, InvoiceElement source) {
        if (page == null || source == null) return null;
        try {
            JSONObject json = source.toJson();
            InvoiceElement copy = InvoiceElement.fromJson(json);
            if (copy == null) return null;
            copy.setId(UUID.randomUUID().toString());
            copy.setLabel(source.getLabel() + " (نسخة)");
            copy.setX(source.getX() + 12f);
            copy.setY(source.getY() + 12f);
            copy.setLocked(false);
            page.addElement(copy);
            select(page, copy);
            return copy;
        } catch (JSONException e) {
            return null;
        }
    }

    public boolean deleteElement(InvoicePage page, InvoiceElement element) {
        if (page == null || element == null) return false;
        boolean removed = page.removeElement(element.getId());
        if (removed && element.getId().equals(selectedElementId)) {
            clearSelection();
        }
        normalizeZOrders(page);
        return removed;
    }

    /**
     * Moves a single unlocked, visible element on {@code page} by {@code (deltaX, deltaY)}
     * in document coordinates while keeping it within document boundaries without altering size.
     *
     * @return {@code true} if the element position changed, {@code false} if blocked or unchanged.
     */
    public boolean moveElementBy(InvoiceDocument document,
                                 InvoicePage page,
                                 InvoiceElement element,
                                 float deltaX,
                                 float deltaY) {
        if (page == null || element == null || element.isLocked() || !element.isVisible()) {
            return false;
        }
        if (indexOf(page.getElements(), element.getId()) < 0) {
            return false;
        }

        float newX = element.getX() + deltaX;
        float newY = element.getY() + deltaY;

        if (document != null) {
            float pageW = document.getPageWidthPt();
            float pageH = document.getPageHeightPt();
            float minX = Math.min(0f, pageW - element.getWidth());
            float maxX = Math.max(0f, pageW - element.getWidth());
            float minY = Math.min(0f, pageH - element.getHeight());
            float maxY = Math.max(0f, pageH - element.getHeight());
            newX = Math.max(minX, Math.min(maxX, newX));
            newY = Math.max(minY, Math.min(maxY, newY));
        }

        if (Float.compare(newX, element.getX()) == 0
                && Float.compare(newY, element.getY()) == 0) {
            return false;
        }

        element.setX(newX);
        element.setY(newY);
        return true;
    }

    public void bringForward(InvoicePage page, InvoiceElement element) {
        if (page == null || element == null) return;
        List<InvoiceElement> sorted = page.getElementsSortedByZ();
        int idx = indexOf(sorted, element.getId());
        if (idx >= 0 && idx < sorted.size() - 1) {
            InvoiceElement above = sorted.get(idx + 1);
            int zA = element.getZOrder();
            element.setZOrder(above.getZOrder());
            above.setZOrder(zA);
            normalizeZOrders(page);
        }
    }

    public void sendBackward(InvoicePage page, InvoiceElement element) {
        if (page == null || element == null) return;
        List<InvoiceElement> sorted = page.getElementsSortedByZ();
        int idx = indexOf(sorted, element.getId());
        if (idx > 0) {
            InvoiceElement below = sorted.get(idx - 1);
            int zA = element.getZOrder();
            element.setZOrder(below.getZOrder());
            below.setZOrder(zA);
            normalizeZOrders(page);
        }
    }

    public void bringToFront(InvoicePage page, InvoiceElement element) {
        if (page == null || element == null) return;
        int maxZ = 0;
        for (InvoiceElement e : page.getElements()) {
            if (e.getZOrder() > maxZ) maxZ = e.getZOrder();
        }
        element.setZOrder(maxZ + 1);
        normalizeZOrders(page);
    }

    public void sendToBack(InvoicePage page, InvoiceElement element) {
        if (page == null || element == null) return;
        int minZ = 0;
        for (InvoiceElement e : page.getElements()) {
            if (e.getZOrder() < minZ) minZ = e.getZOrder();
        }
        element.setZOrder(minZ - 1);
        normalizeZOrders(page);
    }

    public static void normalizeZOrders(InvoicePage page) {
        if (page == null) return;
        List<InvoiceElement> sorted = page.getElementsSortedByZ();
        for (int i = 0; i < sorted.size(); i++) {
            sorted.get(i).setZOrder(i);
        }
    }

    private static int indexOf(List<InvoiceElement> list, String id) {
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).getId())) return i;
        }
        return -1;
    }
}
