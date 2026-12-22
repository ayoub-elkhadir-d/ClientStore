package com.client.mystore.models;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete Tax Invoice (Facture avec TVA) model, separate from Bon de livraison ({@link SalesInvoice}).
 */
public class TaxInvoice {

    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_PARTIAL = "PARTIAL";
    public static final String STATUS_UNPAID = "UNPAID";

    public static final String DISCOUNT_FIXED = "FIXED";
    public static final String DISCOUNT_PERCENT = "PERCENT";

    private long id;
    private String invoiceNumber;
    private String invoiceDate;
    private long invoiceDateMillis;
    private String paymentMethod = "Virement";
    private String orderReference;
    private String deliveryDate;

    private String paymentStatus = STATUS_PAID;
    private double amountPaid;
    private double remainingAmount;
    private String paymentDate;
    private String dueDate;
    private String paymentReference;
    private boolean includeBankOnTransfer = true;

    private long customerId;
    private String customerName;
    private String customerIce;
    private String customerIf;
    private String customerCode;
    private String customerAddress;
    private String customerPhone;
    private String customerEmail;

    private String discountType = DISCOUNT_FIXED;
    private double discountValue;
    private double totalHt;
    private double totalDiscount;
    private double taxableBase;
    private double totalTva;
    private double totalTtc;

    private String storeSnapshotJson;
    private String storeVisibilityJson;
    private String templateJsonSnapshot;
    private String notes;
    private long createdAtMillis;

    private List<TaxInvoiceItem> items = new ArrayList<>();
    private Map<Double, Double> vatBreakdown = new LinkedHashMap<>();

    public TaxInvoice() {
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getInvoiceNumber() {
        return invoiceNumber != null ? invoiceNumber : "";
    }

    public void setInvoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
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

    public String getPaymentMethod() {
        return paymentMethod != null ? paymentMethod : "Virement";
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getOrderReference() {
        return orderReference != null ? orderReference : "";
    }

    public void setOrderReference(String orderReference) {
        this.orderReference = orderReference;
    }

    public String getDeliveryDate() {
        return deliveryDate != null ? deliveryDate : "";
    }

    public void setDeliveryDate(String deliveryDate) {
        this.deliveryDate = deliveryDate;
    }

    public String getPaymentStatus() {
        return paymentStatus != null ? paymentStatus : STATUS_PAID;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public double getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(double amountPaid) {
        this.amountPaid = Math.max(0.0, amountPaid);
    }

    public double getRemainingAmount() {
        return remainingAmount;
    }

    public void setRemainingAmount(double remainingAmount) {
        this.remainingAmount = Math.max(0.0, remainingAmount);
    }

    public String getPaymentDate() {
        return paymentDate != null ? paymentDate : "";
    }

    public void setPaymentDate(String paymentDate) {
        this.paymentDate = paymentDate;
    }

    public String getDueDate() {
        return dueDate != null ? dueDate : "";
    }

    public void setDueDate(String dueDate) {
        this.dueDate = dueDate;
    }

    public String getPaymentReference() {
        return paymentReference != null ? paymentReference : "";
    }

    public void setPaymentReference(String paymentReference) {
        this.paymentReference = paymentReference;
    }

    public boolean isIncludeBankOnTransfer() {
        return includeBankOnTransfer;
    }

    public void setIncludeBankOnTransfer(boolean includeBankOnTransfer) {
        this.includeBankOnTransfer = includeBankOnTransfer;
    }

    public long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(long customerId) {
        this.customerId = customerId;
    }

    public String getCustomerName() {
        return customerName != null ? customerName : "";
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerIce() {
        return customerIce != null ? customerIce : "";
    }

    public void setCustomerIce(String customerIce) {
        this.customerIce = customerIce;
    }

    public String getCustomerIf() {
        return customerIf != null ? customerIf : "";
    }

    public void setCustomerIf(String customerIf) {
        this.customerIf = customerIf;
    }

    public String getCustomerCode() {
        return customerCode != null ? customerCode : "";
    }

    public void setCustomerCode(String customerCode) {
        this.customerCode = customerCode;
    }

    public String getCustomerAddress() {
        return customerAddress != null ? customerAddress : "";
    }

    public void setCustomerAddress(String customerAddress) {
        this.customerAddress = customerAddress;
    }

    public String getCustomerPhone() {
        return customerPhone != null ? customerPhone : "";
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public String getCustomerEmail() {
        return customerEmail != null ? customerEmail : "";
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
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

    public double getTotalHt() {
        return totalHt;
    }

    public void setTotalHt(double totalHt) {
        this.totalHt = totalHt;
    }

    public double getTotalDiscount() {
        return totalDiscount;
    }

    public void setTotalDiscount(double totalDiscount) {
        this.totalDiscount = totalDiscount;
    }

    public double getTaxableBase() {
        return taxableBase;
    }

    public void setTaxableBase(double taxableBase) {
        this.taxableBase = taxableBase;
    }

    public double getTotalTva() {
        return totalTva;
    }

    public void setTotalTva(double totalTva) {
        this.totalTva = totalTva;
    }

    public double getTotalTtc() {
        return totalTtc;
    }

    public void setTotalTtc(double totalTtc) {
        this.totalTtc = totalTtc;
    }

    public String getStoreSnapshotJson() {
        return storeSnapshotJson != null ? storeSnapshotJson : "{}";
    }

    public void setStoreSnapshotJson(String storeSnapshotJson) {
        this.storeSnapshotJson = storeSnapshotJson;
    }

    public String getStoreVisibilityJson() {
        return storeVisibilityJson != null ? storeVisibilityJson : "{}";
    }

    public void setStoreVisibilityJson(String storeVisibilityJson) {
        this.storeVisibilityJson = storeVisibilityJson;
    }

    public String getTemplateJsonSnapshot() {
        return templateJsonSnapshot != null ? templateJsonSnapshot : "";
    }

    public void setTemplateJsonSnapshot(String templateJsonSnapshot) {
        this.templateJsonSnapshot = templateJsonSnapshot;
    }

    public String getNotes() {
        return notes != null ? notes : "";
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public void setCreatedAtMillis(long createdAtMillis) {
        this.createdAtMillis = createdAtMillis;
    }

    public List<TaxInvoiceItem> getItems() {
        return items;
    }

    public void setItems(List<TaxInvoiceItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public Map<Double, Double> getVatBreakdown() {
        return vatBreakdown;
    }

    public void setVatBreakdown(Map<Double, Double> vatBreakdown) {
        this.vatBreakdown = vatBreakdown != null ? vatBreakdown : new LinkedHashMap<>();
    }
}
