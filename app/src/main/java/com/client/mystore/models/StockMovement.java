package com.client.mystore.models;

/**
 * Audit trail entry for product inventory quantity changes.
 */
public class StockMovement {

    public static final String REASON_INITIAL = "INITIAL";
    public static final String REASON_ADJUSTMENT = "ADJUSTMENT";
    public static final String REASON_SALE = "SALE";
    public static final String REASON_GOODS_RECEIVED = "GOODS_RECEIVED";
    public static final String REASON_RETURN = "RETURN";

    private long id;
    private long productId;
    private int deltaQty;
    private String reason;
    private long referenceId;
    private String note;
    private long createdAt;

    public StockMovement() {
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getProductId() {
        return productId;
    }

    public void setProductId(long productId) {
        this.productId = productId;
    }

    public int getDeltaQty() {
        return deltaQty;
    }

    public void setDeltaQty(int deltaQty) {
        this.deltaQty = deltaQty;
    }

    public String getReason() {
        return reason != null ? reason : REASON_ADJUSTMENT;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public long getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(long referenceId) {
        this.referenceId = referenceId;
    }

    public String getNote() {
        return note != null ? note : "";
    }

    public void setNote(String note) {
        this.note = note;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
