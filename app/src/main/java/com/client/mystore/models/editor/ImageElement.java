package com.client.mystore.models.editor;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Image element (Store Logo or persistent local image).
 */
public class ImageElement extends InvoiceElement {

    public static final String SOURCE_STORE_LOGO = "STORE_LOGO";
    public static final String SOURCE_LOCAL_FILE = "LOCAL_FILE";

    public static final String SCALE_FIT_CENTER = "FIT_CENTER";
    public static final String SCALE_CENTER_CROP = "CENTER_CROP";

    private String imageSource = SOURCE_LOCAL_FILE;
    private String imagePath = "";
    private String scaleMode = SCALE_FIT_CENTER;
    private float cornerRadiusPt = 0f;

    public ImageElement() {
        super(TYPE_IMAGE);
    }

    @Override
    protected void writeSpecificJson(JSONObject o) throws JSONException {
        o.put("imageSource", imageSource);
        o.put("imagePath", imagePath);
        o.put("scaleMode", scaleMode);
        o.put("cornerRadiusPt", cornerRadiusPt);
    }

    @Override
    protected void readSpecificJson(JSONObject o) {
        imageSource = o.optString("imageSource", SOURCE_LOCAL_FILE);
        imagePath = o.optString("imagePath", "");
        scaleMode = o.optString("scaleMode", SCALE_FIT_CENTER);
        cornerRadiusPt = Math.max(0f, (float) o.optDouble("cornerRadiusPt", 0.0));
    }

    public String getImageSource() {
        return imageSource != null ? imageSource : SOURCE_LOCAL_FILE;
    }

    public void setImageSource(String imageSource) {
        this.imageSource = imageSource != null ? imageSource : SOURCE_LOCAL_FILE;
    }

    public String getImagePath() {
        return imagePath != null ? imagePath : "";
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath != null ? imagePath : "";
    }

    public String getScaleMode() {
        return scaleMode != null ? scaleMode : SCALE_FIT_CENTER;
    }

    public void setScaleMode(String scaleMode) {
        this.scaleMode = scaleMode != null ? scaleMode : SCALE_FIT_CENTER;
    }

    public float getCornerRadiusPt() {
        return cornerRadiusPt;
    }

    public void setCornerRadiusPt(float cornerRadiusPt) {
        this.cornerRadiusPt = Math.max(0f, cornerRadiusPt);
    }
}
