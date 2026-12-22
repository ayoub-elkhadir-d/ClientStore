package com.client.mystore.fragments;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.AddInvoiceActivity;
import com.client.mystore.InvoiceViewerActivity;
import com.client.mystore.R;
import com.client.mystore.adapters.InvoiceAdapter;
import com.client.mystore.adapters.InvoiceCategoryAdapter;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.Invoice;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Photo-based Purchase Receipts section (preserved {@code invoices} table).
 */
public class PurchaseReceiptsFragment extends Fragment implements MainSectionFragment, InvoiceAdapter.OnInvoiceClickListener {

    private DatabaseHelper databaseHelper;
    private MainShellHost host;

    private InvoiceAdapter invoiceAdapter;
    private InvoiceCategoryAdapter invoiceCategoryAdapter;
    private RecyclerView rvInvoices;
    private LinearLayout layoutEmptyInvoices;

    private String selectedInvoiceCategory = null;
    private boolean isInvoiceFavoriteOnly = false;
    private String currentSearchQuery = "";

    private final ActivityResultLauncher<Intent> addInvoiceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    populateInvoiceCategories();
                    refreshInvoiceData();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_purchase_receipts, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        databaseHelper = DatabaseHelper.getInstance(requireContext());
        host = (getActivity() instanceof MainShellHost) ? (MainShellHost) getActivity() : null;
        if (host != null) {
            currentSearchQuery = host.getCurrentSearchQuery();
        }

        layoutEmptyInvoices = view.findViewById(R.id.layout_empty_invoices);
        rvInvoices = view.findViewById(R.id.rv_invoices);
        rvInvoices.setLayoutManager(new GridLayoutManager(requireContext(), calculateSpanCount()));
        invoiceAdapter = new InvoiceAdapter(requireContext(), this);
        rvInvoices.setAdapter(invoiceAdapter);

        if (host != null) {
            RecyclerView rvInvoiceCategories = host.getHeaderInvoiceCategoriesRecyclerView();
            if (rvInvoiceCategories != null) {
                rvInvoiceCategories.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(
                        requireContext(), androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL, false));
                invoiceCategoryAdapter = new InvoiceCategoryAdapter(requireContext(), (position, categoryName, isFavorites) -> {
                    selectedInvoiceCategory = categoryName;
                    isInvoiceFavoriteOnly = isFavorites;
                    refreshInvoiceData();
                });
                rvInvoiceCategories.setAdapter(invoiceCategoryAdapter);
            }
        }

        populateInvoiceCategories();
        refreshInvoiceData();
    }

    @Override
    public void onResume() {
        super.onResume();
        populateInvoiceCategories();
        refreshInvoiceData();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (rvInvoices == null || !isAdded()) return;
        int cols = calculateSpanCount();
        RecyclerView.LayoutManager lm = rvInvoices.getLayoutManager();
        if (lm instanceof GridLayoutManager) {
            ((GridLayoutManager) lm).setSpanCount(cols);
        } else {
            rvInvoices.setLayoutManager(new GridLayoutManager(requireContext(), cols));
        }
    }

    private int calculateSpanCount() {
        int screenWidthDp = getResources().getConfiguration().screenWidthDp;
        if (screenWidthDp >= 1150) return 5;
        if (screenWidthDp >= 840) return 4;
        if (screenWidthDp >= 600) return 3;
        return 2;
    }

    private void populateInvoiceCategories() {
        if (databaseHelper == null || invoiceCategoryAdapter == null) return;
        invoiceCategoryAdapter.setCategories(databaseHelper.getAllCategoriesForInvoices());
    }

    private void refreshInvoiceData() {
        if (databaseHelper == null || invoiceAdapter == null || !isAdded()) return;

        List<Invoice> invoices = databaseHelper.getAllInvoices(isInvoiceFavoriteOnly);
        if (selectedInvoiceCategory != null && !selectedInvoiceCategory.trim().isEmpty()) {
            List<Invoice> byCat = new ArrayList<>();
            for (Invoice inv : invoices) {
                if (selectedInvoiceCategory.equalsIgnoreCase(inv.getCategoryName())) {
                    byCat.add(inv);
                }
            }
            invoices = byCat;
        }
        if (currentSearchQuery != null && !currentSearchQuery.trim().isEmpty()) {
            String query = currentSearchQuery.trim().toLowerCase(Locale.getDefault());
            List<Invoice> filtered = new ArrayList<>();
            for (Invoice inv : invoices) {
                boolean matchesTitle = inv.getTitle() != null && inv.getTitle().toLowerCase(Locale.getDefault()).contains(query);
                boolean matchesSupplier = inv.getSupplierName() != null && inv.getSupplierName().toLowerCase(Locale.getDefault()).contains(query);
                boolean matchesNotes = inv.getNotes() != null && inv.getNotes().toLowerCase(Locale.getDefault()).contains(query);
                boolean matchesCat = inv.getCategoryName() != null && inv.getCategoryName().toLowerCase(Locale.getDefault()).contains(query);
                if (matchesTitle || matchesSupplier || matchesNotes || matchesCat) {
                    filtered.add(inv);
                }
            }
            invoices = filtered;
        }

        invoiceAdapter.setInvoiceList(invoices);
        if (layoutEmptyInvoices != null) {
            layoutEmptyInvoices.setVisibility(invoices.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void resetInvoicesToAll() {
        selectedInvoiceCategory = null;
        isInvoiceFavoriteOnly = false;
        if (invoiceCategoryAdapter != null) {
            invoiceCategoryAdapter.setSelectedPosition(InvoiceCategoryAdapter.POSITION_ALL);
        }
        refreshInvoiceData();
    }

    @Override
    public void onInvoiceClick(Invoice invoice) {
        Intent intent = new Intent(requireContext(), InvoiceViewerActivity.class);
        intent.putExtra(InvoiceViewerActivity.EXTRA_INVOICE_ID, invoice.getId());
        addInvoiceLauncher.launch(intent);
    }

    @Override
    public void onInvoiceLongClick(Invoice invoice) {
        Intent intent = new Intent(requireContext(), AddInvoiceActivity.class);
        intent.putExtra(AddInvoiceActivity.EXTRA_INVOICE_ID, invoice.getId());
        addInvoiceLauncher.launch(intent);
    }

    @Override
    public void onInvoiceFavoriteToggle(Invoice invoice) {
        boolean newState = !invoice.isFavorite();
        invoice.setFavorite(newState);
        databaseHelper.setInvoiceFavorite(invoice.getId(), newState);
        invoiceAdapter.notifyDataSetChanged();
        Toast.makeText(requireContext(),
                newState ? R.string.added_to_favorites : R.string.removed_from_favorites,
                Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onSearchQueryChanged(String query) {
        currentSearchQuery = query != null ? query : "";
        refreshInvoiceData();
    }

    @Override
    public void onFabClicked() {
        addInvoiceLauncher.launch(new Intent(requireContext(), AddInvoiceActivity.class));
    }

    @Override
    public void onQuickAddCategoryClicked() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_category_quick, null);
        EditText etCategoryName = dialogView.findViewById(R.id.et_quick_category_name);
        TextView tvDialogTitle = dialogView.findViewById(R.id.tv_quick_category_title);
        tvDialogTitle.setText(R.string.add_invoice_category_title);
        etCategoryName.setHint(R.string.invoice_category_name_hint);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .create();

        dialogView.findViewById(R.id.btn_cancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btn_save).setOnClickListener(v -> {
            String name = etCategoryName.getText().toString().trim();
            if (name.isEmpty()) {
                etCategoryName.setError(getString(R.string.error_category_name_empty));
                return;
            }
            long id = databaseHelper.insertInvoiceCategory(name);
            if (id != -1) {
                populateInvoiceCategories();
                selectedInvoiceCategory = name;
                if (invoiceCategoryAdapter != null) {
                    invoiceCategoryAdapter.setSelectedCategory(name);
                }
                refreshInvoiceData();
                dialog.dismiss();
                Toast.makeText(requireContext(), R.string.add_invoice_category_title, Toast.LENGTH_SHORT).show();
            } else {
                etCategoryName.setError("هذا القسم موجود بالفعل");
            }
        });
        dialog.show();
    }

    @Override
    public boolean handleBackPressed() {
        if (selectedInvoiceCategory != null || isInvoiceFavoriteOnly) {
            resetInvoicesToAll();
            return true;
        }
        return false;
    }

    @Override
    public void onExternalDataRefresh() {
        populateInvoiceCategories();
        refreshInvoiceData();
    }
}
