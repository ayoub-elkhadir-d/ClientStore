package com.client.mystore.models.editor;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Horizontal or vertical separator/accent line element.
 */
public class LineElement extends InvoiceElement {

    public static final String ORIENT_HORIZONTAL = "HORIZONTAL";
    public static final String ORIENT_VERTICAL = "VERTICAL";

    private int strokeColor = 0xFFCBD5E1;
    private float strokeWidthPt = 1.2f;
    private boolean dashed = false;
    private String orientation = ORIENT_HORIZONTAL;

    public LineElement() {
        super(TYPE_LINE);
    }

    @Override
    protected void writeSpecificJson(JSONObject o) throws JSONException {
        o.put("strokeColor", strokeColor);
        o.put("strokeWidthPt", strokeWidthPt);
        o.put("dashed", dashed);
        o.put("orientation", orientation);
    }

    @Override
    protected void readSpecificJson(JSONObject o) {
        strokeColor = o.optInt("strokeColor", 0xFFCBD5E1);
        strokeWidthPt = Math.max(0.4f, (float) o.optDouble("strokeWidthPt", 1.2));
        dashed = o.optBoolean("dashed", false);
        orientation = o.optString("orientation", ORIENT_HORIZONTAL);
    }

    public int getStrokeColor() {
        return strokeColor;
    }

    public void setStrokeColor(int strokeColor) {
        this.strokeColor = strokeColor;
    }

    public float getStrokeWidthPt() {
        return strokeWidthPt;
    }

    public void setStrokeWidthPt(float strokeWidthPt) {
        this.strokeWidthPt = Math.max(0.4f, strokeWidthPt);
    }

    public boolean isDashed() {
        return dashed;
    }

    public void setDashed(boolean dashed) {
        this.dashed = dashed;
    }

    public String getOrientation() {
        return ORIENT_VERTICAL.equals(orientation) ? ORIENT_VERTICAL : ORIENT_HORIZONTAL;
    }

    public void setOrientation(String orientation) {
        this.orientation = ORIENT_VERTICAL.equals(orientation) ? ORIENT_VERTICAL : ORIENT_HORIZONTAL;
    }
}
