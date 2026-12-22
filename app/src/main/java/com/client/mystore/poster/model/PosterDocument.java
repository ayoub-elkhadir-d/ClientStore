package com.client.mystore.poster.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Editable poster document model used by the Poster Editor and SQLite template persistence.
 * Stores style ID, background asset reference, product image reference, canvas dimensions,
 * and ordered editable elements.
 */
public class PosterDocument {

    public static final String RATIO_WHATSAPP_STORY = "9:16";

    public long id = -1;
    public long productId = -1;
    public String title = "";
    public String styleId = "modern_blue";
    public String backgroundAssetId = "";
    public String preservedBackgroundPath = "";
    public String productImagePath = "";
    public String aspectRatio = PosterConfig.RATIO_PORTRAIT;
    public int canvasWidth = 1080;
    public int canvasHeight = 1350;
    public boolean rtl = false;
    public long updatedAt = 0L;

    public final List<PosterElement> elements = new ArrayList<>();

    public void setCanvasForRatio(String ratio, int customW, int customH) {
        this.aspectRatio = ratio != null ? ratio : PosterConfig.RATIO_PORTRAIT;
        if (PosterConfig.RATIO_SQUARE.equals(this.aspectRatio)) {
            canvasWidth = 1080;
            canvasHeight = 1080;
        } else if (PosterConfig.RATIO_LANDSCAPE.equals(this.aspectRatio)) {
            canvasWidth = 1280;
            canvasHeight = 720;
        } else if (RATIO_WHATSAPP_STORY.equals(this.aspectRatio)) {
            canvasWidth = 1080;
            canvasHeight = 1920;
        } else if (customW >= 480 && customH >= 480) {
            canvasWidth = customW;
            canvasHeight = customH;
        } else {
            canvasWidth = 1080;
            canvasHeight = 1350;
        }
    }

    public PosterElement findById(String elementId) {
        for (PosterElement e : elements) {
            if (e.id.equals(elementId)) return e;
        }
        return null;
    }

    public List<PosterElement> getElementsSortedByZ() {
        List<PosterElement> sorted = new ArrayList<>(elements);
        Collections.sort(sorted, Comparator.comparingInt(a -> a.zOrder));
        return sorted;
    }

    public PosterDocument copy() {
        PosterDocument d = new PosterDocument();
        d.id = id;
        d.productId = productId;
        d.title = title;
        d.styleId = styleId;
        d.backgroundAssetId = backgroundAssetId;
        d.preservedBackgroundPath = preservedBackgroundPath;
        d.productImagePath = productImagePath;
        d.aspectRatio = aspectRatio;
        d.canvasWidth = canvasWidth;
        d.canvasHeight = canvasHeight;
        d.rtl = rtl;
        d.updatedAt = updatedAt;
        for (PosterElement e : elements) {
            d.elements.add(e.copy());
        }
        return d;
    }

    public String toElementsJson() {
        JSONArray arr = new JSONArray();
        for (PosterElement e : elements) {
            try {
                arr.put(e.toJson());
            } catch (JSONException ignored) {
            }
        }
        return arr.toString();
    }

    public void loadElementsFromJson(String json) {
        elements.clear();
        if (json == null || json.trim().isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                elements.add(PosterElement.fromJson(obj));
            }
        } catch (JSONException ignored) {
        }
    }
}
