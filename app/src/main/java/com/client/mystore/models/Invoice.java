package com.client.mystore.models;

import java.io.Serializable;
import java.util.Locale;

/**
 * Model representing a dedicated purchase receipt / store invoice.
 * Completely independent of Credit / Debt records.
 */
public class Invoice implements Serializable {

    private long id;
    private String supplierName;
    private String title;
    private double amount;
    private String currency = "درهم";
    private String invoiceDate;
    private long invoiceDateMillis;
    private String imagePath;
    private String notes;
    private String categoryName;
    private boolean isFavorite = false;
    private long createdAt;

    public Invoice() {
    }

    public Invoice(long id, String supplierName, String title, double amount, String currency,
                   String invoiceDate, long invoiceDateMillis, String imagePath, String notes,
                   String categoryName, boolean isFavorite, long createdAt) {
        this.id = id;
        this.supplierName = supplierName;
        this.title = title;
        this.amount = amount;
        this.currency = (currency != null && !currency.trim().isEmpty()) ? currency : "درهم";
        this.invoiceDate = invoiceDate;
        this.invoiceDateMillis = invoiceDateMillis;
        this.imagePath = imagePath;
        this.notes = notes;
        this.categoryName = categoryName;
        this.isFavorite = isFavorite;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getSupplierName() {
        return supplierName != null ? supplierName : "";
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public String getTitle() {
        return title != null ? title : "";
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return (currency != null && !currency.trim().isEmpty()) ? currency : "درهم";
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getInvoiceDate() {
        return invoiceDate != null ? invoiceDate : "";
    }

    public void setInvoiceDate(String invoiceDate) {
        this.invoiceDate = invoiceDate;
    }

    public long getInvoiceDateMillis() {
        return invoiceDateMillis;
    }

    public void setInvoiceDateMillis(long invoiceDateMillis) {
        this.invoiceDateMillis = invoiceDateMillis;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public boolean hasImage() {
        return imagePath != null && !imagePath.trim().isEmpty();
    }

    public String getNotes() {
        return notes != null ? notes : "";
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getCategoryName() {
        return categoryName != null ? categoryName : "";
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public boolean hasCategory() {
        return categoryName != null && !categoryName.trim().isEmpty();
    }

    public boolean isFavorite() {
        return isFavorite;
    }

    public void setFavorite(boolean favorite) {
        isFavorite = favorite;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public boolean hasAmount() {
        return amount > 0;
    }

    public String getFormattedAmount() {
        if (!hasAmount()) {
            return "غير محدد";
        }
        return String.format(Locale.getDefault(), "%.2f %s", amount, getCurrency());
    }
}
