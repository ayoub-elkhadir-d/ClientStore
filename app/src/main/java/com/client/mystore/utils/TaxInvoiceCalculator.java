package com.client.mystore.utils;

import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Exact BigDecimal calculation engine for Tax Invoices (Facture avec TVA).
 * Supports per-item VAT rates, exempt lines, item-level discounts, and invoice-level discounts.
 */
public final class TaxInvoiceCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private TaxInvoiceCalculator() {
    }

    public static void recalculate(TaxInvoice invoice) {
        if (invoice == null) return;
        List<TaxInvoiceItem> items = invoice.getItems();

        BigDecimal totalGrossHt = BigDecimal.ZERO;
        BigDecimal totalItemDiscounts = BigDecimal.ZERO;
        BigDecimal totalItemsNetHt = BigDecimal.ZERO;

        for (TaxInvoiceItem item : items) {
            BigDecimal qty = bd(Math.max(0.0, item.getQuantity()));
            BigDecimal price = bd(Math.max(0.0, item.getUnitPrice()));
            BigDecimal lineGross = round2(qty.multiply(price));

            BigDecimal itemDiscVal = bd(Math.max(0.0, item.getDiscountValue()));
            BigDecimal lineDisc;
            if (TaxInvoiceItem.DISCOUNT_PERCENT.equals(item.getDiscountType())) {
                BigDecimal pct = itemDiscVal.min(HUNDRED);
                lineDisc = round2(lineGross.multiply(pct).divide(HUNDRED, 4, RoundingMode.HALF_UP));
            } else {
                lineDisc = round2(itemDiscVal.min(lineGross));
            }

            BigDecimal lineNetHt = round2(lineGross.subtract(lineDisc));

            item.setLineHt(lineGross.doubleValue());
            item.setLineDiscount(lineDisc.doubleValue());
            item.setLineNetHt(lineNetHt.doubleValue());

            totalGrossHt = totalGrossHt.add(lineGross);
            totalItemDiscounts = totalItemDiscounts.add(lineDisc);
            totalItemsNetHt = totalItemsNetHt.add(lineNetHt);
        }

        BigDecimal invDiscVal = bd(Math.max(0.0, invoice.getDiscountValue()));
        BigDecimal invDiscount;
        if (TaxInvoice.DISCOUNT_PERCENT.equals(invoice.getDiscountType())) {
            BigDecimal pct = invDiscVal.min(HUNDRED);
            invDiscount = round2(totalItemsNetHt.multiply(pct).divide(HUNDRED, 4, RoundingMode.HALF_UP));
        } else {
            invDiscount = round2(invDiscVal.min(totalItemsNetHt));
        }

        BigDecimal taxableBase = round2(totalItemsNetHt.subtract(invDiscount));
        BigDecimal totalDiscount = round2(totalItemDiscounts.add(invDiscount));

        BigDecimal discountRatio = totalItemsNetHt.compareTo(BigDecimal.ZERO) > 0
                ? taxableBase.divide(totalItemsNetHt, 8, RoundingMode.HALF_UP)
                : BigDecimal.ONE;

        Map<Double, BigDecimal> vatByRate = new TreeMap<>();
        BigDecimal totalTva = BigDecimal.ZERO;

        for (TaxInvoiceItem item : items) {
            BigDecimal lineNetHt = bd(item.getLineNetHt());
            BigDecimal adjustedBase = lineNetHt.multiply(discountRatio);
            BigDecimal rate = item.isExempt() ? BigDecimal.ZERO : bd(Math.max(0.0, item.getVatRate()));
            BigDecimal lineTva = item.isExempt() || rate.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : round2(adjustedBase.multiply(rate).divide(HUNDRED, 4, RoundingMode.HALF_UP));
            BigDecimal lineTtc = round2(lineNetHt.add(lineTva));

            item.setLineTva(lineTva.doubleValue());
            item.setLineTtc(lineTtc.doubleValue());

            if (!item.isExempt() && rate.compareTo(BigDecimal.ZERO) > 0) {
                double rateKey = rate.doubleValue();
                BigDecimal current = vatByRate.getOrDefault(rateKey, BigDecimal.ZERO);
                vatByRate.put(rateKey, current.add(lineTva));
            }
            totalTva = totalTva.add(lineTva);
        }

        totalTva = round2(totalTva);
        BigDecimal totalTtc = round2(taxableBase.add(totalTva));

        invoice.setTotalHt(round2(totalGrossHt).doubleValue());
        invoice.setTotalDiscount(totalDiscount.doubleValue());
        invoice.setTaxableBase(taxableBase.doubleValue());
        invoice.setTotalTva(totalTva.doubleValue());
        invoice.setTotalTtc(totalTtc.doubleValue());

        Map<Double, Double> breakdownDouble = new TreeMap<>();
        for (Map.Entry<Double, BigDecimal> entry : vatByRate.entrySet()) {
            breakdownDouble.put(entry.getKey(), round2(entry.getValue()).doubleValue());
        }
        invoice.setVatBreakdown(breakdownDouble);

        BigDecimal paid = bd(Math.max(0.0, invoice.getAmountPaid()));
        if (TaxInvoice.STATUS_PAID.equals(invoice.getPaymentStatus())) {
            paid = totalTtc;
            invoice.setAmountPaid(totalTtc.doubleValue());
        } else if (TaxInvoice.STATUS_UNPAID.equals(invoice.getPaymentStatus())) {
            paid = BigDecimal.ZERO;
            invoice.setAmountPaid(0.0);
        } else {
            paid = round2(paid.min(totalTtc));
            invoice.setAmountPaid(paid.doubleValue());
        }
        invoice.setRemainingAmount(round2(totalTtc.subtract(paid).max(BigDecimal.ZERO)).doubleValue());
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v);
    }

    private static BigDecimal round2(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    public static String formatCapital(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String cleaned = raw.trim();
        String upper = cleaned.toUpperCase(java.util.Locale.US);
        if (upper.contains("DH") || upper.contains("MAD") || upper.contains("د.م")) {
            return cleaned;
        }
        String numeric = cleaned.replaceAll("[\\s,]", "").replace(",", ".");
        try {
            double val = Double.parseDouble(numeric);
            return String.format(java.util.Locale.FRANCE, "%,.2f DH", val);
        } catch (NumberFormatException e) {
            return cleaned + " DH";
        }
    }
}
