package com.client.mystore.database;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.client.mystore.models.Product;
import com.client.mystore.models.SupplierTransaction;

import java.util.ArrayList;
import java.util.List;

/**
 * Read-only analytics & dashboard KPI query helper with divide-by-zero protection.
 */
public class AnalyticsDao {

    private final DatabaseHelper dbHelper;

    public AnalyticsDao(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    public AnalyticsDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public static class PeriodKpis {
        public double totalRevenue;
        public double netProfit;
        public int salesCount;
        public double averageTicket;
        public double totalCollected;
        public double unpaidReceivables;
        public double marginPercent;
    }

    public static class ChartPoint {
        public int bucketIndex;
        public double revenue;
        public double profit;
    }

    public static class TopProductStat {
        public long productId;
        public String productName;
        public int unitsSold;
        public double revenue;
    }

    public static class DashboardSummary {
        public PeriodKpis periodKpis;
        public double inventoryValue;
        public double supplierObligations;
        public int lowStockCount;
        public int outOfStockCount;
        public List<TopProductStat> topProducts = new ArrayList<>();
        public List<ChartPoint> chartSeries = new ArrayList<>();
    }

    public static double computeAverageTicket(double totalRevenue, int salesCount) {
        if (salesCount <= 0) return 0.0;
        return totalRevenue / salesCount;
    }

    public static double computeMarginPercent(double profit, double revenue) {
        if (revenue <= 0.0001) return 0.0;
        return (profit / revenue) * 100.0;
    }

    public static int bucketIndexForTimestamp(long ts, long startMillis, long endMillis, int bucketCount) {
        if (bucketCount <= 1 || endMillis <= startMillis) return 0;
        if (ts <= startMillis) return 0;
        if (ts >= endMillis) return bucketCount - 1;
        long span = endMillis - startMillis;
        int idx = (int) (((ts - startMillis) * bucketCount) / span);
        return Math.max(0, Math.min(bucketCount - 1, idx));
    }

    public PeriodKpis getPeriodKpis(long startMillis, long endMillis) {
        PeriodKpis kpis = new PeriodKpis();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        String invSql = "SELECT COALESCE(SUM(" + DatabaseHelper.COL_SI_TOTAL_NET + "), 0), "
                + "COUNT(*), "
                + "COALESCE(SUM(" + DatabaseHelper.COL_SI_AMOUNT_PAID + "), 0), "
                + "COALESCE(SUM(MAX(0, " + DatabaseHelper.COL_SI_TOTAL_NET + " - " + DatabaseHelper.COL_SI_AMOUNT_PAID + ")), 0) "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICES
                + " WHERE " + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " >= ? AND "
                + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " <= ?";
        Cursor c = db.rawQuery(invSql, new String[]{String.valueOf(startMillis), String.valueOf(endMillis)});
        if (c != null) {
            if (c.moveToFirst()) {
                kpis.totalRevenue = c.getDouble(0);
                kpis.salesCount = c.getInt(1);
                kpis.totalCollected = c.getDouble(2);
                kpis.unpaidReceivables = c.getDouble(3);
            }
            c.close();
        }

        String cogsSql = "SELECT COALESCE(SUM(ii." + DatabaseHelper.COL_SII_UNIT_COST + " * ii." + DatabaseHelper.COL_SII_QTY + "), 0) "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " ii "
                + "INNER JOIN " + DatabaseHelper.TABLE_SALES_INVOICES + " si ON ii." + DatabaseHelper.COL_SII_INVOICE_ID + " = si." + DatabaseHelper.COL_SI_ID
                + " WHERE si." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " >= ? AND si." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " <= ?";
        double totalCogs = 0.0;
        Cursor c2 = db.rawQuery(cogsSql, new String[]{String.valueOf(startMillis), String.valueOf(endMillis)});
        if (c2 != null) {
            if (c2.moveToFirst()) {
                totalCogs = c2.getDouble(0);
            }
            c2.close();
        }

        kpis.netProfit = kpis.totalRevenue - totalCogs;
        kpis.averageTicket = computeAverageTicket(kpis.totalRevenue, kpis.salesCount);
        kpis.marginPercent = computeMarginPercent(kpis.netProfit, kpis.totalRevenue);
        return kpis;
    }

    public List<ChartPoint> getSalesChartSeries(long startMillis, long endMillis, int bucketCount) {
        int safeBuckets = Math.max(1, bucketCount);
        List<ChartPoint> points = new ArrayList<>(safeBuckets);
        for (int i = 0; i < safeBuckets; i++) {
            ChartPoint pt = new ChartPoint();
            pt.bucketIndex = i;
            points.add(pt);
        }

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT si." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + ", si." + DatabaseHelper.COL_SI_TOTAL_NET + ", "
                + "COALESCE((SELECT SUM(ii." + DatabaseHelper.COL_SII_UNIT_COST + " * ii." + DatabaseHelper.COL_SII_QTY + ") "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " ii WHERE ii." + DatabaseHelper.COL_SII_INVOICE_ID + " = si." + DatabaseHelper.COL_SI_ID + "), 0) AS cogs "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICES + " si "
                + "WHERE si." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " >= ? AND si." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " <= ?";
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(startMillis), String.valueOf(endMillis)});
        if (c != null) {
            while (c.moveToNext()) {
                long ts = c.getLong(0);
                double rev = c.getDouble(1);
                double cogs = c.getDouble(2);
                int idx = bucketIndexForTimestamp(ts, startMillis, endMillis, safeBuckets);
                ChartPoint pt = points.get(idx);
                pt.revenue += rev;
                pt.profit += (rev - cogs);
            }
            c.close();
        }
        return points;
    }

    public List<TopProductStat> getTopSellingProducts(long startMillis, long endMillis, int limit) {
        List<TopProductStat> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT COALESCE(ii." + DatabaseHelper.COL_SII_PRODUCT_ID + ", 0), "
                + "ii." + DatabaseHelper.COL_SII_PRODUCT_NAME + ", "
                + "SUM(ii." + DatabaseHelper.COL_SII_QTY + ") AS units_sold, "
                + "SUM(ii." + DatabaseHelper.COL_SII_LINE_TOTAL + ") AS revenue "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " ii "
                + "INNER JOIN " + DatabaseHelper.TABLE_SALES_INVOICES + " si ON ii." + DatabaseHelper.COL_SII_INVOICE_ID + " = si." + DatabaseHelper.COL_SI_ID
                + " WHERE si." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " >= ? AND si." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " <= ? "
                + "GROUP BY COALESCE(ii." + DatabaseHelper.COL_SII_PRODUCT_ID + ", 0), ii." + DatabaseHelper.COL_SII_PRODUCT_NAME
                + " ORDER BY units_sold DESC, revenue DESC LIMIT ?";
        Cursor c = db.rawQuery(sql, new String[]{
                String.valueOf(startMillis), String.valueOf(endMillis), String.valueOf(Math.max(1, limit))
        });
        if (c != null) {
            while (c.moveToNext()) {
                TopProductStat stat = new TopProductStat();
                stat.productId = c.getLong(0);
                stat.productName = c.getString(1);
                stat.unitsSold = c.getInt(2);
                stat.revenue = c.getDouble(3);
                list.add(stat);
            }
            c.close();
        }
        return list;
    }

    public int getOutOfStockCount() {
        return querySingleInt("SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_PRODUCTS
                + " WHERE " + DatabaseHelper.COL_PROD_STOCK_QTY + " <= 0");
    }

    public int getLowStockCount() {
        return querySingleInt("SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_PRODUCTS
                + " WHERE " + DatabaseHelper.COL_PROD_STOCK_QTY + " > 0 AND "
                + DatabaseHelper.COL_PROD_MIN_STOCK_ALERT + " > 0 AND "
                + DatabaseHelper.COL_PROD_STOCK_QTY + " <= " + DatabaseHelper.COL_PROD_MIN_STOCK_ALERT);
    }

    public double getTotalInventoryValue() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COALESCE(SUM(" + DatabaseHelper.COL_PROD_PURCHASE_PRICE
                + " * MAX(0, " + DatabaseHelper.COL_PROD_STOCK_QTY + ")), 0) FROM " + DatabaseHelper.TABLE_PRODUCTS, null);
        double value = 0.0;
        if (c != null) {
            if (c.moveToFirst()) value = c.getDouble(0);
            c.close();
        }
        return value;
    }

    public double getTotalSupplierObligations() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT COALESCE(SUM(MAX(0, received - paid)), 0) FROM ("
                + "SELECT "
                + "COALESCE(SUM(CASE WHEN " + DatabaseHelper.COL_ST_TYPE + " = '" + SupplierTransaction.TYPE_GOODS_RECEIVED + "' THEN " + DatabaseHelper.COL_ST_AMOUNT + " ELSE 0 END), 0) AS received, "
                + "COALESCE(SUM(CASE WHEN " + DatabaseHelper.COL_ST_TYPE + " = '" + SupplierTransaction.TYPE_PAYMENT + "' THEN " + DatabaseHelper.COL_ST_AMOUNT + " ELSE 0 END), 0) AS paid "
                + "FROM " + DatabaseHelper.TABLE_SUPPLIER_TRANSACTIONS
                + " GROUP BY " + DatabaseHelper.COL_ST_SUPPLIER_ID + ")";
        Cursor c = db.rawQuery(sql, null);
        double total = 0.0;
        if (c != null) {
            if (c.moveToFirst()) total = c.getDouble(0);
            c.close();
        }
        return total;
    }

    public List<Product> getLowStockProducts(int limit) {
        List<Product> all = dbHelper.searchProducts(null, 0, false);
        List<Product> low = new ArrayList<>();
        for (Product p : all) {
            if (p.isOutOfStock() || p.isLowStock()) {
                low.add(p);
                if (low.size() >= limit) break;
            }
        }
        return low;
    }

    public List<Product> getStagnantProducts(int daysThreshold, int limit) {
        long cutoffMillis = System.currentTimeMillis() - (Math.max(1, daysThreshold) * 86400000L);
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT p." + DatabaseHelper.COL_PROD_ID + " FROM " + DatabaseHelper.TABLE_PRODUCTS + " p "
                + "WHERE p." + DatabaseHelper.COL_PROD_STOCK_QTY + " > 0 "
                + "AND NOT EXISTS (SELECT 1 FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " ii "
                + "INNER JOIN " + DatabaseHelper.TABLE_SALES_INVOICES + " si ON ii." + DatabaseHelper.COL_SII_INVOICE_ID + " = si." + DatabaseHelper.COL_SI_ID
                + " WHERE ii." + DatabaseHelper.COL_SII_PRODUCT_ID + " = p." + DatabaseHelper.COL_PROD_ID
                + " AND si." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " >= ?) "
                + "ORDER BY p." + DatabaseHelper.COL_PROD_STOCK_QTY + " DESC LIMIT ?";
        List<Product> list = new ArrayList<>();
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(cutoffMillis), String.valueOf(Math.max(1, limit))});
        if (c != null) {
            while (c.moveToNext()) {
                Product p = dbHelper.getProductById(c.getLong(0));
                if (p != null) list.add(p);
            }
            c.close();
        }
        return list;
    }

    public DashboardSummary getDashboardSummary(long startMillis, long endMillis, int chartBuckets) {
        DashboardSummary summary = new DashboardSummary();
        summary.periodKpis = getPeriodKpis(startMillis, endMillis);
        summary.inventoryValue = getTotalInventoryValue();
        summary.supplierObligations = getTotalSupplierObligations();
        summary.lowStockCount = getLowStockCount();
        summary.outOfStockCount = getOutOfStockCount();
        summary.topProducts = getTopSellingProducts(startMillis, endMillis, 4);
        summary.chartSeries = getSalesChartSeries(startMillis, endMillis, chartBuckets);
        return summary;
    }

    private int querySingleInt(String sql) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery(sql, null);
        int count = 0;
        if (c != null) {
            if (c.moveToFirst()) count = c.getInt(0);
            c.close();
        }
        return count;
    }
}
