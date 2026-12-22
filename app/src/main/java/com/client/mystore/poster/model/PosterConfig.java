package com.client.mystore.poster.model;

/**
 * Complete configuration state for the Promotional Poster Creation Wizard.
 * Preserves user selections across steps without mutating the underlying Product record.
 */
public class PosterConfig {

    public static final String RATIO_PORTRAIT = "4:5";
    public static final String RATIO_SQUARE = "1:1";
    public static final String RATIO_LANDSCAPE = "16:9";

    public static final String STYLE_LIGHT_STUDIO = "LIGHT_STUDIO";
    public static final String STYLE_DARK_LUXURY = "DARK_LUXURY";
    public static final String STYLE_BRAND_ACCENT = "BRAND_ACCENT";

    // Image & Background
    public String imagePath;
    public boolean isCutout;
    public float imageScale = 1.0f;
    public String backgroundAssetId;
    public String backgroundPath;
    public String aspectRatio = RATIO_PORTRAIT;
    public String styleMode = STYLE_LIGHT_STUDIO;

    // Core Info
    public boolean showName = true;
    public boolean showSellingPrice = true;
    public boolean showPreviousPrice = false;
    public double previousPrice = 0.0;
    public boolean showDiscountPercent = false;
    public boolean showDescription = false;
    public boolean showCategory = false;
    public boolean showCode = false;

    // Product Attributes (only offered when non-empty on Product)
    public boolean showColor = false;
    public boolean showSize = false;
    public boolean showDimensions = false;
    public boolean showMaterial = false;
    public boolean showBrand = false;

    // Promotional Claims (opt-in only)
    public boolean promoSpecialOffer = false;
    public boolean promoLimitedTime = false;
    public boolean promoBestSeller = false;
    public boolean promoNewProduct = false;
    public boolean promoFreeGift = false;
    public boolean promoLimitedStock = false;

    // Delivery & Service Claims (opt-in only)
    public boolean serviceFreeDelivery = false;
    public boolean serviceFastDelivery = false;
    public boolean serviceEasyReturns = false;
    public boolean serviceWarranty = false;
    public boolean serviceCod = false;
    public boolean serviceWhatsapp = false;

    // Custom Text
    public String customHeadline = "";
    public String customSubtitle = "";
    public String customCta = "";
    public String customNote = "";

    // Store Info (prepopulated from StoreProfileManager, toggleable)
    public boolean showStoreName = true;
    public boolean showStoreLogo = true;
    public boolean showStorePhone = true;
    public boolean showStoreAddress = false;
    public String storeSocial = "";
    public String storeWebsite = "";
}
