package com.client.mystore.models;

/**
 * Moroccan A4 legal FACTURE visual template configuration (Stitch S-13 & S-14).
 */
public class InvoiceTemplate {

    public static final String PRESET_NAVY = "NAVY";
    public static final String PRESET_BLUE = "BLUE";
    public static final String PRESET_BORDERED = "BORDERED";

    private long id;
    private String name = "Facture Officielle (TVA)";
    private boolean isDefault = true;
    private String paperSize = "A4";
    private String themePreset = PRESET_NAVY;
    private boolean showLogo = true;
    private boolean showStamp = false;
    private String stampImagePath = "";
    private float stampRotation = -3f;
    private boolean showColTva = false;
    private boolean showColRef = false;
    private boolean showColRemise = false;
    private boolean showColDesc = true;
    private boolean showRib = true;
    private String bankName = "";
    private String ribNumber = "";
    private String blocksJson = "";
    private int editorVersion = 1;
    private long updatedAt;

    public InvoiceTemplate() {
    }

    public InvoiceTemplate copy() {
        InvoiceTemplate t = new InvoiceTemplate();
        t.id = id;
        t.name = name;
        t.isDefault = isDefault;
        t.paperSize = paperSize;
        t.themePreset = themePreset;
        t.showLogo = showLogo;
        t.showStamp = showStamp;
        t.stampImagePath = stampImagePath;
        t.stampRotation = stampRotation;
        t.showColTva = showColTva;
        t.showColRef = showColRef;
        t.showColRemise = showColRemise;
        t.showColDesc = showColDesc;
        t.showRib = showRib;
        t.bankName = bankName;
        t.ribNumber = ribNumber;
        t.blocksJson = blocksJson;
        t.editorVersion = editorVersion;
        t.updatedAt = updatedAt;
        return t;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getName() {
        return name != null ? name : "";
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isDefault() {
        return isDefault;
    }

    public void setDefault(boolean aDefault) {
        isDefault = aDefault;
    }

    public String getPaperSize() {
        return paperSize != null ? paperSize : "A4";
    }

    public void setPaperSize(String paperSize) {
        this.paperSize = paperSize;
    }

    public String getThemePreset() {
        return themePreset != null ? themePreset : PRESET_NAVY;
    }

    public void setThemePreset(String themePreset) {
        this.themePreset = themePreset;
    }

    public boolean isShowLogo() {
        return showLogo;
    }

    public void setShowLogo(boolean showLogo) {
        this.showLogo = showLogo;
    }

    public boolean isShowStamp() {
        return showStamp;
    }

    public void setShowStamp(boolean showStamp) {
        this.showStamp = showStamp;
    }

    public String getStampImagePath() {
        return stampImagePath != null ? stampImagePath : "";
    }

    public void setStampImagePath(String stampImagePath) {
        this.stampImagePath = stampImagePath;
    }

    public float getStampRotation() {
        return stampRotation;
    }

    public void setStampRotation(float stampRotation) {
        this.stampRotation = stampRotation;
    }

    public boolean isShowColTva() {
        return showColTva;
    }

    public void setShowColTva(boolean showColTva) {
        this.showColTva = showColTva;
    }

    public boolean isShowColRef() {
        return showColRef;
    }

    public void setShowColRef(boolean showColRef) {
        this.showColRef = showColRef;
    }

    public boolean isShowColRemise() {
        return showColRemise;
    }

    public void setShowColRemise(boolean showColRemise) {
        this.showColRemise = showColRemise;
    }

    public boolean isShowColDesc() {
        return showColDesc;
    }

    public void setShowColDesc(boolean showColDesc) {
        this.showColDesc = showColDesc;
    }

    public boolean isShowRib() {
        return showRib;
    }

    public void setShowRib(boolean showRib) {
        this.showRib = showRib;
    }

    public String getBankName() {
        return bankName != null ? bankName : "";
    }

    public void setBankName(String bankName) {
        this.bankName = bankName;
    }

    public String getRibNumber() {
        return ribNumber != null ? ribNumber : "";
    }

    public void setRibNumber(String ribNumber) {
        this.ribNumber = ribNumber;
    }

    public String getBlocksJson() {
        return blocksJson != null ? blocksJson : "";
    }

    public void setBlocksJson(String blocksJson) {
        this.blocksJson = blocksJson;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public int getEditorVersion() {
        return editorVersion;
    }

    public void setEditorVersion(int editorVersion) {
        this.editorVersion = editorVersion;
    }
}
