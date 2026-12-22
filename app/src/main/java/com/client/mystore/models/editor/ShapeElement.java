package com.client.mystore.models.editor;

import android.graphics.Color;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Geometric shape element (Rectangle, Rounded Card, Circle/Oval).
 */
public class ShapeElement extends InvoiceElement {

    public static final String SHAPE_RECT = "RECT";
    public static final String SHAPE_CIRCLE = "CIRCLE";

    private String shapeType = SHAPE_RECT;
    private int fillColor = Color.TRANSPARENT;
    private int strokeColor = 0xFFCBD5E1;
    private float strokeWidthPt = 1f;
    private float cornerRadiusPt = 0f;

    public ShapeElement() {
        super(TYPE_SHAPE);
    }

    @Override
    protected void writeSpecificJson(JSONObject o) throws JSONException {
        o.put("shapeType", shapeType);
        o.put("fillColor", fillColor);
        o.put("strokeColor", strokeColor);
        o.put("strokeWidthPt", strokeWidthPt);
        o.put("cornerRadiusPt", cornerRadiusPt);
    }

    @Override
    protected void readSpecificJson(JSONObject o) {
        shapeType = o.optString("shapeType", SHAPE_RECT);
        fillColor = o.optInt("fillColor", Color.TRANSPARENT);
        strokeColor = o.optInt("strokeColor", 0xFFCBD5E1);
        strokeWidthPt = Math.max(0f, (float) o.optDouble("strokeWidthPt", 1.0));
        cornerRadiusPt = Math.max(0f, (float) o.optDouble("cornerRadiusPt", 0.0));
    }

    public String getShapeType() {
        return SHAPE_CIRCLE.equals(shapeType) ? SHAPE_CIRCLE : SHAPE_RECT;
    }

    public void setShapeType(String shapeType) {
        this.shapeType = SHAPE_CIRCLE.equals(shapeType) ? SHAPE_CIRCLE : SHAPE_RECT;
    }

    public int getFillColor() {
        return fillColor;
    }

    public void setFillColor(int fillColor) {
        this.fillColor = fillColor;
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
        this.strokeWidthPt = Math.max(0f, strokeWidthPt);
    }

    public float getCornerRadiusPt() {
        return cornerRadiusPt;
    }

    public void setCornerRadiusPt(float cornerRadiusPt) {
        this.cornerRadiusPt = Math.max(0f, cornerRadiusPt);
    }
}
