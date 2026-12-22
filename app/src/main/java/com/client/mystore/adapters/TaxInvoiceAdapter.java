package com.client.mystore.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.TaxInvoice;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for saved Tax Invoices (Factures) supporting
 * full-width date section headers above a 2-column grid of compact invoice cards.
 */
public class TaxInvoiceAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder>
        implements com.client.mystore.utils.CenteredUnpairedGridHelper.GroupedGridAdapter {

    public static final int TYPE_HEADER = 0;
    public static final int TYPE_INVOICE = 1;

    public static class ListRow {
        public final int type;
        public final String dateTitle;
        public final int groupCount;
        public final TaxInvoice invoice;

        private ListRow(int type, String dateTitle, int groupCount, TaxInvoice invoice) {
            this.type = type;
            this.dateTitle = dateTitle;
            this.groupCount = groupCount;
            this.invoice = invoice;
        }

        public static ListRow header(String title, int count) {
            return new ListRow(TYPE_HEADER, title, count, null);
        }

        public static ListRow invoice(TaxInvoice inv) {
            return new ListRow(TYPE_INVOICE, null, 0, inv);
        }
    }

    public interface OnTaxInvoiceActionListener {
        void onViewInvoice(TaxInvoice invoice);
        void onPrintInvoice(TaxInvoice invoice);
        void onExportPdf(TaxInvoice invoice);
        void onExportImage(TaxInvoice invoice);
        void onShareInvoice(TaxInvoice invoice);
    }

    private final List<ListRow> rows = new ArrayList<>();
    private final OnTaxInvoiceActionListener listener;

    public TaxInvoiceAdapter(List<TaxInvoice> flatItems, OnTaxInvoiceActionListener listener) {
        this.listener = listener;
        if (flatItems != null) {
            for (TaxInvoice inv : flatItems) {
                rows.add(ListRow.invoice(inv));
            }
        }
    }

    public void setRows(List<ListRow> newRows) {
        rows.clear();
        if (newRows != null) {
            rows.addAll(newRows);
        }
        notifyDataSetChanged();
    }

    public boolean isHeader(int position) {
        return position >= 0 && position < rows.size() && rows.get(position).type == TYPE_HEADER;
    }

    @Override
    public boolean isUnpairedInGroup(int position) {
        if (position < 0 || position >= rows.size() || rows.get(position).type == TYPE_HEADER) {
            return false;
        }
        boolean isLastInGroup = (position + 1 >= rows.size())
                || (rows.get(position + 1).type == TYPE_HEADER);
        if (!isLastInGroup) return false;
        int countBefore = 0;
        for (int i = position - 1; i >= 0 && rows.get(i).type != TYPE_HEADER; i--) {
            countBefore++;
        }
        return ((countBefore + 1) % 2) == 1;
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            View v = inflater.inflate(R.layout.item_sales_invoice_date_header, parent, false);
            return new HeaderViewHolder(v);
        }
        View v = inflater.inflate(R.layout.item_tax_invoice, parent, false);
        if (v instanceof com.client.mystore.views.SerratedDocumentCardView) {
            ((com.client.mystore.views.SerratedDocumentCardView) v)
                    .setDocumentStyle(com.client.mystore.views.SerratedDocumentCardView.STYLE_FACTURE);
        }
        return new InvoiceViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ListRow row = rows.get(position);
        if (holder instanceof HeaderViewHolder) {
            HeaderViewHolder hh = (HeaderViewHolder) holder;
            hh.tvTitle.setText(row.dateTitle);
            hh.tvCount.setText(String.valueOf(row.groupCount));
            return;
        }

        InvoiceViewHolder h = (InvoiceViewHolder) holder;
        TaxInvoice inv = row.invoice;
        if (inv == null) return;

        h.tvNumber.setText(inv.getInvoiceNumber());
        String cust = inv.getCustomerName() != null && !inv.getCustomerName().trim().isEmpty()
                ? inv.getCustomerName() : "Client comptant";
        h.tvCustomer.setText(cust);
        h.tvDate.setText(inv.getInvoiceDate());
        h.tvTtc.setText(formatMoney(inv.getTotalTtc()));

        if (h.tvHt != null) h.tvHt.setText("HT: " + formatCompact(inv.getTotalHt()));
        if (h.tvTva != null) h.tvTva.setText("TVA: " + formatCompact(inv.getTotalTva()));
        if (h.tvRate != null) {
            double base = inv.getTaxableBase() > 0 ? inv.getTaxableBase() : inv.getTotalHt();
            if (inv.getTotalTva() > 0.0 && base > 0.0) {
                double effRate = (inv.getTotalTva() / base) * 100.0;
                h.tvRate.setVisibility(View.VISIBLE);
                h.tvRate.setText(String.format(Locale.US, "TVA %.0f%%", effRate));
            } else {
                h.tvRate.setVisibility(View.GONE);
            }
        }
        if (h.tvMethod != null) {
            String method = inv.getPaymentMethod();
            if (method != null && !method.trim().isEmpty()) {
                h.tvMethod.setVisibility(View.VISIBLE);
                h.tvMethod.setText(method);
            } else {
                h.tvMethod.setVisibility(View.GONE);
            }
        }

        bindStatus(h.tvStatus, inv.getPaymentStatus());

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onViewInvoice(inv);
        });
        h.btnView.setOnClickListener(v -> {
            if (listener != null) listener.onViewInvoice(inv);
        });
        h.btnMore.setOnClickListener(v -> showPopup(v, inv));
    }

    private void bindStatus(TextView tv, String status) {
        if (TaxInvoice.STATUS_UNPAID.equals(status)) {
            tv.setText(R.string.pay_status_unpaid);
            tv.setBackgroundResource(R.drawable.bg_status_pill_error);
            tv.setTextColor(androidx.core.content.ContextCompat.getColor(tv.getContext(), R.color.stitch_on_error_container));
        } else if (TaxInvoice.STATUS_PARTIAL.equals(status)) {
            tv.setText(R.string.pay_status_partial);
            tv.setBackgroundResource(R.drawable.bg_status_pill_warning);
            tv.setTextColor(androidx.core.content.ContextCompat.getColor(tv.getContext(), R.color.stitch_on_tertiary_container));
        } else {
            tv.setText(R.string.pay_status_paid);
            tv.setBackgroundResource(R.drawable.bg_status_pill_success);
            tv.setTextColor(androidx.core.content.ContextCompat.getColor(tv.getContext(), R.color.stitch_on_secondary_container));
        }
    }

    private void showPopup(View anchor, TaxInvoice inv) {
        PopupMenu menu = new PopupMenu(anchor.getContext(), anchor);
        menu.getMenu().add(0, 1, 0, R.string.menu_view_invoice);
        menu.getMenu().add(0, 2, 1, R.string.menu_print_invoice);
        menu.getMenu().add(0, 3, 2, R.string.menu_export_pdf);
        menu.getMenu().add(0, 4, 3, R.string.menu_export_image);
        menu.getMenu().add(0, 5, 4, R.string.menu_share);
        menu.setOnMenuItemClickListener(item -> {
            if (listener == null) return false;
            switch (item.getItemId()) {
                case 1: listener.onViewInvoice(inv); return true;
                case 2: listener.onPrintInvoice(inv); return true;
                case 3: listener.onExportPdf(inv); return true;
                case 4: listener.onExportImage(inv); return true;
                case 5: listener.onShareInvoice(inv); return true;
                default: return false;
            }
        });
        menu.show();
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    private static String formatMoney(double val) {
        return String.format(Locale.FRANCE, "%,.2f DH", val);
    }

    private static String formatCompact(double val) {
        return String.format(Locale.FRANCE, "%,.2f", val);
    }

    static class HeaderViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle;
        final TextView tvCount;

        HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_si_date_header);
            tvCount = itemView.findViewById(R.id.tv_si_date_count);
        }
    }

    static class InvoiceViewHolder extends RecyclerView.ViewHolder {
        final TextView tvNumber, tvStatus, tvCustomer, tvRate, tvHt, tvTva, tvTtc, tvDate, tvMethod;
        final ImageButton btnMore;
        final MaterialButton btnView;

        InvoiceViewHolder(@NonNull View itemView) {
            super(itemView);
            tvNumber = itemView.findViewById(R.id.tv_tax_inv_number);
            tvStatus = itemView.findViewById(R.id.tv_tax_inv_status);
            tvCustomer = itemView.findViewById(R.id.tv_tax_inv_customer);
            tvRate = itemView.findViewById(R.id.tv_tax_inv_rate);
            tvHt = itemView.findViewById(R.id.tv_tax_inv_ht);
            tvTva = itemView.findViewById(R.id.tv_tax_inv_tva);
            tvTtc = itemView.findViewById(R.id.tv_tax_inv_ttc);
            tvDate = itemView.findViewById(R.id.tv_tax_inv_date);
            tvMethod = itemView.findViewById(R.id.tv_tax_inv_method);
            btnMore = itemView.findViewById(R.id.btn_tax_inv_more);
            btnView = itemView.findViewById(R.id.btn_tax_inv_view);
        }
    }
}
