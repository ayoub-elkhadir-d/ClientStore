package com.client.mystore.fragments;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.AddCreditActivity;
import com.client.mystore.ImageViewerActivity;
import com.client.mystore.R;
import com.client.mystore.adapters.CreditAdapter;
import com.client.mystore.adapters.CreditCategoryAdapter;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.CreditRecord;
import com.client.mystore.utils.CreditReminderHelper;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Credit & Debt ledger section with KPI summary cards, filter chips, and reminders.
 */
public class CreditsFragment extends Fragment implements MainSectionFragment, CreditAdapter.OnCreditActionListener {

    private static final String ARG_INITIAL_FILTER = "arg_initial_filter";

    private DatabaseHelper databaseHelper;
    private MainShellHost host;

    private CreditAdapter creditAdapter;
    private CreditCategoryAdapter creditCategoryAdapter;

    private TextView tvSummaryLentAmount;
    private TextView tvSummaryLentCount;
    private TextView tvSummaryBorrowedAmount;
    private TextView tvSummaryBorrowedCount;
    private TextView tvSummaryNetAmount;
    private LinearLayout layoutEmptyCredit;

    private int selectedCreditFilterId = CreditCategoryAdapter.FILTER_ALL;
    private String currentSearchQuery = "";

    private final ActivityResultLauncher<Intent> addCreditLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    refreshCreditData();
                    if (host != null) host.refreshNotificationBadge();
                }
            });

    public static CreditsFragment newInstance(int initialFilterId) {
        CreditsFragment fragment = new CreditsFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_INITIAL_FILTER, initialFilterId);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_credits, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        databaseHelper = DatabaseHelper.getInstance(requireContext());
        host = (getActivity() instanceof MainShellHost) ? (MainShellHost) getActivity() : null;

        if (getArguments() != null) {
            selectedCreditFilterId = getArguments().getInt(ARG_INITIAL_FILTER, CreditCategoryAdapter.FILTER_ALL);
        }
        if (host != null) {
            currentSearchQuery = host.getCurrentSearchQuery();
        }

        tvSummaryLentAmount = view.findViewById(R.id.tv_summary_lent_amount);
        tvSummaryLentCount = view.findViewById(R.id.tv_summary_lent_count);
        tvSummaryBorrowedAmount = view.findViewById(R.id.tv_summary_borrowed_amount);
        tvSummaryBorrowedCount = view.findViewById(R.id.tv_summary_borrowed_count);
        tvSummaryNetAmount = view.findViewById(R.id.tv_summary_net_amount);
        layoutEmptyCredit = view.findViewById(R.id.layout_empty_credit);

        MaterialCardView cardSummaryLent = view.findViewById(R.id.card_summary_lent);
        if (cardSummaryLent != null) {
            cardSummaryLent.setOnClickListener(v -> applyFilter(CreditCategoryAdapter.FILTER_LENT));
        }
        MaterialCardView cardSummaryBorrowed = view.findViewById(R.id.card_summary_borrowed);
        if (cardSummaryBorrowed != null) {
            cardSummaryBorrowed.setOnClickListener(v -> applyFilter(CreditCategoryAdapter.FILTER_BORROWED));
        }

        RecyclerView rvCredits = view.findViewById(R.id.rv_credits);
        rvCredits.setLayoutManager(new LinearLayoutManager(requireContext()));
        creditAdapter = new CreditAdapter(requireContext(), this);
        rvCredits.setAdapter(creditAdapter);

        if (host != null) {
            RecyclerView rvCreditCategories = host.getHeaderCreditCategoriesRecyclerView();
            if (rvCreditCategories != null) {
                rvCreditCategories.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(
                        requireContext(), androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL, false));
                creditCategoryAdapter = new CreditCategoryAdapter(requireContext(), filterId -> {
                    selectedCreditFilterId = filterId;
                    refreshCreditList();
                });
                creditCategoryAdapter.setSelectedFilterId(selectedCreditFilterId);
                rvCreditCategories.setAdapter(creditCategoryAdapter);
            }
        }

        refreshCreditData();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshCreditData();
    }

    public void applyFilter(int filterId) {
        selectedCreditFilterId = filterId;
        if (creditCategoryAdapter != null) {
            creditCategoryAdapter.setSelectedFilterId(filterId);
        }
        refreshCreditList();
    }

    private void refreshCreditData() {
        if (databaseHelper == null || !isAdded()) return;
        double totalLent = databaseHelper.getTotalAmountByType(CreditRecord.TYPE_LENT);
        double totalBorrowed = databaseHelper.getTotalAmountByType(CreditRecord.TYPE_BORROWED);
        double netBalance = totalLent - totalBorrowed;

        List<CreditRecord> lentList = databaseHelper.getCreditsByType(CreditRecord.TYPE_LENT);
        List<CreditRecord> borrowedList = databaseHelper.getCreditsByType(CreditRecord.TYPE_BORROWED);

        if (tvSummaryLentAmount != null) {
            tvSummaryLentAmount.setText(String.format(Locale.getDefault(), "%.2f درهم", totalLent));
        }
        if (tvSummaryLentCount != null) {
            tvSummaryLentCount.setText(getString(R.string.credit_summary_count, lentList.size()));
        }
        if (tvSummaryBorrowedAmount != null) {
            tvSummaryBorrowedAmount.setText(String.format(Locale.getDefault(), "%.2f درهم", totalBorrowed));
        }
        if (tvSummaryBorrowedCount != null) {
            tvSummaryBorrowedCount.setText(getString(R.string.credit_summary_count, borrowedList.size()));
        }
        if (tvSummaryNetAmount != null) {
            if (netBalance >= 0) {
                tvSummaryNetAmount.setText(String.format(Locale.getDefault(), "+ %.2f درهم", netBalance));
                tvSummaryNetAmount.setTextColor(Color.parseColor("#10B981"));
            } else {
                tvSummaryNetAmount.setText(String.format(Locale.getDefault(), "- %.2f درهم", Math.abs(netBalance)));
                tvSummaryNetAmount.setTextColor(Color.parseColor("#D97706"));
            }
        }
        refreshCreditList();
    }

    private void refreshCreditList() {
        if (databaseHelper == null || creditAdapter == null || !isAdded()) return;

        List<CreditRecord> list;
        if (selectedCreditFilterId == CreditCategoryAdapter.FILTER_BORROWED) {
            list = databaseHelper.getCreditsByType(CreditRecord.TYPE_BORROWED);
        } else if (selectedCreditFilterId == CreditCategoryAdapter.FILTER_FAVORITES) {
            list = databaseHelper.getAllCredits(true);
        } else if (selectedCreditFilterId == CreditCategoryAdapter.FILTER_DUE) {
            list = databaseHelper.getPendingDueReminders();
        } else if (selectedCreditFilterId == CreditCategoryAdapter.FILTER_LENT) {
            list = databaseHelper.getCreditsByType(CreditRecord.TYPE_LENT);
        } else {
            list = databaseHelper.getAllCredits(false);
        }

        if (currentSearchQuery != null && !currentSearchQuery.trim().isEmpty()) {
            String query = currentSearchQuery.trim().toLowerCase(Locale.getDefault());
            List<CreditRecord> filtered = new ArrayList<>();
            for (CreditRecord r : list) {
                boolean matchesName = r.getPersonName() != null && r.getPersonName().toLowerCase(Locale.getDefault()).contains(query);
                boolean matchesTitle = r.getTitle() != null && r.getTitle().toLowerCase(Locale.getDefault()).contains(query);
                boolean matchesAmount = String.valueOf(r.getAmount()).contains(query);
                if (matchesName || matchesTitle || matchesAmount) {
                    filtered.add(r);
                }
            }
            list = filtered;
        }

        creditAdapter.setCreditList(list);
        if (layoutEmptyCredit != null) {
            layoutEmptyCredit.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void showCreditTypeSelectionDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_credit_type_selection, null);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .create();

        dialogView.findViewById(R.id.card_select_borrowed).setOnClickListener(v -> {
            dialog.dismiss();
            launchAddCredit(CreditRecord.TYPE_BORROWED);
        });
        dialogView.findViewById(R.id.card_select_lent).setOnClickListener(v -> {
            dialog.dismiss();
            launchAddCredit(CreditRecord.TYPE_LENT);
        });
        dialog.show();
    }

    private void launchAddCredit(String creditType) {
        Intent intent = new Intent(requireContext(), AddCreditActivity.class);
        intent.putExtra(AddCreditActivity.EXTRA_DEFAULT_TYPE, creditType);
        addCreditLauncher.launch(intent);
    }

    @Override
    public void onCreditClick(CreditRecord credit) {
        Intent intent = new Intent(requireContext(), AddCreditActivity.class);
        intent.putExtra(AddCreditActivity.EXTRA_CREDIT_ID, credit.getId());
        addCreditLauncher.launch(intent);
    }

    @Override
    public void onInvoiceClick(CreditRecord credit) {
        if (credit.hasInvoice()) {
            Intent intent = new Intent(requireContext(), ImageViewerActivity.class);
            ArrayList<String> paths = new ArrayList<>();
            paths.add(credit.getInvoiceImagePath());
            intent.putStringArrayListExtra(ImageViewerActivity.EXTRA_IMAGE_PATHS, paths);
            intent.putExtra(ImageViewerActivity.EXTRA_INITIAL_POSITION, 0);
            startActivity(intent);
        }
    }

    @Override
    public void onTogglePaid(CreditRecord credit) {
        boolean newPaidState = !credit.isPaid();
        databaseHelper.setCreditPaid(credit.getId(), newPaidState);
        if (newPaidState) {
            CreditReminderHelper.cancelReminder(requireContext(), credit.getId());
        } else if (credit.getDueDateMillis() > 0) {
            CreditReminderHelper.scheduleReminder(requireContext(), credit);
        }
        refreshCreditData();
        if (host != null) host.refreshNotificationBadge();
    }

    @Override
    public void onCreditFavoriteToggle(CreditRecord credit) {
        boolean newState = !credit.isFavorite();
        credit.setFavorite(newState);
        databaseHelper.setCreditFavorite(credit.getId(), newState);
        creditAdapter.notifyDataSetChanged();
        Toast.makeText(requireContext(),
                newState ? R.string.added_to_favorites : R.string.removed_from_favorites,
                Toast.LENGTH_SHORT).show();
        refreshCreditList();
    }

    @Override
    public void onEditCredit(CreditRecord credit) {
        onCreditClick(credit);
    }

    @Override
    public void onDeleteCredit(CreditRecord credit) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.confirm_delete_title)
                .setMessage(getString(R.string.confirm_delete_credit, credit.getPersonName()))
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    databaseHelper.deleteCredit(credit.getId());
                    CreditReminderHelper.cancelReminder(requireContext(), credit.getId());
                    refreshCreditData();
                    if (host != null) host.refreshNotificationBadge();
                    Toast.makeText(requireContext(), R.string.credit_deleted_success, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public void onSearchQueryChanged(String query) {
        currentSearchQuery = query != null ? query : "";
        refreshCreditList();
    }

    @Override
    public void onFabClicked() {
        showCreditTypeSelectionDialog();
    }

    @Override
    public void onQuickAddCategoryClicked() {
        // Not applicable for credits
    }

    @Override
    public boolean handleBackPressed() {
        if (selectedCreditFilterId != CreditCategoryAdapter.FILTER_ALL) {
            applyFilter(CreditCategoryAdapter.FILTER_ALL);
            return true;
        }
        return false;
    }

    @Override
    public void onExternalDataRefresh() {
        refreshCreditData();
    }
}
