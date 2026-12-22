package com.client.mystore.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.CreateTaxInvoiceActivity;
import com.client.mystore.R;
import com.client.mystore.TaxInvoiceDetailsActivity;
import com.client.mystore.adapters.TaxInvoiceAdapter;
import com.client.mystore.database.TaxInvoiceDao;
import com.client.mystore.dialogs.SalesInvoicesFilterBottomSheet;
import com.client.mystore.dialogs.SalesInvoicesSortBottomSheet;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.TaxInvoice;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dedicated Factures history section hosted inside {@link com.client.mystore.MainActivity}
 * so it shares the global blue wavy header, sidebar, notifications, search bar, bottom nav, and FAB.
 */
public class TaxInvoicesFragment extends Fragment implements
        TaxInvoiceAdapter.OnTaxInvoiceActionListener,
        MainSectionFragment {

    private TaxInvoiceDao taxInvoiceDao;
    private TaxInvoiceAdapter adapter;
    private final List<TaxInvoice> allInvoices = new ArrayList<>();
    private final List<TaxInvoice> filteredInvoices = new ArrayList<>();

    private TextView tvFilterBadge;
    private TextView tvCount;
    private MaterialButton btnSort;
    private View layoutEmpty;

    private String currentQuery = "";
    private String statusFilter = "ALL";
    private int dateFilterMode = SalesInvoicesFilterBottomSheet.DATE_ALL;
    private long specificDateMillis = 0L;
    private long rangeStartMillis = 0L;
    private long rangeEndMillis = 0L;
    private int sortMode = SalesInvoicesSortBottomSheet.SORT_NEWEST;

    private final ActivityResultLauncher<Intent> createLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> loadInvoices());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_tax_invoices, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        taxInvoiceDao = new TaxInvoiceDao(requireContext());

        tvFilterBadge = view.findViewById(R.id.tv_tax_filter_badge);
        tvCount = view.findViewById(R.id.tv_tax_count);
        btnSort = view.findViewById(R.id.btn_tax_sort);
        layoutEmpty = view.findViewById(R.id.layout_tax_empty_state);

        ImageView ivEmpty = view.findViewById(R.id.iv_empty_icon);
        TextView tvEmptyTitle = view.findViewById(R.id.tv_empty_title);
        TextView tvEmptySub = view.findViewById(R.id.tv_empty_subtitle);
        if (ivEmpty != null) ivEmpty.setImageResource(R.drawable.ic_empty_invoices_illustration);
        if (tvEmptyTitle != null) tvEmptyTitle.setText(R.string.tax_invoices_empty_title);
        if (tvEmptySub != null) tvEmptySub.setText(R.string.tax_invoices_empty_desc);

        RecyclerView rv = view.findViewById(R.id.rv_tax_invoices_list);
        androidx.recyclerview.widget.GridLayoutManager glm =
                new androidx.recyclerview.widget.GridLayoutManager(requireContext(), 2);
        adapter = new TaxInvoiceAdapter(filteredInvoices, this);
        com.client.mystore.utils.CenteredUnpairedGridHelper.attach(rv, glm, adapter);
        rv.setAdapter(adapter);

        view.findViewById(R.id.btn_tax_filter).setOnClickListener(v -> openFilterSheet());
        btnSort.setOnClickListener(v -> toggleSort());
        view.findViewById(R.id.btn_tax_empty_create).setOnClickListener(v -> onFabClicked());

        loadInvoices();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadInvoices();
    }

    private void loadInvoices() {
        if (taxInvoiceDao == null) return;
        allInvoices.clear();
        allInvoices.addAll(taxInvoiceDao.getAllTaxInvoices());
        applyFilters();
    }

    private void toggleSort() {
        sortMode = (sortMode == SalesInvoicesSortBottomSheet.SORT_NEWEST)
                ? SalesInvoicesSortBottomSheet.SORT_OLDEST
                : SalesInvoicesSortBottomSheet.SORT_NEWEST;
        btnSort.setText(sortMode == SalesInvoicesSortBottomSheet.SORT_NEWEST
                ? R.string.sort_newest_first : R.string.sort_oldest_first);
        applyFilters();
    }

    private void openFilterSheet() {
        SalesInvoicesFilterBottomSheet sheet = SalesInvoicesFilterBottomSheet.newInstance(
                statusFilter, dateFilterMode, specificDateMillis, rangeStartMillis, rangeEndMillis,
                (status, dateMode, specMillis, startMillis, endMillis) -> {
                    statusFilter = status;
                    dateFilterMode = dateMode;
                    specificDateMillis = specMillis;
                    rangeStartMillis = startMillis;
                    rangeEndMillis = endMillis;
                    applyFilters();
                });
        sheet.show(getChildFragmentManager(), "tax_invoice_filter");
    }

    private void applyFilters() {
        filteredInvoices.clear();
        String q = currentQuery.toLowerCase(Locale.ROOT);
        for (TaxInvoice inv : allInvoices) {
            if (!"ALL".equals(statusFilter) && !statusFilter.equals(inv.getPaymentStatus())) {
                continue;
            }
            if (!q.isEmpty()) {
                String num = inv.getInvoiceNumber() != null ? inv.getInvoiceNumber().toLowerCase(Locale.ROOT) : "";
                String cust = inv.getCustomerName() != null ? inv.getCustomerName().toLowerCase(Locale.ROOT) : "";
                if (!num.contains(q) && !cust.contains(q)) continue;
            }
            if (!matchesDate(inv)) {
                continue;
            }
            filteredInvoices.add(inv);
        }

        filteredInvoices.sort((a, b) -> {
            long ta = resolveInvoiceDayStart(a);
            long tb = resolveInvoiceDayStart(b);
            int cmp = Long.compare(tb, ta);
            if (cmp != 0) {
                return sortMode == SalesInvoicesSortBottomSheet.SORT_OLDEST ? -cmp : cmp;
            }
            long ca = a.getCreatedAtMillis() > 0 ? a.getCreatedAtMillis() : a.getId();
            long cb = b.getCreatedAtMillis() > 0 ? b.getCreatedAtMillis() : b.getId();
            return Long.compare(cb, ca);
        });

        List<TaxInvoiceAdapter.ListRow> groupedRows = buildDateGroupedRows(filteredInvoices);

        int activeFilters = 0;
        if (!"ALL".equals(statusFilter)) activeFilters++;
        if (dateFilterMode != SalesInvoicesFilterBottomSheet.DATE_ALL) activeFilters++;
        if (tvFilterBadge != null) {
            tvFilterBadge.setVisibility(activeFilters > 0 ? View.VISIBLE : View.GONE);
            tvFilterBadge.setText(String.valueOf(activeFilters));
        }

        adapter.setRows(groupedRows);
        if (tvCount != null) {
            tvCount.setText(getString(R.string.sales_count_format, filteredInvoices.size()));
        }
        if (layoutEmpty != null) {
            layoutEmpty.setVisibility(filteredInvoices.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private List<TaxInvoiceAdapter.ListRow> buildDateGroupedRows(List<TaxInvoice> invoices) {
        List<TaxInvoiceAdapter.ListRow> rows = new ArrayList<>();
        if (invoices.isEmpty()) return rows;

        java.util.LinkedHashMap<Long, List<TaxInvoice>> groups = new java.util.LinkedHashMap<>();
        for (TaxInvoice inv : invoices) {
            long dayKey = resolveInvoiceDayStart(inv);
            List<TaxInvoice> bucket = groups.get(dayKey);
            if (bucket == null) {
                bucket = new ArrayList<>();
                groups.put(dayKey, bucket);
            }
            bucket.add(inv);
        }

        java.util.Calendar cal = java.util.Calendar.getInstance();
        long todayStart = startOfDayMillis(cal);
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1);
        long yesterdayStart = startOfDayMillis(cal);
        java.text.SimpleDateFormat dateFmt = new java.text.SimpleDateFormat("d MMMM yyyy",
                com.client.mystore.utils.LocaleManager.getDisplayLocale(requireContext()));

        for (java.util.Map.Entry<Long, List<TaxInvoice>> entry : groups.entrySet()) {
            long dayKey = entry.getKey();
            List<TaxInvoice> bucket = entry.getValue();
            if (bucket.isEmpty()) continue;

            String title;
            if (dayKey <= 0L) {
                title = getString(R.string.date_unspecified);
            } else {
                String dateStr = com.client.mystore.utils.LocaleManager.toWesternDigits(
                        dateFmt.format(new java.util.Date(dayKey)));
                if (dayKey == todayStart) {
                    title = getString(R.string.date_today_prefix, dateStr);
                } else if (dayKey == yesterdayStart) {
                    title = getString(R.string.date_yesterday_prefix, dateStr);
                } else {
                    title = dateStr;
                }
            }

            rows.add(TaxInvoiceAdapter.ListRow.header(title, bucket.size()));
            for (TaxInvoice inv : bucket) {
                rows.add(TaxInvoiceAdapter.ListRow.invoice(inv));
            }
        }
        return rows;
    }

    private long resolveInvoiceDayStart(TaxInvoice inv) {
        long ms = inv.getInvoiceDateMillis();
        if (ms <= 0 && inv.getInvoiceDate() != null && !inv.getInvoiceDate().trim().isEmpty()) {
            String raw = inv.getInvoiceDate().trim();
            String[] patterns = {"dd/MM/yyyy", "yyyy-MM-dd", "dd-MM-yyyy"};
            for (String p : patterns) {
                try {
                    java.util.Date d = new java.text.SimpleDateFormat(p, Locale.US).parse(raw);
                    if (d != null) {
                        ms = d.getTime();
                        break;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        if (ms <= 0) {
            ms = inv.getCreatedAtMillis();
        }
        if (ms <= 0) return 0L;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(ms);
        return startOfDayMillis(c);
    }

    private static long startOfDayMillis(java.util.Calendar c) {
        java.util.Calendar copy = (java.util.Calendar) c.clone();
        copy.set(java.util.Calendar.HOUR_OF_DAY, 0);
        copy.set(java.util.Calendar.MINUTE, 0);
        copy.set(java.util.Calendar.SECOND, 0);
        copy.set(java.util.Calendar.MILLISECOND, 0);
        return copy.getTimeInMillis();
    }

    private boolean matchesDate(TaxInvoice inv) {
        if (dateFilterMode == SalesInvoicesFilterBottomSheet.DATE_ALL) return true;
        long ts = inv.getInvoiceDateMillis() > 0 ? inv.getInvoiceDateMillis() : inv.getCreatedAtMillis();
        if (dateFilterMode == SalesInvoicesFilterBottomSheet.DATE_SPECIFIC && specificDateMillis > 0) {
            return ts >= specificDateMillis && ts < specificDateMillis + 86_400_000L;
        } else if (dateFilterMode == SalesInvoicesFilterBottomSheet.DATE_RANGE && rangeEndMillis >= rangeStartMillis) {
            return ts >= rangeStartMillis && ts <= rangeEndMillis + 86_399_999L;
        }
        return true;
    }

    private TaxInvoice loadFullInvoice(TaxInvoice summary) {
        TaxInvoice full = taxInvoiceDao.getTaxInvoiceById(summary.getId());
        return full != null ? full : summary;
    }

    @Override
    public void onViewInvoice(TaxInvoice invoice) {
        Intent i = new Intent(requireContext(), TaxInvoiceDetailsActivity.class);
        i.putExtra(TaxInvoiceDetailsActivity.EXTRA_TAX_INVOICE_ID, invoice.getId());
        startActivity(i);
    }

    @Override
    public void onPrintInvoice(TaxInvoice invoice) {
        TaxInvoiceDetailsActivity.printHistorical(
                requireActivity(), loadFullInvoice(invoice), PaperConfig.load(requireContext()));
    }

    @Override
    public void onExportPdf(TaxInvoice invoice) {
        TaxInvoiceDetailsActivity.exportPdfHistorical(
                requireContext(), loadFullInvoice(invoice), PaperConfig.load(requireContext()));
    }

    @Override
    public void onExportImage(TaxInvoice invoice) {
        TaxInvoiceDetailsActivity.exportImageHistorical(
                requireContext(), loadFullInvoice(invoice), PaperConfig.load(requireContext()));
    }

    @Override
    public void onShareInvoice(TaxInvoice invoice) {
        TaxInvoiceDetailsActivity.showShareHistorical(
                requireContext(), loadFullInvoice(invoice), PaperConfig.load(requireContext()));
    }

    @Override
    public void onSearchQueryChanged(String query) {
        currentQuery = query != null ? query.trim() : "";
        applyFilters();
    }

    @Override
    public void onFabClicked() {
        createLauncher.launch(new Intent(requireContext(), CreateTaxInvoiceActivity.class));
    }

    @Override
    public void onQuickAddCategoryClicked() {
    }

    @Override
    public boolean handleBackPressed() {
        return false;
    }

    @Override
    public void onExternalDataRefresh() {
        loadInvoices();
    }
}
