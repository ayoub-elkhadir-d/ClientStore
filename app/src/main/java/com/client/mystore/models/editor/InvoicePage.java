package com.client.mystore.models.editor;

import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Single page inside an {@link InvoiceDocument}, holding ordered visual elements.
 */
public class InvoicePage {

    private String pageId;
    private int pageIndex;
    private int backgroundColor = Color.WHITE;
    private final List<InvoiceElement> elements = new ArrayList<>();

    public InvoicePage() {
        this.pageId = UUID.randomUUID().toString();
    }

    public InvoicePage(int pageIndex) {
        this();
        this.pageIndex = pageIndex;
    }

    public void addElement(InvoiceElement element) {
        if (element == null) return;
        int maxZ = -1;
        for (InvoiceElement e : elements) {
            if (e.getZOrder() > maxZ) maxZ = e.getZOrder();
        }
        element.setZOrder(maxZ + 1);
        elements.add(element);
    }

    public boolean removeElement(String elementId) {
        if (elementId == null) return false;
        for (int i = 0; i < elements.size(); i++) {
            if (elementId.equals(elements.get(i).getId())) {
                elements.remove(i);
                return true;
            }
        }
        return false;
    }

    public List<InvoiceElement> getElementsSortedByZ() {
        List<InvoiceElement> sorted = new ArrayList<>(elements);
        Collections.sort(sorted, Comparator.comparingInt(InvoiceElement::getZOrder));
        return sorted;
    }

    public List<InvoiceElement> getElements() {
        return elements;
    }

    public String getPageId() {
        return pageId;
    }

    public int getPageIndex() {
        return pageIndex;
    }

    public void setPageIndex(int pageIndex) {
        this.pageIndex = pageIndex;
    }

    public int getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(int backgroundColor) {
        this.backgroundColor = backgroundColor;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("pageId", pageId);
        o.put("pageIndex", pageIndex);
        o.put("backgroundColor", backgroundColor);
        JSONArray arr = new JSONArray();
        for (InvoiceElement e : getElementsSortedByZ()) {
            arr.put(e.toJson());
        }
        o.put("elements", arr);
        return o;
    }

    public static InvoicePage fromJson(JSONObject o) {
        InvoicePage page = new InvoicePage();
        if (o == null) return page;
        page.pageId = o.optString("pageId", UUID.randomUUID().toString());
        page.pageIndex = o.optInt("pageIndex", 0);
        page.backgroundColor = o.optInt("backgroundColor", Color.WHITE);
        JSONArray arr = o.optJSONArray("elements");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                InvoiceElement el = InvoiceElement.fromJson(arr.optJSONObject(i));
                if (el != null) {
                    page.elements.add(el);
                }
            }
        }
        return page;
    }
}
