package com.client.mystore.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.client.mystore.models.Supplier;
import com.client.mystore.models.SupplierTransaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Focused DAO for suppliers and transactional supplier ledger operations.
 */
public class SupplierDao {

    private final DatabaseHelper dbHelper;

    public SupplierDao(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    public SupplierDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /**
     * Pure helper to compute the next running balance after a supplier transaction.
     */
    public static double computeNextRunningBalance(double currentBalance, String type, double amount) {
        double safeAmount = Math.max(0.0, amount);
        if (SupplierTransaction.TYPE_GOODS_RECEIVED.equals(type)) {
            return currentBalance + safeAmount;
        } else if (SupplierTransaction.TYPE_PAYMENT.equals(type)) {
            return Math.max(0.0, currentBalance - safeAmount);
        }
        return currentBalance;
    }

    public long insertSupplier(Supplier supplier) {
        if (supplier == null) return -1;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = buildSupplierValues(supplier);
        long now = supplier.getCreatedAt() > 0 ? supplier.getCreatedAt() : System.currentTimeMillis();
        cv.put(DatabaseHelper.COL_SUP_CREATED_AT, now);
        long id = db.insert(DatabaseHelper.TABLE_SUPPLIERS, null, cv);
        if (id != -1) {
            supplier.setId(id);
            dbHelper.logChange("INSERT_SUPPLIER", DatabaseHelper.TABLE_SUPPLIERS, id, "إضافة مورد: " + supplier.getFullName());
        }
        return id;
    }

    public boolean updateSupplier(Supplier supplier) {
        if (supplier == null || supplier.getId() <= 0) return false;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = buildSupplierValues(supplier);
        int rows = db.update(DatabaseHelper.TABLE_SUPPLIERS, cv,
                DatabaseHelper.COL_SUP_ID + " = ?", new String[]{String.valueOf(supplier.getId())});
        if (rows > 0) {
            dbHelper.logChange("UPDATE_SUPPLIER", DatabaseHelper.TABLE_SUPPLIERS, supplier.getId(), "تعديل مورد: " + supplier.getFullName());
        }
        return rows > 0;
    }

    public boolean deleteSupplier(long supplierId) {
        if (supplierId <= 0) return false;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        boolean result = false;
        try {
            boolean hasHistory = false;
            Cursor histCursor = db.rawQuery(
                    "SELECT (SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES
                            + " WHERE " + DatabaseHelper.COL_SP_SUPPLIER_ID + " = ?) + "
                            + "(SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS
                            + " WHERE " + DatabaseHelper.COL_ST_SUPPLIER_ID + " = ?)",
                    new String[]{String.valueOf(supplierId), String.valueOf(supplierId)});
            if (histCursor.moveToFirst()) {
                hasHistory = histCursor.getInt(0) > 0;
            }
            histCursor.close();

            if (hasHistory) {
                // Preserve historical purchase and payment records by deactivating instead of deleting
                ContentValues deactivate = new ContentValues();
                deactivate.put(DatabaseHelper.COL_SUP_IS_ACTIVE, 0);
                int rows = db.update(DatabaseHelper.TABLE_SUPPLIERS, deactivate,
                        DatabaseHelper.COL_SUP_ID + " = ?", new String[]{String.valueOf(supplierId)});
                result = rows > 0;
            } else {
                ContentValues unlink = new ContentValues();
                unlink.putNull(DatabaseHelper.COL_PROD_SUPPLIER_ID);
                db.update(DatabaseHelper.TABLE_PRODUCTS, unlink,
                        DatabaseHelper.COL_PROD_SUPPLIER_ID + " = ?", new String[]{String.valueOf(supplierId)});
                int rows = db.delete(DatabaseHelper.TABLE_SUPPLIERS,
                        DatabaseHelper.COL_SUP_ID + " = ?", new String[]{String.valueOf(supplierId)});
                result = rows > 0;
            }
            db.setTransactionSuccessful();
            if (result) {
                dbHelper.logChange(hasHistory ? "DEACTIVATE_SUPPLIER" : "DELETE_SUPPLIER",
                        DatabaseHelper.TABLE_SUPPLIERS, supplierId,
                        (hasHistory ? "أرشفة مورد ID: " : "حذف مورد ID: ") + supplierId);
            }
        } finally {
            db.endTransaction();
        }
        return result;
    }

    public Supplier getSupplierById(long supplierId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = buildSupplierAggregateQuery() + " WHERE s." + DatabaseHelper.COL_SUP_ID + " = ? LIMIT 1";
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(supplierId)});
        Supplier supplier = null;
        if (c != null) {
            if (c.moveToFirst()) {
                supplier = parseSupplierCursor(c);
            }
            c.close();
        }
        return supplier;
    }

    public List<Supplier> getAllSuppliers(String query, String statusFilter) {
        List<Supplier> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        StringBuilder sql = new StringBuilder(buildSupplierAggregateQuery());
        List<String> args = new ArrayList<>();

        sql.append(" WHERE COALESCE(s.").append(DatabaseHelper.COL_SUP_IS_ACTIVE).append(", 1) = 1");
        if (query != null && !query.trim().isEmpty()) {
            String pattern = "%" + query.trim() + "%";
            sql.append(" AND (s.").append(DatabaseHelper.COL_SUP_NAME).append(" LIKE ?")
                    .append(" OR s.").append(DatabaseHelper.COL_SUP_COMPANY).append(" LIKE ?")
                    .append(" OR s.").append(DatabaseHelper.COL_SUP_PHONE).append(" LIKE ?)");
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
        }
        sql.append(" ORDER BY s.").append(DatabaseHelper.COL_SUP_CREATED_AT).append(" DESC");

        Cursor c = db.rawQuery(sql.toString(), args.isEmpty() ? null : args.toArray(new String[0]));
        if (c != null) {
            while (c.moveToNext()) {
                Supplier s = parseSupplierCursor(c);
                if (statusFilter == null || statusFilter.trim().isEmpty() || "ALL".equalsIgnoreCase(statusFilter)) {
                    result.add(s);
                } else if (statusFilter.equalsIgnoreCase(s.getPaymentStatus())) {
                    result.add(s);
                }
            }
            c.close();
        }
        return result;
    }

    public long recordSupplierTransaction(SupplierTransaction tx) {
        if (tx == null || tx.getSupplierId() <= 0) return -1;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        long id = -1;
        try {
            double currentBalance = querySupplierOutstandingBalance(db, tx.getSupplierId());
            double nextBalance = computeNextRunningBalance(currentBalance, tx.getType(), tx.getAmount());
            tx.setRunningBalance(nextBalance);

            long now = tx.getCreatedAt() > 0 ? tx.getCreatedAt() : System.currentTimeMillis();
            long millis = tx.getTransactionMillis() > 0 ? tx.getTransactionMillis() : now;

            ContentValues cv = new ContentValues();
            cv.put(DatabaseHelper.COL_ST_SUPPLIER_ID, tx.getSupplierId());
            cv.put(DatabaseHelper.COL_ST_TYPE, tx.getType());
            cv.put(DatabaseHelper.COL_ST_AMOUNT, tx.getAmount());
            cv.put(DatabaseHelper.COL_ST_PAYMENT_METHOD, tx.getPaymentMethod());
            cv.put(DatabaseHelper.COL_ST_DATE, tx.getTransactionDate());
            cv.put(DatabaseHelper.COL_ST_MILLIS, millis);
            cv.put(DatabaseHelper.COL_ST_NOTE, tx.getNote());
            cv.put(DatabaseHelper.COL_ST_RECEIPT_PATH, tx.getReceiptImagePath());
            cv.put(DatabaseHelper.COL_ST_RUNNING_BALANCE, nextBalance);
            cv.put(DatabaseHelper.COL_ST_CREATED_AT, now);

            id = db.insert(DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, null, cv);
            if (id != -1) {
                tx.setId(id);
                db.setTransactionSuccessful();
                dbHelper.logChange("INSERT_SUPPLIER_TX", DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, id,
                        String.format(Locale.US, "معاملة مورد %d: %.2f", tx.getSupplierId(), tx.getAmount()));
            }
        } finally {
            db.endTransaction();
        }
        return id;
    }

    public List<SupplierTransaction> getSupplierTransactions(long supplierId, String typeFilter) {
        List<SupplierTransaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String selection = DatabaseHelper.COL_ST_SUPPLIER_ID + " = ?";
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(supplierId));

        if (typeFilter != null && !typeFilter.trim().isEmpty() && !"ALL".equalsIgnoreCase(typeFilter)) {
            selection += " AND " + DatabaseHelper.COL_ST_TYPE + " = ?";
            args.add(typeFilter);
        }

        Cursor c = db.query(DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS, null,
                selection, args.toArray(new String[0]),
                null, null, DatabaseHelper.COL_ST_MILLIS + " DESC, " + DatabaseHelper.COL_ST_ID + " DESC");
        if (c != null) {
            while (c.moveToNext()) {
                SupplierTransaction tx = new SupplierTransaction();
                tx.setId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_ID)));
                tx.setSupplierId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_SUPPLIER_ID)));
                tx.setType(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_TYPE)));
                tx.setAmount(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_AMOUNT)));
                tx.setPaymentMethod(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_PAYMENT_METHOD)));
                tx.setTransactionDate(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_DATE)));
                tx.setTransactionMillis(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_MILLIS)));
                tx.setNote(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_NOTE)));
                tx.setReceiptImagePath(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_RECEIPT_PATH)));
                tx.setRunningBalance(c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_RUNNING_BALANCE)));
                tx.setCreatedAt(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ST_CREATED_AT)));
                list.add(tx);
            }
            c.close();
        }
        return list;
    }

    public double getTotalSupplierObligations() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT COALESCE(SUM(MAX(0, "
                + "COALESCE((SELECT SUM(t1." + DatabaseHelper.COL_ST_AMOUNT + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS + " t1 "
                + " WHERE t1." + DatabaseHelper.COL_ST_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID
                + " AND t1." + DatabaseHelper.COL_ST_TYPE + " = '" + SupplierTransaction.TYPE_GOODS_RECEIVED + "'), 0) - "
                + "COALESCE((SELECT SUM(t2." + DatabaseHelper.COL_ST_AMOUNT + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS + " t2 "
                + " WHERE t2." + DatabaseHelper.COL_ST_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID
                + " AND t2." + DatabaseHelper.COL_ST_TYPE + " = '" + SupplierTransaction.TYPE_PAYMENT + "'), 0)"
                + ")), 0) FROM " + DatabaseHelper.TABLE_SUPPLIERS + " s";
        Cursor c = db.rawQuery(sql, null);
        double total = 0.0;
        if (c != null) {
            if (c.moveToFirst() && !c.isNull(0)) {
                total = Math.max(0.0, c.getDouble(0));
            }
            c.close();
        }
        return total;
    }

    private double querySupplierOutstandingBalance(SQLiteDatabase db, long supplierId) {
        String sql = "SELECT "
                + "COALESCE(SUM(CASE WHEN " + DatabaseHelper.COL_ST_TYPE + " = ? THEN " + DatabaseHelper.COL_ST_AMOUNT + " ELSE 0 END), 0) - "
                + "COALESCE(SUM(CASE WHEN " + DatabaseHelper.COL_ST_TYPE + " = ? THEN " + DatabaseHelper.COL_ST_AMOUNT + " ELSE 0 END), 0) "
                + "FROM " + DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS
                + " WHERE " + DatabaseHelper.COL_ST_SUPPLIER_ID + " = ?";
        Cursor c = db.rawQuery(sql, new String[]{
                SupplierTransaction.TYPE_GOODS_RECEIVED,
                SupplierTransaction.TYPE_PAYMENT,
                String.valueOf(supplierId)
        });
        double balance = 0.0;
        if (c != null) {
            if (c.moveToFirst() && !c.isNull(0)) {
                balance = Math.max(0.0, c.getDouble(0));
            }
            c.close();
        }
        return balance;
    }

    private String buildSupplierAggregateQuery() {
        return "SELECT s.*, "
                + "COALESCE((SELECT SUM(t1." + DatabaseHelper.COL_ST_AMOUNT + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS + " t1 "
                + " WHERE t1." + DatabaseHelper.COL_ST_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID
                + " AND t1." + DatabaseHelper.COL_ST_TYPE + " = '" + SupplierTransaction.TYPE_GOODS_RECEIVED + "'), 0) AS total_goods_received, "
                + "COALESCE((SELECT SUM(t2." + DatabaseHelper.COL_ST_AMOUNT + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS + " t2 "
                + " WHERE t2." + DatabaseHelper.COL_ST_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID
                + " AND t2." + DatabaseHelper.COL_ST_TYPE + " = '" + SupplierTransaction.TYPE_PAYMENT + "'), 0) AS total_paid_tx, "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_AMOUNT_PAID + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID + "), 0) AS total_paid_batches, "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_SUPPLIED_QTY + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID + "), 0) AS total_supplied_qty, "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_SOLD_QTY + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID + "), 0) AS total_sold_qty, "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_REMAINING_QTY + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID + "), 0) AS total_unsold_qty, "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_TOTAL_COST + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID + "), 0) AS total_purchase_value, "
                + "COALESCE((SELECT SUM(sp." + DatabaseHelper.COL_SP_PAYABLE_GENERATED + ") FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES + " sp "
                + " WHERE sp." + DatabaseHelper.COL_SP_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID + "), 0) AS total_payable, "
                + "(SELECT COUNT(DISTINCT pid) FROM ("
                + " SELECT " + DatabaseHelper.COL_SP_PRODUCT_ID + " AS pid FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES
                + " WHERE " + DatabaseHelper.COL_SP_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID
                + " UNION SELECT " + DatabaseHelper.COL_PROD_ID + " AS pid FROM " + DatabaseHelper.TABLE_PRODUCTS
                + " WHERE " + DatabaseHelper.COL_PROD_SUPPLIER_ID + " = s." + DatabaseHelper.COL_SUP_ID
                + ")) AS linked_products_count "
                + "FROM " + DatabaseHelper.TABLE_SUPPLIERS + " s";
    }

    private Supplier parseSupplierCursor(Cursor c) {
        Supplier s = new Supplier();
        s.setId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SUP_ID)));
        s.setFullName(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SUP_NAME)));
        s.setPhone(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SUP_PHONE)));
        s.setCompanyName(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SUP_COMPANY)));
        s.setAddress(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SUP_ADDRESS)));
        s.setExtraContact(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SUP_EXTRA_CONTACT)));
        s.setPaymentTerm(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SUP_PAYMENT_TERM)));
        int modeIdx = c.getColumnIndex(DatabaseHelper.COL_SUP_PAYMENT_MODE);
        if (modeIdx >= 0 && !c.isNull(modeIdx)) {
            s.setPaymentMode(c.getString(modeIdx));
        }
        int activeIdx = c.getColumnIndex(DatabaseHelper.COL_SUP_IS_ACTIVE);
        if (activeIdx >= 0 && !c.isNull(activeIdx)) {
            s.setActive(c.getInt(activeIdx) != 0);
        }
        s.setNotes(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_SUP_NOTES)));
        s.setCreatedAt(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_SUP_CREATED_AT)));

        double totalGoods = c.getDouble(c.getColumnIndexOrThrow("total_goods_received"));
        double totalPaidTx = c.getDouble(c.getColumnIndexOrThrow("total_paid_tx"));
        double totalPaidBatches = c.getDouble(c.getColumnIndexOrThrow("total_paid_batches"));
        int suppliedQty = c.getInt(c.getColumnIndexOrThrow("total_supplied_qty"));
        int soldQty = c.getInt(c.getColumnIndexOrThrow("total_sold_qty"));
        int unsoldQty = c.getInt(c.getColumnIndexOrThrow("total_unsold_qty"));
        double purchaseVal = c.getDouble(c.getColumnIndexOrThrow("total_purchase_value"));
        double payableVal = c.getDouble(c.getColumnIndexOrThrow("total_payable"));

        s.setTotalGoodsReceived(totalGoods);
        s.setTotalSuppliedQty(suppliedQty);
        s.setTotalSoldQty(soldQty);
        s.setTotalUnsoldQty(unsoldQty);
        s.setTotalPurchaseValue(purchaseVal);
        s.setTotalPayable(payableVal);
        s.setTotalPaid((suppliedQty > 0 || purchaseVal > 0) ? totalPaidBatches : totalPaidTx);
        s.setLinkedProductsCount(c.getInt(c.getColumnIndexOrThrow("linked_products_count")));
        return s;
    }

    private ContentValues buildSupplierValues(Supplier s) {
        ContentValues cv = new ContentValues();
        cv.put(DatabaseHelper.COL_SUP_NAME, s.getFullName());
        cv.put(DatabaseHelper.COL_SUP_PHONE, s.getPhone());
        cv.put(DatabaseHelper.COL_SUP_COMPANY, s.getCompanyName());
        cv.put(DatabaseHelper.COL_SUP_ADDRESS, s.getAddress());
        cv.put(DatabaseHelper.COL_SUP_EXTRA_CONTACT, s.getExtraContact());
        cv.put(DatabaseHelper.COL_SUP_PAYMENT_TERM, s.getPaymentTerm());
        cv.put(DatabaseHelper.COL_SUP_PAYMENT_MODE, s.getPaymentMode());
        cv.put(DatabaseHelper.COL_SUP_IS_ACTIVE, s.isActive() ? 1 : 0);
        cv.put(DatabaseHelper.COL_SUP_NOTES, s.getNotes());
        return cv;
    }
}
