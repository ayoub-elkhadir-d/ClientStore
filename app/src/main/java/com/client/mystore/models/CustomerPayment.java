package com.client.mystore.models;

/**
 * Persisted customer payment record, linked to a TaxCustomer and optionally
 * to a TaxInvoice and/or SalesInvoice receipt.
 */
public class CustomerPayment {
    private long id;
    private long customerId;
    private long taxInvoiceId;
    private long salesInvoiceId;
    private String receiptNumber;
    private double amount;
    private String paymentMethod;
    private String paymentDate;
    private String notes;
    private String idempotencyKey;
    private long createdAtMillis;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(long customerId) {
        this.customerId = customerId;
    }

    public long getTaxInvoiceId() {
        return taxInvoiceId;
    }

    public void setTaxInvoiceId(long taxInvoiceId) {
        this.taxInvoiceId = taxInvoiceId;
    }

    public long getSalesInvoiceId() {
        return salesInvoiceId;
    }

    public void setSalesInvoiceId(long salesInvoiceId) {
        this.salesInvoiceId = salesInvoiceId;
    }

    public String getReceiptNumber() {
        return receiptNumber != null ? receiptNumber : "";
    }

    public void setReceiptNumber(String receiptNumber) {
        this.receiptNumber = receiptNumber;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public String getPaymentMethod() {
        return paymentMethod != null ? paymentMethod : "";
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentDate() {
        return paymentDate != null ? paymentDate : "";
    }

    public void setPaymentDate(String paymentDate) {
        this.paymentDate = paymentDate;
    }

    public String getNotes() {
        return notes != null ? notes : "";
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getIdempotencyKey() {
        return idempotencyKey != null ? idempotencyKey : "";
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public void setCreatedAtMillis(long createdAtMillis) {
        this.createdAtMillis = createdAtMillis;
    }
}
