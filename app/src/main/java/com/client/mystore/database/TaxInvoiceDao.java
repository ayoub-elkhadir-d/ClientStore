package com.client.mystore.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.client.mystore.models.CustomerFinancialSummary;
import com.client.mystore.models.CustomerPayment;
import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.TaxCustomer;
import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceItem;
import com.client.mystore.utils.PaymentStatusHelper;
import com.client.mystore.utils.TaxInvoiceCalculator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * DAO for Tax Invoices (Facture avec TVA) and Tax Customers.
 */
public class TaxInvoiceDao {

    private final DatabaseHelper dbHelper;

    public TaxInvoiceDao(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    public TaxInvoiceDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public TaxCustomer getCustomerById(long customerId) {
        if (customerId <= 0) return null;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_TAX_CUSTOMERS + " WHERE id = ? LIMIT 1",
                new String[]{String.valueOf(customerId)});
        TaxCustomer cust = null;
        if (c != null) {
            if (c.moveToFirst()) {
                cust = parseCustomer(c);
            }
            c.close();
        }
        return cust;
    }

    public TaxCustomer findExistingCustomer(String phone, String ice, String ifNumber, String email) {
        return findExistingCustomer(TaxCustomer.DOMAIN_TAX_INVOICE, phone, ice, ifNumber, email);
    }

    public TaxCustomer findExistingCustomer(String domain, String phone, String ice, String ifNumber, String email) {
        return findExistingCustomer(dbHelper.getReadableDatabase(), domain, phone, ice, ifNumber, email);
    }

    /**
     * Looks up an existing customer within the given domain by normalized phone, ICE, IF number, or email.
     * Never matches across domains and never matches by name alone.
     */
    public TaxCustomer findExistingCustomer(SQLiteDatabase db, String domain, String phone, String ice, String ifNumber, String email) {
        String safeDomain = (domain != null && !domain.trim().isEmpty())
                ? domain.trim()
                : TaxCustomer.DOMAIN_TAX_INVOICE;
        String normPhone = PaymentStatusHelper.normalizePhone(phone);
        String normIce = PaymentStatusHelper.normalizeIdentifier(ice);
        String normIf = PaymentStatusHelper.normalizeIdentifier(ifNumber);
        String normEmail = PaymentStatusHelper.normalizeIdentifier(email);
        if (normPhone.isEmpty() && normIce.isEmpty() && normIf.isEmpty() && normEmail.isEmpty()) {
            return null;
        }
        Cursor c = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_TAX_CUSTOMERS
                + " WHERE COALESCE(customer_domain, 'TAX_INVOICE') = ? ORDER BY id ASC",
                new String[]{safeDomain});
        TaxCustomer matched = null;
        if (c != null) {
            while (c.moveToNext()) {
                TaxCustomer candidate = parseCustomer(c);
                if (!normPhone.isEmpty() && normPhone.equals(PaymentStatusHelper.normalizePhone(candidate.getPhone()))) {
                    matched = candidate;
                    break;
                }
                if (!normIce.isEmpty() && normIce.equals(PaymentStatusHelper.normalizeIdentifier(candidate.getIce()))) {
                    matched = candidate;
                    break;
                }
                if (!normIf.isEmpty() && normIf.equals(PaymentStatusHelper.normalizeIdentifier(candidate.getIfNumber()))) {
                    matched = candidate;
                    break;
                }
                if (!normEmail.isEmpty() && normEmail.equals(PaymentStatusHelper.normalizeIdentifier(candidate.getEmail()))) {
                    matched = candidate;
                    break;
                }
            }
            c.close();
        }
        return matched;
    }

    public List<TaxCustomer> getAllCustomers() {
        return getCustomersByDomain(TaxCustomer.DOMAIN_TAX_INVOICE);
    }

    public List<TaxCustomer> getCustomersByDomain(String domain) {
        String safeDomain = (domain != null && !domain.trim().isEmpty())
                ? domain.trim()
                : TaxCustomer.DOMAIN_TAX_INVOICE;
        List<TaxCustomer> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_TAX_CUSTOMERS
                + " WHERE COALESCE(customer_domain, 'TAX_INVOICE') = ?"
                + " ORDER BY name COLLATE NOCASE ASC", new String[]{safeDomain});
        if (c != null) {
            while (c.moveToNext()) {
                list.add(parseCustomer(c));
            }
            c.close();
        }
        return list;
    }

    public long saveCustomer(TaxCustomer customer) {
        return saveOrReuseCustomer(dbHelper.getWritableDatabase(), customer);
    }

    public long saveOrReuseCustomer(SQLiteDatabase db, TaxCustomer customer) {
        if (customer == null) return -1;
        if (customer.getId() > 0) {
            ContentValues cv = new ContentValues();
            cv.put("name", customer.getName());
            cv.put("ice", customer.getIce());
            cv.put("if_number", customer.getIfNumber());
            cv.put("code", customer.getCode());
            cv.put("address", customer.getAddress());
            cv.put("phone", customer.getPhone());
            cv.put("email", customer.getEmail());
            db.update(DatabaseHelper.TABLE_TAX_CUSTOMERS, cv, "id = ?",
                    new String[]{String.valueOf(customer.getId())});
            dbHelper.logChange("UPDATE_TAX_CUSTOMER", DatabaseHelper.TABLE_TAX_CUSTOMERS, customer.getId(), "تعديل عميل: " + customer.getName());
            return customer.getId();
        }

        TaxCustomer existing = findExistingCustomer(db, customer.getCustomerDomain(), customer.getPhone(),
                customer.getIce(), customer.getIfNumber(), customer.getEmail());
        if (existing != null) {
            // Reuse existing customer ID and fill only blank profile fields non-destructively
            ContentValues patch = new ContentValues();
            if (existing.getAddress().trim().isEmpty() && !customer.getAddress().trim().isEmpty()) {
                patch.put("address", customer.getAddress().trim());
                existing.setAddress(customer.getAddress().trim());
            }
            if (existing.getIce().trim().isEmpty() && !customer.getIce().trim().isEmpty()) {
                patch.put("ice", customer.getIce().trim());
                existing.setIce(customer.getIce().trim());
            }
            if (existing.getIfNumber().trim().isEmpty() && !customer.getIfNumber().trim().isEmpty()) {
                patch.put("if_number", customer.getIfNumber().trim());
                existing.setIfNumber(customer.getIfNumber().trim());
            }
            if (existing.getEmail().trim().isEmpty() && !customer.getEmail().trim().isEmpty()) {
                patch.put("email", customer.getEmail().trim());
                existing.setEmail(customer.getEmail().trim());
            }
            if (patch.size() > 0) {
                db.update(DatabaseHelper.TABLE_TAX_CUSTOMERS, patch, "id = ?",
                        new String[]{String.valueOf(existing.getId())});
            }
            customer.setId(existing.getId());
            if (customer.getCode().trim().isEmpty()) customer.setCode(existing.getCode());
            return existing.getId();
        }

        if (customer.getCode().trim().isEmpty()) {
            customer.setCode(getNextCustomerCode(db));
        }
        ContentValues cv = new ContentValues();
        cv.put("name", customer.getName().trim());
        cv.put("ice", customer.getIce().trim());
        cv.put("if_number", customer.getIfNumber().trim());
        cv.put("code", customer.getCode().trim());
        cv.put("address", customer.getAddress().trim());
        cv.put("phone", customer.getPhone().trim());
        cv.put("email", customer.getEmail().trim());
        cv.put("customer_domain", customer.getCustomerDomain());
        long now = System.currentTimeMillis();
        customer.setCreatedAtMillis(now);
        cv.put("created_at_millis", now);
        long id = db.insert(DatabaseHelper.TABLE_TAX_CUSTOMERS, null, cv);
        customer.setId(id);
        if (id != -1) {
            dbHelper.logChange("INSERT_TAX_CUSTOMER", DatabaseHelper.TABLE_TAX_CUSTOMERS, id, "إضافة عميل: " + customer.getName());
        }
        return id;
    }

    public String getNextCustomerCode() {
        return getNextCustomerCode(dbHelper.getReadableDatabase());
    }

    private String getNextCustomerCode(SQLiteDatabase db) {
        int count = 0;
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_TAX_CUSTOMERS, null);
        if (c != null) {
            if (c.moveToFirst()) count = c.getInt(0);
            c.close();
        }
        return String.format(Locale.US, "CL-%04d", count + 1);
    }

    public boolean isInvoiceNumberExists(String invoiceNumber) {
        if (invoiceNumber == null || invoiceNumber.trim().isEmpty()) return false;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT 1 FROM " + DatabaseHelper.TABLE_TAX_INVOICES
                + " WHERE invoice_number = ? LIMIT 1", new String[]{invoiceNumber.trim()});
        boolean exists = c != null && c.moveToFirst();
        if (c != null) c.close();
        return exists;
    }

    public long insertTaxInvoice(TaxInvoice invoice) {
        TaxInvoiceCalculator.recalculate(invoice);
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            long now = invoice.getCreatedAtMillis() > 0
                    ? invoice.getCreatedAtMillis()
                    : System.currentTimeMillis();
            invoice.setCreatedAtMillis(now);

            ContentValues cv = new ContentValues();
            cv.put("invoice_number", invoice.getInvoiceNumber());
            cv.put("invoice_date", invoice.getInvoiceDate());
            cv.put("invoice_date_millis", invoice.getInvoiceDateMillis());
            cv.put("payment_method", invoice.getPaymentMethod());
            cv.put("order_reference", invoice.getOrderReference());
            cv.put("delivery_date", invoice.getDeliveryDate());
            cv.put("payment_status", invoice.getPaymentStatus());
            cv.put("amount_paid", invoice.getAmountPaid());
            cv.put("remaining_amount", invoice.getRemainingAmount());
            cv.put("payment_date", invoice.getPaymentDate());
            cv.put("due_date", invoice.getDueDate());
            cv.put("payment_reference", invoice.getPaymentReference());
            cv.put("include_bank_on_transfer", invoice.isIncludeBankOnTransfer() ? 1 : 0);
            cv.put("customer_id", invoice.getCustomerId());
            cv.put("customer_name", invoice.getCustomerName());
            cv.put("customer_ice", invoice.getCustomerIce());
            cv.put("customer_if", invoice.getCustomerIf());
            cv.put("customer_code", invoice.getCustomerCode());
            cv.put("customer_address", invoice.getCustomerAddress());
            cv.put("customer_phone", invoice.getCustomerPhone());
            cv.put("customer_email", invoice.getCustomerEmail());
            cv.put("discount_type", invoice.getDiscountType());
            cv.put("discount_value", invoice.getDiscountValue());
            cv.put("total_ht", invoice.getTotalHt());
            cv.put("total_discount", invoice.getTotalDiscount());
            cv.put("taxable_base", invoice.getTaxableBase());
            cv.put("total_tva", invoice.getTotalTva());
            cv.put("total_ttc", invoice.getTotalTtc());
            cv.put("store_snapshot_json", invoice.getStoreSnapshotJson());
            cv.put("store_visibility_json", invoice.getStoreVisibilityJson());
            cv.put("template_json_snapshot", invoice.getTemplateJsonSnapshot());
            cv.put("notes", invoice.getNotes());
            cv.put("created_at_millis", now);

            long invoiceId = db.insertOrThrow(DatabaseHelper.TABLE_TAX_INVOICES, null, cv);
            invoice.setId(invoiceId);

            for (TaxInvoiceItem item : invoice.getItems()) {
                item.setTaxInvoiceId(invoiceId);
                ContentValues iv = new ContentValues();
                iv.put("tax_invoice_id", invoiceId);
                iv.put("product_id", item.getProductId());
                iv.put("designation", item.getDesignation());
                iv.put("quantity", item.getQuantity());
                iv.put("unit", item.getUnit());
                iv.put("unit_price", item.getUnitPrice());
                iv.put("discount_type", item.getDiscountType());
                iv.put("discount_value", item.getDiscountValue());
                iv.put("vat_rate", item.getVatRate());
                iv.put("is_exempt", item.isExempt() ? 1 : 0);
                iv.put("line_ht", item.getLineHt());
                iv.put("line_discount", item.getLineDiscount());
                iv.put("line_net_ht", item.getLineNetHt());
                iv.put("line_tva", item.getLineTva());
                iv.put("line_ttc", item.getLineTtc());
                long itemId = db.insertOrThrow(DatabaseHelper.TABLE_TAX_INVOICE_ITEMS, null, iv);
                item.setId(itemId);
                // Business Rule: Tax Invoices are purely financial/documentation records and NEVER modify inventory or supplier batches.
            }

            db.setTransactionSuccessful();
            dbHelper.logChange("INSERT_TAX_INVOICE", DatabaseHelper.TABLE_TAX_INVOICES, invoiceId, "فاتورة ضريبية: " + invoice.getInvoiceNumber());
            return invoiceId;
        } finally {
            db.endTransaction();
        }
    }

    public boolean deleteTaxInvoice(long invoiceId) {
        return deleteTaxInvoice(invoiceId, false);
    }

    public boolean deleteTaxInvoice(long invoiceId, boolean restoreStock) {
        // Business Rule: Tax Invoices never modify inventory on creation, edit, cancellation, or deletion.
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        boolean deleted = false;
        try {
            int rows = db.delete(DatabaseHelper.TABLE_TAX_INVOICES, "id = ?", new String[]{String.valueOf(invoiceId)});
            db.setTransactionSuccessful();
            deleted = rows > 0;
        } finally {
            db.endTransaction();
        }
        return deleted;
    }

    public TaxInvoice getTaxInvoiceById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_TAX_INVOICES + " WHERE id = ?",
                new String[]{String.valueOf(id)});
        TaxInvoice invoice = null;
        if (c != null) {
            if (c.moveToFirst()) {
                invoice = parseInvoice(c);
            }
            c.close();
        }
        if (invoice != null) {
            invoice.setItems(getItemsForInvoice(db, id));
            TaxInvoiceCalculator.recalculate(invoice);
        }
        return invoice;
    }

    public List<TaxInvoice> getAllTaxInvoices() {
        List<TaxInvoice> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_TAX_INVOICES
                + " ORDER BY created_at_millis DESC, id DESC", null);
        if (c != null) {
            while (c.moveToNext()) {
                list.add(parseInvoice(c));
            }
            c.close();
        }
        return list;
    }

    private List<TaxInvoiceItem> getItemsForInvoice(SQLiteDatabase db, long invoiceId) {
        List<TaxInvoiceItem> items = new ArrayList<>();
        Cursor c = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_TAX_INVOICE_ITEMS
                + " WHERE tax_invoice_id = ? ORDER BY id ASC", new String[]{String.valueOf(invoiceId)});
        if (c != null) {
            while (c.moveToNext()) {
                TaxInvoiceItem item = new TaxInvoiceItem();
                item.setId(c.getLong(c.getColumnIndexOrThrow("id")));
                item.setTaxInvoiceId(c.getLong(c.getColumnIndexOrThrow("tax_invoice_id")));
                item.setProductId(c.getLong(c.getColumnIndexOrThrow("product_id")));
                item.setDesignation(c.getString(c.getColumnIndexOrThrow("designation")));
                item.setQuantity(c.getDouble(c.getColumnIndexOrThrow("quantity")));
                item.setUnit(c.getString(c.getColumnIndexOrThrow("unit")));
                item.setUnitPrice(c.getDouble(c.getColumnIndexOrThrow("unit_price")));
                item.setDiscountType(c.getString(c.getColumnIndexOrThrow("discount_type")));
                item.setDiscountValue(c.getDouble(c.getColumnIndexOrThrow("discount_value")));
                item.setVatRate(c.getDouble(c.getColumnIndexOrThrow("vat_rate")));
                item.setExempt(c.getInt(c.getColumnIndexOrThrow("is_exempt")) == 1);
                item.setLineHt(c.getDouble(c.getColumnIndexOrThrow("line_ht")));
                item.setLineDiscount(c.getDouble(c.getColumnIndexOrThrow("line_discount")));
                item.setLineNetHt(c.getDouble(c.getColumnIndexOrThrow("line_net_ht")));
                item.setLineTva(c.getDouble(c.getColumnIndexOrThrow("line_tva")));
                item.setLineTtc(c.getDouble(c.getColumnIndexOrThrow("line_ttc")));
                items.add(item);
            }
            c.close();
        }
        return items;
    }

    private TaxCustomer parseCustomer(Cursor c) {
        TaxCustomer cust = new TaxCustomer();
        cust.setId(c.getLong(c.getColumnIndexOrThrow("id")));
        cust.setName(c.getString(c.getColumnIndexOrThrow("name")));
        cust.setIce(c.getString(c.getColumnIndexOrThrow("ice")));
        cust.setIfNumber(c.getString(c.getColumnIndexOrThrow("if_number")));
        cust.setCode(c.getString(c.getColumnIndexOrThrow("code")));
        cust.setAddress(c.getString(c.getColumnIndexOrThrow("address")));
        cust.setPhone(c.getString(c.getColumnIndexOrThrow("phone")));
        cust.setEmail(c.getString(c.getColumnIndexOrThrow("email")));
        int domIdx = c.getColumnIndex("customer_domain");
        if (domIdx != -1 && !c.isNull(domIdx)) {
            cust.setCustomerDomain(c.getString(domIdx));
        }
        cust.setCreatedAtMillis(c.getLong(c.getColumnIndexOrThrow("created_at_millis")));
        return cust;
    }

    private TaxInvoice parseInvoice(Cursor c) {
        TaxInvoice inv = new TaxInvoice();
        inv.setId(c.getLong(c.getColumnIndexOrThrow("id")));
        inv.setInvoiceNumber(c.getString(c.getColumnIndexOrThrow("invoice_number")));
        inv.setInvoiceDate(c.getString(c.getColumnIndexOrThrow("invoice_date")));
        inv.setInvoiceDateMillis(c.getLong(c.getColumnIndexOrThrow("invoice_date_millis")));
        inv.setPaymentMethod(c.getString(c.getColumnIndexOrThrow("payment_method")));
        inv.setOrderReference(c.getString(c.getColumnIndexOrThrow("order_reference")));
        inv.setDeliveryDate(c.getString(c.getColumnIndexOrThrow("delivery_date")));
        inv.setPaymentStatus(c.getString(c.getColumnIndexOrThrow("payment_status")));
        inv.setAmountPaid(c.getDouble(c.getColumnIndexOrThrow("amount_paid")));
        inv.setRemainingAmount(c.getDouble(c.getColumnIndexOrThrow("remaining_amount")));
        inv.setPaymentDate(c.getString(c.getColumnIndexOrThrow("payment_date")));
        inv.setDueDate(c.getString(c.getColumnIndexOrThrow("due_date")));
        inv.setPaymentReference(c.getString(c.getColumnIndexOrThrow("payment_reference")));
        inv.setIncludeBankOnTransfer(c.getInt(c.getColumnIndexOrThrow("include_bank_on_transfer")) == 1);
        inv.setCustomerId(c.getLong(c.getColumnIndexOrThrow("customer_id")));
        inv.setCustomerName(c.getString(c.getColumnIndexOrThrow("customer_name")));
        inv.setCustomerIce(c.getString(c.getColumnIndexOrThrow("customer_ice")));
        inv.setCustomerIf(c.getString(c.getColumnIndexOrThrow("customer_if")));
        inv.setCustomerCode(c.getString(c.getColumnIndexOrThrow("customer_code")));
        inv.setCustomerAddress(c.getString(c.getColumnIndexOrThrow("customer_address")));
        inv.setCustomerPhone(c.getString(c.getColumnIndexOrThrow("customer_phone")));
        inv.setCustomerEmail(c.getString(c.getColumnIndexOrThrow("customer_email")));
        inv.setDiscountType(c.getString(c.getColumnIndexOrThrow("discount_type")));
        inv.setDiscountValue(c.getDouble(c.getColumnIndexOrThrow("discount_value")));
        inv.setTotalHt(c.getDouble(c.getColumnIndexOrThrow("total_ht")));
        inv.setTotalDiscount(c.getDouble(c.getColumnIndexOrThrow("total_discount")));
        inv.setTaxableBase(c.getDouble(c.getColumnIndexOrThrow("taxable_base")));
        inv.setTotalTva(c.getDouble(c.getColumnIndexOrThrow("total_tva")));
        inv.setTotalTtc(c.getDouble(c.getColumnIndexOrThrow("total_ttc")));
        inv.setStoreSnapshotJson(c.getString(c.getColumnIndexOrThrow("store_snapshot_json")));
        inv.setStoreVisibilityJson(c.getString(c.getColumnIndexOrThrow("store_visibility_json")));
        int tplIdx = c.getColumnIndex("template_json_snapshot");
        if (tplIdx >= 0) {
            inv.setTemplateJsonSnapshot(c.getString(tplIdx));
        }
        inv.setNotes(c.getString(c.getColumnIndexOrThrow("notes")));
        inv.setCreatedAtMillis(c.getLong(c.getColumnIndexOrThrow("created_at_millis")));
        return inv;
    }

    public List<TaxInvoice> getUnpaidOrPartialInvoicesForCustomer(long customerId) {
        List<TaxInvoice> list = new ArrayList<>();
        if (customerId <= 0) return list;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_TAX_INVOICES
                        + " WHERE customer_id = ? AND payment_status != ? ORDER BY created_at_millis DESC, id DESC",
                new String[]{String.valueOf(customerId), TaxInvoice.STATUS_PAID});
        if (c != null) {
            while (c.moveToNext()) {
                list.add(parseInvoice(c));
            }
            c.close();
        }
        return list;
    }

    /**
     * Records a payment against a Tax Invoice inside an active transaction,
     * with idempotency protection so duplicate submissions never double-count.
     */
    public boolean applyPaymentReceiptToTaxInvoice(SQLiteDatabase db,
                                                   long taxInvoiceId,
                                                   long customerId,
                                                   long salesInvoiceId,
                                                   String receiptNumber,
                                                   double paymentAmount,
                                                   String paymentMethod,
                                                   String paymentDate,
                                                   String notes,
                                                   String idempotencyKey) {
        if (taxInvoiceId <= 0 || paymentAmount <= 0) return false;
        if (isIdempotencyKeyRecorded(db, idempotencyKey)) {
            return false;
        }
        Cursor c = db.rawQuery("SELECT total_ttc, amount_paid FROM " + DatabaseHelper.TABLE_TAX_INVOICES
                + " WHERE id = ? LIMIT 1", new String[]{String.valueOf(taxInvoiceId)});
        if (c == null) return false;
        double totalTtc = 0.0;
        double currentPaid = 0.0;
        boolean found = false;
        if (c.moveToFirst()) {
            found = true;
            totalTtc = c.getDouble(0);
            currentPaid = c.getDouble(1);
        }
        c.close();
        if (!found) return false;

        PaymentStatusHelper.PaymentResult result = PaymentStatusHelper.applyIncrementalPayment(
                totalTtc, currentPaid, paymentAmount);

        ContentValues invCv = new ContentValues();
        invCv.put("amount_paid", result.amountPaid);
        invCv.put("remaining_amount", result.remainingAmount);
        invCv.put("payment_status", result.status);
        if (paymentDate != null && !paymentDate.trim().isEmpty()) {
            invCv.put("payment_date", paymentDate.trim());
        }
        db.update(DatabaseHelper.TABLE_TAX_INVOICES, invCv, "id = ?",
                new String[]{String.valueOf(taxInvoiceId)});

        insertCustomerPaymentRow(db, customerId, taxInvoiceId, salesInvoiceId,
                receiptNumber, paymentAmount, paymentMethod, paymentDate, notes, idempotencyKey);
        return true;
    }

    public boolean recordStandaloneCustomerPayment(SQLiteDatabase db,
                                                 long customerId,
                                                 long salesInvoiceId,
                                                 String receiptNumber,
                                                 double paymentAmount,
                                                 String paymentMethod,
                                                 String paymentDate,
                                                 String notes,
                                                 String idempotencyKey) {
        if (paymentAmount <= 0) return false;
        if (isIdempotencyKeyRecorded(db, idempotencyKey)) return false;
        insertCustomerPaymentRow(db, customerId, 0, salesInvoiceId,
                receiptNumber, paymentAmount, paymentMethod, paymentDate, notes, idempotencyKey);
        return true;
    }

    private boolean isIdempotencyKeyRecorded(SQLiteDatabase db, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.trim().isEmpty()) return false;
        Cursor c = db.rawQuery("SELECT 1 FROM " + DatabaseHelper.TABLE_CUSTOMER_PAYMENTS
                + " WHERE idempotency_key = ? LIMIT 1", new String[]{idempotencyKey.trim()});
        boolean exists = c != null && c.moveToFirst();
        if (c != null) c.close();
        return exists;
    }

    private void insertCustomerPaymentRow(SQLiteDatabase db,
                                          long customerId,
                                          long taxInvoiceId,
                                          long salesInvoiceId,
                                          String receiptNumber,
                                          double amount,
                                          String paymentMethod,
                                          String paymentDate,
                                          String notes,
                                          String idempotencyKey) {
        ContentValues cv = new ContentValues();
        cv.put("customer_id", customerId);
        cv.put("tax_invoice_id", taxInvoiceId);
        cv.put("sales_invoice_id", salesInvoiceId);
        cv.put("receipt_number", receiptNumber != null ? receiptNumber : "");
        cv.put("amount", PaymentStatusHelper.round2(amount));
        cv.put("payment_method", paymentMethod != null ? paymentMethod : "");
        cv.put("payment_date", paymentDate != null ? paymentDate : "");
        cv.put("notes", notes != null ? notes : "");
        if (idempotencyKey != null && !idempotencyKey.trim().isEmpty()) {
            cv.put("idempotency_key", idempotencyKey.trim());
        }
        cv.put("created_at_millis", System.currentTimeMillis());
        db.insert(DatabaseHelper.TABLE_CUSTOMER_PAYMENTS, null, cv);
    }

    public CustomerFinancialSummary getCustomerFinancialSummary(long customerId) {
        CustomerFinancialSummary summary = new CustomerFinancialSummary();
        TaxCustomer customer = getCustomerById(customerId);
        summary.setCustomer(customer);
        if (customerId <= 0 || customer == null) return summary;

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        List<TaxInvoice> taxInvoices = new ArrayList<>();
        double totalInvoiced = 0.0;
        double totalPaidOnTaxInvoices = 0.0;
        double outstanding = 0.0;

        Cursor cTax = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_TAX_INVOICES
                        + " WHERE customer_id = ? ORDER BY created_at_millis DESC, id DESC",
                new String[]{String.valueOf(customerId)});
        if (cTax != null) {
            while (cTax.moveToNext()) {
                TaxInvoice inv = parseInvoice(cTax);
                taxInvoices.add(inv);
                totalInvoiced += inv.getTotalTtc();
                totalPaidOnTaxInvoices += inv.getAmountPaid();
                outstanding += inv.getRemainingAmount();
            }
            cTax.close();
        }
        summary.setTaxInvoices(taxInvoices);
        summary.setInvoiceCount(taxInvoices.size());

        List<CustomerPayment> payments = new ArrayList<>();
        double standalonePayments = 0.0;
        Cursor cPay = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_CUSTOMER_PAYMENTS
                        + " WHERE customer_id = ? ORDER BY created_at_millis DESC, id DESC",
                new String[]{String.valueOf(customerId)});
        if (cPay != null) {
            while (cPay.moveToNext()) {
                CustomerPayment cp = new CustomerPayment();
                cp.setId(cPay.getLong(cPay.getColumnIndexOrThrow("id")));
                cp.setCustomerId(cPay.getLong(cPay.getColumnIndexOrThrow("customer_id")));
                cp.setTaxInvoiceId(cPay.getLong(cPay.getColumnIndexOrThrow("tax_invoice_id")));
                cp.setSalesInvoiceId(cPay.getLong(cPay.getColumnIndexOrThrow("sales_invoice_id")));
                cp.setReceiptNumber(cPay.getString(cPay.getColumnIndexOrThrow("receipt_number")));
                cp.setAmount(cPay.getDouble(cPay.getColumnIndexOrThrow("amount")));
                cp.setPaymentMethod(cPay.getString(cPay.getColumnIndexOrThrow("payment_method")));
                cp.setPaymentDate(cPay.getString(cPay.getColumnIndexOrThrow("payment_date")));
                cp.setNotes(cPay.getString(cPay.getColumnIndexOrThrow("notes")));
                cp.setIdempotencyKey(cPay.getString(cPay.getColumnIndexOrThrow("idempotency_key")));
                cp.setCreatedAtMillis(cPay.getLong(cPay.getColumnIndexOrThrow("created_at_millis")));
                payments.add(cp);
                if (cp.getTaxInvoiceId() == 0) {
                    standalonePayments += cp.getAmount();
                }
            }
            cPay.close();
        }
        summary.setPayments(payments);

        SalesInvoiceDao salesDao = new SalesInvoiceDao(dbHelper);
        List<SalesInvoice> salesReceipts = salesDao.getSalesInvoicesForCustomer(customerId);
        summary.setSalesReceipts(salesReceipts);
        summary.setReceiptCount(salesReceipts.size());

        for (SalesInvoice si : salesReceipts) {
            if (!SalesInvoice.DOC_TYPE_DELIVERY_NOTE.equals(si.getDocType())
                    && si.getLinkedTaxInvoiceId() == 0) {
                if (si.getTotalNet() > 0) {
                    totalInvoiced += si.getTotalNet();
                    outstanding += Math.max(0.0, si.getTotalNet() - si.getAmountPaid());
                }
                if (payments.isEmpty() || si.getAmountPaid() > 0) {
                    // Only count sales_invoices without a customer_payments row to avoid double-counting
                    boolean hasPaymentRow = false;
                    for (CustomerPayment cp : payments) {
                        if (cp.getSalesInvoiceId() == si.getId()) {
                            hasPaymentRow = true;
                            break;
                        }
                    }
                    if (!hasPaymentRow) {
                        standalonePayments += si.getAmountPaid();
                    }
                }
            }
        }

        summary.setTotalInvoiced(PaymentStatusHelper.round2(totalInvoiced));
        summary.setTotalPaid(PaymentStatusHelper.round2(totalPaidOnTaxInvoices + standalonePayments));
        summary.setOutstandingBalance(PaymentStatusHelper.round2(outstanding));
        return summary;
    }
}
