package com.client.mystore.poster.model;

/**
 * Metadata POJO for a promotional poster background asset.
 * Large image files are stored in app internal filesDir, never as SQLite BLOBs.
 */
public class PosterBackground {

    public static final String STATUS_AVAILABLE = "AVAILABLE";
    public static final String STATUS_DOWNLOADING = "DOWNLOADING";
    public static final String STATUS_DOWNLOADED = "DOWNLOADED";
    public static final String STATUS_FAILED = "FAILED";

    public static final String CAT_MINIMAL_WHITE = "MINIMAL_WHITE";
    public static final String CAT_MINIMAL_DARK = "MINIMAL_DARK";
    public static final String CAT_LUXURY_BLACK_GOLD = "LUXURY_BLACK_GOLD";
    public static final String CAT_BLUE_MODERN = "BLUE_MODERN";
    public static final String CAT_GREEN_NATURAL = "GREEN_NATURAL";
    public static final String CAT_WARM_BEIGE = "WARM_BEIGE";
    public static final String CAT_TECHNOLOGY = "TECHNOLOGY";
    public static final String CAT_ELECTRONICS = "ELECTRONICS";
    public static final String CAT_FASHION = "FASHION";
    public static final String CAT_BEAUTY_COSMETICS = "BEAUTY_COSMETICS";
    public static final String CAT_FOOD_DRINKS = "FOOD_DRINKS";
    public static final String CAT_HOME_FURNITURE = "HOME_FURNITURE";
    public static final String CAT_JEWELRY_ACCESSORIES = "JEWELRY_ACCESSORIES";
    public static final String CAT_SPORTS = "SPORTS";
    public static final String CAT_SEASONAL_PROMO = "SEASONAL_PROMO";
    public static final String CAT_DISCOUNT_OFFERS = "DISCOUNT_OFFERS";
    public static final String CAT_STUDIO_DISPLAY = "STUDIO_DISPLAY";
    public static final String CAT_ABSTRACT_GEOMETRIC = "ABSTRACT_GEOMETRIC";
    public static final String CAT_SOFT_GRADIENTS = "SOFT_GRADIENTS";
    public static final String CAT_NEUTRAL_TEXTURES = "NEUTRAL_TEXTURES";

    public static final String[] ALL_CATEGORIES = {
            CAT_MINIMAL_WHITE, CAT_MINIMAL_DARK, CAT_LUXURY_BLACK_GOLD, CAT_BLUE_MODERN,
            CAT_GREEN_NATURAL, CAT_WARM_BEIGE, CAT_TECHNOLOGY, CAT_ELECTRONICS,
            CAT_FASHION, CAT_BEAUTY_COSMETICS, CAT_FOOD_DRINKS, CAT_HOME_FURNITURE,
            CAT_JEWELRY_ACCESSORIES, CAT_SPORTS, CAT_SEASONAL_PROMO, CAT_DISCOUNT_OFFERS,
            CAT_STUDIO_DISPLAY, CAT_ABSTRACT_GEOMETRIC, CAT_SOFT_GRADIENTS, CAT_NEUTRAL_TEXTURES
    };

    private long id;
    private String assetId;
    private String titleEn;
    private String titleFr;
    private String titleAr;
    private String category;
    private String imagePath;
    private String thumbPath;
    private int width = 1080;
    private int height = 1350;
    private String aspectRatio = "4:5";
    private String paletteHex;
    private String source;
    private String author;
    private String licenseInfo;
    private String sourceUrl;
    private String styleSpec;
    private String downloadStatus = STATUS_AVAILABLE;
    private boolean favorite;
    private long lastUsedAt;
    private boolean usedInPoster;
    private long createdAt;

    public PosterBackground() {
    }

    public PosterBackground(String assetId, String titleEn, String titleFr, String titleAr,
                            String category, String paletteHex, String styleSpec,
                            String source, String author, String licenseInfo, String sourceUrl) {
        this.assetId = assetId;
        this.titleEn = titleEn;
        this.titleFr = titleFr;
        this.titleAr = titleAr;
        this.category = category;
        this.paletteHex = paletteHex;
        this.styleSpec = styleSpec;
        this.source = source;
        this.author = author;
        this.licenseInfo = licenseInfo;
        this.sourceUrl = sourceUrl;
        this.createdAt = System.currentTimeMillis();
    }

    public String getLocalizedTitle(String lang) {
        if ("ar".equals(lang)) return titleAr != null && !titleAr.isEmpty() ? titleAr : titleEn;
        if ("fr".equals(lang)) return titleFr != null && !titleFr.isEmpty() ? titleFr : titleEn;
        return titleEn != null ? titleEn : "";
    }

    public boolean isDownloaded() {
        return STATUS_DOWNLOADED.equals(downloadStatus)
                && imagePath != null && !imagePath.isEmpty()
                && new java.io.File(imagePath).exists();
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getAssetId() { return assetId; }
    public void setAssetId(String assetId) { this.assetId = assetId; }
    public String getTitleEn() { return titleEn; }
    public void setTitleEn(String titleEn) { this.titleEn = titleEn; }
    public String getTitleFr() { return titleFr; }
    public void setTitleFr(String titleFr) { this.titleFr = titleFr; }
    public String getTitleAr() { return titleAr; }
    public void setTitleAr(String titleAr) { this.titleAr = titleAr; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public String getThumbPath() { return thumbPath; }
    public void setThumbPath(String thumbPath) { this.thumbPath = thumbPath; }
    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }
    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }
    public String getAspectRatio() { return aspectRatio; }
    public void setAspectRatio(String aspectRatio) { this.aspectRatio = aspectRatio; }
    public String getPaletteHex() { return paletteHex; }
    public void setPaletteHex(String paletteHex) { this.paletteHex = paletteHex; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getLicenseInfo() { return licenseInfo; }
    public void setLicenseInfo(String licenseInfo) { this.licenseInfo = licenseInfo; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public String getStyleSpec() { return styleSpec; }
    public void setStyleSpec(String styleSpec) { this.styleSpec = styleSpec; }
    public String getDownloadStatus() { return downloadStatus; }
    public void setDownloadStatus(String downloadStatus) { this.downloadStatus = downloadStatus; }
    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean favorite) { this.favorite = favorite; }
    public long getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(long lastUsedAt) { this.lastUsedAt = lastUsedAt; }
    public boolean isUsedInPoster() { return usedInPoster; }
    public void setUsedInPoster(boolean usedInPoster) { this.usedInPoster = usedInPoster; }
    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
}
