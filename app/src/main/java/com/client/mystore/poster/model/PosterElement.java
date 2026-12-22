package com.client.mystore.poster.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Editable element inside a PosterDocument with normalized position (0..1),
 * dimensions, rotation, Z-order, typography/color overrides, and minimum font size.
 */
public class PosterElement {

    public enum Type {
        IMAGE,
        TITLE,
        SUBTITLE,
        PRICE,
        BADGE,
        FEATURES,
        FOOTER
    }

    public final String id;
    public final Type type;
    public String text = "";
    public float x; // normalized center X (0..1)
    public float y; // normalized center Y (0..1)
    public float widthRatio;  // 0..1 of canvas width
    public float heightRatio; // 0..1 of canvas height
    public float scale = 1.0f;
    public float rotationDeg = 0f;
    public int zOrder;
    public boolean visible = true;
    public float fontSizeSp = 18f;
    public float minFontSizeSp = 11f;
    public int colorOverride = 0; // 0 = use style color
    public int alignment = 0; // -1 start, 0 center, 1 end

    // Image composition effects
    public boolean shadowEnabled = true;
    public boolean outlineEnabled = false;
    public boolean glowEnabled = false;

    public PosterElement(String id, Type type, float x, float y, float widthRatio, float heightRatio, int zOrder) {
        this.id = id;
        this.type = type;
        this.x = x;
        this.y = y;
        this.widthRatio = widthRatio;
        this.heightRatio = heightRatio;
        this.zOrder = zOrder;
    }

    public PosterElement copy() {
        PosterElement c = new PosterElement(id, type, x, y, widthRatio, heightRatio, zOrder);
        c.text = text;
        c.scale = scale;
        c.rotationDeg = rotationDeg;
        c.visible = visible;
        c.fontSizeSp = fontSizeSp;
        c.minFontSizeSp = minFontSizeSp;
        c.colorOverride = colorOverride;
        c.alignment = alignment;
        c.shadowEnabled = shadowEnabled;
        c.outlineEnabled = outlineEnabled;
        c.glowEnabled = glowEnabled;
        return c;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("type", type.name());
        o.put("text", text);
        o.put("x", x);
        o.put("y", y);
        o.put("w", widthRatio);
        o.put("h", heightRatio);
        o.put("scale", scale);
        o.put("rot", rotationDeg);
        o.put("z", zOrder);
        o.put("vis", visible);
        o.put("fs", fontSizeSp);
        o.put("minFs", minFontSizeSp);
        o.put("color", colorOverride);
        o.put("align", alignment);
        o.put("shadow", shadowEnabled);
        o.put("outline", outlineEnabled);
        o.put("glow", glowEnabled);
        return o;
    }

    public static PosterElement fromJson(JSONObject o) throws JSONException {
        Type t = Type.valueOf(o.getString("type"));
        PosterElement e = new PosterElement(
                o.getString("id"),
                t,
                (float) o.getDouble("x"),
                (float) o.getDouble("y"),
                (float) o.getDouble("w"),
                (float) o.getDouble("h"),
                o.optInt("z", 0));
        e.text = o.optString("text", "");
        e.scale = (float) o.optDouble("scale", 1.0);
        e.rotationDeg = (float) o.optDouble("rot", 0.0);
        e.visible = o.optBoolean("vis", true);
        e.fontSizeSp = (float) o.optDouble("fs", 18.0);
        e.minFontSizeSp = (float) o.optDouble("minFs", 11.0);
        e.colorOverride = o.optInt("color", 0);
        e.alignment = o.optInt("align", 0);
        e.shadowEnabled = o.optBoolean("shadow", true);
        e.outlineEnabled = o.optBoolean("outline", false);
        e.glowEnabled = o.optBoolean("glow", false);
        return e;
    }
}
