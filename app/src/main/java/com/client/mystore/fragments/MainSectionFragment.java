package com.client.mystore.fragments;

/**
 * Optional lifecycle/action contract for top-level fragments hosted in MainActivity.
 */
public interface MainSectionFragment {
    void onSearchQueryChanged(String query);
    void onFabClicked();
    void onQuickAddCategoryClicked();
    boolean handleBackPressed();
    void onExternalDataRefresh();
}
