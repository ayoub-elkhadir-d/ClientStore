package com.client.mystore;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.adapters.TaxInvoiceAdapter;
import com.client.mystore.database.TaxInvoiceDao;
import com.client.mystore.dialogs.SalesInvoicesFilterBottomSheet;
import com.client.mystore.dialogs.SalesInvoicesSortBottomSheet;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.TaxInvoice;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Dedicated Invoice History section ("Factures") displaying saved Tax Invoices only.
 * Never displays Bons de commande or Bons de livraison.
 */
public class TaxInvoicesActivity extends BaseActivity implements TaxInvoiceAdapter.OnTaxInvoiceActionListener {

    private TaxInvoiceDao taxInvoiceDao;
    private TaxInvoiceAdapter adapter;
    private final List<TaxInvoice> allInvoices = new ArrayList<>();
    private final List<TaxInvoice> filteredInvoices = new ArrayList<>();

    private TextView tvCount;
    private View layoutEmpty;
    private MaterialButton btnFilter, btnSort;

    private String searchQuery = "";
    private String statusFilter = "ALL";
    private int dateFilterMode = SalesInvoicesFilterBottomSheet.DATE_ALL;
    private long specificDateMillis = 0L;
    private long rangeStartMillis = 0L;
    private long rangeEndMillis = 0L;
    private int sortMode = SalesInvoicesSortBottomSheet.SORT_NEWEST;

    private final ActivityResultLauncher<Intent> createLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> loadInvoices());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_tax_invoices);
        taxInvoiceDao = new TaxInvoiceDao(this);

        findViewById(R.id.btn_tax_hist_back).setOnClickListener(v -> finish());
        tvCount = findViewById(R.id.tv_tax_hist_count);
        layoutEmpty = findViewById(R.id.layout_tax_hist_empty);
        btnFilter = findViewById(R.id.btn_tax_hist_filter);
        btnSort = findViewById(R.id.btn_tax_hist_sort);

        RecyclerView rv = findViewById(R.id.rv_tax_invoices);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TaxInvoiceAdapter(filteredInvoices, this);
        rv.setAdapter(adapter);

        EditText etSearch = findViewById(R.id.et_tax_hist_search);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                applyFilters();
            }
        });

        btnFilter.setOnClickListener(v -> openFilterSheet());
        btnSort.setOnClickListener(v -> toggleSort());

        View.OnClickListener openCreate = v ->
                createLauncher.launch(new Intent(this, CreateTaxInvoiceActivity.class));
        findViewById(R.id.fab_new_tax_invoice).setOnClickListener(openCreate);
        findViewById(R.id.btn_tax_hist_empty_create).setOnClickListener(openCreate);

        loadInvoices();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadInvoices();
    }

    private void loadInvoices() {
        allInvoices.clear();
        allInvoices.addAll(taxInvoiceDao.getAllTaxInvoices());
        applyFilters();
    }

    private void toggleSort() {
        sortMode = (sortMode == SalesInvoicesSortBottomSheet.SORT_NEWEST)
                ? SalesInvoicesSortBottomSheet.SORT_OLDEST
                : SalesInvoicesSortBottomSheet.SORT_NEWEST;
        btnSort.setText(sortMode == SalesInvoicesSortBottomSheet.SORT_NEWEST
                ? "الأحدث أولاً" : "الأقدم أولاً");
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
        sheet.show(getSupportFragmentManager(), "tax_invoice_filter");
    }

    private void applyFilters() {
        filteredInvoices.clear();
        for (TaxInvoice inv : allInvoices) {
            if (!"ALL".equals(statusFilter) && !statusFilter.equals(inv.getPaymentStatus())) {
                continue;
            }
            if (!matchesSearch(inv)) {
                continue;
            }
            if (!matchesDate(inv)) {
                continue;
            }
            filteredInvoices.add(inv);
        }

        Collections.sort(filteredInvoices, (a, b) -> {
            long ta = a.getCreatedAtMillis() > 0 ? a.getCreatedAtMillis() : a.getInvoiceDateMillis();
            long tb = b.getCreatedAtMillis() > 0 ? b.getCreatedAtMillis() : b.getInvoiceDateMillis();
            return sortMode == SalesInvoicesSortBottomSheet.SORT_NEWEST
                    ? Long.compare(tb, ta)
                    : Long.compare(ta, tb);
        });

        adapter.notifyDataSetChanged();
        tvCount.setText(String.format(Locale.US, "%d فاتورة", filteredInvoices.size()));
        layoutEmpty.setVisibility(filteredInvoices.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean matchesSearch(TaxInvoice inv) {
        if (searchQuery.isEmpty()) return true;
        String num = inv.getInvoiceNumber() != null ? inv.getInvoiceNumber().toLowerCase(Locale.ROOT) : "";
        String cust = inv.getCustomerName() != null ? inv.getCustomerName().toLowerCase(Locale.ROOT) : "";
        return num.contains(searchQuery) || cust.contains(searchQuery);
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
        Intent i = new Intent(this, TaxInvoiceDetailsActivity.class);
        i.putExtra(TaxInvoiceDetailsActivity.EXTRA_TAX_INVOICE_ID, invoice.getId());
        startActivity(i);
    }

    @Override
    public void onPrintInvoice(TaxInvoice invoice) {
        TaxInvoiceDetailsActivity.printHistorical(this, loadFullInvoice(invoice), PaperConfig.load(this));
    }

    @Override
    public void onExportPdf(TaxInvoice invoice) {
        TaxInvoiceDetailsActivity.exportPdfHistorical(this, loadFullInvoice(invoice), PaperConfig.load(this));
    }

    @Override
    public void onExportImage(TaxInvoice invoice) {
        TaxInvoiceDetailsActivity.exportImageHistorical(this, loadFullInvoice(invoice), PaperConfig.load(this));
    }

    @Override
    public void onShareInvoice(TaxInvoice invoice) {
        TaxInvoiceDetailsActivity.showShareHistorical(this, loadFullInvoice(invoice), PaperConfig.load(this));
    }
}
