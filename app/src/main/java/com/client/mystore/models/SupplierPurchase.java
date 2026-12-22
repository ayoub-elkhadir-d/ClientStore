package com.client.mystore.models;

import java.util.Locale;

/**
 * Represents a stock purchase batch from a specific supplier for a specific product.
 * Stores a snapshot of the supplier's payment mode and unit cost at purchase time.
 */
public class SupplierPurchase {

    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_PARTIAL = "PARTIAL";
    public static final String STATUS_UNPAID = "UNPAID";

    private long id;
    private long supplierId;
    private String supplierName;
    private long productId;
    private String productName;
    private int suppliedQty;
    private int remainingQty;
    private int soldQty;
    private double unitCost;
    private double totalCost;
    private String paymentModeSnapshot;
    private String paymentTermSnapshot;
    private double amountPaid;
    private double payableGenerated;
    private String paymentStatus;
    private String purchaseDate;
    private long purchaseMillis;
    private String note;
    private long createdAt;

    public SupplierPurchase() {
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getSupplierId() { return supplierId; }
    public void setSupplierId(long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName != null ? supplierName : ""; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public long getProductId() { return productId; }
    public void setProductId(long productId) { this.productId = productId; }

    public String getProductName() { return productName != null ? productName : ""; }
    public void setProductName(String productName) { this.productName = productName; }

    public int getSuppliedQty() { return suppliedQty; }
    public void setSuppliedQty(int suppliedQty) { this.suppliedQty = suppliedQty; }

    public int getRemainingQty() { return remainingQty; }
    public void setRemainingQty(int remainingQty) { this.remainingQty = remainingQty; }

    public int getSoldQty() { return soldQty; }
    public void setSoldQty(int soldQty) { this.soldQty = soldQty; }

    public double getUnitCost() { return unitCost; }
    public void setUnitCost(double unitCost) { this.unitCost = unitCost; }

    public double getTotalCost() { return totalCost; }
    public void setTotalCost(double totalCost) { this.totalCost = totalCost; }

    public String getPaymentModeSnapshot() {
        return Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(paymentModeSnapshot)
                ? Supplier.PAYMENT_MODE_DEFERRED_ON_SALE
                : Supplier.PAYMENT_MODE_IMMEDIATE;
    }

    public void setPaymentModeSnapshot(String paymentModeSnapshot) {
        this.paymentModeSnapshot = paymentModeSnapshot;
    }

    public boolean isDeferredOnSale() {
        return Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(getPaymentModeSnapshot());
    }

    public String getPaymentTermSnapshot() {
        return paymentTermSnapshot != null ? paymentTermSnapshot : "";
    }

    public void setPaymentTermSnapshot(String paymentTermSnapshot) {
        this.paymentTermSnapshot = paymentTermSnapshot;
    }

    public double getAmountPaid() { return amountPaid; }
    public void setAmountPaid(double amountPaid) { this.amountPaid = amountPaid; }

    public double getPayableGenerated() { return payableGenerated; }
    public void setPayableGenerated(double payableGenerated) { this.payableGenerated = payableGenerated; }

    public double getRemainingPayable() {
        return Math.max(0.0, payableGenerated - amountPaid);
    }

    public String getPaymentStatus() {
        return paymentStatus != null ? paymentStatus : STATUS_UNPAID;
    }

    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    public String getPurchaseDate() { return purchaseDate != null ? purchaseDate : ""; }
    public void setPurchaseDate(String purchaseDate) { this.purchaseDate = purchaseDate; }

    public long getPurchaseMillis() { return purchaseMillis; }
    public void setPurchaseMillis(long purchaseMillis) { this.purchaseMillis = purchaseMillis; }

    public String getNote() { return note != null ? note : ""; }
    public void setNote(String note) { this.note = note; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public String getFormattedAmount(double val, String currency) {
        String c = (currency == null || currency.trim().isEmpty()) ? "د.م" : currency.trim();
        if (Math.abs(val - Math.round(val)) < 0.005) {
            return String.format(Locale.US, "%,d %s", Math.round(val), c);
        }
        return String.format(Locale.US, "%,.2f %s", val, c);
    }
}
