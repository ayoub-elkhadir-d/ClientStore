package com.client.mystore.models.editor;

import android.graphics.Color;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Static free-form text element on an invoice page with full typography & RTL/LTR controls.
 */
public class TextElement extends InvoiceElement {

    public static final String ALIGN_START = "START";
    public static final String ALIGN_LEFT = "LEFT";
    public static final String ALIGN_CENTER = "CENTER";
    public static final String ALIGN_RIGHT = "RIGHT";

    public static final String VALIGN_TOP = "TOP";
    public static final String VALIGN_CENTER = "CENTER";
    public static final String VALIGN_BOTTOM = "BOTTOM";

    public static final String DIR_AUTO = "AUTO";
    public static final String DIR_RTL = "RTL";
    public static final String DIR_LTR = "LTR";

    public static final String FONT_DEFAULT = "default";
    public static final String FONT_SANS = "sans";
    public static final String FONT_SERIF = "serif";
    public static final String FONT_MONO = "monospace";

    private String text = "";
    private String fontFamily = FONT_DEFAULT;
    private float fontSizePt = 10f;
    private int textColor = 0xFF0F172A;
    private boolean bold = false;
    private boolean italic = false;
    private boolean underline = false;
    private boolean strikethrough = false;
    private String alignment = ALIGN_START;
    private String verticalAlignment = VALIGN_TOP;
    private String textDirection = DIR_AUTO;
    private float lineSpacingMult = 1.0f;
    private float letterSpacing = 0.0f;
    private float paddingPt = 2.0f;
    private int backgroundColor = Color.TRANSPARENT;
    private float cornerRadiusPt = 0f;
    private boolean autoWidth = true;
    private transient float measuredTextWidth = 0f;
    private transient float measuredTextHeight = 0f;

    public TextElement() {
        super(TYPE_TEXT);
    }

    protected TextElement(String type) {
        super(type);
    }

    @Override
    protected void writeSpecificJson(JSONObject o) throws JSONException {
        o.put("text", text);
        o.put("fontFamily", fontFamily);
        o.put("fontSizePt", fontSizePt);
        o.put("textColor", textColor);
        o.put("bold", bold);
        o.put("italic", italic);
        o.put("underline", underline);
        o.put("strikethrough", strikethrough);
        o.put("alignment", alignment);
        o.put("verticalAlignment", verticalAlignment);
        o.put("textDirection", textDirection);
        o.put("lineSpacingMult", lineSpacingMult);
        o.put("letterSpacing", letterSpacing);
        o.put("paddingPt", paddingPt);
        o.put("backgroundColor", backgroundColor);
        o.put("cornerRadiusPt", cornerRadiusPt);
        o.put("autoWidth", autoWidth);
    }

    @Override
    protected void readSpecificJson(JSONObject o) {
        text = o.optString("text", "");
        fontFamily = o.optString("fontFamily", FONT_DEFAULT);
        fontSizePt = Math.max(6f, (float) o.optDouble("fontSizePt", 10.0));
        textColor = o.optInt("textColor", 0xFF0F172A);
        bold = o.optBoolean("bold", false);
        italic = o.optBoolean("italic", false);
        underline = o.optBoolean("underline", false);
        strikethrough = o.optBoolean("strikethrough", false);
        alignment = o.optString("alignment", ALIGN_START);
        verticalAlignment = o.optString("verticalAlignment", VALIGN_TOP);
        textDirection = o.optString("textDirection", DIR_AUTO);
        lineSpacingMult = Math.max(0.8f, Math.min(2.5f, (float) o.optDouble("lineSpacingMult", 1.0)));
        letterSpacing = Math.max(-0.05f, Math.min(0.5f, (float) o.optDouble("letterSpacing", 0.0)));
        paddingPt = Math.max(0f, (float) o.optDouble("paddingPt", 2.0));
        backgroundColor = o.optInt("backgroundColor", Color.TRANSPARENT);
        cornerRadiusPt = Math.max(0f, (float) o.optDouble("cornerRadiusPt", 0.0));
        if (o.has("autoWidth")) {
            autoWidth = o.optBoolean("autoWidth", true);
        } else {
            String fk = o.optString("fieldKey", "");
            autoWidth = !"footer.legal".equals(fk);
        }
    }

    public String getText() {
        return text != null ? text : "";
    }

    public void setText(String text) {
        this.text = text != null ? text : "";
    }

    public String getFontFamily() {
        return fontFamily != null ? fontFamily : FONT_DEFAULT;
    }

    public void setFontFamily(String fontFamily) {
        this.fontFamily = fontFamily != null ? fontFamily : FONT_DEFAULT;
    }

    public float getFontSizePt() {
        return fontSizePt;
    }

    public void setFontSizePt(float fontSizePt) {
        this.fontSizePt = Math.max(6f, Math.min(72f, fontSizePt));
    }

    public int getTextColor() {
        return textColor;
    }

    public void setTextColor(int textColor) {
        this.textColor = textColor;
    }

    public boolean isBold() {
        return bold;
    }

    public void setBold(boolean bold) {
        this.bold = bold;
    }

    public boolean isItalic() {
        return italic;
    }

    public void setItalic(boolean italic) {
        this.italic = italic;
    }

    public boolean isUnderline() {
        return underline;
    }

    public void setUnderline(boolean underline) {
        this.underline = underline;
    }

    public boolean isStrikethrough() {
        return strikethrough;
    }

    public void setStrikethrough(boolean strikethrough) {
        this.strikethrough = strikethrough;
    }

    public String getAlignment() {
        return alignment != null ? alignment : ALIGN_START;
    }

    public void setAlignment(String alignment) {
        this.alignment = alignment != null ? alignment : ALIGN_START;
    }

    public String getVerticalAlignment() {
        return verticalAlignment != null ? verticalAlignment : VALIGN_TOP;
    }

    public void setVerticalAlignment(String verticalAlignment) {
        this.verticalAlignment = verticalAlignment != null ? verticalAlignment : VALIGN_TOP;
    }

    public String getTextDirection() {
        return textDirection != null ? textDirection : DIR_AUTO;
    }

    public void setTextDirection(String textDirection) {
        this.textDirection = textDirection != null ? textDirection : DIR_AUTO;
    }

    public float getLineSpacingMult() {
        return lineSpacingMult;
    }

    public void setLineSpacingMult(float lineSpacingMult) {
        this.lineSpacingMult = Math.max(0.8f, Math.min(2.5f, lineSpacingMult));
    }

    public float getLetterSpacing() {
        return letterSpacing;
    }

    public void setLetterSpacing(float letterSpacing) {
        this.letterSpacing = Math.max(-0.05f, Math.min(0.5f, letterSpacing));
    }

    public float getPaddingPt() {
        return paddingPt;
    }

    public void setPaddingPt(float paddingPt) {
        this.paddingPt = Math.max(0f, Math.min(24f, paddingPt));
    }

    public int getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(int backgroundColor) {
        this.backgroundColor = backgroundColor;
    }

    public float getCornerRadiusPt() {
        return cornerRadiusPt;
    }

    public void setCornerRadiusPt(float cornerRadiusPt) {
        this.cornerRadiusPt = Math.max(0f, cornerRadiusPt);
    }

    public boolean isAutoWidth() {
        return autoWidth;
    }

    public void setAutoWidth(boolean autoWidth) {
        this.autoWidth = autoWidth;
    }

    public float getMeasuredTextWidth() {
        return measuredTextWidth;
    }

    public void setMeasuredTextWidth(float measuredTextWidth) {
        this.measuredTextWidth = Math.max(0f, measuredTextWidth);
    }

    public float getMeasuredTextHeight() {
        return measuredTextHeight;
    }

    public void setMeasuredTextHeight(float measuredTextHeight) {
        this.measuredTextHeight = Math.max(0f, measuredTextHeight);
    }
}
