package com.client.mystore.fragments;

import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.adapters.HeaderQuickChipAdapter;

import java.util.List;

/**
 * Host interface implemented by {@link com.client.mystore.MainActivity} so fragments
 * can interact with the shared app bar, selection toolbar, navigation, and launchers.
 */
public interface MainShellHost {
    String getCurrentSearchQuery();
    void setSearchQuery(String query);
    RecyclerView getHeaderCategoriesRecyclerView();
    RecyclerView getHeaderCreditCategoriesRecyclerView();
    RecyclerView getHeaderInvoiceCategoriesRecyclerView();
    void setHeaderQuickChips(List<HeaderQuickChipAdapter.ChipItem> items,
                             int selectedId,
                             HeaderQuickChipAdapter.OnChipSelectedListener listener);
    void setHeaderTitle(int titleRes);
    void onSelectionModeStarted(int count, int totalCount);
    void onSelectionCountChanged(int count, int totalCount);
    void onSelectionModeEnded();
    void navigateToSection(int sectionId);
    void refreshNotificationBadge();
    void refreshDrawerDynamicData();
    void launchCategories();
    void launchBackup();
    void launchBackupHistory();
    void launchSettings();
}
