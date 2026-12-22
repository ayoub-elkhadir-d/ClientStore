package com.client.mystore.models;

/**
 * Line item inside a Tax Invoice (Facture avec TVA).
 * Supports inventory products (productId > 0) and custom services/lines (productId <= 0).
 */
public class TaxInvoiceItem {

    public static final String DISCOUNT_FIXED = "FIXED";
    public static final String DISCOUNT_PERCENT = "PERCENT";

    private long id;
    private long taxInvoiceId;
    private long productId;
    private String designation;
    private double quantity = 1.0;
    private String unit = "وحدة";
    private double unitPrice;
    private String discountType = DISCOUNT_FIXED;
    private double discountValue;
    private double vatRate = 20.0;
    private boolean exempt = false;

    // Computed amounts (populated by TaxInvoiceCalculator)
    private double lineHt;
    private double lineDiscount;
    private double lineNetHt;
    private double lineTva;
    private double lineTtc;

    public TaxInvoiceItem() {
    }

    public TaxInvoiceItem(long productId, String designation, double quantity, String unit,
                          double unitPrice, double vatRate, boolean exempt) {
        this.productId = productId;
        this.designation = designation;
        this.quantity = quantity;
        this.unit = unit != null && !unit.trim().isEmpty() ? unit.trim() : "وحدة";
        this.unitPrice = unitPrice;
        this.vatRate = vatRate;
        this.exempt = exempt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getTaxInvoiceId() {
        return taxInvoiceId;
    }

    public void setTaxInvoiceId(long taxInvoiceId) {
        this.taxInvoiceId = taxInvoiceId;
    }

    public long getProductId() {
        return productId;
    }

    public void setProductId(long productId) {
        this.productId = productId;
    }

    public String getDesignation() {
        return designation != null ? designation : "";
    }

    public void setDesignation(String designation) {
        this.designation = designation;
    }

    public double getQuantity() {
        return quantity;
    }

    public void setQuantity(double quantity) {
        this.quantity = Math.max(0.0, quantity);
    }

    public String getUnit() {
        return unit != null && !unit.trim().isEmpty() ? unit : "وحدة";
    }

    public void setUnit(String unit) {
        this.unit = (unit != null && !unit.trim().isEmpty()) ? unit.trim() : "وحدة";
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(double unitPrice) {
        this.unitPrice = Math.max(0.0, unitPrice);
    }

    public String getDiscountType() {
        return DISCOUNT_PERCENT.equals(discountType) ? DISCOUNT_PERCENT : DISCOUNT_FIXED;
    }

    public void setDiscountType(String discountType) {
        this.discountType = DISCOUNT_PERCENT.equals(discountType) ? DISCOUNT_PERCENT : DISCOUNT_FIXED;
    }

    public double getDiscountValue() {
        return discountValue;
    }

    public void setDiscountValue(double discountValue) {
        this.discountValue = Math.max(0.0, discountValue);
    }

    public double getVatRate() {
        return exempt ? 0.0 : vatRate;
    }

    public void setVatRate(double vatRate) {
        this.vatRate = Math.max(0.0, Math.min(100.0, vatRate));
    }

    public boolean isExempt() {
        return exempt;
    }

    public void setExempt(boolean exempt) {
        this.exempt = exempt;
    }

    public double getLineHt() {
        return lineHt;
    }

    public void setLineHt(double lineHt) {
        this.lineHt = lineHt;
    }

    public double getLineDiscount() {
        return lineDiscount;
    }

    public void setLineDiscount(double lineDiscount) {
        this.lineDiscount = lineDiscount;
    }

    public double getLineNetHt() {
        return lineNetHt;
    }

    public void setLineNetHt(double lineNetHt) {
        this.lineNetHt = lineNetHt;
    }

    public double getLineTva() {
        return lineTva;
    }

    public void setLineTva(double lineTva) {
        this.lineTva = lineTva;
    }

    public double getLineTtc() {
        return lineTtc;
    }

    public void setLineTtc(double lineTtc) {
        this.lineTtc = lineTtc;
    }
}
