package com.client.mystore.models.editor;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/**
 * Base abstraction for all visual elements on an {@link InvoicePage}.
 * Coordinates and dimensions are stored in document points (pt), independent of screen density.
 */
public abstract class InvoiceElement {

    public static final String TYPE_TEXT = "TEXT";
    public static final String TYPE_DYNAMIC_FIELD = "DYNAMIC_FIELD";
    public static final String TYPE_IMAGE = "IMAGE";
    public static final String TYPE_SHAPE = "SHAPE";
    public static final String TYPE_LINE = "LINE";
    public static final String TYPE_TABLE = "TABLE";

    private String id;
    private String type;
    private String label;
    private float x;
    private float y;
    private float width;
    private float height;
    private float rotation = 0f;
    private boolean visible = true;
    private boolean locked = false;
    private int layerIndex = 0;
    private int zOrder = 0;
    private float opacity = 1.0f;

    protected InvoiceElement(String type) {
        this.id = UUID.randomUUID().toString();
        this.type = type;
        this.label = type;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("type", type);
        o.put("label", label);
        o.put("x", x);
        o.put("y", y);
        o.put("width", width);
        o.put("height", height);
        o.put("rotation", rotation);
        o.put("visible", visible);
        o.put("locked", locked);
        o.put("layerIndex", layerIndex);
        o.put("zOrder", zOrder);
        o.put("opacity", opacity);
        writeSpecificJson(o);
        return o;
    }

    protected abstract void writeSpecificJson(JSONObject o) throws JSONException;

    protected abstract void readSpecificJson(JSONObject o);

    public static InvoiceElement fromJson(JSONObject o) {
        if (o == null) return null;
        String type = o.optString("type", TYPE_TEXT);
        InvoiceElement el;
        switch (type) {
            case TYPE_DYNAMIC_FIELD:
                el = new DynamicInvoiceElement();
                break;
            case TYPE_IMAGE:
                el = new ImageElement();
                break;
            case TYPE_SHAPE:
                el = new ShapeElement();
                break;
            case TYPE_LINE:
                el = new LineElement();
                break;
            case TYPE_TABLE:
                el = new TableElement();
                break;
            case TYPE_TEXT:
            default:
                el = new TextElement();
                break;
        }
        el.id = o.optString("id", UUID.randomUUID().toString());
        el.type = type;
        el.label = o.optString("label", type);
        el.x = (float) o.optDouble("x", 0.0);
        el.y = (float) o.optDouble("y", 0.0);
        el.width = Math.max(4f, (float) o.optDouble("width", 100.0));
        el.height = Math.max(2f, (float) o.optDouble("height", 24.0));
        el.rotation = (float) o.optDouble("rotation", 0.0);
        el.visible = o.optBoolean("visible", true);
        el.locked = o.optBoolean("locked", false);
        el.layerIndex = o.optInt("layerIndex", 0);
        el.zOrder = o.optInt("zOrder", el.layerIndex);
        el.opacity = Math.max(0f, Math.min(1f, (float) o.optDouble("opacity", 1.0)));
        el.readSpecificJson(o);
        return el;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = (id != null && !id.isEmpty()) ? id : UUID.randomUUID().toString();
    }

    public String getType() {
        return type;
    }

    public String getLabel() {
        return label != null ? label : type;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public float getX() {
        return x;
    }

    public void setX(float x) {
        this.x = x;
    }

    public float getY() {
        return y;
    }

    public void setY(float y) {
        this.y = y;
    }

    public float getWidth() {
        return width;
    }

    public void setWidth(float width) {
        this.width = Math.max(4f, width);
    }

    public float getHeight() {
        return height;
    }

    public void setHeight(float height) {
        this.height = Math.max(2f, height);
    }

    public float getRotation() {
        return rotation;
    }

    public void setRotation(float rotation) {
        this.rotation = ((rotation % 360f) + 360f) % 360f;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public int getLayerIndex() {
        return layerIndex;
    }

    public void setLayerIndex(int layerIndex) {
        this.layerIndex = layerIndex;
        this.zOrder = layerIndex;
    }

    public int getZOrder() {
        return zOrder;
    }

    public void setZOrder(int zOrder) {
        this.zOrder = zOrder;
        this.layerIndex = zOrder;
    }

    public float getOpacity() {
        return opacity;
    }

    public void setOpacity(float opacity) {
        this.opacity = Math.max(0f, Math.min(1f, opacity));
    }
}
