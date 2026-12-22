package com.client.mystore.utils;

import com.client.mystore.models.TaxInvoice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Pure monetary and identity normalization helpers for customer registration,
 * payment status reconciliation (PAID / PARTIAL / UNPAID), and receipt application.
 */
public final class PaymentStatusHelper {

    private static final double EPS = 0.005;

    public static final class PaymentResult {
        public final String status;
        public final double amountPaid;
        public final double remainingAmount;

        public PaymentResult(String status, double amountPaid, double remainingAmount) {
            this.status = status;
            this.amountPaid = amountPaid;
            this.remainingAmount = remainingAmount;
        }
    }

    private PaymentStatusHelper() {
    }

    public static String normalizePhone(String phone) {
        if (phone == null) return "";
        String trimmed = phone.trim();
        if (trimmed.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (Character.isDigit(c) || (c == '+' && sb.length() == 0)) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String normalizeIdentifier(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isWalkInCustomerName(String name) {
        if (name == null) return true;
        String trimmed = name.trim();
        if (trimmed.isEmpty()) return true;
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return "زبون نقدي".equals(trimmed)
                || "client comptant".equals(lower)
                || "cash customer".equals(lower)
                || "walk-in".equals(lower)
                || "walk in".equals(lower);
    }

    public static double round2(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0;
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /**
     * Reconciles requested status and entered paid amount against totalTtc.
     * Prevents negative payments, overpayments, and contradictory status/balance pairs.
     */
    public static PaymentResult reconcileFromStatus(String requestedStatus, double totalTtc, double enteredPaid) {
        double safeTotal = Math.max(0.0, round2(totalTtc));
        if (TaxInvoice.STATUS_PAID.equals(requestedStatus)) {
            return new PaymentResult(TaxInvoice.STATUS_PAID, safeTotal, 0.0);
        }
        if (TaxInvoice.STATUS_UNPAID.equals(requestedStatus)) {
            return new PaymentResult(TaxInvoice.STATUS_UNPAID, 0.0, safeTotal);
        }
        double clampedPaid = Math.max(0.0, Math.min(safeTotal, round2(enteredPaid)));
        double remaining = Math.max(0.0, round2(safeTotal - clampedPaid));
        if (safeTotal > EPS && remaining <= EPS) {
            return new PaymentResult(TaxInvoice.STATUS_PAID, safeTotal, 0.0);
        }
        if (clampedPaid <= EPS && safeTotal > EPS) {
            return new PaymentResult(TaxInvoice.STATUS_UNPAID, 0.0, safeTotal);
        }
        if (safeTotal <= EPS) {
            return new PaymentResult(TaxInvoice.STATUS_PAID, 0.0, 0.0);
        }
        return new PaymentResult(TaxInvoice.STATUS_PARTIAL, clampedPaid, remaining);
    }

    /**
     * Reconciles payment status automatically from a user-entered paid amount.
     */
    public static PaymentResult reconcileFromEnteredAmount(double totalTtc, double enteredPaid) {
        double safeTotal = Math.max(0.0, round2(totalTtc));
        double clampedPaid = Math.max(0.0, Math.min(safeTotal, round2(enteredPaid)));
        double remaining = Math.max(0.0, round2(safeTotal - clampedPaid));
        if (safeTotal <= EPS || remaining <= EPS) {
            return new PaymentResult(TaxInvoice.STATUS_PAID, safeTotal, 0.0);
        }
        if (clampedPaid <= EPS) {
            return new PaymentResult(TaxInvoice.STATUS_UNPAID, 0.0, safeTotal);
        }
        return new PaymentResult(TaxInvoice.STATUS_PARTIAL, clampedPaid, remaining);
    }

    /**
     * Applies an incremental payment receipt amount onto an existing invoice.
     * A partial payment never marks an invoice as PAID.
     */
    public static PaymentResult applyIncrementalPayment(double totalTtc, double currentPaid, double additionalPayment) {
        double safeTotal = Math.max(0.0, round2(totalTtc));
        double safeCurrent = Math.max(0.0, Math.min(safeTotal, round2(currentPaid)));
        double safeAdd = Math.max(0.0, round2(additionalPayment));
        double nextPaid = Math.min(safeTotal, round2(safeCurrent + safeAdd));
        return reconcileFromEnteredAmount(safeTotal, nextPaid);
    }
}
