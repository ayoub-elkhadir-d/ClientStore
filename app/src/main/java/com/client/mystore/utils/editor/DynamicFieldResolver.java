package com.client.mystore.utils.editor;

import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceItem;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.client.mystore.utils.TaxInvoiceCalculator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Resolves {@link DynamicInvoiceElement} field keys against real {@link TaxInvoice} and
 * {@link TaxInvoiceStoreProfile} data. Never invents values; hides empty/disabled fields cleanly.
 */
public final class DynamicFieldResolver {

    private DynamicFieldResolver() {
    }

    public static String resolve(DynamicInvoiceElement el, TaxInvoice invoice, TaxInvoiceStoreProfile store) {
        if (el == null) return "";
        String raw = resolveRawValue(el.getFieldKey(), invoice, store);
        if (raw.isEmpty()) {
            return el.isHideIfEmpty() ? "" : "";
        }
        return el.getPrefix() + raw + el.getSuffix();
    }

    public static String resolveRawValue(String key, TaxInvoice invoice, TaxInvoiceStoreProfile store) {
        if (key == null) return "";
        switch (key) {
            // Store
            case "store.name":
                return store != null ? safe(store.storeName) : "";
            case "store.address":
                return store != null && store.showAdresse ? safe(store.adresse) : "";
            case "store.phone":
                return store != null && store.showTel ? safe(store.tel) : "";
            case "store.fax":
                return store != null && store.showFax ? safe(store.fax) : "";
            case "store.email":
                return store != null && store.showEmail ? safe(store.email) : "";
            case "store.ice":
                return store != null && store.showIce ? safe(store.ice) : "";
            case "store.rc":
                return store != null && store.showRc ? safe(store.rc) : "";
            case "store.if":
                return store != null && store.showIf ? safe(store.ifNumber) : "";
            case "store.tp":
                return store != null && store.showTp ? safe(store.tpNumber) : "";
            case "store.cnss":
                return store != null && store.showCnss ? safe(store.cnss) : "";
            case "store.capital":
                return store != null && store.showCapital ? TaxInvoiceCalculator.formatCapital(store.capital) : "";
            case "store.rib":
                return store != null && store.showRib && allowBank(invoice) ? safe(store.rib) : "";
            case "store.banque":
                return store != null && store.showBanque && allowBank(invoice) ? safe(store.banque) : "";
            case "store.agence":
                return store != null && store.showAgence && allowBank(invoice) ? safe(store.agence) : "";

            // Invoice
            case "invoice.number":
                return invoice != null ? safe(invoice.getInvoiceNumber()) : "";
            case "invoice.date":
                return invoice != null ? safe(invoice.getInvoiceDate()) : "";
            case "invoice.due_date":
                return invoice != null ? safe(invoice.getDueDate()) : "";
            case "invoice.payment_method":
                return invoice != null ? safe(invoice.getPaymentMethod()) : "";
            case "invoice.payment_status":
                return invoice != null ? formatStatus(invoice.getPaymentStatus()) : "";
            case "invoice.order_ref":
                return invoice != null ? safe(invoice.getOrderReference()) : "";

            // Customer
            case "customer.name":
                return invoice != null ? safe(invoice.getCustomerName()) : "";
            case "customer.code":
                return invoice != null ? safe(invoice.getCustomerCode()) : "";
            case "customer.ice":
                return invoice != null ? safe(invoice.getCustomerIce()) : "";
            case "customer.if":
                return invoice != null ? safe(invoice.getCustomerIf()) : "";
            case "customer.address":
                return invoice != null ? safe(invoice.getCustomerAddress()) : "";
            case "customer.phone":
                return invoice != null ? safe(invoice.getCustomerPhone()) : "";
            case "customer.email":
                return invoice != null ? safe(invoice.getCustomerEmail()) : "";

            // Financial Summary (strictly from TaxInvoiceCalculator results)
            case "totals.ht":
                return invoice != null ? formatMoney(invoice.getTotalHt()) + " DH" : "0,00 DH";
            case "totals.discount":
                return (invoice != null && invoice.getTotalDiscount() > 0.001)
                        ? "-" + formatMoney(invoice.getTotalDiscount()) + " DH" : "";
            case "totals.taxable_base":
                return (invoice != null && invoice.getTotalDiscount() > 0.001)
                        ? formatMoney(invoice.getTaxableBase()) + " DH" : "";
            case "totals.tva_summary":
                return buildVatSummary(invoice);
            case "totals.total_tva":
                return invoice != null ? formatMoney(invoice.getTotalTva()) + " DH" : "0,00 DH";
            case "totals.ttc":
            case "invoice.total_ttc":
                return invoice != null ? formatMoney(invoice.getTotalTtc()) + " DH" : "0,00 DH";
            case "totals.paid":
                return (invoice != null
                        && TaxInvoice.STATUS_PARTIAL.equals(invoice.getPaymentStatus())
                        && invoice.getRemainingAmount() > 0.001)
                        ? formatMoney(invoice.getAmountPaid()) + " DH" : "";
            case "totals.remaining":
                return (invoice != null
                        && (TaxInvoice.STATUS_PARTIAL.equals(invoice.getPaymentStatus())
                        || TaxInvoice.STATUS_UNPAID.equals(invoice.getPaymentStatus()))
                        && invoice.getRemainingAmount() > 0.001)
                        ? formatMoney(invoice.getRemainingAmount()) + " DH" : "";

            case "footer.legal":
                return buildLegalFooter(store, invoice);
            default:
                return "";
        }
    }

    private static boolean allowBank(TaxInvoice invoice) {
        return invoice == null
                || !"Virement".equalsIgnoreCase(invoice.getPaymentMethod())
                || invoice.isIncludeBankOnTransfer();
    }

    private static String formatStatus(String status) {
        if (TaxInvoice.STATUS_PARTIAL.equals(status)) return "مدفوعة جزئياً";
        if (TaxInvoice.STATUS_UNPAID.equals(status)) return "غير مدفوعة";
        return "مدفوعة";
    }

    private static String buildVatSummary(TaxInvoice invoice) {
        if (invoice == null || invoice.getVatBreakdown().isEmpty()) {
            return "Montant TVA : 0,00 DH";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Double, Double> e : invoice.getVatBreakdown().entrySet()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(String.format(Locale.US, "Montant TVA (%.0f%%) : %s DH",
                    e.getKey(), formatMoney(e.getValue())));
        }
        return sb.toString();
    }

    private static String buildLegalFooter(TaxInvoiceStoreProfile store, TaxInvoice invoice) {
        if (store == null) return "";
        List<String> lines = new ArrayList<>();
        if (store.showAdresse && !store.adresse.isEmpty()) lines.add(store.adresse);

        List<String> legal = new ArrayList<>();
        if (store.showRc && !store.rc.isEmpty()) legal.add("RC : " + store.rc);
        if (store.showIf && !store.ifNumber.isEmpty()) legal.add("IF : " + store.ifNumber);
        if (store.showTp && !store.tpNumber.isEmpty()) legal.add("TP : " + store.tpNumber);
        if (store.showIce && !store.ice.isEmpty()) legal.add("ICE : " + store.ice);
        if (store.showCnss && !store.cnss.isEmpty()) legal.add("CNSS : " + store.cnss);
        if (store.showCapital && !store.capital.isEmpty()) {
            legal.add("Capital : " + TaxInvoiceCalculator.formatCapital(store.capital));
        }
        if (!legal.isEmpty()) lines.add(join(legal));

        List<String> contact = new ArrayList<>();
        if (store.showEmail && !store.email.isEmpty()) contact.add("E-mail : " + store.email);
        if (store.showTel && !store.tel.isEmpty()) contact.add("Tél : " + store.tel);
        if (store.showFax && !store.fax.isEmpty()) contact.add("Fax : " + store.fax);
        if (!contact.isEmpty()) lines.add(join(contact));

        if (allowBank(invoice)) {
            List<String> bank = new ArrayList<>();
            if (store.showBanque && !store.banque.isEmpty()) bank.add("Banque : " + store.banque);
            if (store.showAgence && !store.agence.isEmpty()) bank.add("Agence : " + store.agence);
            if (store.showRib && !store.rib.isEmpty()) bank.add("RIB : " + store.rib);
            if (!bank.isEmpty()) lines.add(join(bank));
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) out.append("\n");
            out.append(lines.get(i));
        }
        return out.toString();
    }

    public static TaxInvoice createSampleInvoice(TaxInvoiceStoreProfile store) {
        TaxInvoice inv = new TaxInvoice();
        inv.setInvoiceNumber("FA-2026-0001");
        inv.setInvoiceDate("20/12/2026");
        inv.setPaymentMethod("Virement");
        inv.setCustomerName("Client Exemple");
        inv.setCustomerCode("CL-0001");
        inv.setCustomerIce("001234567890123");
        inv.setCustomerAddress("Casablanca, Maroc");
        inv.setCustomerPhone("06 00 00 00 00");
        inv.getItems().add(new TaxInvoiceItem(1L, "Produit / Service 1", 2.0, "وحدة", 150.0, 20.0, false));
        inv.getItems().add(new TaxInvoiceItem(2L, "Produit / Service 2", 1.0, "وحدة", 300.0, 20.0, false));
        TaxInvoiceCalculator.recalculate(inv);
        if (store != null) {
            inv.setStoreSnapshotJson(store.toSnapshotJson());
            inv.setStoreVisibilityJson(store.toVisibilityJson());
        }
        return inv;
    }

    private static String join(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(" • ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    private static String safe(String s) {
        return s != null ? s.trim() : "";
    }

    private static String formatMoney(double amount) {
        return String.format(Locale.FRANCE, "%,.2f", amount);
    }
}
