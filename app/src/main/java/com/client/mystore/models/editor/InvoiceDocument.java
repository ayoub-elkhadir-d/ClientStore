package com.client.mystore.models.editor;

import com.client.mystore.models.PaperConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Multi-page, resolution-independent Invoice Design Document (coordinates in points).
 */
public class InvoiceDocument {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    private int schemaVersion = CURRENT_SCHEMA_VERSION;
    private long templateId;
    private String name = "Facture Officielle";
    private String paperPreset = PaperConfig.PRESET_A4;
    private float pageWidthPt = 595f;
    private float pageHeightPt = 842f;
    private boolean landscape = false;
    private float marginPt = 28f;
    private final List<InvoicePage> pages = new ArrayList<>();

    public InvoiceDocument() {
        pages.add(new InvoicePage(0));
    }

    public void applyPaperConfig(PaperConfig cfg) {
        if (cfg == null) return;
        float oldW = Math.max(120f, this.pageWidthPt);
        float oldH = Math.max(160f, this.pageHeightPt);

        this.paperPreset = cfg.getPreset();
        this.landscape = cfg.isLandscape();
        this.pageWidthPt = cfg.getPageWidthPt();
        this.pageHeightPt = cfg.getPageHeightPt() > 0 ? cfg.getPageHeightPt() : 620f;
        this.marginPt = cfg.getMarginPt();

        float sx = this.pageWidthPt / oldW;
        float sy = this.pageHeightPt / oldH;
        float minFont = cfg.isThermal58() ? 6.5f : 7.5f;
        if (Math.abs(sx - 1f) > 0.01f || Math.abs(sy - 1f) > 0.01f) {
            for (InvoicePage page : pages) {
                for (InvoiceElement el : page.getElements()) {
                    el.setX(el.getX() * sx);
                    el.setY(el.getY() * sy);
                    el.setWidth(Math.max(12f, el.getWidth() * sx));
                    el.setHeight(Math.max(2f, el.getHeight() * sy));
                    if (el instanceof TextElement) {
                        TextElement te = (TextElement) el;
                        te.setFontSizePt(Math.max(minFont, te.getFontSizePt() * Math.min(sx, sy)));
                    } else if (el instanceof TableElement) {
                        TableElement tbl = (TableElement) el;
                        tbl.setFontSizePt(Math.max(minFont, tbl.getFontSizePt() * Math.min(sx, sy)));
                    }
                }
            }
        }
    }

    public InvoicePage addPage() {
        InvoicePage page = new InvoicePage(pages.size());
        pages.add(page);
        reindexPages();
        return page;
    }

    public boolean removePage(int index) {
        if (pages.size() <= 1 || index < 0 || index >= pages.size()) {
            return false;
        }
        pages.remove(index);
        reindexPages();
        return true;
    }

    public InvoicePage duplicatePage(int index) {
        if (index < 0 || index >= pages.size()) return null;
        try {
            JSONObject copyJson = pages.get(index).toJson();
            InvoicePage dup = InvoicePage.fromJson(copyJson);
            dup.setPageIndex(index + 1);
            pages.add(index + 1, dup);
            reindexPages();
            return dup;
        } catch (JSONException e) {
            return null;
        }
    }

    public boolean movePage(int fromIndex, int toIndex) {
        if (fromIndex < 0 || fromIndex >= pages.size()
                || toIndex < 0 || toIndex >= pages.size()
                || fromIndex == toIndex) {
            return false;
        }
        Collections.swap(pages, fromIndex, toIndex);
        reindexPages();
        return true;
    }

    private void reindexPages() {
        for (int i = 0; i < pages.size(); i++) {
            pages.get(i).setPageIndex(i);
        }
    }

    public InvoicePage getPage(int index) {
        if (pages.isEmpty()) {
            pages.add(new InvoicePage(0));
        }
        int safe = Math.max(0, Math.min(index, pages.size() - 1));
        return pages.get(safe);
    }

    public List<InvoicePage> getPages() {
        return pages;
    }

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(long templateId) {
        this.templateId = templateId;
    }

    public String getName() {
        return name != null ? name : "";
    }

    public void setName(String name) {
        this.name = name != null ? name : "";
    }

    public String getPaperPreset() {
        return paperPreset;
    }

    public float getPageWidthPt() {
        return pageWidthPt;
    }

    public float getPageHeightPt() {
        return pageHeightPt;
    }

    public boolean isLandscape() {
        return landscape;
    }

    public float getMarginPt() {
        return marginPt;
    }

    public String toJsonString() {
        try {
            JSONObject o = new JSONObject();
            o.put("schemaVersion", schemaVersion);
            o.put("templateId", templateId);
            o.put("name", name);
            o.put("paperPreset", paperPreset);
            o.put("pageWidthPt", pageWidthPt);
            o.put("pageHeightPt", pageHeightPt);
            o.put("landscape", landscape);
            o.put("marginPt", marginPt);
            JSONArray arr = new JSONArray();
            for (InvoicePage p : pages) {
                arr.put(p.toJson());
            }
            o.put("pages", arr);
            return o.toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    public static InvoiceDocument fromJsonString(String json) {
        InvoiceDocument doc = new InvoiceDocument();
        if (json == null || json.trim().isEmpty()) return doc;
        try {
            JSONObject o = new JSONObject(json);
            doc.schemaVersion = o.optInt("schemaVersion", CURRENT_SCHEMA_VERSION);
            doc.templateId = o.optLong("templateId", 0L);
            doc.name = o.optString("name", "Facture Officielle");
            doc.paperPreset = o.optString("paperPreset", PaperConfig.PRESET_A4);
            doc.pageWidthPt = Math.max(120f, (float) o.optDouble("pageWidthPt", 595.0));
            doc.pageHeightPt = Math.max(160f, (float) o.optDouble("pageHeightPt", 842.0));
            doc.landscape = o.optBoolean("landscape", false);
            doc.marginPt = Math.max(4f, (float) o.optDouble("marginPt", 28.0));

            JSONArray arr = o.optJSONArray("pages");
            if (arr != null && arr.length() > 0) {
                doc.pages.clear();
                for (int i = 0; i < arr.length(); i++) {
                    doc.pages.add(InvoicePage.fromJson(arr.optJSONObject(i)));
                }
                doc.reindexPages();
            }
        } catch (JSONException ignored) {
        }
        return doc;
    }
}
