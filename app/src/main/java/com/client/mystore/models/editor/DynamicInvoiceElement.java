package com.client.mystore.models.editor;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Data-bound text element that resolves its content dynamically from StoreProfile / TaxInvoice.
 */
public class DynamicInvoiceElement extends TextElement {

    private String fieldKey = "";
    private String prefix = "";
    private String suffix = "";
    private boolean hideIfEmpty = true;

    public DynamicInvoiceElement() {
        super(TYPE_DYNAMIC_FIELD);
    }

    @Override
    protected void writeSpecificJson(JSONObject o) throws JSONException {
        super.writeSpecificJson(o);
        o.put("fieldKey", fieldKey);
        o.put("prefix", prefix);
        o.put("suffix", suffix);
        o.put("hideIfEmpty", hideIfEmpty);
    }

    @Override
    protected void readSpecificJson(JSONObject o) {
        super.readSpecificJson(o);
        fieldKey = o.optString("fieldKey", "");
        prefix = o.optString("prefix", "");
        suffix = o.optString("suffix", "");
        hideIfEmpty = o.optBoolean("hideIfEmpty", true);
    }

    public String getFieldKey() {
        return fieldKey != null ? fieldKey : "";
    }

    public void setFieldKey(String fieldKey) {
        this.fieldKey = fieldKey != null ? fieldKey : "";
    }

    public String getPrefix() {
        return prefix != null ? prefix : "";
    }

    public void setPrefix(String prefix) {
        this.prefix = prefix != null ? prefix : "";
    }

    public String getSuffix() {
        return suffix != null ? suffix : "";
    }

    public void setSuffix(String suffix) {
        this.suffix = suffix != null ? suffix : "";
    }

    public boolean isHideIfEmpty() {
        return hideIfEmpty;
    }

    public void setHideIfEmpty(boolean hideIfEmpty) {
        this.hideIfEmpty = hideIfEmpty;
    }
}
