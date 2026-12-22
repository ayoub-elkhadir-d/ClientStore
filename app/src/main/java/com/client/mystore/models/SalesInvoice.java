package com.client.mystore.models;

import java.util.ArrayList;
import java.util.List;

/**
 * Line-item sales invoice (distinct from photo-based purchase receipts in {@link Invoice}).
 */
public class SalesInvoice {

    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_PARTIAL = "PARTIAL";
    public static final String STATUS_UNPAID = "UNPAID";

    public static final String MODE_STANDARD = "STANDARD";
    public static final String MODE_RETAIL = "RETAIL";
    public static final String MODE_WHOLESALE = "WHOLESALE";

    public static final String DISCOUNT_FIXED = "FIXED";
    public static final String DISCOUNT_PERCENT = "PERCENT";

    public static final String SCOPE_ALL = "ALL";
    public static final String SCOPE_SELECTED = "SELECTED";

    public static final String DOC_TYPE_BON_COMMANDE = "BON_COMMANDE";
    public static final String DOC_TYPE_DELIVERY_NOTE = "BON_LIVRAISON";
    public static final String DOC_TYPE_PAYMENT_RECEIPT = "PAYMENT_RECEIPT";

    private long id;
    private String invoiceNumber;
    private long customerId;
    private long linkedTaxInvoiceId;
    private String customerName;
    private String customerPhone;
    private String customerCode;
    private String customerIce;
    private String customerAddress;
    private String status = STATUS_PAID;
    private String paymentMethod = "نقداً";
    private String pricingMode = MODE_STANDARD;
    private double subtotalOriginal;
    private String discountType = DISCOUNT_FIXED;
    private double discountValue;
    private double discountAmount;
    private String discountScope = SCOPE_ALL;
    private double taxRate;
    private double taxAmount;
    private double totalNet;
    private double amountPaid;
    private double remainingAmount;
    private String idempotencyKey;
    private long createdAtMillis;
    private String createdAtLabel;
    private String notes;
    private String docType = DOC_TYPE_DELIVERY_NOTE;
    private String deliveryDate;
    private String relatedInvoiceRef;
    private String deliveryLocation;
    private String receiverName;
    private boolean receiverConfirmed;
    private int itemCount;
    private int totalUnits;

    private List<SalesInvoiceItem> items = new ArrayList<>();

    public SalesInvoice() {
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

    public long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(long customerId) {
        this.customerId = customerId;
    }

    public long getLinkedTaxInvoiceId() {
        return linkedTaxInvoiceId;
    }

    public void setLinkedTaxInvoiceId(long linkedTaxInvoiceId) {
        this.linkedTaxInvoiceId = linkedTaxInvoiceId;
    }

    public void setRemainingAmount(double remainingAmount) {
        this.remainingAmount = remainingAmount;
    }

    public String getIdempotencyKey() {
        return idempotencyKey != null ? idempotencyKey : "";
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getCustomerName() {
        return customerName != null && !customerName.trim().isEmpty() ? customerName : "زبون نقدي";
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerPhone() {
        return customerPhone != null ? customerPhone : "";
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public String getCustomerCode() {
        return customerCode != null ? customerCode : "";
    }

    public void setCustomerCode(String customerCode) {
        this.customerCode = customerCode;
    }

    public String getCustomerIce() {
        return customerIce != null ? customerIce : "";
    }

    public void setCustomerIce(String customerIce) {
        this.customerIce = customerIce;
    }

    public String getCustomerAddress() {
        return customerAddress != null ? customerAddress : "";
    }

    public void setCustomerAddress(String customerAddress) {
        this.customerAddress = customerAddress;
    }

    public String getStatus() {
        return status != null ? status : STATUS_PAID;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPaymentMethod() {
        return paymentMethod != null ? paymentMethod : "نقداً";
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPricingMode() {
        return pricingMode != null ? pricingMode : MODE_STANDARD;
    }

    public void setPricingMode(String pricingMode) {
        this.pricingMode = pricingMode;
    }

    public double getSubtotalOriginal() {
        return subtotalOriginal;
    }

    public void setSubtotalOriginal(double subtotalOriginal) {
        this.subtotalOriginal = subtotalOriginal;
    }

    public String getDiscountType() {
        return discountType != null ? discountType : DISCOUNT_FIXED;
    }

    public void setDiscountType(String discountType) {
        this.discountType = discountType;
    }

    public double getDiscountValue() {
        return discountValue;
    }

    public void setDiscountValue(double discountValue) {
        this.discountValue = discountValue;
    }

    public double getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(double discountAmount) {
        this.discountAmount = discountAmount;
    }

    public String getDiscountScope() {
        return discountScope != null ? discountScope : SCOPE_ALL;
    }

    public void setDiscountScope(String discountScope) {
        this.discountScope = discountScope;
    }

    public double getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(double taxRate) {
        this.taxRate = taxRate;
    }

    public double getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(double taxAmount) {
        this.taxAmount = taxAmount;
    }

    public double getTotalNet() {
        return totalNet;
    }

    public void setTotalNet(double totalNet) {
        this.totalNet = totalNet;
    }

    public double getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(double amountPaid) {
        this.amountPaid = amountPaid;
    }

    public double getRemainingAmount() {
        return remainingAmount > 0 ? remainingAmount : Math.max(0.0, totalNet - amountPaid);
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public void setCreatedAtMillis(long createdAtMillis) {
        this.createdAtMillis = createdAtMillis;
    }

    public String getCreatedAtLabel() {
        return createdAtLabel != null ? createdAtLabel : "";
    }

    public void setCreatedAtLabel(String createdAtLabel) {
        this.createdAtLabel = createdAtLabel;
    }

    public String getNotes() {
        return notes != null ? notes : "";
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public int getItemCount() {
        return items.isEmpty() ? itemCount : items.size();
    }

    public void setItemCount(int itemCount) {
        this.itemCount = itemCount;
    }

    public int getTotalUnits() {
        if (items.isEmpty()) return totalUnits;
        int sum = 0;
        for (SalesInvoiceItem item : items) {
            sum += item.getQuantity();
        }
        return sum;
    }

    public void setTotalUnits(int totalUnits) {
        this.totalUnits = totalUnits;
    }

    public List<SalesInvoiceItem> getItems() {
        return items;
    }

    public void setItems(List<SalesInvoiceItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    /**
     * Pure calculation helper mirroring the Stitch S-10 pricing & discount rules.
     */
    public static double applyPricingMode(double standardPrice, String pricingMode) {
        if (MODE_RETAIL.equals(pricingMode)) {
            return Math.round(standardPrice * 0.95);
        } else if (MODE_WHOLESALE.equals(pricingMode)) {
            return Math.round(standardPrice * 0.85);
        }
        return standardPrice;
    }

    /**
     * Pure discount calculator shared by UI and tests.
     */
    public static double computeDiscountAmount(double targetedSubtotal, String discountType, double discountValue) {
        if (targetedSubtotal <= 0 || discountValue <= 0) return 0.0;
        double raw;
        if (DISCOUNT_PERCENT.equals(discountType)) {
            double clampedPct = Math.min(100.0, discountValue);
            raw = targetedSubtotal * (clampedPct / 100.0);
        } else {
            raw = discountValue;
        }
        return Math.min(targetedSubtotal, raw);
    }

    public static class Totals {
        public final double subtotalOriginal;
        public final double discountAmount;
        public final double taxAmount;
        public final double totalNet;
        public final int totalUnits;

        public Totals(double subtotalOriginal, double discountAmount, double taxAmount, double totalNet, int totalUnits) {
            this.subtotalOriginal = subtotalOriginal;
            this.discountAmount = discountAmount;
            this.taxAmount = taxAmount;
            this.totalNet = totalNet;
            this.totalUnits = totalUnits;
        }
    }

    public String getDocType() {
        return docType != null && !docType.isEmpty() ? docType : DOC_TYPE_BON_COMMANDE;
    }

    public void setDocType(String docType) {
        this.docType = docType;
    }

    public String getDeliveryDate() {
        return deliveryDate != null ? deliveryDate : "";
    }

    public void setDeliveryDate(String deliveryDate) {
        this.deliveryDate = deliveryDate;
    }

    public String getRelatedInvoiceRef() {
        return relatedInvoiceRef != null ? relatedInvoiceRef : "";
    }

    public void setRelatedInvoiceRef(String relatedInvoiceRef) {
        this.relatedInvoiceRef = relatedInvoiceRef;
    }

    public String getDeliveryLocation() {
        return deliveryLocation != null ? deliveryLocation : "";
    }

    public void setDeliveryLocation(String deliveryLocation) {
        this.deliveryLocation = deliveryLocation;
    }

    public String getReceiverName() {
        return receiverName != null ? receiverName : "";
    }

    public void setReceiverName(String receiverName) {
        this.receiverName = receiverName;
    }

    public boolean isReceiverConfirmed() {
        return receiverConfirmed;
    }

    public void setReceiverConfirmed(boolean receiverConfirmed) {
        this.receiverConfirmed = receiverConfirmed;
    }

    /**
     * Pure calculation engine computing subtotal, scoped discount, tax, and net total.
     */
    public static Totals computeTotals(List<SalesInvoiceItem> items, String pricingMode,
                                      String discountType, double discountValue,
                                      String discountScope, double taxRate) {
        double subtotal = 0.0;
        double eligibleSubtotal = 0.0;
        int units = 0;
        if (items != null) {
            for (SalesInvoiceItem item : items) {
                double applied = applyPricingMode(item.getUnitPriceStandard(), pricingMode);
                item.setUnitPriceApplied(applied);
                double line = item.getLineTotal();
                subtotal += line;
                units += item.getQuantity();
                if (!SCOPE_SELECTED.equals(discountScope) || item.isDiscountEligible()) {
                    eligibleSubtotal += line;
                }
            }
        }
        double discount = computeDiscountAmount(eligibleSubtotal, discountType, discountValue);
        double taxable = Math.max(0.0, subtotal - discount);
        double tax = taxable * (Math.max(0.0, taxRate) / 100.0);
        double net = taxable + tax;
        return new Totals(subtotal, discount, tax, net, units);
    }
}
