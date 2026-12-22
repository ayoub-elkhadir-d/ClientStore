package com.client.mystore.models;

import java.util.Locale;

/**
 * Represents a supplier in the directory along with computed balance KPIs.
 */
public class Supplier {

    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_PARTIAL = "PARTIAL";
    public static final String STATUS_UNPAID = "UNPAID";

    public static final String PAYMENT_MODE_IMMEDIATE = "IMMEDIATE";
    public static final String PAYMENT_MODE_DEFERRED_ON_SALE = "DEFERRED_ON_SALE";

    private long id;
    private String fullName;
    private String phone;
    private String companyName;
    private String address;
    private String extraContact;
    private String paymentTerm;
    private String paymentMode = PAYMENT_MODE_IMMEDIATE;
    private boolean isActive = true;
    private String notes;
    private long createdAt;

    // Aggregated / derived values (populated by queries)
    private double totalGoodsReceived;
    private double totalPaid;
    private int linkedProductsCount;
    private int totalSuppliedQty;
    private int totalSoldQty;
    private int totalUnsoldQty;
    private double totalPurchaseValue;
    private double totalPayable;

    public Supplier() {
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName != null ? fullName : "";
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone != null ? phone : "";
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getCompanyName() {
        return companyName != null ? companyName : "";
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getAddress() {
        return address != null ? address : "";
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getExtraContact() {
        return extraContact != null ? extraContact : "";
    }

    public void setExtraContact(String extraContact) {
        this.extraContact = extraContact;
    }

    public String getPaymentTerm() {
        if (paymentTerm != null && !paymentTerm.trim().isEmpty()) {
            return paymentTerm;
        }
        return isDeferredOnSale() ? "دفع بعد البيع" : "دفع فوري";
    }

    public void setPaymentTerm(String paymentTerm) {
        this.paymentTerm = paymentTerm;
    }

    public String getPaymentMode() {
        return PAYMENT_MODE_DEFERRED_ON_SALE.equals(paymentMode)
                ? PAYMENT_MODE_DEFERRED_ON_SALE
                : PAYMENT_MODE_IMMEDIATE;
    }

    public void setPaymentMode(String paymentMode) {
        this.paymentMode = PAYMENT_MODE_DEFERRED_ON_SALE.equals(paymentMode)
                ? PAYMENT_MODE_DEFERRED_ON_SALE
                : PAYMENT_MODE_IMMEDIATE;
    }

    public boolean isDeferredOnSale() {
        return PAYMENT_MODE_DEFERRED_ON_SALE.equals(getPaymentMode());
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    public String getNotes() {
        return notes != null ? notes : "";
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public double getTotalGoodsReceived() {
        return totalGoodsReceived;
    }

    public void setTotalGoodsReceived(double totalGoodsReceived) {
        this.totalGoodsReceived = totalGoodsReceived;
    }

    public double getTotalPaid() {
        return totalPaid;
    }

    public void setTotalPaid(double totalPaid) {
        this.totalPaid = totalPaid;
    }

    public int getLinkedProductsCount() {
        return linkedProductsCount;
    }

    public void setLinkedProductsCount(int linkedProductsCount) {
        this.linkedProductsCount = linkedProductsCount;
    }

    public int getTotalSuppliedQty() {
        return totalSuppliedQty;
    }

    public void setTotalSuppliedQty(int totalSuppliedQty) {
        this.totalSuppliedQty = totalSuppliedQty;
    }

    public int getTotalSoldQty() {
        return totalSoldQty;
    }

    public void setTotalSoldQty(int totalSoldQty) {
        this.totalSoldQty = totalSoldQty;
    }

    public int getTotalUnsoldQty() {
        return totalUnsoldQty;
    }

    public void setTotalUnsoldQty(int totalUnsoldQty) {
        this.totalUnsoldQty = totalUnsoldQty;
    }

    public double getTotalPurchaseValue() {
        return totalPurchaseValue > 0 ? totalPurchaseValue : totalGoodsReceived;
    }

    public void setTotalPurchaseValue(double totalPurchaseValue) {
        this.totalPurchaseValue = totalPurchaseValue;
    }

    public double getTotalPayable() {
        return totalPayable;
    }

    public void setTotalPayable(double totalPayable) {
        this.totalPayable = totalPayable;
    }

    public double getOutstandingBalance() {
        double basis = (totalPurchaseValue > 0 || totalSuppliedQty > 0)
                ? totalPayable
                : totalGoodsReceived;
        return Math.max(0.0, basis - totalPaid);
    }

    public String getPaymentStatus() {
        double balance = getOutstandingBalance();
        if (balance <= 0.001) {
            return STATUS_PAID;
        } else if (totalPaid > 0.001) {
            return STATUS_PARTIAL;
        } else {
            return STATUS_UNPAID;
        }
    }

    public String getAvatarInitial() {
        String source = getFullName().trim();
        if (source.isEmpty()) source = getCompanyName().trim();
        return source.isEmpty() ? "م" : source.substring(0, 1);
    }

    public String getFormattedOutstanding(String currency) {
        double val = getOutstandingBalance();
        String c = (currency == null || currency.trim().isEmpty()) ? "د.م" : currency.trim();
        if (val == (long) val) {
            return String.format(Locale.US, "%,d %s", (long) val, c);
        }
        return String.format(Locale.US, "%,.2f %s", val, c);
    }
}
