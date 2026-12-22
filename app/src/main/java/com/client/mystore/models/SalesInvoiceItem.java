package com.client.mystore.models;

/**
 * Single line item inside a {@link SalesInvoice}.
 */
public class SalesInvoiceItem {

    private long id;
    private long salesInvoiceId;
    private Long productId; // Nullable for quick ad-hoc items
    private String productNameSnapshot;
    private double unitPriceStandard;
    private double unitPriceApplied;
    private double unitCostSnapshot;
    private int quantity;
    private int requestedQty;
    private double lineTotal;
    private boolean discountEligible = true;

    public SalesInvoiceItem() {
    }

    public SalesInvoiceItem(Long productId, String productNameSnapshot, double unitPriceStandard,
                            double unitPriceApplied, double unitCostSnapshot, int quantity) {
        this.productId = productId;
        this.productNameSnapshot = productNameSnapshot;
        this.unitPriceStandard = unitPriceStandard;
        this.unitPriceApplied = unitPriceApplied;
        this.unitCostSnapshot = unitCostSnapshot;
        this.quantity = Math.max(1, quantity);
        this.lineTotal = this.unitPriceApplied * this.quantity;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getSalesInvoiceId() {
        return salesInvoiceId;
    }

    public void setSalesInvoiceId(long salesInvoiceId) {
        this.salesInvoiceId = salesInvoiceId;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getProductNameSnapshot() {
        return productNameSnapshot != null ? productNameSnapshot : "";
    }

    public void setProductNameSnapshot(String productNameSnapshot) {
        this.productNameSnapshot = productNameSnapshot;
    }

    public double getUnitPriceStandard() {
        return unitPriceStandard;
    }

    public void setUnitPriceStandard(double unitPriceStandard) {
        this.unitPriceStandard = unitPriceStandard;
    }

    public double getUnitPriceApplied() {
        return unitPriceApplied;
    }

    public void setUnitPriceApplied(double unitPriceApplied) {
        this.unitPriceApplied = unitPriceApplied;
        this.lineTotal = this.unitPriceApplied * this.quantity;
    }

    public double getUnitCostSnapshot() {
        return unitCostSnapshot;
    }

    public void setUnitCostSnapshot(double unitCostSnapshot) {
        this.unitCostSnapshot = unitCostSnapshot;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = Math.max(1, quantity);
        this.lineTotal = this.unitPriceApplied * this.quantity;
    }

    public double getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(double lineTotal) {
        this.lineTotal = lineTotal;
    }

    public boolean isDiscountEligible() {
        return discountEligible;
    }

    public void setDiscountEligible(boolean discountEligible) {
        this.discountEligible = discountEligible;
    }

    public int getRequestedQty() {
        return requestedQty;
    }

    public void setRequestedQty(int requestedQty) {
        this.requestedQty = Math.max(0, requestedQty);
    }

    public int getRemainingQty() {
        return requestedQty > quantity ? (requestedQty - quantity) : 0;
    }
}
