package com.client.mystore.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.dialogs.SalesInvoicesSortBottomSheet;
import com.client.mystore.models.SalesInvoice;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Grouped 2-column Grid RecyclerView adapter for Sales Invoices.
 * Groups invoices by creation date (Today, Yesterday, or formatted date) newest-first,
 * and displays exact creation time with seconds (HH:mm:ss) and a 3-dot action menu.
 */
public class SalesInvoiceAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder>
        implements com.client.mystore.utils.CenteredUnpairedGridHelper.GroupedGridAdapter {

    public static final int VIEW_TYPE_HEADER = 0;
    public static final int VIEW_TYPE_INVOICE = 1;

    private static final int MENU_PRINT = 1;
    private static final int MENU_SHARE_IMAGE = 2;
    private static final int MENU_SHARE_PDF = 3;

    public interface OnSalesInvoiceActionListener {
        void onViewInvoice(SalesInvoice invoice);
        void onPrintInvoice(SalesInvoice invoice);
        void onShareInvoiceImage(SalesInvoice invoice);
        void onShareInvoicePdf(SalesInvoice invoice);
    }

    static class ListItem {
        final int type;
        final String dateHeader;
        final int groupCount;
        final SalesInvoice invoice;

        ListItem(String dateHeader, int groupCount) {
            this.type = VIEW_TYPE_HEADER;
            this.dateHeader = dateHeader;
            this.groupCount = groupCount;
            this.invoice = null;
        }

        ListItem(SalesInvoice invoice) {
            this.type = VIEW_TYPE_INVOICE;
            this.dateHeader = null;
            this.groupCount = 0;
            this.invoice = invoice;
        }
    }

    private final Context context;
    private final List<ListItem> items = new ArrayList<>();
    private final OnSalesInvoiceActionListener listener;
    private final SimpleDateFormat cardDateTimeFormat =
            new SimpleDateFormat("dd/MM/yyyy – HH:mm:ss", Locale.US);
    private final SimpleDateFormat headerDateFormat;
    private final SimpleDateFormat dayKeyFormat =
            new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    public SalesInvoiceAdapter(Context context, OnSalesInvoiceActionListener listener) {
        this.context = context;
        this.listener = listener;
        this.headerDateFormat = new SimpleDateFormat("d MMMM yyyy",
                com.client.mystore.utils.LocaleManager.getDisplayLocale(context));
    }

    public boolean isHeader(int position) {
        return position >= 0 && position < items.size() && items.get(position).type == VIEW_TYPE_HEADER;
    }

    @Override
    public boolean isUnpairedInGroup(int position) {
        if (position < 0 || position >= items.size() || items.get(position).type == VIEW_TYPE_HEADER) {
            return false;
        }
        boolean isLastInGroup = (position + 1 >= items.size())
                || (items.get(position + 1).type == VIEW_TYPE_HEADER);
        if (!isLastInGroup) return false;
        int countBefore = 0;
        for (int i = position - 1; i >= 0 && items.get(i).type != VIEW_TYPE_HEADER; i--) {
            countBefore++;
        }
        return ((countBefore + 1) % 2) == 1;
    }

    public void setInvoices(List<SalesInvoice> list) {
        setInvoices(list, SalesInvoicesSortBottomSheet.SORT_NEWEST);
    }

    public void setInvoices(List<SalesInvoice> list, int sortMode) {
        items.clear();
        if (list != null && !list.isEmpty()) {
            List<SalesInvoice> sorted = new ArrayList<>(list);
            if (sortMode == SalesInvoicesSortBottomSheet.SORT_OLDEST) {
                Collections.sort(sorted, (a, b) -> {
                    int cmp = Long.compare(a.getCreatedAtMillis(), b.getCreatedAtMillis());
                    return cmp != 0 ? cmp : Long.compare(a.getId(), b.getId());
                });
                addDateGroupedItems(sorted);
            } else if (sortMode == SalesInvoicesSortBottomSheet.SORT_AMOUNT_DESC) {
                Collections.sort(sorted, (a, b) -> {
                    int cmp = Double.compare(b.getTotalNet(), a.getTotalNet());
                    return cmp != 0 ? cmp : Long.compare(b.getCreatedAtMillis(), a.getCreatedAtMillis());
                });
                for (SalesInvoice inv : sorted) items.add(new ListItem(inv));
            } else if (sortMode == SalesInvoicesSortBottomSheet.SORT_AMOUNT_ASC) {
                Collections.sort(sorted, (a, b) -> {
                    int cmp = Double.compare(a.getTotalNet(), b.getTotalNet());
                    return cmp != 0 ? cmp : Long.compare(b.getCreatedAtMillis(), a.getCreatedAtMillis());
                });
                for (SalesInvoice inv : sorted) items.add(new ListItem(inv));
            } else if (sortMode == SalesInvoicesSortBottomSheet.SORT_PAID_FIRST) {
                Collections.sort(sorted, (a, b) -> {
                    int cmp = Integer.compare(statusRank(a.getStatus(), true), statusRank(b.getStatus(), true));
                    return cmp != 0 ? cmp : Long.compare(b.getCreatedAtMillis(), a.getCreatedAtMillis());
                });
                for (SalesInvoice inv : sorted) items.add(new ListItem(inv));
            } else if (sortMode == SalesInvoicesSortBottomSheet.SORT_UNPAID_FIRST) {
                Collections.sort(sorted, (a, b) -> {
                    int cmp = Integer.compare(statusRank(a.getStatus(), false), statusRank(b.getStatus(), false));
                    return cmp != 0 ? cmp : Long.compare(b.getCreatedAtMillis(), a.getCreatedAtMillis());
                });
                for (SalesInvoice inv : sorted) items.add(new ListItem(inv));
            } else {
                Collections.sort(sorted, (a, b) -> {
                    int cmp = Long.compare(b.getCreatedAtMillis(), a.getCreatedAtMillis());
                    return cmp != 0 ? cmp : Long.compare(b.getId(), a.getId());
                });
                addDateGroupedItems(sorted);
            }
        }
        notifyDataSetChanged();
    }

    private int statusRank(String status, boolean paidFirst) {
        if (paidFirst) {
            if (SalesInvoice.STATUS_PAID.equals(status)) return 0;
            if (SalesInvoice.STATUS_PARTIAL.equals(status)) return 1;
            return 2;
        } else {
            if (SalesInvoice.STATUS_UNPAID.equals(status)) return 0;
            if (SalesInvoice.STATUS_PARTIAL.equals(status)) return 1;
            return 2;
        }
    }

    private void addDateGroupedItems(List<SalesInvoice> sorted) {
        Calendar todayCal = Calendar.getInstance();
        String todayKey = dayKeyFormat.format(todayCal.getTime());
        Calendar yesterdayCal = Calendar.getInstance();
        yesterdayCal.add(Calendar.DAY_OF_YEAR, -1);
        String yesterdayKey = dayKeyFormat.format(yesterdayCal.getTime());

        Map<String, List<SalesInvoice>> grouped = new LinkedHashMap<>();
        for (SalesInvoice inv : sorted) {
            long ts = inv.getCreatedAtMillis();
            String key = ts > 0 ? dayKeyFormat.format(new Date(ts)) : "unknown";
            List<SalesInvoice> bucket = grouped.get(key);
            if (bucket == null) {
                bucket = new ArrayList<>();
                grouped.put(key, bucket);
            }
            bucket.add(inv);
        }

        for (Map.Entry<String, List<SalesInvoice>> entry : grouped.entrySet()) {
            List<SalesInvoice> groupList = entry.getValue();
            long sampleTs = groupList.get(0).getCreatedAtMillis();
            String key = entry.getKey();
            String headerTitle;
            if (sampleTs <= 0) {
                headerTitle = context.getString(R.string.date_unspecified);
            } else {
                String formattedDate = headerDateFormat.format(new Date(sampleTs));
                if (key.equals(todayKey)) {
                    headerTitle = context.getString(R.string.date_today_prefix, formattedDate);
                } else if (key.equals(yesterdayKey)) {
                    headerTitle = context.getString(R.string.date_yesterday_prefix, formattedDate);
                } else {
                    headerTitle = formattedDate;
                }
            }
            items.add(new ListItem(headerTitle, groupList.size()));
            for (SalesInvoice inv : groupList) {
                items.add(new ListItem(inv));
            }
        }
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(context);
        if (viewType == VIEW_TYPE_HEADER) {
            View v = inflater.inflate(R.layout.item_sales_invoice_date_header, parent, false);
            return new HeaderViewHolder(v);
        }
        View v = inflater.inflate(R.layout.item_sales_invoice, parent, false);
        return new InvoiceViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ListItem item = items.get(position);
        if (holder instanceof HeaderViewHolder) {
            HeaderViewHolder hh = (HeaderViewHolder) holder;
            hh.tvHeader.setText(com.client.mystore.utils.LocaleManager.toWesternDigits(item.dateHeader));
            hh.tvCount.setText(String.valueOf(item.groupCount));
            return;
        }

        InvoiceViewHolder h = (InvoiceViewHolder) holder;
        SalesInvoice inv = item.invoice;
        if (inv == null) return;

        if (h.tvDocType != null) {
            if (SalesInvoice.DOC_TYPE_BON_COMMANDE.equals(inv.getDocType())) {
                h.tvDocType.setText("Bon de commande");
            } else if (SalesInvoice.DOC_TYPE_DELIVERY_NOTE.equals(inv.getDocType())) {
                h.tvDocType.setText(R.string.bon_de_commande_title);
            } else {
                h.tvDocType.setText(R.string.receipt_doc_title);
            }
        }
        h.tvNumber.setText(inv.getInvoiceNumber());
        h.tvCustomer.setText(inv.getCustomerName());
        h.tvTotalNet.setText(String.format(Locale.US, "%,.2f د.م", inv.getTotalNet()));
        if (h.tvItemsCount != null) {
            int count = inv.getItemCount() > 0 ? inv.getItemCount() : inv.getItems().size();
            h.tvItemsCount.setText(String.valueOf(count));
        }

        long ts = inv.getCreatedAtMillis();
        if (ts > 0) {
            h.tvDate.setText(cardDateTimeFormat.format(new Date(ts)));
        } else {
            h.tvDate.setText(inv.getCreatedAtLabel());
        }

        if (SalesInvoice.DOC_TYPE_DELIVERY_NOTE.equals(inv.getDocType())) {
            h.tvStatusPill.setText(inv.isReceiverConfirmed()
                    ? R.string.dl_receiver_confirmed
                    : R.string.pay_doc_type_delivery);
            h.tvStatusPill.setBackgroundResource(R.drawable.bg_status_pill_neutral);
            h.tvStatusPill.setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.text_secondary));
        } else {
            String status = inv.getStatus();
            if (SalesInvoice.STATUS_PAID.equals(status)) {
                h.tvStatusPill.setText(R.string.pay_status_paid);
                h.tvStatusPill.setBackgroundResource(R.drawable.bg_status_pill_success);
                h.tvStatusPill.setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.stitch_on_secondary_container));
            } else if (SalesInvoice.STATUS_PARTIAL.equals(status)) {
                h.tvStatusPill.setText(R.string.pay_status_partial);
                h.tvStatusPill.setBackgroundResource(R.drawable.bg_status_pill_warning);
                h.tvStatusPill.setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.stitch_on_tertiary_container));
            } else {
                h.tvStatusPill.setText(R.string.pay_status_unpaid);
                h.tvStatusPill.setBackgroundResource(R.drawable.bg_status_pill_error);
                h.tvStatusPill.setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.stitch_on_error_container));
            }
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onViewInvoice(inv);
        });
        h.btnView.setOnClickListener(v -> {
            if (listener != null) listener.onViewInvoice(inv);
        });
        h.btnMore.setOnClickListener(v -> showMoreMenu(v, inv));
    }

    private void showMoreMenu(View anchor, SalesInvoice inv) {
        PopupMenu popup = new PopupMenu(context, anchor);
        popup.getMenu().add(0, MENU_PRINT, 0, R.string.menu_print_invoice);
        popup.getMenu().add(0, MENU_SHARE_IMAGE, 1, R.string.menu_share_image);
        popup.getMenu().add(0, MENU_SHARE_PDF, 2, R.string.menu_share_pdf);
        popup.setOnMenuItemClickListener(menuItem -> {
            if (listener == null) return false;
            int id = menuItem.getItemId();
            if (id == MENU_PRINT) {
                listener.onPrintInvoice(inv);
                return true;
            } else if (id == MENU_SHARE_IMAGE) {
                listener.onShareInvoiceImage(inv);
                return true;
            } else if (id == MENU_SHARE_PDF) {
                listener.onShareInvoicePdf(inv);
                return true;
            }
            return false;
        });
        popup.show();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class HeaderViewHolder extends RecyclerView.ViewHolder {
        final TextView tvHeader, tvCount;

        HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvHeader = itemView.findViewById(R.id.tv_si_date_header);
            tvCount = itemView.findViewById(R.id.tv_si_date_count);
        }
    }

    static class InvoiceViewHolder extends RecyclerView.ViewHolder {
        final TextView tvDocType, tvNumber, tvStatusPill, tvCustomer, tvItemsCount, tvDate, tvTotalNet;
        final View btnView, btnMore;

        InvoiceViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDocType = itemView.findViewById(R.id.tv_si_doc_type);
            tvNumber = itemView.findViewById(R.id.tv_si_number);
            tvStatusPill = itemView.findViewById(R.id.tv_si_status_pill);
            tvCustomer = itemView.findViewById(R.id.tv_si_customer);
            tvItemsCount = itemView.findViewById(R.id.tv_si_items_count);
            tvDate = itemView.findViewById(R.id.tv_si_date);
            tvTotalNet = itemView.findViewById(R.id.tv_si_total_net);
            btnView = itemView.findViewById(R.id.btn_si_view);
            btnMore = itemView.findViewById(R.id.btn_si_more);
        }
    }
}
