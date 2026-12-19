package com.client.mystore.models;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Model representing a Credit/Debt or Invoice transaction.
 * Supports:
 * - TYPE_LENT ("الناس اللي سلفتهم" - Money I Lent)
 * - TYPE_BORROWED ("الناس اللي سلفوني" - Money I Borrowed)
 */
public class CreditRecord {

    public static final String TYPE_LENT = "LENT";
    public static final String TYPE_BORROWED = "BORROWED";

    private long id;
    private String type = TYPE_LENT;
    private String title;
    private String personName;
    private double amount;
    private String currency = "درهم";
    private String creditDate;
    private String dueDate;
    private long dueDateMillis;
    private String invoiceImagePath;
    private boolean isPaid;
    private String notes;
    private String createdAt;
    private boolean isFavorite = false;

    public boolean isFavorite() {
        return isFavorite;
    }

    public void setFavorite(boolean favorite) {
        isFavorite = favorite;
    }

    public CreditRecord() {
    }

    public CreditRecord(long id, String type, String title, String personName, double amount,
                        String currency, String creditDate, String dueDate, long dueDateMillis,
                        String invoiceImagePath, boolean isPaid, String notes, String createdAt) {
        this.id = id;
        this.type = type != null ? type : TYPE_LENT;
        this.title = title;
        this.personName = personName;
        this.amount = amount;
        this.currency = (currency != null && !currency.trim().isEmpty()) ? currency : "درهم";
        this.creditDate = creditDate;
        this.dueDate = dueDate;
        this.dueDateMillis = dueDateMillis;
        this.invoiceImagePath = invoiceImagePath;
        this.isPaid = isPaid;
        this.notes = notes;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getType() {
        return type != null ? type : TYPE_LENT;
    }

    public void setType(String type) {
        this.type = type;
    }

    public boolean isLent() {
        return TYPE_LENT.equalsIgnoreCase(type);
    }

    public boolean isBorrowed() {
        return TYPE_BORROWED.equalsIgnoreCase(type);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getPersonName() {
        return personName;
    }

    public void setPersonName(String personName) {
        this.personName = personName;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return (currency != null && !currency.trim().isEmpty()) ? currency : "درهم";
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getCreditDate() {
        return creditDate;
    }

    public void setCreditDate(String creditDate) {
        this.creditDate = creditDate;
    }

    public String getDueDate() {
        return dueDate;
    }

    public void setDueDate(String dueDate) {
        this.dueDate = dueDate;
    }

    public long getDueDateMillis() {
        return dueDateMillis;
    }

    public void setDueDateMillis(long dueDateMillis) {
        this.dueDateMillis = dueDateMillis;
    }

    public boolean hasDueDate() {
        return (dueDate != null && !dueDate.trim().isEmpty()) || dueDateMillis > 0;
    }

    public String getInvoiceImagePath() {
        return invoiceImagePath;
    }

    public void setInvoiceImagePath(String invoiceImagePath) {
        this.invoiceImagePath = invoiceImagePath;
    }

    public boolean hasInvoiceImage() {
        return invoiceImagePath != null && !invoiceImagePath.trim().isEmpty();
    }

    public boolean hasInvoice() {
        return hasInvoiceImage();
    }

    public boolean isPaid() {
        return isPaid;
    }

    public void setPaid(boolean paid) {
        isPaid = paid;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getFormattedAmount() {
        if (amount <= 0) {
            return "غير محدد";
        }
        return String.format(Locale.US, "%.2f %s", amount, getCurrency());
    }

    public boolean isOverdue() {
        if (!hasDueDate() || isPaid) return false;
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);

        if (dueDateMillis > 0) {
            return dueDateMillis < today.getTimeInMillis();
        }
        return false;
    }

    public boolean isDueToday() {
        if (!hasDueDate() || isPaid) return false;
        if (dueDateMillis <= 0) return false;

        Calendar today = Calendar.getInstance();
        Calendar due = Calendar.getInstance();
        due.setTimeInMillis(dueDateMillis);

        return today.get(Calendar.YEAR) == due.get(Calendar.YEAR) &&
               today.get(Calendar.DAY_OF_YEAR) == due.get(Calendar.DAY_OF_YEAR);
    }
}
