package com.client.mystore.models;

/**
 * Financial ledger entry for a supplier: goods received, payment made, or linked sale note.
 */
public class SupplierTransaction {

    public static final String TYPE_GOODS_RECEIVED = "GOODS_RECEIVED";
    public static final String TYPE_PAYMENT = "PAYMENT";
    public static final String TYPE_LINKED_SALE_INFO = "LINKED_SALE_INFO";

    public static final String METHOD_CASH = "CASH";
    public static final String METHOD_BANK_TRANSFER = "BANK_TRANSFER";
    public static final String METHOD_CHECK = "CHECK";

    private long id;
    private long supplierId;
    private String type;
    private double amount;
    private String paymentMethod;
    private String transactionDate;
    private long transactionMillis;
    private String note;
    private String receiptImagePath;
    private double runningBalance;
    private long createdAt;

    public SupplierTransaction() {
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(long supplierId) {
        this.supplierId = supplierId;
    }

    public String getType() {
        return type != null ? type : TYPE_PAYMENT;
    }

    public void setType(String type) {
        this.type = type;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public String getPaymentMethod() {
        return paymentMethod != null ? paymentMethod : METHOD_CASH;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getTransactionDate() {
        return transactionDate != null ? transactionDate : "";
    }

    public void setTransactionDate(String transactionDate) {
        this.transactionDate = transactionDate;
    }

    public long getTransactionMillis() {
        return transactionMillis;
    }

    public void setTransactionMillis(long transactionMillis) {
        this.transactionMillis = transactionMillis;
    }

    public String getNote() {
        return note != null ? note : "";
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getReceiptImagePath() {
        return receiptImagePath != null ? receiptImagePath : "";
    }

    public void setReceiptImagePath(String receiptImagePath) {
        this.receiptImagePath = receiptImagePath;
    }

    public boolean hasReceiptImage() {
        return receiptImagePath != null && !receiptImagePath.trim().isEmpty();
    }

    public double getRunningBalance() {
        return runningBalance;
    }

    public void setRunningBalance(double runningBalance) {
        this.runningBalance = runningBalance;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public String getPaymentMethodArabic() {
        switch (getPaymentMethod()) {
            case METHOD_BANK_TRANSFER:
                return "تحويل بنكي";
            case METHOD_CHECK:
                return "شيك";
            case METHOD_CASH:
            default:
                return "نقداً";
        }
    }
}
