package com.client.mystore.utils;

import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.SalesInvoiceItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;

/**
 * Pure accounting helper for computing internal realized profit for a Payment Receipt
 * using actual net sales amount and FIFO supplier batch allocations (with snapshot fallback).
 */
public final class ReceiptProfitCalculator {

    private ReceiptProfitCalculator() {
    }

    public static final class BatchAllocation {
        public final long itemId;
        public final int netAllocatedQty;
        public final double unitCost;

        public BatchAllocation(long itemId, int netAllocatedQty, double unitCost) {
            this.itemId = itemId;
            this.netAllocatedQty = Math.max(0, netAllocatedQty);
            this.unitCost = Math.max(0.0, unitCost);
        }
    }

    public static final class ProfitSummary {
        public final boolean available;
        public final double salesAmount;
        public final double purchaseCost;
        public final double realizedProfit;
        public final boolean isPartialOrUnpaidSale;
        public final boolean hasUnknownCost;

        private ProfitSummary(boolean available, double salesAmount, double purchaseCost,
                              double realizedProfit, boolean isPartialOrUnpaidSale, boolean hasUnknownCost) {
            this.available = available;
            this.salesAmount = salesAmount;
            this.purchaseCost = purchaseCost;
            this.realizedProfit = realizedProfit;
            this.isPartialOrUnpaidSale = isPartialOrUnpaidSale;
            this.hasUnknownCost = hasUnknownCost;
        }

        public static ProfitSummary unavailable() {
            return new ProfitSummary(false, 0.0, 0.0, 0.0, false, false);
        }
    }

    public static ProfitSummary calculate(SalesInvoice invoice, List<BatchAllocation> allocations) {
        if (invoice == null || invoice.getItems() == null || invoice.getItems().isEmpty()
                || invoice.getTotalNet() <= 0.001) {
            return ProfitSummary.unavailable();
        }
        List<BatchAllocation> safeAllocations = allocations != null ? allocations : Collections.emptyList();

        BigDecimal totalCost = BigDecimal.ZERO;
        boolean hasUnknownCost = false;

        for (SalesInvoiceItem item : invoice.getItems()) {
            if (item == null || item.getQuantity() <= 0) continue;
            int itemQty = item.getQuantity();
            int allocatedQtySum = 0;
            BigDecimal allocatedCostSum = BigDecimal.ZERO;

            for (BatchAllocation alloc : safeAllocations) {
                if (alloc != null && alloc.itemId == item.getId() && alloc.netAllocatedQty > 0) {
                    int usableQty = Math.min(alloc.netAllocatedQty, Math.max(0, itemQty - allocatedQtySum));
                    if (usableQty > 0) {
                        allocatedQtySum += usableQty;
                        allocatedCostSum = allocatedCostSum.add(
                                bd(alloc.unitCost).multiply(BigDecimal.valueOf(usableQty)));
                    }
                }
            }

            totalCost = totalCost.add(allocatedCostSum);
            int remainingQty = Math.max(0, itemQty - allocatedQtySum);
            if (remainingQty > 0) {
                if (item.getUnitCostSnapshot() > 0.0) {
                    totalCost = totalCost.add(
                            bd(item.getUnitCostSnapshot()).multiply(BigDecimal.valueOf(remainingQty)));
                } else {
                    hasUnknownCost = true;
                }
            }
        }

        BigDecimal salesBd = round2(bd(invoice.getTotalNet()));
        BigDecimal costBd = round2(totalCost);
        BigDecimal profitBd = round2(salesBd.subtract(costBd));
        boolean isPartialOrUnpaid = SalesInvoice.STATUS_PARTIAL.equals(invoice.getStatus())
                || SalesInvoice.STATUS_UNPAID.equals(invoice.getStatus());

        return new ProfitSummary(true, salesBd.doubleValue(), costBd.doubleValue(),
                profitBd.doubleValue(), isPartialOrUnpaid, hasUnknownCost);
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v);
    }

    private static BigDecimal round2(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
