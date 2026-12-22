package com.client.mystore.models;

/**
 * Aggregated supplier-product summary displayed on ProductDetailsActivity
 * when a product is supplied by one or more suppliers.
 */
public class ProductSupplierSummary {

    private long supplierId;
    private String supplierName;
    private String supplierPhone;
    private String paymentMode;
    private int totalSuppliedQty;
    private int totalSoldQty;
    private int totalRemainingQty;
    private double latestUnitCost;
    private double totalPayable;
    private double totalPaid;

    public long getSupplierId() { return supplierId; }
    public void setSupplierId(long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName != null ? supplierName : ""; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getSupplierPhone() { return supplierPhone != null ? supplierPhone : ""; }
    public void setSupplierPhone(String supplierPhone) { this.supplierPhone = supplierPhone; }

    public String getPaymentMode() {
        return Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(paymentMode)
                ? Supplier.PAYMENT_MODE_DEFERRED_ON_SALE
                : Supplier.PAYMENT_MODE_IMMEDIATE;
    }

    public void setPaymentMode(String paymentMode) { this.paymentMode = paymentMode; }

    public boolean isDeferredOnSale() {
        return Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(getPaymentMode());
    }

    public int getTotalSuppliedQty() { return totalSuppliedQty; }
    public void setTotalSuppliedQty(int totalSuppliedQty) { this.totalSuppliedQty = totalSuppliedQty; }

    public int getTotalSoldQty() { return totalSoldQty; }
    public void setTotalSoldQty(int totalSoldQty) { this.totalSoldQty = totalSoldQty; }

    public int getTotalRemainingQty() { return totalRemainingQty; }
    public void setTotalRemainingQty(int totalRemainingQty) { this.totalRemainingQty = totalRemainingQty; }

    public double getLatestUnitCost() { return latestUnitCost; }
    public void setLatestUnitCost(double latestUnitCost) { this.latestUnitCost = latestUnitCost; }

    public double getTotalPayable() { return totalPayable; }
    public void setTotalPayable(double totalPayable) { this.totalPayable = totalPayable; }

    public double getTotalPaid() { return totalPaid; }
    public void setTotalPaid(double totalPaid) { this.totalPaid = totalPaid; }
}
