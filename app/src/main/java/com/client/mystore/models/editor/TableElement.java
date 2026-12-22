package com.client.mystore.models.editor;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Structured product line-items table element with customizable columns, padding, borders, and styling.
 */
public class TableElement extends InvoiceElement {

    private int headerBgColor = 0xFFF1F5F9;
    private int headerTextColor = 0xFF0F172A;
    private int rowTextColor = 0xFF0F172A;
    private int borderColor = 0xFFCBD5E1;
    private float fontSizePt = 9f;
    private float cellPaddingPt = 4f;
    private float borderWidthPt = 0.9f;

    private boolean showColQty = true;
    private boolean showColUnit = false;
    private boolean showColUnitPrice = true;
    private boolean showColDiscount = false;
    private boolean showColVat = true;
    private boolean showColTotal = true;

    private float colWeightDesc = 0.43f;
    private float colWeightQty = 0.11f;
    private float colWeightPrice = 0.17f;
    private float colWeightVat = 0.11f;
    private float colWeightTotal = 0.18f;

    public TableElement() {
        super(TYPE_TABLE);
    }

    @Override
    protected void writeSpecificJson(JSONObject o) throws JSONException {
        o.put("headerBgColor", headerBgColor);
        o.put("headerTextColor", headerTextColor);
        o.put("rowTextColor", rowTextColor);
        o.put("borderColor", borderColor);
        o.put("fontSizePt", fontSizePt);
        o.put("cellPaddingPt", cellPaddingPt);
        o.put("borderWidthPt", borderWidthPt);
        o.put("showColQty", showColQty);
        o.put("showColUnit", showColUnit);
        o.put("showColUnitPrice", showColUnitPrice);
        o.put("showColDiscount", showColDiscount);
        o.put("showColVat", showColVat);
        o.put("showColTotal", showColTotal);
        o.put("colWeightDesc", colWeightDesc);
        o.put("colWeightQty", colWeightQty);
        o.put("colWeightPrice", colWeightPrice);
        o.put("colWeightVat", colWeightVat);
        o.put("colWeightTotal", colWeightTotal);
    }

    @Override
    protected void readSpecificJson(JSONObject o) {
        headerBgColor = o.optInt("headerBgColor", 0xFFF1F5F9);
        headerTextColor = o.optInt("headerTextColor", 0xFF0F172A);
        rowTextColor = o.optInt("rowTextColor", 0xFF0F172A);
        borderColor = o.optInt("borderColor", 0xFFCBD5E1);
        fontSizePt = Math.max(6.5f, (float) o.optDouble("fontSizePt", 9.0));
        cellPaddingPt = Math.max(1f, (float) o.optDouble("cellPaddingPt", 4.0));
        borderWidthPt = Math.max(0.4f, (float) o.optDouble("borderWidthPt", 0.9));
        showColQty = o.optBoolean("showColQty", true);
        showColUnit = o.optBoolean("showColUnit", false);
        showColUnitPrice = o.optBoolean("showColUnitPrice", true);
        showColDiscount = o.optBoolean("showColDiscount", false);
        showColVat = o.optBoolean("showColVat", true);
        showColTotal = o.optBoolean("showColTotal", true);
        colWeightDesc = (float) o.optDouble("colWeightDesc", 0.43);
        colWeightQty = (float) o.optDouble("colWeightQty", 0.11);
        colWeightPrice = (float) o.optDouble("colWeightPrice", 0.17);
        colWeightVat = (float) o.optDouble("colWeightVat", 0.11);
        colWeightTotal = (float) o.optDouble("colWeightTotal", 0.18);
    }

    public int getHeaderBgColor() { return headerBgColor; }
    public void setHeaderBgColor(int headerBgColor) { this.headerBgColor = headerBgColor; }

    public int getHeaderTextColor() { return headerTextColor; }
    public void setHeaderTextColor(int headerTextColor) { this.headerTextColor = headerTextColor; }

    public int getRowTextColor() { return rowTextColor; }
    public void setRowTextColor(int rowTextColor) { this.rowTextColor = rowTextColor; }

    public int getBorderColor() { return borderColor; }
    public void setBorderColor(int borderColor) { this.borderColor = borderColor; }

    public float getFontSizePt() { return fontSizePt; }
    public void setFontSizePt(float fontSizePt) { this.fontSizePt = Math.max(6.5f, Math.min(20f, fontSizePt)); }

    public float getCellPaddingPt() { return cellPaddingPt; }
    public void setCellPaddingPt(float cellPaddingPt) { this.cellPaddingPt = Math.max(1f, Math.min(12f, cellPaddingPt)); }

    public float getBorderWidthPt() { return borderWidthPt; }
    public void setBorderWidthPt(float borderWidthPt) { this.borderWidthPt = Math.max(0.4f, Math.min(4f, borderWidthPt)); }

    public boolean isShowColQty() { return showColQty; }
    public void setShowColQty(boolean showColQty) { this.showColQty = showColQty; }

    public boolean isShowColUnit() { return showColUnit; }
    public void setShowColUnit(boolean showColUnit) { this.showColUnit = showColUnit; }

    public boolean isShowColUnitPrice() { return showColUnitPrice; }
    public void setShowColUnitPrice(boolean showColUnitPrice) { this.showColUnitPrice = showColUnitPrice; }

    public boolean isShowColDiscount() { return showColDiscount; }
    public void setShowColDiscount(boolean showColDiscount) { this.showColDiscount = showColDiscount; }

    public boolean isShowColVat() { return showColVat; }
    public void setShowColVat(boolean showColVat) { this.showColVat = showColVat; }

    public boolean isShowColTotal() { return showColTotal; }
    public void setShowColTotal(boolean showColTotal) { this.showColTotal = showColTotal; }

    public float getColWeightDesc() { return colWeightDesc; }
    public float getColWeightQty() { return colWeightQty; }
    public float getColWeightPrice() { return colWeightPrice; }
    public float getColWeightVat() { return colWeightVat; }
    public float getColWeightTotal() { return colWeightTotal; }
}
