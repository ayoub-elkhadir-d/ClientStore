package com.client.mystore.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.SalesInvoiceItem;
import com.client.mystore.models.StockMovement;
import com.client.mystore.models.TaxCustomer;
import com.client.mystore.utils.PaymentStatusHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Focused DAO for line-item sales invoices and transactional stock deduction.
 */
public class SalesInvoiceDao {

    private final DatabaseHelper dbHelper;

    public SalesInvoiceDao(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    public SalesInvoiceDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /**
     * Pure helper to compute remaining stock after a sale, clamped at zero.
     */
    public static int computeDeductedStock(int currentStock, int soldQuantity) {
        int safeQty = Math.max(0, soldQuantity);
        return Math.max(0, currentStock - safeQty);
    }

    public long createSalesInvoice(SalesInvoice invoice) {
        if (invoice == null) return -1;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        long invoiceId = -1;
        try {
            long now = invoice.getCreatedAtMillis() > 0 ? invoice.getCreatedAtMillis() : System.currentTimeMillis();
            invoice.setCreatedAtMillis(now);

            ContentValues cv = new ContentValues();
            cv.put(DatabaseHelper.COL_SI_NUMBER, invoice.getInvoiceNumber());
            cv.put(DatabaseHelper.COL_SI_CUSTOMER_ID, invoice.getCustomerId());
            cv.put(DatabaseHelper.COL_SI_LINKED_TAX_INVOICE_ID, invoice.getLinkedTaxInvoiceId());
            cv.put(DatabaseHelper.COL_SI_REMAINING_AMOUNT, invoice.getRemainingAmount());
            cv.put(DatabaseHelper.COL_SI_CUSTOMER_NAME, invoice.getCustomerName());
            cv.put(DatabaseHelper.COL_SI_CUSTOMER_PHONE, invoice.getCustomerPhone());
            cv.put(DatabaseHelper.COL_SI_CUSTOMER_CODE, invoice.getCustomerCode());
            cv.put(DatabaseHelper.COL_SI_CUSTOMER_ICE, invoice.getCustomerIce());
            cv.put(DatabaseHelper.COL_SI_CUSTOMER_ADDRESS, invoice.getCustomerAddress());
            cv.put(DatabaseHelper.COL_SI_STATUS, invoice.getStatus());
            cv.put(DatabaseHelper.COL_SI_PAYMENT_METHOD, invoice.getPaymentMethod());
            cv.put(DatabaseHelper.COL_SI_PRICING_MODE, invoice.getPricingMode());
            cv.put(DatabaseHelper.COL_SI_SUBTOTAL_ORIGINAL, invoice.getSubtotalOriginal());
            cv.put(DatabaseHelper.COL_SI_DISCOUNT_TYPE, invoice.getDiscountType());
            cv.put(DatabaseHelper.COL_SI_DISCOUNT_VALUE, invoice.getDiscountValue());
            cv.put(DatabaseHelper.COL_SI_DISCOUNT_AMOUNT, invoice.getDiscountAmount());
            cv.put(DatabaseHelper.COL_SI_DISCOUNT_SCOPE, invoice.getDiscountScope());
            cv.put(DatabaseHelper.COL_SI_TAX_RATE, invoice.getTaxRate());
            cv.put(DatabaseHelper.COL_SI_TAX_AMOUNT, invoice.getTaxAmount());
            cv.put(DatabaseHelper.COL_SI_TOTAL_NET, invoice.getTotalNet());
            cv.put(DatabaseHelper.COL_SI_AMOUNT_PAID, invoice.getAmountPaid());
            cv.put(DatabaseHelper.COL_SI_CREATED_AT_MILLIS, now);
            cv.put(DatabaseHelper.COL_SI_CREATED_AT_LABEL, invoice.getCreatedAtLabel());
            cv.put(DatabaseHelper.COL_SI_NOTES, invoice.getNotes());
            cv.put(DatabaseHelper.COL_SI_DOC_TYPE, invoice.getDocType());
            cv.put(DatabaseHelper.COL_SI_DELIVERY_DATE, invoice.getDeliveryDate());
            cv.put(DatabaseHelper.COL_SI_RELATED_INVOICE_REF, invoice.getRelatedInvoiceRef());
            cv.put(DatabaseHelper.COL_SI_DELIVERY_LOCATION, invoice.getDeliveryLocation());
            cv.put(DatabaseHelper.COL_SI_RECEIVER_NAME, invoice.getReceiverName());
            cv.put(DatabaseHelper.COL_SI_RECEIVER_CONFIRMED, invoice.isReceiverConfirmed() ? 1 : 0);

            invoiceId = db.insert(DatabaseHelper.TABLE_SALES_INVOICES, null, cv);
            if (invoiceId == -1) return -1;
            invoice.setId(invoiceId);

            for (SalesInvoiceItem item : invoice.getItems()) {
                double costSnapshot = item.getUnitCostSnapshot();
                if (item.getProductId() != null && item.getProductId() > 0) {
                    ProductStockSnapshot snap = queryProductSnapshot(db, item.getProductId());
                    if (snap != null) {
                        if (costSnapshot <= 0) {
                            costSnapshot = snap.purchasePrice;
                            item.setUnitCostSnapshot(costSnapshot);
                        }
                        int nextStock = computeDeductedStock(snap.stockQty, item.getQuantity());
                        ContentValues stockCv = new ContentValues();
                        stockCv.put(DatabaseHelper.COL_PROD_STOCK_QTY, nextStock);
                        db.update(DatabaseHelper.TABLE_PRODUCTS, stockCv,
                                DatabaseHelper.COL_PROD_ID + " = ?", new String[]{String.valueOf(item.getProductId())});

                        ContentValues smCv = new ContentValues();
                        smCv.put(DatabaseHelper.COL_SM_PRODUCT_ID, item.getProductId());
                        smCv.put(DatabaseHelper.COL_SM_DELTA_QTY, -item.getQuantity());
                        smCv.put(DatabaseHelper.COL_SM_REASON, StockMovement.REASON_SALE);
                        smCv.put(DatabaseHelper.COL_SM_REFERENCE_ID, invoiceId);
                        smCv.put(DatabaseHelper.COL_SM_NOTE, "فاتورة بيع: " + invoice.getInvoiceNumber());
                        smCv.put(DatabaseHelper.COL_SM_CREATED_AT, now);
                        db.insert(DatabaseHelper.TABLE_STOCK_MOVEMENTS, null, smCv);
                    }
                }

                ContentValues itemCv = new ContentValues();
                itemCv.put(DatabaseHelper.COL_SII_INVOICE_ID, invoiceId);
                if (item.getProductId() != null && item.getProductId() > 0) {
                    itemCv.put(DatabaseHelper.COL_SII_PRODUCT_ID, item.getProductId());
                } else {
                    itemCv.putNull(DatabaseHelper.COL_SII_PRODUCT_ID);
                }
                itemCv.put(DatabaseHelper.COL_SII_PRODUCT_NAME, item.getProductNameSnapshot());
                itemCv.put(DatabaseHelper.COL_SII_UNIT_PRICE_STD, item.getUnitPriceStandard());
                itemCv.put(DatabaseHelper.COL_SII_UNIT_PRICE_APP, item.getUnitPriceApplied());
                itemCv.put(DatabaseHelper.COL_SII_UNIT_COST, costSnapshot);
                itemCv.put(DatabaseHelper.COL_SII_QTY, item.getQuantity());
                itemCv.put(DatabaseHelper.COL_SII_LINE_TOTAL, item.getLineTotal());
                itemCv.put(DatabaseHelper.COL_SII_DISCOUNT_ELIGIBLE, item.isDiscountEligible() ? 1 : 0);
                itemCv.put(DatabaseHelper.COL_SII_REQUESTED_QTY, item.getRequestedQty());
                long itemId = db.insert(DatabaseHelper.TABLE_SALES_INVOICE_ITEMS, null, itemCv);
                item.setId(itemId);
                item.setSalesInvoiceId(invoiceId);
                if (item.getProductId() != null && item.getProductId() > 0 && itemId > 0) {
                    SupplierPurchaseDao.allocateSaleFifo(db, DatabaseHelper.SOURCE_SALES_INVOICE,
                            invoiceId, itemId, item.getProductId(), item.getQuantity(), now);
                }
            }

            // Transactional automatic customer registration / reuse (zero orphans on rollback)
            TaxInvoiceDao taxDao = new TaxInvoiceDao(dbHelper);
            if (invoice.getCustomerId() == 0
                    && !PaymentStatusHelper.isWalkInCustomerName(invoice.getCustomerName())) {
                TaxCustomer cand = new TaxCustomer();
                cand.setCustomerDomain(TaxCustomer.DOMAIN_PAYMENT_RECEIPT);
                cand.setName(invoice.getCustomerName());
                cand.setPhone(invoice.getCustomerPhone());
                cand.setIce(invoice.getCustomerIce());
                cand.setCode(invoice.getCustomerCode());
                cand.setAddress(invoice.getCustomerAddress());
                long custId = taxDao.saveOrReuseCustomer(db, cand);
                if (custId > 0) {
                    invoice.setCustomerId(custId);
                    ContentValues custPatch = new ContentValues();
                    custPatch.put(DatabaseHelper.COL_SI_CUSTOMER_ID, custId);
                    db.update(DatabaseHelper.TABLE_SALES_INVOICES, custPatch,
                            DatabaseHelper.COL_SI_ID + " = ?", new String[]{String.valueOf(invoiceId)});
                }
            }

            // Payment Receipt accounting (linked to Tax Invoice or standalone)
            if (SalesInvoice.DOC_TYPE_PAYMENT_RECEIPT.equals(invoice.getDocType())
                    && invoice.getAmountPaid() > 0) {
                String idem = !invoice.getIdempotencyKey().isEmpty()
                        ? invoice.getIdempotencyKey()
                        : ("SALES_RECEIPT_" + invoiceId);
                if (invoice.getLinkedTaxInvoiceId() > 0) {
                    taxDao.applyPaymentReceiptToTaxInvoice(db,
                            invoice.getLinkedTaxInvoiceId(),
                            invoice.getCustomerId(),
                            invoiceId,
                            invoice.getInvoiceNumber(),
                            invoice.getAmountPaid(),
                            invoice.getPaymentMethod(),
                            invoice.getCreatedAtLabel(),
                            invoice.getNotes(),
                            idem);
                } else {
                    taxDao.recordStandaloneCustomerPayment(db,
                            invoice.getCustomerId(),
                            invoiceId,
                            invoice.getInvoiceNumber(),
                            invoice.getAmountPaid(),
                            invoice.getPaymentMethod(),
                            invoice.getCreatedAtLabel(),
                            invoice.getNotes(),
                            idem);
                }
            }

            db.setTransactionSuccessful();
            dbHelper.logChange("INSERT_SALES_INVOICE", DatabaseHelper.TABLE_SALES_INVOICES, invoiceId,
                    "فاتورة بيع: " + invoice.getInvoiceNumber());
        } finally {
            db.endTransaction();
        }
        return invoiceId;
    }

    public SalesInvoice getSalesInvoiceById(long invoiceId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = buildInvoiceAggregateQuery() + " WHERE si." + DatabaseHelper.COL_SI_ID + " = ? LIMIT 1";
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(invoiceId)});
        SalesInvoice invoice = null;
        if (c != null) {
            if (c.moveToFirst()) {
                invoice = parseInvoiceCursor(c);
            }
            c.close();
        }
        if (invoice != null) {
            invoice.setItems(getItemsForInvoice(db, invoiceId));
        }
        return invoice;
    }

    public List<SalesInvoice> getSalesInvoices(String query, String statusFilter) {
        List<SalesInvoice> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        StringBuilder sql = new StringBuilder(buildInvoiceAggregateQuery());
        List<String> args = new ArrayList<>();
        boolean hasWhere = false;

        if (statusFilter != null && !statusFilter.trim().isEmpty() && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append(" WHERE si.").append(DatabaseHelper.COL_SI_STATUS).append(" = ?");
            args.add(statusFilter.trim());
            hasWhere = true;
        }
        if (query != null && !query.trim().isEmpty()) {
            sql.append(hasWhere ? " AND " : " WHERE ");
            sql.append("(si.").append(DatabaseHelper.COL_SI_NUMBER).append(" LIKE ?")
                    .append(" OR si.").append(DatabaseHelper.COL_SI_CUSTOMER_NAME).append(" LIKE ?")
                    .append(" OR si.").append(DatabaseHelper.COL_SI_CUSTOMER_PHONE).append(" LIKE ?)");
            String p = "%" + query.trim() + "%";
            args.add(p);
            args.add(p);
            args.add(p);
        }
        sql.append(" ORDER BY si.").append(DatabaseHelper.COL_SI_CREATED_AT_MILLIS).append(" DESC, si.")
                .append(DatabaseHelper.COL_SI_ID).append(" DESC");

        Cursor c = db.rawQuery(sql.toString(), args.isEmpty() ? null : args.toArray(new String[0]));
        if (c != null) {
            while (c.moveToNext()) {
                list.add(parseInvoiceCursor(c));
            }
            c.close();
        }
        return list;
    }

    public List<SalesInvoice> getSalesInvoicesForCustomer(long customerId) {
        List<SalesInvoice> list = new ArrayList<>();
        if (customerId <= 0) return list;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = buildInvoiceAggregateQuery()
                + " WHERE si." + DatabaseHelper.COL_SI_CUSTOMER_ID + " = ?"
                + " ORDER BY si." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " DESC, si." + DatabaseHelper.COL_SI_ID + " DESC";
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(customerId)});
        if (c != null) {
            while (c.moveToNext()) {
                list.add(parseInvoiceCursor(c));
            }
            c.close();
        }
        return list;
    }

    public boolean updateSalesInvoicePayment(long invoiceId, double newAmountPaid, String newStatus, String paymentMethod) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(DatabaseHelper.COL_SI_AMOUNT_PAID, Math.max(0.0, newAmountPaid));
        cv.put(DatabaseHelper.COL_SI_STATUS, newStatus);
        if (paymentMethod != null && !paymentMethod.trim().isEmpty()) {
            cv.put(DatabaseHelper.COL_SI_PAYMENT_METHOD, paymentMethod);
        }
        int rows = db.update(DatabaseHelper.TABLE_SALES_INVOICES, cv,
                DatabaseHelper.COL_SI_ID + " = ?", new String[]{String.valueOf(invoiceId)});
        if (rows > 0) {
            dbHelper.logChange("UPDATE_SALES_INVOICE", DatabaseHelper.TABLE_SALES_INVOICES, invoiceId,
                    "تحديث سداد فاتورة بيع ID: " + invoiceId);
        }
        return rows > 0;
    }

    public boolean deleteSalesInvoice(long invoiceId, boolean restoreStock) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        boolean deleted = false;
        try {
            if (restoreStock) {
                List<SalesInvoiceItem> items = getItemsForInvoice(db, invoiceId);
                long now = System.currentTimeMillis();
                for (SalesInvoiceItem item : items) {
                    if (item.getProductId() != null && item.getProductId() > 0) {
                        ProductStockSnapshot snap = queryProductSnapshot(db, item.getProductId());
                        if (snap != null) {
                            ContentValues stockCv = new ContentValues();
                            stockCv.put(DatabaseHelper.COL_PROD_STOCK_QTY, snap.stockQty + item.getQuantity());
                            db.update(DatabaseHelper.TABLE_PRODUCTS, stockCv,
                                    DatabaseHelper.COL_PROD_ID + " = ?", new String[]{String.valueOf(item.getProductId())});

                            ContentValues smCv = new ContentValues();
                            smCv.put(DatabaseHelper.COL_SM_PRODUCT_ID, item.getProductId());
                            smCv.put(DatabaseHelper.COL_SM_DELTA_QTY, item.getQuantity());
                            smCv.put(DatabaseHelper.COL_SM_REASON, StockMovement.REASON_RETURN);
                            smCv.put(DatabaseHelper.COL_SM_REFERENCE_ID, invoiceId);
                            smCv.put(DatabaseHelper.COL_SM_NOTE, "إلغاء فاتورة بيع ID: " + invoiceId);
                            smCv.put(DatabaseHelper.COL_SM_CREATED_AT, now);
                            db.insert(DatabaseHelper.TABLE_STOCK_MOVEMENTS, null, smCv);
                        }
                    }
                }
                SupplierPurchaseDao.reverseSaleAllocations(db, DatabaseHelper.SOURCE_SALES_INVOICE, invoiceId);
            }
            int rows = db.delete(DatabaseHelper.TABLE_SALES_INVOICES,
                    DatabaseHelper.COL_SI_ID + " = ?", new String[]{String.valueOf(invoiceId)});
            db.setTransactionSuccessful();
            deleted = rows > 0;
            if (deleted) {
                dbHelper.logChange("DELETE_SALES_INVOICE", DatabaseHelper.TABLE_SALES_INVOICES, invoiceId,
                        "حذف فاتورة بيع ID: " + invoiceId);
            }
        } finally {
            db.endTransaction();
        }
        return deleted;
    }

    private List<SalesInvoiceItem> getItemsForInvoice(SQLiteDatabase db, long invoiceId) {
        List<SalesInvoiceItem> items = new ArrayList<>();
        Cursor c = db.query(DatabaseHelper.TABLE_SALES_INVOICE_ITEMS, null,
                DatabaseHelper.COL_SII_INVOICE_ID + " = ?", new String[]{String.valueOf(invoiceId)},
                null, null, DatabaseHelper.COL_SII_ID + " ASC");
        if (c != null) {
            while (c.moveToNext()) {
                SalesInvoiceItem item = new SalesInvoiceItem();
                item.setId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SII_ID)));
                item.setSalesInvoiceId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SII_INVOICE_ID)));
                int prodIdx = c.getColumnIndex(DatabaseHelper.COL_SII_PRODUCT_ID);
                if (prodIdx != -1 && !c.isNull(prodIdx)) {
                    item.setProductId(c.getLong(prodIdx));
                }
                item.setProductNameSnapshot(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SII_PRODUCT_NAME)));
                item.setUnitPriceStandard(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SII_UNIT_PRICE_STD)));
                item.setUnitPriceApplied(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SII_UNIT_PRICE_APP)));
                item.setUnitCostSnapshot(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SII_UNIT_COST)));
                item.setQuantity(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_SII_QTY)));
                item.setLineTotal(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SII_LINE_TOTAL)));
                item.setDiscountEligible(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_SII_DISCOUNT_ELIGIBLE)) == 1);
                int reqIdx = c.getColumnIndex(DatabaseHelper.COL_SII_REQUESTED_QTY);
                if (reqIdx != -1) item.setRequestedQty(c.getInt(reqIdx));
                items.add(item);
            }
            c.close();
        }
        return items;
    }

    public List<com.client.mystore.utils.ReceiptProfitCalculator.BatchAllocation> getBatchAllocationsForInvoice(long invoiceId) {
        List<com.client.mystore.utils.ReceiptProfitCalculator.BatchAllocation> list = new ArrayList<>();
        if (invoiceId <= 0) return list;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_STOCK_SALE_ALLOCATIONS,
                new String[]{
                        DatabaseHelper.COL_SSA_ITEM_ID,
                        DatabaseHelper.COL_SSA_QTY_ALLOCATED,
                        DatabaseHelper.COL_SSA_QTY_RETURNED,
                        DatabaseHelper.COL_SSA_UNIT_COST_SNAP
                },
                DatabaseHelper.COL_SSA_SOURCE_TYPE + " = ? AND " + DatabaseHelper.COL_SSA_INVOICE_ID + " = ?",
                new String[]{DatabaseHelper.SOURCE_SALES_INVOICE, String.valueOf(invoiceId)},
                null, null, null);
        if (c != null) {
            while (c.moveToNext()) {
                long itemId = c.getLong(0);
                int allocated = c.getInt(1);
                int returned = c.getInt(2);
                double unitCost = c.getDouble(3);
                int netQty = Math.max(0, allocated - returned);
                if (netQty > 0) {
                    list.add(new com.client.mystore.utils.ReceiptProfitCalculator.BatchAllocation(
                            itemId, netQty, unitCost));
                }
            }
            c.close();
        }
        return list;
    }

    private ProductStockSnapshot queryProductSnapshot(SQLiteDatabase db, long productId) {
        Cursor c = db.query(DatabaseHelper.TABLE_PRODUCTS,
                new String[]{DatabaseHelper.COL_PROD_STOCK_QTY, DatabaseHelper.COL_PROD_PURCHASE_PRICE},
                DatabaseHelper.COL_PROD_ID + " = ?", new String[]{String.valueOf(productId)},
                null, null, null);
        ProductStockSnapshot snap = null;
        if (c != null) {
            if (c.moveToFirst()) {
                snap = new ProductStockSnapshot();
                snap.stockQty = !c.isNull(0) ? c.getInt(0) : 0;
                snap.purchasePrice = !c.isNull(1) ? c.getDouble(1) : 0.0;
            }
            c.close();
        }
        return snap;
    }

    private String buildInvoiceAggregateQuery() {
        return "SELECT si.*, "
                + "(SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " ii "
                + " WHERE ii." + DatabaseHelper.COL_SII_INVOICE_ID + " = si." + DatabaseHelper.COL_SI_ID + ") AS item_count, "
                + "COALESCE((SELECT SUM(ii2." + DatabaseHelper.COL_SII_QTY + ") FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " ii2 "
                + " WHERE ii2." + DatabaseHelper.COL_SII_INVOICE_ID + " = si." + DatabaseHelper.COL_SI_ID + "), 0) AS total_units "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICES + " si";
    }

    private SalesInvoice parseInvoiceCursor(Cursor c) {
        SalesInvoice inv = new SalesInvoice();
        inv.setId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_ID)));
        inv.setInvoiceNumber(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_NUMBER)));
        int cidIdx = c.getColumnIndex(DatabaseHelper.COL_SI_CUSTOMER_ID);
        if (cidIdx != -1 && !c.isNull(cidIdx)) inv.setCustomerId(c.getLong(cidIdx));
        int ltiIdx = c.getColumnIndex(DatabaseHelper.COL_SI_LINKED_TAX_INVOICE_ID);
        if (ltiIdx != -1 && !c.isNull(ltiIdx)) inv.setLinkedTaxInvoiceId(c.getLong(ltiIdx));
        int remIdx = c.getColumnIndex(DatabaseHelper.COL_SI_REMAINING_AMOUNT);
        if (remIdx != -1 && !c.isNull(remIdx)) inv.setRemainingAmount(c.getDouble(remIdx));
        inv.setCustomerName(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_CUSTOMER_NAME)));
        inv.setCustomerPhone(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_CUSTOMER_PHONE)));
        inv.setCustomerCode(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_CUSTOMER_CODE)));
        inv.setCustomerIce(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_CUSTOMER_ICE)));
        inv.setCustomerAddress(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_CUSTOMER_ADDRESS)));
        inv.setStatus(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_STATUS)));
        inv.setPaymentMethod(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_PAYMENT_METHOD)));
        inv.setPricingMode(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_PRICING_MODE)));
        inv.setSubtotalOriginal(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_SUBTOTAL_ORIGINAL)));
        inv.setDiscountType(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_DISCOUNT_TYPE)));
        inv.setDiscountValue(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_DISCOUNT_VALUE)));
        inv.setDiscountAmount(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_DISCOUNT_AMOUNT)));
        inv.setDiscountScope(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_DISCOUNT_SCOPE)));
        inv.setTaxRate(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_TAX_RATE)));
        inv.setTaxAmount(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_TAX_AMOUNT)));
        inv.setTotalNet(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_TOTAL_NET)));
        inv.setAmountPaid(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_AMOUNT_PAID)));
        inv.setCreatedAtMillis(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_CREATED_AT_MILLIS)));
        inv.setCreatedAtLabel(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_CREATED_AT_LABEL)));
        inv.setNotes(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SI_NOTES)));
        int dtIdx = c.getColumnIndex(DatabaseHelper.COL_SI_DOC_TYPE);
        if (dtIdx != -1 && !c.isNull(dtIdx)) inv.setDocType(c.getString(dtIdx));
        int ddIdx = c.getColumnIndex(DatabaseHelper.COL_SI_DELIVERY_DATE);
        if (ddIdx != -1 && !c.isNull(ddIdx)) inv.setDeliveryDate(c.getString(ddIdx));
        int refIdx = c.getColumnIndex(DatabaseHelper.COL_SI_RELATED_INVOICE_REF);
        if (refIdx != -1 && !c.isNull(refIdx)) inv.setRelatedInvoiceRef(c.getString(refIdx));
        int locIdx = c.getColumnIndex(DatabaseHelper.COL_SI_DELIVERY_LOCATION);
        if (locIdx != -1 && !c.isNull(locIdx)) inv.setDeliveryLocation(c.getString(locIdx));
        int recIdx = c.getColumnIndex(DatabaseHelper.COL_SI_RECEIVER_NAME);
        if (recIdx != -1 && !c.isNull(recIdx)) inv.setReceiverName(c.getString(recIdx));
        int confIdx = c.getColumnIndex(DatabaseHelper.COL_SI_RECEIVER_CONFIRMED);
        if (confIdx != -1 && !c.isNull(confIdx)) inv.setReceiverConfirmed(c.getInt(confIdx) == 1);
        inv.setItemCount(c.getInt(c.getColumnIndexOrThrow("item_count")));
        inv.setTotalUnits(c.getInt(c.getColumnIndexOrThrow("total_units")));
        return inv;
    }

    private static class ProductStockSnapshot {
        int stockQty;
        double purchasePrice;
    }
}
