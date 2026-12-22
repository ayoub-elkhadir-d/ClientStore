package com.client.mystore.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.AddSupplierActivity;
import com.client.mystore.R;
import com.client.mystore.SupplierDetailsActivity;
import com.client.mystore.adapters.SupplierAdapter;
import com.client.mystore.database.SupplierDao;
import com.client.mystore.models.Supplier;
import com.client.mystore.utils.concurrent.AppExecutors;
import com.client.mystore.utils.concurrent.TaskCallback;
import com.client.mystore.utils.concurrent.TaskHandle;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Suppliers directory tab (Stitch S-05): KPI strip, search, status filter chips, and dialer integration.
 */
public class SuppliersFragment extends Fragment implements
        SupplierAdapter.OnSupplierActionListener,
        MainSectionFragment {

    private SupplierDao supplierDao;
    private SupplierAdapter adapter;
    private MainShellHost host;

    private TextView tvFilterBadge;
    private TextView tvKpiTotal, tvKpiWithBalance, tvKpiOwed;
    private View layoutEmpty;

    private String currentQuery = "";
    private int filterMode = 0; // 0=All, 1=With balance, 2=Paid
    private int sortMode = 0; // 0=Default/Newest, 1=Name A-Z, 2=Highest Balance
    private TaskHandle suppliersTaskHandle;

    private final ActivityResultLauncher<Intent> addSupplierLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == android.app.Activity.RESULT_OK) {
                    refreshSuppliers();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_suppliers, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        supplierDao = new SupplierDao(requireContext());
        host = (getActivity() instanceof MainShellHost) ? (MainShellHost) getActivity() : null;
        if (host != null) {
            currentQuery = host.getCurrentSearchQuery();
        }

        tvFilterBadge = view.findViewById(R.id.tv_sup_filter_badge);
        tvKpiTotal = view.findViewById(R.id.tv_kpi_sup_total);
        tvKpiWithBalance = view.findViewById(R.id.tv_kpi_sup_with_balance);
        tvKpiOwed = view.findViewById(R.id.tv_kpi_sup_owed);
        layoutEmpty = view.findViewById(R.id.layout_suppliers_empty);

        ImageView ivEmpty = view.findViewById(R.id.iv_empty_icon);
        TextView tvEmptyTitle = view.findViewById(R.id.tv_empty_title);
        TextView tvEmptySub = view.findViewById(R.id.tv_empty_subtitle);
        if (ivEmpty != null) ivEmpty.setImageResource(R.drawable.ic_empty_suppliers_illustration);
        if (tvEmptyTitle != null) tvEmptyTitle.setText(R.string.suppliers_empty_title);
        if (tvEmptySub != null) tvEmptySub.setText(R.string.suppliers_empty_desc);

        View btnFilter = view.findViewById(R.id.btn_sup_filter);
        if (btnFilter != null) btnFilter.setOnClickListener(this::showFilterMenu);

        View btnSort = view.findViewById(R.id.btn_sup_sort);
        if (btnSort != null) btnSort.setOnClickListener(this::showSortMenu);

        View btnEmptyCreate = view.findViewById(R.id.btn_sup_empty_create);
        if (btnEmptyCreate != null) btnEmptyCreate.setOnClickListener(v -> onFabClicked());

        RecyclerView rv = view.findViewById(R.id.rv_suppliers);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new SupplierAdapter(requireContext(), this);
        rv.setAdapter(adapter);

        refreshSuppliers();
    }

    private void showFilterMenu(View anchor) {
        java.util.List<com.client.mystore.utils.CustomSelectPopup.Option> opts = new ArrayList<>();
        opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(0, getString(R.string.suppliers_filter_all), "", R.drawable.ic_local_shipping));
        opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(1, getString(R.string.suppliers_filter_unpaid), "", R.drawable.ic_payments));
        opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(2, getString(R.string.suppliers_filter_paid), "", R.drawable.ic_check_circle));
        com.client.mystore.utils.CustomSelectPopup.show(
                anchor, getString(R.string.suppliers_filter_title), opts, filterMode, false, opt -> {
                    filterMode = opt.index;
                    refreshSuppliers();
                });
    }

    private void showSortMenu(View anchor) {
        java.util.List<com.client.mystore.utils.CustomSelectPopup.Option> opts = new ArrayList<>();
        opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(0, getString(R.string.sort_newest_first), "", R.drawable.ic_sort_arrows));
        opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(1, getString(R.string.suppliers_sort_name_az), "", R.drawable.ic_person));
        opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(2, getString(R.string.suppliers_sort_highest_balance), "", R.drawable.ic_payments));
        com.client.mystore.utils.CustomSelectPopup.show(
                anchor, getString(R.string.suppliers_sort_title), opts, sortMode, false, opt -> {
                    sortMode = opt.index;
                    refreshSuppliers();
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshSuppliers();
    }

    private static final class SupplierLoadResult {
        final int totalCount;
        final int withBalanceCount;
        final double totalOwed;
        final List<Supplier> filtered;

        SupplierLoadResult(int totalCount, int withBalanceCount, double totalOwed, List<Supplier> filtered) {
            this.totalCount = totalCount;
            this.withBalanceCount = withBalanceCount;
            this.totalOwed = totalOwed;
            this.filtered = filtered;
        }
    }

    private void refreshSuppliers() {
        if (supplierDao == null || adapter == null || !isAdded()) return;
        if (suppliersTaskHandle != null) suppliersTaskHandle.cancel();

        final String querySnapshot = currentQuery;
        final int filterSnapshot = filterMode;
        final int sortSnapshot = sortMode;

        suppliersTaskHandle = AppExecutors.getInstance().executeForFragment(this, () -> {
            List<Supplier> all = supplierDao.getAllSuppliers(querySnapshot, "ALL");
            int totalCount = all.size();
            int withBalanceCount = 0;
            double totalOwed = 0.0;

            List<Supplier> filtered = new ArrayList<>();
            for (Supplier s : all) {
                double balance = s.getOutstandingBalance();
                if (balance > 0.001) {
                    withBalanceCount++;
                    totalOwed += balance;
                }
                if (filterSnapshot == 1 && balance <= 0.001) continue;
                if (filterSnapshot == 2 && balance > 0.001) continue;
                filtered.add(s);
            }

            if (sortSnapshot == 1) {
                filtered.sort((a, b) -> a.getFullName().compareToIgnoreCase(b.getFullName()));
            } else if (sortSnapshot == 2) {
                filtered.sort((a, b) -> Double.compare(b.getOutstandingBalance(), a.getOutstandingBalance()));
            }
            return new SupplierLoadResult(totalCount, withBalanceCount, totalOwed, filtered);
        }, new TaskCallback<SupplierLoadResult>() {
            @Override
            public void onSuccess(SupplierLoadResult res) {
                if (tvFilterBadge != null) {
                    tvFilterBadge.setVisibility(filterSnapshot != 0 ? View.VISIBLE : View.GONE);
                    tvFilterBadge.setText("1");
                }
                if (tvKpiTotal != null) tvKpiTotal.setText(String.valueOf(res.totalCount));
                if (tvKpiWithBalance != null) tvKpiWithBalance.setText(String.valueOf(res.withBalanceCount));
                if (tvKpiOwed != null) {
                    tvKpiOwed.setText(String.format(Locale.US, "%,.0f د.م", res.totalOwed));
                }

                adapter.setSuppliers(res.filtered);
                if (layoutEmpty != null) {
                    layoutEmpty.setVisibility(res.filtered.isEmpty() ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void onError(@NonNull Exception error) {
                if (getContext() != null) {
                    Toast.makeText(getContext(), R.string.error_load_suppliers, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    @Override
    public void onDestroyView() {
        if (suppliersTaskHandle != null) {
            suppliersTaskHandle.cancel();
            suppliersTaskHandle = null;
        }
        super.onDestroyView();
    }

    @Override
    public void onSupplierDetails(Supplier supplier) {
        Intent intent = new Intent(requireContext(), SupplierDetailsActivity.class);
        intent.putExtra(SupplierDetailsActivity.EXTRA_SUPPLIER_ID, supplier.getId());
        startActivity(intent);
    }

    @Override
    public void onSupplierCall(Supplier supplier) {
        if (supplier.getPhone().isEmpty()) return;
        Intent dial = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + supplier.getPhone()));
        startActivity(dial);
    }

    @Override
    public void onSupplierEdit(Supplier supplier) {
        Intent intent = new Intent(requireContext(), AddSupplierActivity.class);
        intent.putExtra(AddSupplierActivity.EXTRA_SUPPLIER_ID, supplier.getId());
        addSupplierLauncher.launch(intent);
    }

    @Override
    public void onSearchQueryChanged(String query) {
        currentQuery = query != null ? query.trim() : "";
        refreshSuppliers();
    }

    @Override
    public void onFabClicked() {
        addSupplierLauncher.launch(new Intent(requireContext(), AddSupplierActivity.class));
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
        refreshSuppliers();
    }
}
