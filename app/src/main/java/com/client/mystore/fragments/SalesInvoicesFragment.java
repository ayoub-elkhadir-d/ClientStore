package com.client.mystore.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.CreateSalesInvoiceActivity;
import com.client.mystore.R;
import com.client.mystore.SalesInvoiceDetailsActivity;
import com.client.mystore.adapters.SalesInvoiceAdapter;
import com.client.mystore.database.SalesInvoiceDao;
import com.client.mystore.dialogs.SalesInvoicesFilterBottomSheet;
import com.client.mystore.dialogs.SalesInvoicesSortBottomSheet;
import com.client.mystore.models.SalesInvoice;
import com.client.mystore.utils.InvoicePdfGenerator;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.utils.concurrent.AppExecutors;
import com.client.mystore.utils.concurrent.TaskCallback;
import com.client.mystore.utils.concurrent.TaskHandle;
import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Sales Invoices List tab (Stitch S-09): KPIs, toolbar filter & sort bottom sheets, and 2-column date-grouped grid.
 */
public class SalesInvoicesFragment extends Fragment implements
        SalesInvoiceAdapter.OnSalesInvoiceActionListener,
        MainSectionFragment {

    private SalesInvoiceDao salesInvoiceDao;
    private SalesInvoiceAdapter adapter;
    private MainShellHost host;

    private TextView tvFilterBadge;
    private MaterialButton btnSort;
    private TextView tvKpiTotal, tvKpiCollected, tvKpiUnpaid, tvKpiCount;
    private View layoutEmpty;

    private String currentQuery = "";
    private String statusFilter = "ALL";
    private int dateFilterMode = SalesInvoicesFilterBottomSheet.DATE_ALL;
    private long specificDateMillis = 0L;
    private long rangeStartMillis = 0L;
    private long rangeEndMillis = 0L;
    private int sortMode = SalesInvoicesSortBottomSheet.SORT_NEWEST;
    private TaskHandle invoicesTaskHandle;

    private final ActivityResultLauncher<android.content.Intent> createInvoiceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == android.app.Activity.RESULT_OK) {
                    refreshInvoices();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_sales_invoices, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        salesInvoiceDao = new SalesInvoiceDao(requireContext());
        host = (getActivity() instanceof MainShellHost) ? (MainShellHost) getActivity() : null;
        if (host != null) {
            currentQuery = host.getCurrentSearchQuery();
        }

        tvFilterBadge = view.findViewById(R.id.tv_invoices_filter_badge);
        MaterialButton btnFilter = view.findViewById(R.id.btn_invoices_filter);
        btnSort = view.findViewById(R.id.btn_invoices_sort);
        tvKpiTotal = view.findViewById(R.id.tv_kpi_si_total);
        tvKpiCollected = view.findViewById(R.id.tv_kpi_si_collected);
        tvKpiUnpaid = view.findViewById(R.id.tv_kpi_si_unpaid);
        tvKpiCount = view.findViewById(R.id.tv_kpi_si_count);
        layoutEmpty = view.findViewById(R.id.layout_sales_empty);

        ImageView ivEmpty = view.findViewById(R.id.iv_empty_icon);
        TextView tvEmptyTitle = view.findViewById(R.id.tv_empty_title);
        TextView tvEmptySub = view.findViewById(R.id.tv_empty_subtitle);
        if (ivEmpty != null) ivEmpty.setImageResource(R.drawable.ic_receipt);
        if (tvEmptyTitle != null) tvEmptyTitle.setText(R.string.sales_empty_title);
        if (tvEmptySub != null) tvEmptySub.setText(R.string.sales_empty_desc);

        RecyclerView rv = view.findViewById(R.id.rv_sales_invoices);
        adapter = new SalesInvoiceAdapter(requireContext(), this);
        GridLayoutManager glm = new GridLayoutManager(requireContext(), 2);
        com.client.mystore.utils.CenteredUnpairedGridHelper.attach(rv, glm, adapter);
        rv.setAdapter(adapter);

        View btnEmptyCreate = view.findViewById(R.id.btn_empty_create_invoice);
        if (btnEmptyCreate != null) {
            btnEmptyCreate.setOnClickListener(v -> onFabClicked());
        }

        if (btnFilter != null) {
            btnFilter.setOnClickListener(v -> SalesInvoicesFilterBottomSheet.newInstance(
                    statusFilter,
                    dateFilterMode,
                    specificDateMillis,
                    rangeStartMillis,
                    rangeEndMillis,
                    (newStatus, newDateMode, newSpecific, newStart, newEnd) -> {
                        statusFilter = newStatus;
                        dateFilterMode = newDateMode;
                        specificDateMillis = newSpecific;
                        rangeStartMillis = newStart;
                        rangeEndMillis = newEnd;
                        updateToolbarIndicators();
                        refreshInvoices();
                    }
            ).show(getParentFragmentManager(), SalesInvoicesFilterBottomSheet.TAG));
        }

        if (btnSort != null) {
            btnSort.setOnClickListener(v -> SalesInvoicesSortBottomSheet.newInstance(
                    sortMode,
                    newSortMode -> {
                        sortMode = newSortMode;
                        updateToolbarIndicators();
                        refreshInvoices();
                    }
            ).show(getParentFragmentManager(), SalesInvoicesSortBottomSheet.TAG));
        }

        updateToolbarIndicators();
        refreshInvoices();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshInvoices();
    }

    private void updateToolbarIndicators() {
        int activeFilters = 0;
        if (statusFilter != null && !"ALL".equals(statusFilter)) {
            activeFilters++;
        }
        if (dateFilterMode != SalesInvoicesFilterBottomSheet.DATE_ALL) {
            activeFilters++;
        }
        if (tvFilterBadge != null) {
            if (activeFilters > 0) {
                tvFilterBadge.setText(String.valueOf(activeFilters));
                tvFilterBadge.setVisibility(View.VISIBLE);
            } else {
                tvFilterBadge.setVisibility(View.GONE);
            }
        }
        if (btnSort != null) {
            btnSort.setText(getString(R.string.sort_prefix_format,
                    SalesInvoicesSortBottomSheet.getSortLabel(requireContext(), sortMode)));
        }
    }

    private boolean matchesDateFilter(SalesInvoice inv) {
        if (dateFilterMode == SalesInvoicesFilterBottomSheet.DATE_ALL) {
            return true;
        }
        long ts = inv.getCreatedAtMillis();
        if (ts <= 0L) return false;

        if (dateFilterMode == SalesInvoicesFilterBottomSheet.DATE_SPECIFIC && specificDateMillis > 0L) {
            Calendar endCal = Calendar.getInstance();
            endCal.setTimeInMillis(specificDateMillis);
            endCal.set(Calendar.HOUR_OF_DAY, 23);
            endCal.set(Calendar.MINUTE, 59);
            endCal.set(Calendar.SECOND, 59);
            endCal.set(Calendar.MILLISECOND, 999);
            return ts >= specificDateMillis && ts <= endCal.getTimeInMillis();
        }

        if (dateFilterMode == SalesInvoicesFilterBottomSheet.DATE_RANGE) {
            if (rangeStartMillis > 0L && ts < rangeStartMillis) return false;
            if (rangeEndMillis > 0L && ts > rangeEndMillis) return false;
            return true;
        }
        return true;
    }

    private static final class SalesInvoiceLoadResult {
        final List<SalesInvoice> filtered;
        final double totalNet;
        final double collected;
        final double unpaid;

        SalesInvoiceLoadResult(List<SalesInvoice> filtered, double totalNet, double collected, double unpaid) {
            this.filtered = filtered;
            this.totalNet = totalNet;
            this.collected = collected;
            this.unpaid = unpaid;
        }
    }

    private void refreshInvoices() {
        if (salesInvoiceDao == null || adapter == null || !isAdded()) return;
        if (invoicesTaskHandle != null) invoicesTaskHandle.cancel();

        final String querySnapshot = currentQuery;
        final String statusSnapshot = statusFilter;
        final int sortSnapshot = sortMode;

        invoicesTaskHandle = AppExecutors.getInstance().executeForFragment(this, () -> {
            List<SalesInvoice> raw = salesInvoiceDao.getSalesInvoices(querySnapshot, statusSnapshot);

            List<SalesInvoice> filtered = new ArrayList<>();
            double totalNet = 0.0;
            double collected = 0.0;
            double unpaid = 0.0;

            for (SalesInvoice inv : raw) {
                if (!matchesDateFilter(inv)) continue;
                filtered.add(inv);
                totalNet += inv.getTotalNet();
                collected += inv.getAmountPaid();
                unpaid += inv.getRemainingAmount();
            }
            return new SalesInvoiceLoadResult(filtered, totalNet, collected, unpaid);
        }, new TaskCallback<SalesInvoiceLoadResult>() {
            @Override
            public void onSuccess(SalesInvoiceLoadResult res) {
                if (tvKpiTotal != null) tvKpiTotal.setText(String.format(Locale.US, "%,.0f د.م", res.totalNet));
                if (tvKpiCollected != null) tvKpiCollected.setText(String.format(Locale.US, "%,.0f د.م", res.collected));
                if (tvKpiUnpaid != null) tvKpiUnpaid.setText(String.format(Locale.US, "%,.0f د.م", res.unpaid));
                if (tvKpiCount != null) tvKpiCount.setText(String.valueOf(res.filtered.size()));

                adapter.setInvoices(res.filtered, sortSnapshot);
                if (layoutEmpty != null) {
                    layoutEmpty.setVisibility(res.filtered.isEmpty() ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void onError(@NonNull Exception error) {
                if (getContext() != null) {
                    Toast.makeText(getContext(), R.string.error_load_invoices, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    @Override
    public void onDestroyView() {
        if (invoicesTaskHandle != null) {
            invoicesTaskHandle.cancel();
            invoicesTaskHandle = null;
        }
        super.onDestroyView();
    }

    @Override
    public void onViewInvoice(SalesInvoice invoice) {
        android.content.Intent intent = new android.content.Intent(requireContext(), SalesInvoiceDetailsActivity.class);
        intent.putExtra(SalesInvoiceDetailsActivity.EXTRA_SALES_INVOICE_ID, invoice.getId());
        createInvoiceLauncher.launch(intent);
    }

    @Override
    public void onPrintInvoice(SalesInvoice invoice) {
        SalesInvoice full = salesInvoiceDao.getSalesInvoiceById(invoice.getId());
        if (full == null) {
            Toast.makeText(requireContext(), R.string.error_load_invoice_details, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            InvoicePdfGenerator.printInvoice(
                    requireContext(), full, StoreProfileManager.getInstance(requireContext()));
        } catch (Exception e) {
            Toast.makeText(requireContext(), R.string.error_prepare_print, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onShareInvoiceImage(SalesInvoice invoice) {
        SalesInvoice full = salesInvoiceDao.getSalesInvoiceById(invoice.getId());
        if (full == null) {
            Toast.makeText(requireContext(), R.string.error_load_invoice_details, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File pdf = InvoicePdfGenerator.generateBonDeCommandePdf(
                    requireContext(), full, StoreProfileManager.getInstance(requireContext()));
            File imageFile = InvoicePdfGenerator.renderPdfToImageFile(
                    requireContext(), pdf, full.getInvoiceNumber());
            InvoicePdfGenerator.shareImage(requireContext(), imageFile);
        } catch (Exception e) {
            Toast.makeText(requireContext(), R.string.error_export_image, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onShareInvoicePdf(SalesInvoice invoice) {
        SalesInvoice full = salesInvoiceDao.getSalesInvoiceById(invoice.getId());
        if (full == null) {
            Toast.makeText(requireContext(), R.string.error_load_invoice_details, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File pdf = InvoicePdfGenerator.generateBonDeCommandePdf(
                    requireContext(), full, StoreProfileManager.getInstance(requireContext()));
            InvoicePdfGenerator.sharePdf(requireContext(), pdf);
        } catch (Exception e) {
            Toast.makeText(requireContext(), R.string.error_export_pdf, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onSearchQueryChanged(String query) {
        currentQuery = query != null ? query.trim() : "";
        refreshInvoices();
    }

    @Override
    public void onFabClicked() {
        createInvoiceLauncher.launch(
                new android.content.Intent(requireContext(), CreateSalesInvoiceActivity.class));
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
        refreshInvoices();
    }
}
