package com.client.mystore.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.client.mystore.models.ProductSupplierSummary;
import com.client.mystore.models.StockMovement;
import com.client.mystore.models.Supplier;
import com.client.mystore.models.SupplierPurchase;
import com.client.mystore.models.SupplierTransaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Transactional DAO for supplier-product stock purchases, FIFO sale allocations,
 * deferred-on-sale payable accrual, and supplier payment allocations.
 */
public class SupplierPurchaseDao {

    private final DatabaseHelper dbHelper;

    public SupplierPurchaseDao(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    public SupplierPurchaseDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public static double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    public static double mul2(double unitCost, int qty) {
        if (qty <= 0 || unitCost <= 0) return 0.0;
        return BigDecimal.valueOf(unitCost)
                .multiply(BigDecimal.valueOf(qty))
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public static String computeBatchStatus(double payableGenerated, double amountPaid) {
        double pGen = round2(Math.max(0.0, payableGenerated));
        double paid = round2(Math.max(0.0, amountPaid));
        if (pGen > 0.004 && paid >= pGen - 0.004) {
            return SupplierPurchase.STATUS_PAID;
        }
        if (paid > 0.004) {
            return SupplierPurchase.STATUS_PARTIAL;
        }
        return SupplierPurchase.STATUS_UNPAID;
    }

    /**
     * Records a new stock purchase batch from a supplier for a product, increments product stock,
     * logs a RESTOCK stock movement, and handles immediate or deferred-on-sale payment accounting.
     */
    public long recordStockPurchase(long supplierId, long productId, int quantity, double unitCost,
                                    double immediatePaidAmount, String paymentMethod, String note) {
        if (supplierId <= 0 || productId <= 0 || quantity <= 0 || unitCost < 0) {
            return -1;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        long purchaseId = -1;
        try {
            Supplier supplier = new SupplierDao(dbHelper).getSupplierById(supplierId);
            if (supplier == null) return -1;

            long now = System.currentTimeMillis();
            String dateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(now));
            String modeSnapshot = supplier.getPaymentMode();
            String termSnapshot = supplier.getPaymentTerm();
            double safeUnitCost = round2(unitCost);
            double totalCost = mul2(safeUnitCost, quantity);

            boolean isDeferred = Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(modeSnapshot);
            double payableGenerated = isDeferred ? 0.0 : totalCost;
            double paidNow = isDeferred ? 0.0 : Math.min(totalCost, Math.max(0.0, round2(immediatePaidAmount)));
            String status = computeBatchStatus(payableGenerated, paidNow);

            ContentValues spCv = new ContentValues();
            spCv.put(DatabaseHelper.COL_SP_SUPPLIER_ID, supplierId);
            spCv.put(DatabaseHelper.COL_SP_PRODUCT_ID, productId);
            spCv.put(DatabaseHelper.COL_SP_SUPPLIED_QTY, quantity);
            spCv.put(DatabaseHelper.COL_SP_REMAINING_QTY, quantity);
            spCv.put(DatabaseHelper.COL_SP_SOLD_QTY, 0);
            spCv.put(DatabaseHelper.COL_SP_UNIT_COST, safeUnitCost);
            spCv.put(DatabaseHelper.COL_SP_TOTAL_COST, totalCost);
            spCv.put(DatabaseHelper.COL_SP_PAYMENT_MODE_SNAP, modeSnapshot);
            spCv.put(DatabaseHelper.COL_SP_PAYMENT_TERM_SNAP, termSnapshot);
            spCv.put(DatabaseHelper.COL_SP_AMOUNT_PAID, paidNow);
            spCv.put(DatabaseHelper.COL_SP_PAYABLE_GENERATED, payableGenerated);
            spCv.put(DatabaseHelper.COL_SP_PAYMENT_STATUS, status);
            spCv.put(DatabaseHelper.COL_SP_PURCHASE_DATE, dateStr);
            spCv.put(DatabaseHelper.COL_SP_PURCHASE_MILLIS, now);
            spCv.put(DatabaseHelper.COL_SP_NOTE, note != null ? note.trim() : "");
            spCv.put(DatabaseHelper.COL_SP_CREATED_AT, now);

            purchaseId = db.insert(DatabaseHelper.TABLE_SUPPLIER_PURCHASES, null, spCv);
            if (purchaseId == -1) return -1;

            // Update product total stock (sum of all valid stock) and preserve existing supplier_id if null
            Cursor prodCursor = db.query(DatabaseHelper.TABLE_PRODUCTS,
                    new String[]{DatabaseHelper.COL_PROD_STOCK_QTY, DatabaseHelper.COL_PROD_SUPPLIER_ID},
                    DatabaseHelper.COL_PROD_ID + " = ?",
                    new String[]{String.valueOf(productId)}, null, null, null);
            int currentStock = 0;
            boolean hasLegacySupplier = false;
            if (prodCursor.moveToFirst()) {
                currentStock = prodCursor.getInt(0);
                hasLegacySupplier = !prodCursor.isNull(1) && prodCursor.getLong(1) > 0;
            }
            prodCursor.close();

            ContentValues prodCv = new ContentValues();
            prodCv.put(DatabaseHelper.COL_PROD_STOCK_QTY, Math.max(0, currentStock) + quantity);
            if (!hasLegacySupplier) {
                prodCv.put(DatabaseHelper.COL_PROD_SUPPLIER_ID, supplierId);
            }
            db.update(DatabaseHelper.TABLE_PRODUCTS, prodCv,
                    DatabaseHelper.COL_PROD_ID + " = ?", new String[]{String.valueOf(productId)});

            // Ensure many-to-many product-supplier link exists (without replacing other suppliers)
            linkProductSupplierInTx(db, productId, supplierId, now);

            // Record stock movement
            ContentValues smCv = new ContentValues();
            smCv.put(DatabaseHelper.COL_SM_PRODUCT_ID, productId);
            smCv.put(DatabaseHelper.COL_SM_DELTA_QTY, quantity);
            smCv.put(DatabaseHelper.COL_SM_REASON, StockMovement.REASON_GOODS_RECEIVED);
            smCv.put(DatabaseHelper.COL_SM_REFERENCE_ID, purchaseId);
            smCv.put(DatabaseHelper.COL_SM_NOTE, note != null && !note.trim().isEmpty()
                    ? note.trim()
                    : ("توريد مخزون من " + supplier.getFullName()));
            smCv.put(DatabaseHelper.COL_SM_CREATED_AT, now);
            db.insert(DatabaseHelper.TABLE_STOCK_MOVEMENTS, null, smCv);

            // For immediate payment suppliers, record ledger charge and optional immediate payment
            if (!isDeferred && totalCost > 0.0) {
                double currentBal = queryOutstandingBalance(db, supplierId);
                double afterGoodsBal = round2(currentBal + totalCost);

                ContentValues goodsCv = new ContentValues();
                goodsCv.put(DatabaseHelper.COL_ST_SUPPLIER_ID, supplierId);
                goodsCv.put(DatabaseHelper.COL_ST_TYPE, SupplierTransaction.TYPE_GOODS_RECEIVED);
                goodsCv.put(DatabaseHelper.COL_ST_AMOUNT, totalCost);
                goodsCv.put(DatabaseHelper.COL_ST_PAYMENT_METHOD,
                        paymentMethod != null ? paymentMethod : SupplierTransaction.METHOD_CASH);
                goodsCv.put(DatabaseHelper.COL_ST_DATE, dateStr);
                goodsCv.put(DatabaseHelper.COL_ST_MILLIS, now);
                goodsCv.put(DatabaseHelper.COL_ST_NOTE, "شراء مخزون (#" + purchaseId + ")");
                goodsCv.put(DatabaseHelper.COL_ST_RECEIPT_PATH, "");
                goodsCv.put(DatabaseHelper.COL_ST_RUNNING_BALANCE, afterGoodsBal);
                goodsCv.put(DatabaseHelper.COL_ST_CREATED_AT, now);
                db.insert(DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, null, goodsCv);

                if (paidNow > 0.004) {
                    double afterPayBal = round2(Math.max(0.0, afterGoodsBal - paidNow));
                    ContentValues payCv = new ContentValues();
                    payCv.put(DatabaseHelper.COL_ST_SUPPLIER_ID, supplierId);
                    payCv.put(DatabaseHelper.COL_ST_TYPE, SupplierTransaction.TYPE_PAYMENT);
                    payCv.put(DatabaseHelper.COL_ST_AMOUNT, paidNow);
                    payCv.put(DatabaseHelper.COL_ST_PAYMENT_METHOD,
                            paymentMethod != null ? paymentMethod : SupplierTransaction.METHOD_CASH);
                    payCv.put(DatabaseHelper.COL_ST_DATE, dateStr);
                    payCv.put(DatabaseHelper.COL_ST_MILLIS, now + 1);
                    payCv.put(DatabaseHelper.COL_ST_NOTE, "دفعة فورية على شراء #" + purchaseId);
                    payCv.put(DatabaseHelper.COL_ST_RECEIPT_PATH, "");
                    payCv.put(DatabaseHelper.COL_ST_RUNNING_BALANCE, afterPayBal);
                    payCv.put(DatabaseHelper.COL_ST_CREATED_AT, now + 1);
                    long txId = db.insert(DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, null, payCv);

                    if (txId > 0) {
                        ContentValues spaCv = new ContentValues();
                        spaCv.put(DatabaseHelper.COL_SPA_TRANSACTION_ID, txId);
                        spaCv.put(DatabaseHelper.COL_SPA_SUPPLIER_ID, supplierId);
                        spaCv.put(DatabaseHelper.COL_SPA_PURCHASE_ID, purchaseId);
                        spaCv.put(DatabaseHelper.COL_SPA_ALLOCATED_AMOUNT, paidNow);
                        spaCv.put(DatabaseHelper.COL_SPA_CREATED_AT, now + 1);
                        db.insert(DatabaseHelper.TABLE_SUPPLIER_PAYMENT_ALLOCATIONS, null, spaCv);
                    }
                }
            }

            db.setTransactionSuccessful();
            dbHelper.logChange("INSERT_STOCK_PURCHASE", DatabaseHelper.TABLE_SUPPLIER_PURCHASES, purchaseId,
                    String.format(Locale.US, "شراء %d وحدة للمنتج %d من المورّد %d", quantity, productId, supplierId));
        } finally {
            db.endTransaction();
        }
        return purchaseId;
    }

    /**
     * Inserts an initial traceable stock purchase batch inside an existing product-insert or migration transaction.
     */
    public static long insertInitialBatchInTransaction(SQLiteDatabase db, long supplierId, long productId,
                                                       int quantity, double unitCost, long now) {
        if (db == null || supplierId <= 0 || productId <= 0 || quantity <= 0) return -1;
        String modeSnapshot = Supplier.PAYMENT_MODE_IMMEDIATE;
        String termSnapshot = "دفع فوري";
        Cursor supCursor = db.query(DatabaseHelper.TABLE_SUPPLIERS,
                new String[]{DatabaseHelper.COL_SUP_PAYMENT_MODE, DatabaseHelper.COL_SUP_PAYMENT_TERM},
                DatabaseHelper.COL_SUP_ID + " = ?",
                new String[]{String.valueOf(supplierId)}, null, null, null);
        if (supCursor.moveToFirst()) {
            if (!supCursor.isNull(0)) {
                modeSnapshot = Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(supCursor.getString(0))
                        ? Supplier.PAYMENT_MODE_DEFERRED_ON_SALE
                        : Supplier.PAYMENT_MODE_IMMEDIATE;
            }
            if (!supCursor.isNull(1) && !supCursor.getString(1).trim().isEmpty()) {
                termSnapshot = supCursor.getString(1).trim();
            } else {
                termSnapshot = Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(modeSnapshot)
                        ? "دفع بعد البيع" : "دفع فوري";
            }
        }
        supCursor.close();

        double safeUnitCost = round2(Math.max(0.0, unitCost));
        double totalCost = mul2(safeUnitCost, quantity);
        boolean isDeferred = Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(modeSnapshot);
        double payableGen = isDeferred ? 0.0 : totalCost;
        String dateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(now));

        ContentValues cv = new ContentValues();
        cv.put(DatabaseHelper.COL_SP_SUPPLIER_ID, supplierId);
        cv.put(DatabaseHelper.COL_SP_PRODUCT_ID, productId);
        cv.put(DatabaseHelper.COL_SP_SUPPLIED_QTY, quantity);
        cv.put(DatabaseHelper.COL_SP_REMAINING_QTY, quantity);
        cv.put(DatabaseHelper.COL_SP_SOLD_QTY, 0);
        cv.put(DatabaseHelper.COL_SP_UNIT_COST, safeUnitCost);
        cv.put(DatabaseHelper.COL_SP_TOTAL_COST, totalCost);
        cv.put(DatabaseHelper.COL_SP_PAYMENT_MODE_SNAP, modeSnapshot);
        cv.put(DatabaseHelper.COL_SP_PAYMENT_TERM_SNAP, termSnapshot);
        cv.put(DatabaseHelper.COL_SP_AMOUNT_PAID, 0.0);
        cv.put(DatabaseHelper.COL_SP_PAYABLE_GENERATED, payableGen);
        cv.put(DatabaseHelper.COL_SP_PAYMENT_STATUS, SupplierPurchase.STATUS_UNPAID);
        cv.put(DatabaseHelper.COL_SP_PURCHASE_DATE, dateStr);
        cv.put(DatabaseHelper.COL_SP_PURCHASE_MILLIS, now);
        cv.put(DatabaseHelper.COL_SP_NOTE, "رصيد افتتاحي للمنتج");
        cv.put(DatabaseHelper.COL_SP_CREATED_AT, now);
        long batchId = db.insert(DatabaseHelper.TABLE_SUPPLIER_PURCHASES, null, cv);
        linkProductSupplierInTx(db, productId, supplierId, now);

        if (batchId > 0 && !isDeferred && totalCost > 0.0) {
            ContentValues goodsCv = new ContentValues();
            goodsCv.put(DatabaseHelper.COL_ST_SUPPLIER_ID, supplierId);
            goodsCv.put(DatabaseHelper.COL_ST_TYPE, SupplierTransaction.TYPE_GOODS_RECEIVED);
            goodsCv.put(DatabaseHelper.COL_ST_AMOUNT, totalCost);
            goodsCv.put(DatabaseHelper.COL_ST_PAYMENT_METHOD, SupplierTransaction.METHOD_CASH);
            goodsCv.put(DatabaseHelper.COL_ST_DATE, dateStr);
            goodsCv.put(DatabaseHelper.COL_ST_MILLIS, now);
            goodsCv.put(DatabaseHelper.COL_ST_NOTE, "رصيد افتتاحي (#" + batchId + ")");
            goodsCv.put(DatabaseHelper.COL_ST_RECEIPT_PATH, "");
            goodsCv.put(DatabaseHelper.COL_ST_RUNNING_BALANCE, totalCost);
            goodsCv.put(DatabaseHelper.COL_ST_CREATED_AT, now);
            db.insert(DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, null, goodsCv);
        }
        return batchId;
    }

    /**
     * Manual stock subtraction: deducts from product stock and open batches FIFO without
     * marking units as sold or generating payable amounts for deferred-payment suppliers.
     */
    public boolean subtractStockAdjustment(long productId, int qtyToRemove, String reasonNote) {
        if (productId <= 0 || qtyToRemove <= 0) return false;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            Cursor prodCursor = db.query(DatabaseHelper.TABLE_PRODUCTS,
                    new String[]{DatabaseHelper.COL_PROD_STOCK_QTY},
                    DatabaseHelper.COL_PROD_ID + " = ?",
                    new String[]{String.valueOf(productId)}, null, null, null);
            int currentStock = 0;
            if (prodCursor.moveToFirst()) {
                currentStock = prodCursor.getInt(0);
            } else {
                prodCursor.close();
                return false;
            }
            prodCursor.close();

            int actualRemove = Math.min(currentStock, qtyToRemove);
            if (actualRemove <= 0) return false;

            ContentValues prodCv = new ContentValues();
            prodCv.put(DatabaseHelper.COL_PROD_STOCK_QTY, currentStock - actualRemove);
            db.update(DatabaseHelper.TABLE_PRODUCTS, prodCv,
                    DatabaseHelper.COL_PROD_ID + " = ?", new String[]{String.valueOf(productId)});

            long now = System.currentTimeMillis();
            ContentValues smCv = new ContentValues();
            smCv.put(DatabaseHelper.COL_SM_PRODUCT_ID, productId);
            smCv.put(DatabaseHelper.COL_SM_DELTA_QTY, -actualRemove);
            smCv.put(DatabaseHelper.COL_SM_REASON, StockMovement.REASON_ADJUSTMENT);
            smCv.put(DatabaseHelper.COL_SM_REFERENCE_ID, 0);
            smCv.put(DatabaseHelper.COL_SM_NOTE, reasonNote != null && !reasonNote.trim().isEmpty()
                    ? reasonNote.trim() : "خصم يدوي من المخزون");
            smCv.put(DatabaseHelper.COL_SM_CREATED_AT, now);
            db.insert(DatabaseHelper.TABLE_STOCK_MOVEMENTS, null, smCv);

            // Reduce remaining_qty FIFO without incrementing sold_qty or payable_generated
            int toDeduct = actualRemove;
            Cursor c = db.query(DatabaseHelper.TABLE_SUPPLIER_PURCHASES,
                    new String[]{DatabaseHelper.COL_SP_ID, DatabaseHelper.COL_SP_REMAINING_QTY},
                    DatabaseHelper.COL_SP_PRODUCT_ID + " = ? AND " + DatabaseHelper.COL_SP_REMAINING_QTY + " > 0",
                    new String[]{String.valueOf(productId)},
                    null, null,
                    DatabaseHelper.COL_SP_PURCHASE_MILLIS + " ASC, " + DatabaseHelper.COL_SP_ID + " ASC");
            while (c.moveToNext() && toDeduct > 0) {
                long batchId = c.getLong(0);
                int batchRemaining = c.getInt(1);
                int take = Math.min(toDeduct, batchRemaining);
                ContentValues spCv = new ContentValues();
                spCv.put(DatabaseHelper.COL_SP_REMAINING_QTY, batchRemaining - take);
                db.update(DatabaseHelper.TABLE_SUPPLIER_PURCHASES, spCv,
                        DatabaseHelper.COL_SP_ID + " = ?", new String[]{String.valueOf(batchId)});
                toDeduct -= take;
            }
            c.close();

            db.setTransactionSuccessful();
            dbHelper.logChange("SUBTRACT_STOCK", DatabaseHelper.TABLE_PRODUCTS, productId,
                    "خصم يدوي: -" + actualRemove);
            return true;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Allocates sold quantity across supplier stock batches in FIFO order inside an active transaction.
     * Accrues payable_generated for DEFERRED_ON_SALE batches using the batch's purchase unit_cost.
     */
    public static void allocateSaleFifo(SQLiteDatabase db, String sourceType, long invoiceId, long itemId,
                                        long productId, int soldQty, long now) {
        if (db == null || productId <= 0 || soldQty <= 0) return;
        String safeSource = (sourceType != null && !sourceType.isEmpty())
                ? sourceType : DatabaseHelper.SOURCE_SALES_INVOICE;

        // Guard against duplicate allocation for the same invoice line item
        Cursor dupCheck = db.rawQuery(
                "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_STOCK_SALE_ALLOCATIONS
                        + " WHERE " + DatabaseHelper.COL_SSA_SOURCE_TYPE + " = ? AND "
                        + DatabaseHelper.COL_SSA_ITEM_ID + " = ?",
                new String[]{safeSource, String.valueOf(itemId)});
        boolean alreadyAllocated = false;
        if (dupCheck.moveToFirst()) {
            alreadyAllocated = dupCheck.getInt(0) > 0;
        }
        dupCheck.close();
        if (alreadyAllocated) return;

        // Safety net: if product has a linked supplier but zero purchase batches, materialize an initial batch
        Cursor anyBatchCheck = db.rawQuery(
                "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES
                        + " WHERE " + DatabaseHelper.COL_SP_PRODUCT_ID + " = ?",
                new String[]{String.valueOf(productId)});
        boolean hasAnyBatch = anyBatchCheck.moveToFirst() && anyBatchCheck.getInt(0) > 0;
        anyBatchCheck.close();
        if (!hasAnyBatch) {
            Cursor prodCur = db.query(DatabaseHelper.TABLE_PRODUCTS,
                    new String[]{DatabaseHelper.COL_PROD_SUPPLIER_ID, DatabaseHelper.COL_PROD_PURCHASE_PRICE, DatabaseHelper.COL_PROD_STOCK_QTY},
                    DatabaseHelper.COL_PROD_ID + " = ?",
                    new String[]{String.valueOf(productId)}, null, null, null);
            if (prodCur.moveToFirst() && !prodCur.isNull(0) && prodCur.getLong(0) > 0) {
                long legacySupId = prodCur.getLong(0);
                double legacyCost = Math.max(0.0, prodCur.getDouble(1));
                int currentRemaining = Math.max(0, prodCur.getInt(2));
                int initBatchQty = currentRemaining + soldQty;
                if (initBatchQty > 0) {
                    insertInitialBatchInTransaction(db, legacySupId, productId, initBatchQty, legacyCost, now);
                }
            }
            prodCur.close();
        }

        int remainingToAllocate = soldQty;
        Cursor c = db.query(DatabaseHelper.TABLE_SUPPLIER_PURCHASES,
                new String[]{
                        DatabaseHelper.COL_SP_ID,
                        DatabaseHelper.COL_SP_SUPPLIER_ID,
                        DatabaseHelper.COL_SP_REMAINING_QTY,
                        DatabaseHelper.COL_SP_SOLD_QTY,
                        DatabaseHelper.COL_SP_UNIT_COST,
                        DatabaseHelper.COL_SP_PAYMENT_MODE_SNAP,
                        DatabaseHelper.COL_SP_PAYABLE_GENERATED,
                        DatabaseHelper.COL_SP_AMOUNT_PAID
                },
                DatabaseHelper.COL_SP_PRODUCT_ID + " = ? AND " + DatabaseHelper.COL_SP_REMAINING_QTY + " > 0",
                new String[]{String.valueOf(productId)},
                null, null,
                DatabaseHelper.COL_SP_PURCHASE_MILLIS + " ASC, " + DatabaseHelper.COL_SP_ID + " ASC");

        while (c.moveToNext() && remainingToAllocate > 0) {
            long purchaseId = c.getLong(0);
            long supplierId = c.getLong(1);
            int batchRemaining = c.getInt(2);
            int batchSold = c.getInt(3);
            double unitCost = c.getDouble(4);
            String modeSnap = c.getString(5);
            double payableGen = c.getDouble(6);
            double amountPaid = c.getDouble(7);

            int allocQty = Math.min(remainingToAllocate, batchRemaining);
            if (allocQty <= 0) continue;

            int nextRemaining = batchRemaining - allocQty;
            int nextSold = batchSold + allocQty;
            boolean isDeferred = Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(modeSnap);
            double payableDelta = isDeferred ? mul2(unitCost, allocQty) : 0.0;
            double nextPayableGen = round2(payableGen + payableDelta);
            String nextStatus = computeBatchStatus(nextPayableGen, amountPaid);

            ContentValues spUpdate = new ContentValues();
            spUpdate.put(DatabaseHelper.COL_SP_REMAINING_QTY, nextRemaining);
            spUpdate.put(DatabaseHelper.COL_SP_SOLD_QTY, nextSold);
            spUpdate.put(DatabaseHelper.COL_SP_PAYABLE_GENERATED, nextPayableGen);
            spUpdate.put(DatabaseHelper.COL_SP_PAYMENT_STATUS, nextStatus);
            db.update(DatabaseHelper.TABLE_SUPPLIER_PURCHASES, spUpdate,
                    DatabaseHelper.COL_SP_ID + " = ?", new String[]{String.valueOf(purchaseId)});

            ContentValues ssaCv = new ContentValues();
            ssaCv.put(DatabaseHelper.COL_SSA_SOURCE_TYPE, safeSource);
            ssaCv.put(DatabaseHelper.COL_SSA_INVOICE_ID, invoiceId);
            ssaCv.put(DatabaseHelper.COL_SSA_ITEM_ID, itemId);
            ssaCv.put(DatabaseHelper.COL_SSA_PRODUCT_ID, productId);
            ssaCv.put(DatabaseHelper.COL_SSA_PURCHASE_ID, purchaseId);
            ssaCv.put(DatabaseHelper.COL_SSA_SUPPLIER_ID, supplierId);
            ssaCv.put(DatabaseHelper.COL_SSA_QTY_ALLOCATED, allocQty);
            ssaCv.put(DatabaseHelper.COL_SSA_QTY_RETURNED, 0);
            ssaCv.put(DatabaseHelper.COL_SSA_UNIT_COST_SNAP, unitCost);
            ssaCv.put(DatabaseHelper.COL_SSA_PAYABLE_DELTA, payableDelta);
            ssaCv.put(DatabaseHelper.COL_SSA_CREATED_AT, now);
            db.insertWithOnConflict(DatabaseHelper.TABLE_STOCK_SALE_ALLOCATIONS, null, ssaCv,
                    SQLiteDatabase.CONFLICT_IGNORE);

            remainingToAllocate -= allocQty;
        }
        c.close();
    }

    /**
     * Reverses FIFO sale allocations when a sales or tax invoice is cancelled or returned,
     * restoring batch remaining quantities and reversing deferred payable accrual.
     */
    public static void reverseSaleAllocations(SQLiteDatabase db, String sourceType, long invoiceId) {
        if (db == null || invoiceId <= 0) return;
        String safeSource = (sourceType != null && !sourceType.isEmpty())
                ? sourceType : DatabaseHelper.SOURCE_SALES_INVOICE;

        Cursor c = db.query(DatabaseHelper.TABLE_STOCK_SALE_ALLOCATIONS,
                new String[]{
                        DatabaseHelper.COL_SSA_ID,
                        DatabaseHelper.COL_SSA_PURCHASE_ID,
                        DatabaseHelper.COL_SSA_QTY_ALLOCATED,
                        DatabaseHelper.COL_SSA_QTY_RETURNED,
                        DatabaseHelper.COL_SSA_PAYABLE_DELTA
                },
                "COALESCE(" + DatabaseHelper.COL_SSA_SOURCE_TYPE + ", 'SALES_INVOICE') = ? AND "
                        + DatabaseHelper.COL_SSA_INVOICE_ID + " = ? AND "
                        + DatabaseHelper.COL_SSA_QTY_ALLOCATED + " > " + DatabaseHelper.COL_SSA_QTY_RETURNED,
                new String[]{safeSource, String.valueOf(invoiceId)},
                null, null, null);

        while (c.moveToNext()) {
            long allocId = c.getLong(0);
            long purchaseId = c.getLong(1);
            int qtyAllocated = c.getInt(2);
            int qtyReturned = c.getInt(3);
            double payableDelta = c.getDouble(4);
            int qtyToReturn = Math.max(0, qtyAllocated - qtyReturned);
            if (qtyToReturn <= 0) continue;

            Cursor spCursor = db.query(DatabaseHelper.TABLE_SUPPLIER_PURCHASES,
                    new String[]{
                            DatabaseHelper.COL_SP_SUPPLIED_QTY,
                            DatabaseHelper.COL_SP_REMAINING_QTY,
                            DatabaseHelper.COL_SP_SOLD_QTY,
                            DatabaseHelper.COL_SP_PAYMENT_MODE_SNAP,
                            DatabaseHelper.COL_SP_PAYABLE_GENERATED,
                            DatabaseHelper.COL_SP_AMOUNT_PAID
                    },
                    DatabaseHelper.COL_SP_ID + " = ?",
                    new String[]{String.valueOf(purchaseId)}, null, null, null);

            if (spCursor.moveToFirst()) {
                int supplied = spCursor.getInt(0);
                int remaining = spCursor.getInt(1);
                int sold = spCursor.getInt(2);
                String modeSnap = spCursor.getString(3);
                double payableGen = spCursor.getDouble(4);
                double amountPaid = spCursor.getDouble(5);

                int nextRemaining = Math.min(supplied, remaining + qtyToReturn);
                int nextSold = Math.max(0, sold - qtyToReturn);
                boolean isDeferred = Supplier.PAYMENT_MODE_DEFERRED_ON_SALE.equals(modeSnap);
                double nextPayableGen = isDeferred
                        ? round2(Math.max(0.0, payableGen - payableDelta))
                        : payableGen;
                String nextStatus = computeBatchStatus(nextPayableGen, amountPaid);

                ContentValues spUpdate = new ContentValues();
                spUpdate.put(DatabaseHelper.COL_SP_REMAINING_QTY, nextRemaining);
                spUpdate.put(DatabaseHelper.COL_SP_SOLD_QTY, nextSold);
                spUpdate.put(DatabaseHelper.COL_SP_PAYABLE_GENERATED, nextPayableGen);
                spUpdate.put(DatabaseHelper.COL_SP_PAYMENT_STATUS, nextStatus);
                db.update(DatabaseHelper.TABLE_SUPPLIER_PURCHASES, spUpdate,
                        DatabaseHelper.COL_SP_ID + " = ?", new String[]{String.valueOf(purchaseId)});
            }
            spCursor.close();

            ContentValues ssaUpdate = new ContentValues();
            ssaUpdate.put(DatabaseHelper.COL_SSA_QTY_RETURNED, qtyAllocated);
            db.update(DatabaseHelper.TABLE_STOCK_SALE_ALLOCATIONS, ssaUpdate,
                    DatabaseHelper.COL_SSA_ID + " = ?", new String[]{String.valueOf(allocId)});
        }
        c.close();
    }

    /**
     * Records a supplier payment and allocates it FIFO across outstanding payable purchase batches.
     * Prevents paying more than the currently payable balance (respecting deferred-on-sale rules).
     */
    public long recordSupplierPayment(long supplierId, double amount, String paymentMethod,
                                      String dateStr, long dateMillis, String note, String receiptPath) {
        double safeAmount = round2(amount);
        if (supplierId <= 0 || safeAmount <= 0.004) return -1;

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        long txId = -1;
        try {
            double outstanding = queryOutstandingBalance(db, supplierId);
            if (safeAmount > outstanding + 0.01) {
                safeAmount = outstanding;
            }
            if (safeAmount <= 0.004) return -1;

            long now = System.currentTimeMillis();
            long millis = dateMillis > 0 ? dateMillis : now;
            double nextRunningBalance = round2(Math.max(0.0, outstanding - safeAmount));

            ContentValues txCv = new ContentValues();
            txCv.put(DatabaseHelper.COL_ST_SUPPLIER_ID, supplierId);
            txCv.put(DatabaseHelper.COL_ST_TYPE, SupplierTransaction.TYPE_PAYMENT);
            txCv.put(DatabaseHelper.COL_ST_AMOUNT, safeAmount);
            txCv.put(DatabaseHelper.COL_ST_PAYMENT_METHOD,
                    paymentMethod != null ? paymentMethod : SupplierTransaction.METHOD_CASH);
            txCv.put(DatabaseHelper.COL_ST_DATE, dateStr != null ? dateStr : "");
            txCv.put(DatabaseHelper.COL_ST_MILLIS, millis);
            txCv.put(DatabaseHelper.COL_ST_NOTE, note != null ? note : "");
            txCv.put(DatabaseHelper.COL_ST_RECEIPT_PATH, receiptPath != null ? receiptPath : "");
            txCv.put(DatabaseHelper.COL_ST_RUNNING_BALANCE, nextRunningBalance);
            txCv.put(DatabaseHelper.COL_ST_CREATED_AT, now);

            txId = db.insert(DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, null, txCv);
            if (txId == -1) return -1;

            // Allocate payment across open payable batches FIFO
            double remainingToAllocate = safeAmount;
            Cursor c = db.query(DatabaseHelper.TABLE_SUPPLIER_PURCHASES,
                    new String[]{
                            DatabaseHelper.COL_SP_ID,
                            DatabaseHelper.COL_SP_PAYABLE_GENERATED,
                            DatabaseHelper.COL_SP_AMOUNT_PAID
                    },
                    DatabaseHelper.COL_SP_SUPPLIER_ID + " = ? AND ("
                            + DatabaseHelper.COL_SP_PAYABLE_GENERATED + " - " + DatabaseHelper.COL_SP_AMOUNT_PAID + ") > 0.004",
                    new String[]{String.valueOf(supplierId)},
                    null, null,
                    DatabaseHelper.COL_SP_PURCHASE_MILLIS + " ASC, " + DatabaseHelper.COL_SP_ID + " ASC");

            while (c.moveToNext() && remainingToAllocate > 0.004) {
                long purchaseId = c.getLong(0);
                double payableGen = c.getDouble(1);
                double paid = c.getDouble(2);
                double batchDue = round2(Math.max(0.0, payableGen - paid));
                double alloc = Math.min(remainingToAllocate, batchDue);
                if (alloc <= 0.004) continue;

                double nextPaid = round2(paid + alloc);
                String nextStatus = computeBatchStatus(payableGen, nextPaid);

                ContentValues spUpdate = new ContentValues();
                spUpdate.put(DatabaseHelper.COL_SP_AMOUNT_PAID, nextPaid);
                spUpdate.put(DatabaseHelper.COL_SP_PAYMENT_STATUS, nextStatus);
                db.update(DatabaseHelper.TABLE_SUPPLIER_PURCHASES, spUpdate,
                        DatabaseHelper.COL_SP_ID + " = ?", new String[]{String.valueOf(purchaseId)});

                ContentValues spaCv = new ContentValues();
                spaCv.put(DatabaseHelper.COL_SPA_TRANSACTION_ID, txId);
                spaCv.put(DatabaseHelper.COL_SPA_SUPPLIER_ID, supplierId);
                spaCv.put(DatabaseHelper.COL_SPA_PURCHASE_ID, purchaseId);
                spaCv.put(DatabaseHelper.COL_SPA_ALLOCATED_AMOUNT, alloc);
                spaCv.put(DatabaseHelper.COL_SPA_CREATED_AT, now);
                db.insertWithOnConflict(DatabaseHelper.TABLE_SUPPLIER_PAYMENT_ALLOCATIONS, null, spaCv,
                        SQLiteDatabase.CONFLICT_IGNORE);

                remainingToAllocate = round2(remainingToAllocate - alloc);
            }
            c.close();

            db.setTransactionSuccessful();
            dbHelper.logChange("INSERT_SUPPLIER_PAYMENT", DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, txId,
                    String.format(Locale.US, "دفعة مورد %d: %.2f", supplierId, safeAmount));
        } finally {
            db.endTransaction();
        }
        return txId;
    }

    public List<SupplierPurchase> getPurchasesForSupplier(long supplierId) {
        List<SupplierPurchase> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT sp.*, p." + DatabaseHelper.COL_PROD_NAME + " AS product_name, "
                + "s." + DatabaseHelper.COL_SUP_NAME + " AS supplier_name "
                + "FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + "LEFT JOIN " + DatabaseHelper.TABLE_PRODUCTS + " p ON sp." + DatabaseHelper.COL_SP_PRODUCT_ID + " = p." + DatabaseHelper.COL_PROD_ID + " "
                + "LEFT JOIN " + DatabaseHelper.TABLE_SUPPLIERS + " s ON sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID + " "
                + "WHERE sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ? "
                + "ORDER BY sp." + DatabaseHelper.COL_SP_PURCHASE_MILLIS + " DESC, sp." + DatabaseHelper.COL_SP_ID + " DESC";
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(supplierId)});
        while (c.moveToNext()) {
            list.add(parsePurchaseCursor(c));
        }
        c.close();
        return list;
    }

    public static void linkProductSupplierInTx(SQLiteDatabase db, long productId, long supplierId, long now) {
        if (db == null || productId <= 0 || supplierId <= 0) return;
        ContentValues psCv = new ContentValues();
        psCv.put(DatabaseHelper.COL_PS_PRODUCT_ID, productId);
        psCv.put(DatabaseHelper.COL_PS_SUPPLIER_ID, supplierId);
        psCv.put(DatabaseHelper.COL_PS_IS_ACTIVE, 1);
        psCv.put(DatabaseHelper.COL_PS_CREATED_AT, now);
        db.insertWithOnConflict(DatabaseHelper.TABLE_PRODUCT_SUPPLIERS, null, psCv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public boolean linkProductSupplier(long productId, long supplierId) {
        if (productId <= 0 || supplierId <= 0) return false;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            linkProductSupplierInTx(db, productId, supplierId, System.currentTimeMillis());
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Explicitly removes a supplier from a product's active supplier list without deleting
     * the supplier record, historical purchases, stock batches, sales, or payment records.
     */
    public boolean unlinkProductSupplier(long productId, long supplierId) {
        if (productId <= 0 || supplierId <= 0) return false;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues cv = new ContentValues();
            cv.put(DatabaseHelper.COL_PS_IS_ACTIVE, 0);
            db.update(DatabaseHelper.TABLE_PRODUCT_SUPPLIERS, cv,
                    DatabaseHelper.COL_PS_PRODUCT_ID + " = ? AND " + DatabaseHelper.COL_PS_SUPPLIER_ID + " = ?",
                    new String[]{String.valueOf(productId), String.valueOf(supplierId)});

            ContentValues prodCv = new ContentValues();
            prodCv.putNull(DatabaseHelper.COL_PROD_SUPPLIER_ID);
            db.update(DatabaseHelper.TABLE_PRODUCTS, prodCv,
                    DatabaseHelper.COL_PROD_ID + " = ? AND " + DatabaseHelper.COL_PROD_SUPPLIER_ID + " = ?",
                    new String[]{String.valueOf(productId), String.valueOf(supplierId)});

            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public List<ProductSupplierSummary> getSupplierSummariesForProduct(long productId) {
        List<ProductSupplierSummary> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT ps." + DatabaseHelper.COL_PS_SUPPLIER_ID + ", "
                + "s." + DatabaseHelper.COL_SUP_NAME + ", "
                + "s." + DatabaseHelper.COL_SUP_PHONE + ", "
                + "COALESCE(s." + DatabaseHelper.COL_SUP_PAYMENT_MODE + ", 'IMMEDIATE'), "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_SUPPLIED_QTY + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_PRODUCT_ID + " = ps." + DatabaseHelper.COL_PS_PRODUCT_ID
                + " AND sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ps." + DatabaseHelper.COL_PS_SUPPLIER_ID + "), 0), "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_SOLD_QTY + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_PRODUCT_ID + " = ps." + DatabaseHelper.COL_PS_PRODUCT_ID
                + " AND sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ps." + DatabaseHelper.COL_PS_SUPPLIER_ID + "), 0), "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_REMAINING_QTY + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_PRODUCT_ID + " = ps." + DatabaseHelper.COL_PS_PRODUCT_ID
                + " AND sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ps." + DatabaseHelper.COL_PS_SUPPLIER_ID + "), 0), "
                + "COALESCE((SELECT sp2." + DatabaseHelper.COL_SP_UNIT_COST + " FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp2 "
                + " WHERE sp2." + DatabaseHelper.COL_SP_PRODUCT_ID + " = ps." + DatabaseHelper.COL_PS_PRODUCT_ID
                + " AND sp2." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ps." + DatabaseHelper.COL_PS_SUPPLIER_ID
                + " ORDER BY sp2." + DatabaseHelper.COL_SP_PURCHASE_MILLIS + " DESC, sp2." + DatabaseHelper.COL_SP_ID + " DESC LIMIT 1), 0), "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_PAYABLE_GENERATED + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_PRODUCT_ID + " = ps." + DatabaseHelper.COL_PS_PRODUCT_ID
                + " AND sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ps." + DatabaseHelper.COL_PS_SUPPLIER_ID + "), 0), "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_AMOUNT_PAID + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_PRODUCT_ID + " = ps." + DatabaseHelper.COL_PS_PRODUCT_ID
                + " AND sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ps." + DatabaseHelper.COL_PS_SUPPLIER_ID + "), 0) "
                + "FROM " + DatabaseHelper.TABLE_PRODUCT_SUPPLIERS + " ps "
                + "LEFT JOIN " + DatabaseHelper.TABLE_SUPPLIERS + " s ON ps." + DatabaseHelper.COL_PS_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID + " "
                + "WHERE ps." + DatabaseHelper.COL_PS_PRODUCT_ID + " = ? AND ps." + DatabaseHelper.COL_PS_IS_ACTIVE + " = 1 "
                + "ORDER BY ps." + DatabaseHelper.COL_PS_CREATED_AT + " DESC";
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(productId)});
        while (c.moveToNext()) {
            ProductSupplierSummary summary = new ProductSupplierSummary();
            summary.setSupplierId(c.getLong(0));
            summary.setSupplierName(c.getString(1));
            summary.setSupplierPhone(c.getString(2));
            summary.setPaymentMode(c.getString(3));
            summary.setTotalSuppliedQty(c.getInt(4));
            summary.setTotalSoldQty(c.getInt(5));
            summary.setTotalRemainingQty(c.getInt(6));
            summary.setLatestUnitCost(c.getDouble(7));
            summary.setTotalPayable(c.getDouble(8));
            summary.setTotalPaid(c.getDouble(9));
            list.add(summary);
        }
        c.close();
        return list;
    }

    public SupplierPurchase getLatestPurchaseForSupplierAndProduct(long supplierId, long productId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT sp.*, p." + DatabaseHelper.COL_PROD_NAME + " AS product_name, "
                + "s." + DatabaseHelper.COL_SUP_NAME + " AS supplier_name "
                + "FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + "LEFT JOIN " + DatabaseHelper.TABLE_PRODUCTS + " p ON sp." + DatabaseHelper.COL_SP_PRODUCT_ID + " = p." + DatabaseHelper.COL_PROD_ID + " "
                + "LEFT JOIN " + DatabaseHelper.TABLE_SUPPLIERS + " s ON sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID + " "
                + "WHERE sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ? AND sp." + DatabaseHelper.COL_SP_PRODUCT_ID + " = ? "
                + "ORDER BY sp." + DatabaseHelper.COL_SP_PURCHASE_MILLIS + " DESC, sp." + DatabaseHelper.COL_SP_ID + " DESC LIMIT 1";
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(supplierId), String.valueOf(productId)});
        SupplierPurchase purchase = null;
        if (c.moveToFirst()) {
            purchase = parsePurchaseCursor(c);
        }
        c.close();
        return purchase;
    }

    private double queryOutstandingBalance(SQLiteDatabase db, long supplierId) {
        Cursor countCursor = db.rawQuery(
                "SELECT COUNT(*), COALESCE(SUM(" + DatabaseHelper.COL_SP_PAYABLE_GENERATED + "), 0), "
                        + "COALESCE(SUM(" + DatabaseHelper.COL_SP_AMOUNT_PAID + "), 0) "
                        + "FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES
                        + " WHERE " + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ?",
                new String[]{String.valueOf(supplierId)});
        double balance = 0.0;
        boolean hasBatches = false;
        if (countCursor.moveToFirst()) {
            hasBatches = countCursor.getInt(0) > 0;
            if (hasBatches) {
                balance = round2(Math.max(0.0, countCursor.getDouble(1) - countCursor.getDouble(2)));
            }
        }
        countCursor.close();
        if (hasBatches) {
            return balance;
        }

        // Legacy fallback when supplier only has supplier_transactions
        Cursor legacy = db.rawQuery(
                "SELECT COALESCE(SUM(CASE WHEN " + DatabaseHelper.COL_ST_TYPE + " = ? THEN " + DatabaseHelper.COL_ST_AMOUNT + " ELSE 0 END), 0) - "
                        + "COALESCE(SUM(CASE WHEN " + DatabaseHelper.COL_ST_TYPE + " = ? THEN " + DatabaseHelper.COL_ST_AMOUNT + " ELSE 0 END), 0) "
                        + "FROM " + DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS
                        + " WHERE " + DatabaseHelper.COL_ST_SUPPLIER_ID + " = ?",
                new String[]{
                        SupplierTransaction.TYPE_GOODS_RECEIVED,
                        SupplierTransaction.TYPE_PAYMENT,
                        String.valueOf(supplierId)
                });
        if (legacy.moveToFirst() && !legacy.isNull(0)) {
            balance = round2(Math.max(0.0, legacy.getDouble(0)));
        }
        legacy.close();
        return balance;
    }

    private SupplierPurchase parsePurchaseCursor(Cursor c) {
        SupplierPurchase sp = new SupplierPurchase();
        sp.setId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_ID)));
        sp.setSupplierId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_SUPPLIER_ID)));
        sp.setProductId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_PRODUCT_ID)));
        int prodIdx = c.getColumnIndex("product_name");
        if (prodIdx >= 0 && !c.isNull(prodIdx)) sp.setProductName(c.getString(prodIdx));
        int supIdx = c.getColumnIndex("supplier_name");
        if (supIdx >= 0 && !c.isNull(supIdx)) sp.setSupplierName(c.getString(supIdx));
        sp.setSuppliedQty(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_SUPPLIED_QTY)));
        sp.setRemainingQty(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_REMAINING_QTY)));
        sp.setSoldQty(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_SOLD_QTY)));
        sp.setUnitCost(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_UNIT_COST)));
        sp.setTotalCost(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_TOTAL_COST)));
        sp.setPaymentModeSnapshot(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_PAYMENT_MODE_SNAP)));
        sp.setPaymentTermSnapshot(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_PAYMENT_TERM_SNAP)));
        sp.setAmountPaid(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_AMOUNT_PAID)));
        sp.setPayableGenerated(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_PAYABLE_GENERATED)));
        sp.setPaymentStatus(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_PAYMENT_STATUS)));
        sp.setPurchaseDate(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_PURCHASE_DATE)));
        sp.setPurchaseMillis(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_PURCHASE_MILLIS)));
        sp.setNote(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_NOTE)));
        sp.setCreatedAt(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SP_CREATED_AT)));
        return sp;
    }
}
