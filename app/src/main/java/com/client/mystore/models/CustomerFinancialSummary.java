package com.client.mystore.models;

import java.util.ArrayList;
import java.util.List;

/**
 * Aggregated financial summary and document/payment history for a single customer.
 */
public class CustomerFinancialSummary {
    private TaxCustomer customer;
    private double totalInvoiced;
    private double totalPaid;
    private double outstandingBalance;
    private int invoiceCount;
    private int receiptCount;
    private List<TaxInvoice> taxInvoices = new ArrayList<>();
    private List<SalesInvoice> salesReceipts = new ArrayList<>();
    private List<CustomerPayment> payments = new ArrayList<>();

    public TaxCustomer getCustomer() {
        return customer;
    }

    public void setCustomer(TaxCustomer customer) {
        this.customer = customer;
    }

    public double getTotalInvoiced() {
        return totalInvoiced;
    }

    public void setTotalInvoiced(double totalInvoiced) {
        this.totalInvoiced = totalInvoiced;
    }

    public double getTotalPaid() {
        return totalPaid;
    }

    public void setTotalPaid(double totalPaid) {
        this.totalPaid = totalPaid;
    }

    public double getOutstandingBalance() {
        return outstandingBalance;
    }

    public void setOutstandingBalance(double outstandingBalance) {
        this.outstandingBalance = outstandingBalance;
    }

    public int getInvoiceCount() {
        return invoiceCount;
    }

    public void setInvoiceCount(int invoiceCount) {
        this.invoiceCount = invoiceCount;
    }

    public int getReceiptCount() {
        return receiptCount;
    }

    public void setReceiptCount(int receiptCount) {
        this.receiptCount = receiptCount;
    }

    public List<TaxInvoice> getTaxInvoices() {
        return taxInvoices;
    }

    public void setTaxInvoices(List<TaxInvoice> taxInvoices) {
        this.taxInvoices = taxInvoices != null ? taxInvoices : new ArrayList<>();
    }

    public List<SalesInvoice> getSalesReceipts() {
        return salesReceipts;
    }

    public void setSalesReceipts(List<SalesInvoice> salesReceipts) {
        this.salesReceipts = salesReceipts != null ? salesReceipts : new ArrayList<>();
    }

    public List<CustomerPayment> getPayments() {
        return payments;
    }

    public void setPayments(List<CustomerPayment> payments) {
        this.payments = payments != null ? payments : new ArrayList<>();
    }
}
