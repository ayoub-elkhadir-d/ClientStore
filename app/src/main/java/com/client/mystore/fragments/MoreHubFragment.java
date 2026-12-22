package com.client.mystore.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.client.mystore.R;

/**
 * Hub for preserved modules (Credits, Purchase Receipts, Categories, Backup, Settings, Security)
 * as well as upcoming Store Profile and Saved Templates screens.
 */
public class MoreHubFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_more_hub, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MainShellHost host = (getActivity() instanceof MainShellHost) ? (MainShellHost) getActivity() : null;
        if (host == null) return;

        bindClick(view, R.id.hub_row_customers, () ->
                com.client.mystore.dialogs.TaxCustomerPickerBottomSheet.show(requireContext(), customer -> {
                    android.content.Intent intent = new android.content.Intent(
                            requireContext(), com.client.mystore.CustomerDetailsActivity.class);
                    intent.putExtra(com.client.mystore.CustomerDetailsActivity.EXTRA_CUSTOMER_ID, customer.getId());
                    startActivity(intent);
                }));
        bindClick(view, R.id.hub_row_credits, () -> host.navigateToSection(R.id.nav_credit));
        bindClick(view, R.id.hub_row_purchase_receipts, () -> host.navigateToSection(R.id.nav_invoices));
        bindClick(view, R.id.hub_row_categories, host::launchCategories);
        bindClick(view, R.id.hub_row_backup, host::launchBackup);
        bindClick(view, R.id.hub_row_backup_history, host::launchBackupHistory);
        bindClick(view, R.id.hub_row_settings, host::launchSettings);
        bindClick(view, R.id.hub_row_security, host::launchSettings);

        bindClick(view, R.id.hub_row_store_profile, () ->
                startActivity(new android.content.Intent(requireContext(), com.client.mystore.InvoiceSettingsActivity.class)));
        bindClick(view, R.id.hub_row_saved_templates, () ->
                startActivity(new android.content.Intent(requireContext(), com.client.mystore.SavedTemplatesActivity.class)));
    }

    private void bindClick(View root, int id, Runnable action) {
        View v = root.findViewById(id);
        if (v != null) {
            v.setOnClickListener(clicked -> action.run());
        }
    }
}
