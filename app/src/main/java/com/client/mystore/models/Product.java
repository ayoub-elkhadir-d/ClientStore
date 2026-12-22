package com.client.mystore.models;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Model class representing a product in inventory with Moroccan Dirham pricing,
 * multiple product images, and optional physical measurements.
 */
public class Product {
    private long id;
    private String name;
    private double purchasePrice;
    private double sellingPrice;
    private String currency = "د.م";
    private String color;
    private String size;
    private String imagePath; // Primary image path
    private long categoryId;
    private String categoryName;

    // Multiple images list
    private List<ProductImage> images = new ArrayList<>();

    // Optional measurement fields
    private double lengthValue;
    private String lengthUnit;

    private double widthValue;
    private String widthUnit;

    private double heightValue;
    private String heightUnit;

    private double weightValue;
    private String weightUnit;

    private double volumeValue;
    private String volumeUnit;
    private boolean isFavorite = false;
    private String description;

    // Extended Stitch v7 fields (all optional for backward compatibility)
    public static final String STOCK_AVAILABLE = "AVAILABLE";
    public static final String STOCK_LOW = "LOW";
    public static final String STOCK_OUT = "OUT";

    private String barcode;
    private String sku;
    private String brand;
    private String unit;
    private int stockQuantity;
    private int minStockAlert;
    private Long supplierId;
    private String supplierName;
    private double wholesalePrice;
    private double installmentPrice;
    private double minSellPrice;
    private double tvaRate;
    private double defaultDiscount;
    private String storageLocation;
    private String expiryDate;
    private String lotNumber;
    private String originCountry;
    private String material;
    private boolean availableInPos = true;
    private boolean returnable = true;
    private boolean expiryAlertEnabled = false;

    public String getDescription() {
        return description != null ? description : "";
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isFavorite() {
        return isFavorite;
    }

    public void setFavorite(boolean favorite) {
        isFavorite = favorite;
    }

    public Product() {
    }

    public Product(long id, String name, double purchasePrice, double sellingPrice,
                   String color, String size, String imagePath, long categoryId, String categoryName) {
        this.id = id;
        this.name = name;
        this.purchasePrice = purchasePrice;
        this.sellingPrice = sellingPrice;
        this.color = color;
        this.size = size;
        this.imagePath = imagePath;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getPurchasePrice() {
        return purchasePrice;
    }

    public void setPurchasePrice(double purchasePrice) {
        this.purchasePrice = purchasePrice;
    }

    public double getSellingPrice() {
        return sellingPrice;
    }

    public void setSellingPrice(double sellingPrice) {
        this.sellingPrice = sellingPrice;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getSize() {
        return size;
    }

    public void setSize(String size) {
        this.size = size;
    }

    public String getImagePath() {
        return getPrimaryImagePath();
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public List<ProductImage> getImages() {
        return images;
    }

    public void setImages(List<ProductImage> images) {
        this.images = images != null ? images : new ArrayList<>();
        if (!this.images.isEmpty() && (this.imagePath == null || this.imagePath.isEmpty())) {
            this.imagePath = getPrimaryImagePath();
        }
    }

    public void addImage(ProductImage image) {
        if (this.images == null) {
            this.images = new ArrayList<>();
        }
        this.images.add(image);
        if (image.isPrimary() || this.imagePath == null) {
            this.imagePath = image.getImagePath();
        }
    }

    public String getPrimaryImagePath() {
        if (images != null && !images.isEmpty()) {
            for (ProductImage img : images) {
                if (img.isPrimary()) {
                    return img.getImagePath();
                }
            }
            return images.get(0).getImagePath();
        }
        return imagePath;
    }

    public long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(long categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public double getLengthValue() {
        return lengthValue;
    }

    public void setLengthValue(double lengthValue) {
        this.lengthValue = lengthValue;
    }

    public String getLengthUnit() {
        return lengthUnit;
    }

    public void setLengthUnit(String lengthUnit) {
        this.lengthUnit = lengthUnit;
    }

    public double getWidthValue() {
        return widthValue;
    }

    public void setWidthValue(double widthValue) {
        this.widthValue = widthValue;
    }

    public String getWidthUnit() {
        return widthUnit;
    }

    public void setWidthUnit(String widthUnit) {
        this.widthUnit = widthUnit;
    }

    public double getHeightValue() {
        return heightValue;
    }

    public void setHeightValue(double heightValue) {
        this.heightValue = heightValue;
    }

    public String getHeightUnit() {
        return heightUnit;
    }

    public void setHeightUnit(String heightUnit) {
        this.heightUnit = heightUnit;
    }

    public double getWeightValue() {
        return weightValue;
    }

    public void setWeightValue(double weightValue) {
        this.weightValue = weightValue;
    }

    public String getWeightUnit() {
        return weightUnit;
    }

    public void setWeightUnit(String weightUnit) {
        this.weightUnit = weightUnit;
    }

    public double getVolumeValue() {
        return volumeValue;
    }

    public void setVolumeValue(double volumeValue) {
        this.volumeValue = volumeValue;
    }

    public String getVolumeUnit() {
        return volumeUnit;
    }

    public void setVolumeUnit(String volumeUnit) {
        this.volumeUnit = volumeUnit;
    }

    public String getCurrency() {
        return (currency != null && !currency.trim().isEmpty()) ? currency : "د.م";
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public boolean hasPurchasePrice() {
        return purchasePrice > 0;
    }

    public boolean hasSellingPrice() {
        return sellingPrice > 0;
    }

    public boolean hasProfit() {
        return hasPurchasePrice() && hasSellingPrice();
    }

    /**
     * Calculates net profit in Moroccan Dirham / Rial.
     */
    public double getProfit() {
        if (!hasProfit()) return 0;
        return sellingPrice - purchasePrice;
    }

    /**
     * Calculates profit margin percentage.
     */
    public double getProfitPercentage() {
        if (!hasProfit() || purchasePrice <= 0) return 0;
        return ((sellingPrice - purchasePrice) / purchasePrice) * 100.0;
    }

    /**
     * Formatted currency strings (e.g. "150.00 د.م" or "غير محدد").
     */
    public String getFormattedPurchasePrice() {
        return getFormattedPurchasePrice(getCurrency());
    }

    public String getFormattedPurchasePrice(String currencySymbol) {
        if (!hasPurchasePrice()) {
            return "غير محدد";
        }
        String sym = (currencySymbol != null && !currencySymbol.trim().isEmpty()) ? currencySymbol.trim() : getCurrency();
        return String.format(Locale.US, "%.2f %s", purchasePrice, sym);
    }

    public String getFormattedSellingPrice() {
        return getFormattedSellingPrice(getCurrency());
    }

    public String getFormattedSellingPrice(String currencySymbol) {
        if (!hasSellingPrice()) {
            return "غير محدد";
        }
        String sym = (currencySymbol != null && !currencySymbol.trim().isEmpty()) ? currencySymbol.trim() : getCurrency();
        return String.format(Locale.US, "%.2f %s", sellingPrice, sym);
    }

    public String getFormattedProfit() {
        return getFormattedProfit(getCurrency());
    }

    public String getFormattedProfit(String currencySymbol) {
        if (!hasProfit()) {
            return "غير محدد";
        }
        String sym = (currencySymbol != null && !currencySymbol.trim().isEmpty()) ? currencySymbol.trim() : getCurrency();
        return String.format(Locale.US, "+%.2f %s (%.1f%%)", getProfit(), sym, getProfitPercentage());
    }

    // Measurement format helpers
    public boolean hasLength() {
        return lengthValue > 0;
    }

    public String getFormattedLength() {
        if (lengthValue <= 0) return "";
        String unit = lengthUnit != null ? lengthUnit : "سم";
        return formatMeasurementNumber(lengthValue) + " " + unit;
    }

    public boolean hasWidth() {
        return widthValue > 0;
    }

    public String getFormattedWidth() {
        if (widthValue <= 0) return "";
        String unit = widthUnit != null ? widthUnit : "سم";
        return formatMeasurementNumber(widthValue) + " " + unit;
    }

    public boolean hasHeight() {
        return heightValue > 0;
    }

    public String getFormattedHeight() {
        if (heightValue <= 0) return "";
        String unit = heightUnit != null ? heightUnit : "سم";
        return formatMeasurementNumber(heightValue) + " " + unit;
    }

    public boolean hasWeight() {
        return weightValue > 0;
    }

    public String getFormattedWeight() {
        if (weightValue <= 0) return "";
        String unit = weightUnit != null ? weightUnit : "غ";
        return formatMeasurementNumber(weightValue) + " " + unit;
    }

    public boolean hasVolume() {
        return volumeValue > 0;
    }

    public String getFormattedVolume() {
        if (volumeValue <= 0) return "";
        String unit = volumeUnit != null ? volumeUnit : "مل";
        return formatMeasurementNumber(volumeValue) + " " + unit;
    }

    private String formatMeasurementNumber(double val) {
        if (val == (long) val) {
            return String.format(Locale.US, "%d", (long) val);
        } else {
            return String.format(Locale.US, "%.2f", val);
        }
    }

    // Extended Stitch v7 getters/setters
    public String getBarcode() { return barcode != null ? barcode : ""; }
    public void setBarcode(String barcode) { this.barcode = barcode; }

    public String getSku() { return sku != null ? sku : ""; }
    public void setSku(String sku) { this.sku = sku; }

    public String getBrand() { return brand != null ? brand : ""; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getUnit() { return unit != null ? unit : ""; }
    public void setUnit(String unit) { this.unit = unit; }

    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = Math.max(0, stockQuantity); }

    public int getMinStockAlert() { return minStockAlert; }
    public void setMinStockAlert(int minStockAlert) { this.minStockAlert = Math.max(0, minStockAlert); }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName != null ? supplierName : ""; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public double getWholesalePrice() { return wholesalePrice; }
    public void setWholesalePrice(double wholesalePrice) { this.wholesalePrice = wholesalePrice; }

    public double getInstallmentPrice() { return installmentPrice; }
    public void setInstallmentPrice(double installmentPrice) { this.installmentPrice = installmentPrice; }

    public double getMinSellPrice() { return minSellPrice; }
    public void setMinSellPrice(double minSellPrice) { this.minSellPrice = minSellPrice; }

    public double getTvaRate() { return tvaRate; }
    public void setTvaRate(double tvaRate) { this.tvaRate = tvaRate; }

    public double getDefaultDiscount() { return defaultDiscount; }
    public void setDefaultDiscount(double defaultDiscount) { this.defaultDiscount = defaultDiscount; }

    public String getStorageLocation() { return storageLocation != null ? storageLocation : ""; }
    public void setStorageLocation(String storageLocation) { this.storageLocation = storageLocation; }

    public String getExpiryDate() { return expiryDate != null ? expiryDate : ""; }
    public void setExpiryDate(String expiryDate) { this.expiryDate = expiryDate; }

    public String getLotNumber() { return lotNumber != null ? lotNumber : ""; }
    public void setLotNumber(String lotNumber) { this.lotNumber = lotNumber; }

    public String getOriginCountry() { return originCountry != null ? originCountry : ""; }
    public void setOriginCountry(String originCountry) { this.originCountry = originCountry; }

    public String getMaterial() { return material != null ? material : ""; }
    public void setMaterial(String material) { this.material = material; }

    public boolean isAvailableInPos() { return availableInPos; }
    public void setAvailableInPos(boolean availableInPos) { this.availableInPos = availableInPos; }

    public boolean isReturnable() { return returnable; }
    public void setReturnable(boolean returnable) { this.returnable = returnable; }

    public boolean isExpiryAlertEnabled() { return expiryAlertEnabled; }
    public void setExpiryAlertEnabled(boolean expiryAlertEnabled) { this.expiryAlertEnabled = expiryAlertEnabled; }

    public boolean isOutOfStock() {
        return stockQuantity <= 0;
    }

    public boolean isLowStock() {
        return stockQuantity > 0 && minStockAlert > 0 && stockQuantity <= minStockAlert;
    }

    public String getStockStatus() {
        if (isOutOfStock()) return STOCK_OUT;
        if (isLowStock()) return STOCK_LOW;
        return STOCK_AVAILABLE;
    }
}
