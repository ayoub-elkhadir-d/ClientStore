package com.client.mystore.database;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.client.mystore.views.SalesProfitSplineChartView.ChartPoint;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Aggregation DAO for the executive Analytics Dashboard (Stitch S-01).
 */
public class DashboardDao {

    public static final int TIMEFRAME_DAILY = 0;
    public static final int TIMEFRAME_WEEKLY = 1;
    public static final int TIMEFRAME_MONTHLY = 2;
    public static final int TIMEFRAME_YEARLY = 3;

    public static class DashboardKpis {
        public final double totalSales;
        public final double netProfit;
        public final int invoiceCount;
        public final double amountCollected;
        public final double collectionRate;

        public DashboardKpis(double totalSales, double netProfit, int invoiceCount, double amountCollected) {
            this.totalSales = totalSales;
            this.netProfit = netProfit;
            this.invoiceCount = invoiceCount;
            this.amountCollected = amountCollected;
            this.collectionRate = totalSales > 0.0
                    ? Math.min(100.0, Math.max(0.0, (amountCollected / totalSales) * 100.0))
                    : 0.0;
        }
    }

    public static class TopProductStat {
        public final long productId;
        public final String name;
        public final int unitsSold;
        public final double revenue;

        public TopProductStat(long productId, String name, int unitsSold, double revenue) {
            this.productId = productId;
            this.name = name != null ? name : "";
            this.unitsSold = unitsSold;
            this.revenue = revenue;
        }
    }

    public static class LowStockItem {
        public final long productId;
        public final String name;
        public final int stockQty;
        public final int minAlert;

        public LowStockItem(long productId, String name, int stockQty, int minAlert) {
            this.productId = productId;
            this.name = name != null ? name : "";
            this.stockQty = stockQty;
            this.minAlert = minAlert;
        }
    }

    public static class StagnantItem {
        public final long productId;
        public final String name;
        public final int stockQty;

        public StagnantItem(long productId, String name, int stockQty) {
            this.productId = productId;
            this.name = name != null ? name : "";
            this.stockQty = stockQty;
        }
    }

    private final DatabaseHelper dbHelper;

    public DashboardDao(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    public DashboardDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public DashboardKpis getKpis(long startMillis, long endMillis) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        double totalSales = 0.0;
        double amountCollected = 0.0;
        double totalDiscounts = 0.0;
        int invoiceCount = 0;

        String sql = "SELECT COUNT(*), COALESCE(SUM(" + DatabaseHelper.COL_SI_TOTAL_NET + "), 0), "
                + "COALESCE(SUM(" + DatabaseHelper.COL_SI_AMOUNT_PAID + "), 0), "
                + "COALESCE(SUM(" + DatabaseHelper.COL_SI_DISCOUNT_AMOUNT + "), 0) "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICES
                + " WHERE " + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " BETWEEN ? AND ?";

        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(startMillis), String.valueOf(endMillis)});
        if (c != null) {
            if (c.moveToFirst()) {
                invoiceCount = c.getInt(0);
                totalSales = c.getDouble(1);
                amountCollected = c.getDouble(2);
                totalDiscounts = c.getDouble(3);
            }
            c.close();
        }

        double grossMargin = 0.0;
        String profitSql = "SELECT COALESCE(SUM((i." + DatabaseHelper.COL_SII_UNIT_PRICE_APP
                + " - i." + DatabaseHelper.COL_SII_UNIT_COST + ") * i." + DatabaseHelper.COL_SII_QTY + "), 0) "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " i "
                + "INNER JOIN " + DatabaseHelper.TABLE_SALES_INVOICES + " s "
                + "ON i." + DatabaseHelper.COL_SII_INVOICE_ID + " = s." + DatabaseHelper.COL_SI_ID + " "
                + "WHERE s." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " BETWEEN ? AND ?";

        Cursor pc = db.rawQuery(profitSql, new String[]{String.valueOf(startMillis), String.valueOf(endMillis)});
        if (pc != null) {
            if (pc.moveToFirst()) {
                grossMargin = pc.getDouble(0);
            }
            pc.close();
        }

        double netProfit = grossMargin - totalDiscounts;
        return new DashboardKpis(totalSales, netProfit, invoiceCount, amountCollected);
    }

    public List<ChartPoint> getChartPoints(int timeframe) {
        List<ChartPoint> points = new ArrayList<>();
        Calendar cal = Calendar.getInstance();
        SimpleDateFormat dayFmt = new SimpleDateFormat("dd/MM", Locale.US);
        SimpleDateFormat monthFmt = new SimpleDateFormat("MM/yy", Locale.US);
        SimpleDateFormat yearFmt = new SimpleDateFormat("yyyy", Locale.US);

        if (timeframe == TIMEFRAME_DAILY) {
            for (int i = 6; i >= 0; i--) {
                Calendar day = (Calendar) cal.clone();
                day.add(Calendar.DAY_OF_YEAR, -i);
                long start = startOfDay(day);
                long end = endOfDay(day);
                DashboardKpis k = getKpis(start, end);
                points.add(new ChartPoint(dayFmt.format(new Date(start)), k.totalSales, k.netProfit));
            }
        } else if (timeframe == TIMEFRAME_WEEKLY) {
            for (int i = 3; i >= 0; i--) {
                Calendar endCal = (Calendar) cal.clone();
                endCal.add(Calendar.DAY_OF_YEAR, -(i * 7));
                Calendar startCal = (Calendar) endCal.clone();
                startCal.add(Calendar.DAY_OF_YEAR, -6);
                long start = startOfDay(startCal);
                long end = endOfDay(endCal);
                DashboardKpis k = getKpis(start, end);
                points.add(new ChartPoint("W" + (4 - i), k.totalSales, k.netProfit));
            }
        } else if (timeframe == TIMEFRAME_MONTHLY) {
            for (int i = 5; i >= 0; i--) {
                Calendar m = (Calendar) cal.clone();
                m.add(Calendar.MONTH, -i);
                m.set(Calendar.DAY_OF_MONTH, 1);
                long start = startOfDay(m);
                m.set(Calendar.DAY_OF_MONTH, m.getActualMaximum(Calendar.DAY_OF_MONTH));
                long end = endOfDay(m);
                DashboardKpis k = getKpis(start, end);
                points.add(new ChartPoint(monthFmt.format(new Date(start)), k.totalSales, k.netProfit));
            }
        } else {
            for (int i = 2; i >= 0; i--) {
                Calendar y = (Calendar) cal.clone();
                y.add(Calendar.YEAR, -i);
                y.set(Calendar.MONTH, Calendar.JANUARY);
                y.set(Calendar.DAY_OF_MONTH, 1);
                long start = startOfDay(y);
                y.set(Calendar.MONTH, Calendar.DECEMBER);
                y.set(Calendar.DAY_OF_MONTH, 31);
                long end = endOfDay(y);
                DashboardKpis k = getKpis(start, end);
                points.add(new ChartPoint(yearFmt.format(new Date(start)), k.totalSales, k.netProfit));
            }
        }
        return points;
    }

    /**
     * Efficiently computes an adaptive chart series for any of the 10 date ranges using
     * at most 2 bounded SQLite range queries (invoices + invoice line-item margins).
     */
    public List<ChartPoint> getAdaptiveChartSeries(com.client.mystore.models.ChartSettingsConfig config) {
        if (config == null) config = new com.client.mystore.models.ChartSettingsConfig();
        long[] bounds = resolveDateRangeBounds(config);
        long startMillis = bounds[0];
        long endMillis = bounds[1];

        long spanDays = Math.max(1L, (endMillis - startMillis) / 86_400_000L + 1L);
        final int BUCKET_HOUR = 0, BUCKET_DAY = 1, BUCKET_WEEK = 2, BUCKET_MONTH = 3;
        int grouping;
        if (config.dateRange == com.client.mystore.models.ChartSettingsConfig.RANGE_TODAY || spanDays <= 2) {
            grouping = BUCKET_HOUR;
        } else if (spanDays <= 35) {
            grouping = BUCKET_DAY;
        } else if (spanDays <= 150) {
            grouping = BUCKET_WEEK;
        } else {
            grouping = BUCKET_MONTH;
        }

        List<long[]> bucketRanges = new ArrayList<>();
        List<String> bucketLabels = new ArrayList<>();
        SimpleDateFormat hourFmt = new SimpleDateFormat("HH:00", Locale.US);
        SimpleDateFormat dayFmt = new SimpleDateFormat("dd/MM", Locale.US);
        SimpleDateFormat monthFmt = new SimpleDateFormat("MM/yy", Locale.US);

        Calendar cur = Calendar.getInstance();
        cur.setTimeInMillis(startMillis);

        while (cur.getTimeInMillis() <= endMillis && bucketRanges.size() < 64) {
            long bStart = cur.getTimeInMillis();
            long bEnd;
            String label;
            if (grouping == BUCKET_HOUR) {
                cur.set(Calendar.MINUTE, 59);
                cur.set(Calendar.SECOND, 59);
                cur.set(Calendar.MILLISECOND, 999);
                bEnd = Math.min(endMillis, cur.getTimeInMillis());
                label = hourFmt.format(new Date(bStart));
                cur.add(Calendar.HOUR_OF_DAY, 1);
                cur.set(Calendar.MINUTE, 0);
                cur.set(Calendar.SECOND, 0);
                cur.set(Calendar.MILLISECOND, 0);
            } else if (grouping == BUCKET_DAY) {
                bEnd = Math.min(endMillis, endOfDay(cur));
                label = dayFmt.format(new Date(bStart));
                cur.add(Calendar.DAY_OF_YEAR, 1);
                cur.setTimeInMillis(startOfDay(cur));
            } else if (grouping == BUCKET_WEEK) {
                Calendar wEnd = (Calendar) cur.clone();
                wEnd.add(Calendar.DAY_OF_YEAR, 6);
                bEnd = Math.min(endMillis, endOfDay(wEnd));
                label = dayFmt.format(new Date(bStart));
                cur.add(Calendar.DAY_OF_YEAR, 7);
                cur.setTimeInMillis(startOfDay(cur));
            } else {
                cur.set(Calendar.DAY_OF_MONTH, 1);
                bStart = Math.max(startMillis, startOfDay(cur));
                cur.set(Calendar.DAY_OF_MONTH, cur.getActualMaximum(Calendar.DAY_OF_MONTH));
                bEnd = Math.min(endMillis, endOfDay(cur));
                label = monthFmt.format(new Date(bStart));
                cur.add(Calendar.DAY_OF_MONTH, 1);
                cur.setTimeInMillis(startOfDay(cur));
            }
            bucketRanges.add(new long[]{bStart, bEnd});
            bucketLabels.add(label);
        }

        int n = bucketRanges.size();
        double[] salesArr = new double[n];
        double[] collectedArr = new double[n];
        double[] discountArr = new double[n];
        double[] marginArr = new double[n];
        int[] countArr = new int[n];

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String invSql = "SELECT " + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + ", "
                + DatabaseHelper.COL_SI_TOTAL_NET + ", "
                + DatabaseHelper.COL_SI_AMOUNT_PAID + ", "
                + DatabaseHelper.COL_SI_DISCOUNT_AMOUNT
                + " FROM " + DatabaseHelper.TABLE_SALES_INVOICES
                + " WHERE " + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " BETWEEN ? AND ?";
        Cursor ic = db.rawQuery(invSql, new String[]{String.valueOf(startMillis), String.valueOf(endMillis)});
        if (ic != null) {
            while (ic.moveToNext()) {
                long ts = ic.getLong(0);
                int idx = findBucketIndex(bucketRanges, ts);
                if (idx >= 0) {
                    countArr[idx]++;
                    salesArr[idx] += ic.getDouble(1);
                    collectedArr[idx] += ic.getDouble(2);
                    discountArr[idx] += ic.getDouble(3);
                }
            }
            ic.close();
        }

        String marginSql = "SELECT s." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + ", "
                + "COALESCE(SUM((i." + DatabaseHelper.COL_SII_UNIT_PRICE_APP
                + " - i." + DatabaseHelper.COL_SII_UNIT_COST + ") * i." + DatabaseHelper.COL_SII_QTY + "), 0) "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " i "
                + "INNER JOIN " + DatabaseHelper.TABLE_SALES_INVOICES + " s "
                + "ON i." + DatabaseHelper.COL_SII_INVOICE_ID + " = s." + DatabaseHelper.COL_SI_ID + " "
                + "WHERE s." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " BETWEEN ? AND ? "
                + "GROUP BY s." + DatabaseHelper.COL_SI_ID;
        Cursor mc = db.rawQuery(marginSql, new String[]{String.valueOf(startMillis), String.valueOf(endMillis)});
        if (mc != null) {
            while (mc.moveToNext()) {
                long ts = mc.getLong(0);
                int idx = findBucketIndex(bucketRanges, ts);
                if (idx >= 0) {
                    marginArr[idx] += mc.getDouble(1);
                }
            }
            mc.close();
        }

        List<ChartPoint> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double netProfit = marginArr[i] - discountArr[i];
            double outstanding = Math.max(0.0, salesArr[i] - collectedArr[i]);
            out.add(new ChartPoint(bucketLabels.get(i), salesArr[i], netProfit, countArr[i], collectedArr[i], outstanding));
        }
        return out;
    }

    public static long[] resolveDateRangeBounds(com.client.mystore.models.ChartSettingsConfig config) {
        Calendar now = Calendar.getInstance();
        long start, end;
        switch (config.dateRange) {
            case com.client.mystore.models.ChartSettingsConfig.RANGE_TODAY:
                start = startOfDay(now);
                end = endOfDay(now);
                break;
            case com.client.mystore.models.ChartSettingsConfig.RANGE_THIS_MONTH: {
                Calendar s = (Calendar) now.clone();
                s.set(Calendar.DAY_OF_MONTH, 1);
                start = startOfDay(s);
                end = endOfDay(now);
                break;
            }
            case com.client.mystore.models.ChartSettingsConfig.RANGE_LAST_MONTH: {
                Calendar s = (Calendar) now.clone();
                s.add(Calendar.MONTH, -1);
                s.set(Calendar.DAY_OF_MONTH, 1);
                start = startOfDay(s);
                s.set(Calendar.DAY_OF_MONTH, s.getActualMaximum(Calendar.DAY_OF_MONTH));
                end = endOfDay(s);
                break;
            }
            case com.client.mystore.models.ChartSettingsConfig.RANGE_LAST_30_DAYS: {
                Calendar s = (Calendar) now.clone();
                s.add(Calendar.DAY_OF_YEAR, -29);
                start = startOfDay(s);
                end = endOfDay(now);
                break;
            }
            case com.client.mystore.models.ChartSettingsConfig.RANGE_LAST_3_MONTHS: {
                Calendar s = (Calendar) now.clone();
                s.add(Calendar.MONTH, -3);
                start = startOfDay(s);
                end = endOfDay(now);
                break;
            }
            case com.client.mystore.models.ChartSettingsConfig.RANGE_LAST_6_MONTHS: {
                Calendar s = (Calendar) now.clone();
                s.add(Calendar.MONTH, -6);
                start = startOfDay(s);
                end = endOfDay(now);
                break;
            }
            case com.client.mystore.models.ChartSettingsConfig.RANGE_THIS_YEAR: {
                Calendar s = (Calendar) now.clone();
                s.set(Calendar.MONTH, Calendar.JANUARY);
                s.set(Calendar.DAY_OF_MONTH, 1);
                start = startOfDay(s);
                end = endOfDay(now);
                break;
            }
            case com.client.mystore.models.ChartSettingsConfig.RANGE_LAST_YEAR: {
                Calendar s = (Calendar) now.clone();
                s.add(Calendar.YEAR, -1);
                s.set(Calendar.MONTH, Calendar.JANUARY);
                s.set(Calendar.DAY_OF_MONTH, 1);
                start = startOfDay(s);
                s.set(Calendar.MONTH, Calendar.DECEMBER);
                s.set(Calendar.DAY_OF_MONTH, 31);
                end = endOfDay(s);
                break;
            }
            case com.client.mystore.models.ChartSettingsConfig.RANGE_CUSTOM:
                if (config.customStartMillis > 0 && config.customEndMillis >= config.customStartMillis) {
                    Calendar s = Calendar.getInstance();
                    s.setTimeInMillis(config.customStartMillis);
                    Calendar e = Calendar.getInstance();
                    e.setTimeInMillis(config.customEndMillis);
                    start = startOfDay(s);
                    end = endOfDay(e);
                } else {
                    Calendar s = (Calendar) now.clone();
                    s.add(Calendar.DAY_OF_YEAR, -6);
                    start = startOfDay(s);
                    end = endOfDay(now);
                }
                break;
            case com.client.mystore.models.ChartSettingsConfig.RANGE_LAST_7_DAYS:
            default: {
                Calendar s = (Calendar) now.clone();
                s.add(Calendar.DAY_OF_YEAR, -6);
                start = startOfDay(s);
                end = endOfDay(now);
                break;
            }
        }
        return new long[]{start, end};
    }

    private static int findBucketIndex(List<long[]> ranges, long ts) {
        for (int i = 0; i < ranges.size(); i++) {
            long[] r = ranges.get(i);
            if (ts >= r[0] && ts <= r[1]) return i;
        }
        return -1;
    }

    public List<TopProductStat> getTopProducts(long startMillis, long endMillis, int limit) {
        List<TopProductStat> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT COALESCE(i." + DatabaseHelper.COL_SII_PRODUCT_ID + ", -1), "
                + "i." + DatabaseHelper.COL_SII_PRODUCT_NAME + ", "
                + "COALESCE(SUM(i." + DatabaseHelper.COL_SII_QTY + "), 0) AS qty_sum, "
                + "COALESCE(SUM(i." + DatabaseHelper.COL_SII_LINE_TOTAL + "), 0) AS rev_sum "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " i "
                + "INNER JOIN " + DatabaseHelper.TABLE_SALES_INVOICES + " s "
                + "ON i." + DatabaseHelper.COL_SII_INVOICE_ID + " = s." + DatabaseHelper.COL_SI_ID + " "
                + "WHERE s." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " BETWEEN ? AND ? "
                + "GROUP BY i." + DatabaseHelper.COL_SII_PRODUCT_NAME + " "
                + "ORDER BY rev_sum DESC LIMIT ?";

        Cursor c = db.rawQuery(sql, new String[]{
                String.valueOf(startMillis), String.valueOf(endMillis), String.valueOf(limit)
        });
        if (c != null) {
            while (c.moveToNext()) {
                list.add(new TopProductStat(c.getLong(0), c.getString(1), c.getInt(2), c.getDouble(3)));
            }
            c.close();
        }
        return list;
    }

    public List<LowStockItem> getLowStockProducts(int limit) {
        List<LowStockItem> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT " + DatabaseHelper.COL_PROD_ID + ", "
                + DatabaseHelper.COL_PROD_NAME + ", "
                + DatabaseHelper.COL_PROD_STOCK_QTY + ", "
                + DatabaseHelper.COL_PROD_MIN_STOCK_ALERT + " "
                + "FROM " + DatabaseHelper.TABLE_PRODUCTS + " "
                + "WHERE " + DatabaseHelper.COL_PROD_STOCK_QTY + " <= " + DatabaseHelper.COL_PROD_MIN_STOCK_ALERT + " "
                + "ORDER BY " + DatabaseHelper.COL_PROD_STOCK_QTY + " ASC LIMIT ?";

        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(limit)});
        if (c != null) {
            while (c.moveToNext()) {
                list.add(new LowStockItem(c.getLong(0), c.getString(1), c.getInt(2), c.getInt(3)));
            }
            c.close();
        }
        return list;
    }

    public int getLowStockCount() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_PRODUCTS
                + " WHERE " + DatabaseHelper.COL_PROD_STOCK_QTY + " <= " + DatabaseHelper.COL_PROD_MIN_STOCK_ALERT;
        Cursor c = db.rawQuery(sql, null);
        int count = 0;
        if (c != null) {
            if (c.moveToFirst()) count = c.getInt(0);
            c.close();
        }
        return count;
    }

    public double getTotalInventoryValue() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT COALESCE(SUM(" + DatabaseHelper.COL_PROD_PURCHASE_PRICE
                + " * MAX(0, " + DatabaseHelper.COL_PROD_STOCK_QTY + ")), 0) FROM " + DatabaseHelper.TABLE_PRODUCTS;
        Cursor c = db.rawQuery(sql, null);
        double value = 0.0;
        if (c != null) {
            if (c.moveToFirst()) value = c.getDouble(0);
            c.close();
        }
        return value;
    }

    public List<StagnantItem> getStagnantProducts(int daysWindow, int limit) {
        List<StagnantItem> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        long cutoff = System.currentTimeMillis() - (daysWindow * 86_400_000L);
        String sql = "SELECT p." + DatabaseHelper.COL_PROD_ID + ", p." + DatabaseHelper.COL_PROD_NAME
                + ", p." + DatabaseHelper.COL_PROD_STOCK_QTY + " "
                + "FROM " + DatabaseHelper.TABLE_PRODUCTS + " p "
                + "WHERE p." + DatabaseHelper.COL_PROD_STOCK_QTY + " > 0 "
                + "AND p." + DatabaseHelper.COL_PROD_ID + " NOT IN ("
                + "SELECT DISTINCT i." + DatabaseHelper.COL_SII_PRODUCT_ID + " "
                + "FROM " + DatabaseHelper.TABLE_SALES_INVOICE_ITEMS + " i "
                + "INNER JOIN " + DatabaseHelper.TABLE_SALES_INVOICES + " s "
                + "ON i." + DatabaseHelper.COL_SII_INVOICE_ID + " = s." + DatabaseHelper.COL_SI_ID + " "
                + "WHERE i." + DatabaseHelper.COL_SII_PRODUCT_ID + " IS NOT NULL "
                + "AND s." + DatabaseHelper.COL_SI_CREATED_AT_MILLIS + " >= ?"
                + ") ORDER BY p." + DatabaseHelper.COL_PROD_STOCK_QTY + " DESC LIMIT ?";

        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(cutoff), String.valueOf(limit)});
        if (c != null) {
            while (c.moveToNext()) {
                list.add(new StagnantItem(c.getLong(0), c.getString(1), c.getInt(2)));
            }
            c.close();
        }
        return list;
    }

    public static class BatchSlice {
        public final int remainingQty;
        public final double unitCost;

        public BatchSlice(int remainingQty, double unitCost) {
            this.remainingQty = Math.max(0, remainingQty);
            this.unitCost = unitCost;
        }
    }

    public static class ProductInventoryInput {
        public final int stockQuantity;
        public final double fallbackPurchasePrice;
        public final double sellingPrice;
        public final List<BatchSlice> remainingBatches;

        public ProductInventoryInput(int stockQuantity, double fallbackPurchasePrice,
                                     double sellingPrice, List<BatchSlice> remainingBatches) {
            this.stockQuantity = Math.max(0, stockQuantity);
            this.fallbackPurchasePrice = fallbackPurchasePrice;
            this.sellingPrice = sellingPrice;
            this.remainingBatches = remainingBatches != null ? remainingBatches : new ArrayList<>();
        }
    }

    public static class InventoryIntelligence {
        public final int distinctProductTypes;
        public final int totalStockUnits;
        public final double inventoryCapital;
        public final double estimatedPotentialProfit;
        public final int lowStockCount;
        public final int outOfStockCount;
        public final int unknownCostUnits;
        public final int unknownCostProductCount;

        public InventoryIntelligence(int distinctProductTypes, int totalStockUnits,
                                     double inventoryCapital, double estimatedPotentialProfit,
                                     int lowStockCount, int outOfStockCount,
                                     int unknownCostUnits, int unknownCostProductCount) {
            this.distinctProductTypes = distinctProductTypes;
            this.totalStockUnits = totalStockUnits;
            this.inventoryCapital = inventoryCapital;
            this.estimatedPotentialProfit = estimatedPotentialProfit;
            this.lowStockCount = lowStockCount;
            this.outOfStockCount = outOfStockCount;
            this.unknownCostUnits = unknownCostUnits;
            this.unknownCostProductCount = unknownCostProductCount;
        }
    }

    public static class CategoryStockStat {
        public final String categoryName;
        public final int productTypes;
        public final int totalUnits;
        public final double stockValue;

        public CategoryStockStat(String categoryName, int productTypes, int totalUnits, double stockValue) {
            this.categoryName = categoryName != null ? categoryName : "";
            this.productTypes = productTypes;
            this.totalUnits = totalUnits;
            this.stockValue = stockValue;
        }
    }

    public static InventoryIntelligence computeInventoryIntelligence(
            List<ProductInventoryInput> products, int lowStockCount, int outOfStockCount) {
        int distinctTypes = products != null ? products.size() : 0;
        int totalUnits = 0;
        double capital = 0.0;
        double potentialProfit = 0.0;
        int unknownUnits = 0;
        int unknownProducts = 0;

        if (products != null) {
            for (ProductInventoryInput p : products) {
                totalUnits += p.stockQuantity;
                int batchUnits = 0;
                boolean hasUnknownCost = false;

                for (BatchSlice b : p.remainingBatches) {
                    if (b.remainingQty <= 0) continue;
                    batchUnits += b.remainingQty;
                    if (b.unitCost > 0.0) {
                        capital += b.remainingQty * b.unitCost;
                        if (p.sellingPrice > 0.0) {
                            potentialProfit += b.remainingQty * (p.sellingPrice - b.unitCost);
                        }
                    } else {
                        unknownUnits += b.remainingQty;
                        hasUnknownCost = true;
                    }
                }

                int unassigned = Math.max(0, p.stockQuantity - batchUnits);
                if (unassigned > 0) {
                    if (p.fallbackPurchasePrice > 0.0) {
                        capital += unassigned * p.fallbackPurchasePrice;
                        if (p.sellingPrice > 0.0) {
                            potentialProfit += unassigned * (p.sellingPrice - p.fallbackPurchasePrice);
                        }
                    } else {
                        unknownUnits += unassigned;
                        hasUnknownCost = true;
                    }
                }

                if (hasUnknownCost) {
                    unknownProducts++;
                }
            }
        }
        return new InventoryIntelligence(
                distinctTypes, totalUnits, capital, potentialProfit,
                lowStockCount, outOfStockCount, unknownUnits, unknownProducts);
    }

    public InventoryIntelligence getInventoryIntelligence() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        java.util.Map<Long, List<BatchSlice>> batchMap = new java.util.HashMap<>();
        Cursor bc = db.rawQuery(
                "SELECT " + DatabaseHelper.COL_SP_PRODUCT_ID + ", "
                        + DatabaseHelper.COL_SP_REMAINING_QTY + ", "
                        + DatabaseHelper.COL_SP_UNIT_COST
                        + " FROM " + DatabaseHelper.TABLE_SUPPLIER_PURCHASES
                        + " WHERE " + DatabaseHelper.COL_SP_REMAINING_QTY + " > 0", null);
        if (bc != null) {
            while (bc.moveToNext()) {
                long pid = bc.getLong(0);
                int rem = bc.getInt(1);
                double cost = bc.getDouble(2);
                List<BatchSlice> list = batchMap.get(pid);
                if (list == null) {
                    list = new ArrayList<>();
                    batchMap.put(pid, list);
                }
                list.add(new BatchSlice(rem, cost));
            }
            bc.close();
        }

        List<ProductInventoryInput> inputs = new ArrayList<>();
        int lowCount = 0;
        int outCount = 0;
        Cursor pc = db.rawQuery(
                "SELECT " + DatabaseHelper.COL_PROD_ID + ", "
                        + DatabaseHelper.COL_PROD_STOCK_QTY + ", "
                        + DatabaseHelper.COL_PROD_MIN_STOCK_ALERT + ", "
                        + DatabaseHelper.COL_PROD_PURCHASE_PRICE + ", "
                        + DatabaseHelper.COL_PROD_SELLING_PRICE
                        + " FROM " + DatabaseHelper.TABLE_PRODUCTS, null);
        if (pc != null) {
            while (pc.moveToNext()) {
                long pid = pc.getLong(0);
                int stock = Math.max(0, pc.getInt(1));
                int minAlert = pc.getInt(2);
                double buy = pc.getDouble(3);
                double sell = pc.getDouble(4);
                if (stock <= 0) {
                    outCount++;
                } else if (stock <= minAlert) {
                    lowCount++;
                }
                inputs.add(new ProductInventoryInput(stock, buy, sell, batchMap.get(pid)));
            }
            pc.close();
        }
        return computeInventoryIntelligence(inputs, lowCount, outCount);
    }

    public List<CategoryStockStat> getCategoryStockDistribution() {
        List<CategoryStockStat> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT COALESCE(NULLIF(TRIM(c." + DatabaseHelper.COL_CAT_NAME + "), ''), '') AS cat_name, "
                + "COUNT(p." + DatabaseHelper.COL_PROD_ID + ") AS product_types, "
                + "COALESCE(SUM(CASE WHEN p." + DatabaseHelper.COL_PROD_STOCK_QTY + " > 0 THEN p."
                + DatabaseHelper.COL_PROD_STOCK_QTY + " ELSE 0 END), 0) AS total_units, "
                + "COALESCE(SUM(CASE WHEN p." + DatabaseHelper.COL_PROD_STOCK_QTY + " > 0 THEN p."
                + DatabaseHelper.COL_PROD_STOCK_QTY + " * p." + DatabaseHelper.COL_PROD_SELLING_PRICE
                + " ELSE 0 END), 0) AS stock_value "
                + "FROM " + DatabaseHelper.TABLE_PRODUCTS + " p "
                + "LEFT JOIN " + DatabaseHelper.TABLE_CATEGORIES + " c ON p."
                + DatabaseHelper.COL_PROD_CATEGORY_ID + " = c." + DatabaseHelper.COL_CAT_ID + " "
                + "GROUP BY cat_name "
                + "ORDER BY total_units DESC, product_types DESC";
        Cursor c = db.rawQuery(sql, null);
        if (c != null) {
            while (c.moveToNext()) {
                list.add(new CategoryStockStat(c.getString(0), c.getInt(1), c.getInt(2), c.getDouble(3)));
            }
            c.close();
        }
        return list;
    }

    public int getSupplierCount() {
        return queryCount("SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_SUPPLIERS);
    }

    public int getCustomerCount() {
        return queryCount("SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_CREDITS);
    }

    public int getTotalCategoriesCount() {
        return queryCount("SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_CATEGORIES);
    }

    public double getOutstandingCustomerDebt() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(" + DatabaseHelper.COL_CREDIT_AMOUNT + "), 0) FROM "
                        + DatabaseHelper.TABLE_CREDITS + " WHERE " + DatabaseHelper.COL_CREDIT_IS_PAID + " = 0",
                null);
        double total = 0.0;
        if (c != null) {
            if (c.moveToFirst()) total = c.getDouble(0);
            c.close();
        }
        return total;
    }

    private int queryCount(String sql) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery(sql, null);
        int count = 0;
        if (c != null) {
            if (c.moveToFirst()) count = c.getInt(0);
            c.close();
        }
        return count;
    }

    public static long startOfDay(Calendar c) {
        Calendar copy = (Calendar) c.clone();
        copy.set(Calendar.HOUR_OF_DAY, 0);
        copy.set(Calendar.MINUTE, 0);
        copy.set(Calendar.SECOND, 0);
        copy.set(Calendar.MILLISECOND, 0);
        return copy.getTimeInMillis();
    }

    public static long endOfDay(Calendar c) {
        Calendar copy = (Calendar) c.clone();
        copy.set(Calendar.HOUR_OF_DAY, 23);
        copy.set(Calendar.MINUTE, 59);
        copy.set(Calendar.SECOND, 59);
        copy.set(Calendar.MILLISECOND, 999);
        return copy.getTimeInMillis();
    }
}
