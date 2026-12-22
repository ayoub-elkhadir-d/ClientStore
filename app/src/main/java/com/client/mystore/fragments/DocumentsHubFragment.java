package com.client.mystore.fragments;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.client.mystore.R;

/**
 * Container fragment hosting the prominent segmented two-tab navigation bar
 * (Bon de commande / Factures) directly below the shared MainActivity header wave,
 * and independent child fragments (SalesInvoicesFragment / TaxInvoicesFragment).
 */
public class DocumentsHubFragment extends Fragment implements MainSectionFragment {

    public static final int TAB_BON_COMMANDE = 0;
    public static final int TAB_FACTURES = 1;

    private static final String ARG_INITIAL_TAB = "arg_initial_tab";
    private static final String KEY_SELECTED_TAB = "key_selected_tab";
    private static final String TAG_BON_COMMANDE = "tab_bon_commande";
    private static final String TAG_FACTURES = "tab_factures";

    public interface OnTabChangedListener {
        void onDocumentsHubTabChanged(int tabIndex);
    }

    private OnTabChangedListener tabChangedListener;
    private int selectedTab = TAB_BON_COMMANDE;
    private String lastSearchQuery = "";

    private View tabBon;
    private View tabFactures;
    private ImageView ivBonIcon;
    private ImageView ivFacturesIcon;
    private TextView tvBonLabel;
    private TextView tvFacturesLabel;

    public static DocumentsHubFragment newInstance(int initialTab) {
        DocumentsHubFragment fragment = new DocumentsHubFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_INITIAL_TAB, initialTab);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof OnTabChangedListener) {
            tabChangedListener = (OnTabChangedListener) context;
        }
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            selectedTab = savedInstanceState.getInt(KEY_SELECTED_TAB, TAB_BON_COMMANDE);
        } else if (getArguments() != null) {
            selectedTab = getArguments().getInt(ARG_INITIAL_TAB, TAB_BON_COMMANDE);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_documents_hub, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tabBon = view.findViewById(R.id.tab_bon_commande);
        tabFactures = view.findViewById(R.id.tab_factures);
        ivBonIcon = view.findViewById(R.id.iv_tab_bon_icon);
        ivFacturesIcon = view.findViewById(R.id.iv_tab_factures_icon);
        tvBonLabel = view.findViewById(R.id.tv_tab_bon_label);
        tvFacturesLabel = view.findViewById(R.id.tv_tab_factures_label);

        tabBon.setOnClickListener(v -> selectTab(TAB_BON_COMMANDE));
        tabFactures.setOnClickListener(v -> selectTab(TAB_FACTURES));

        applyTabVisualState(selectedTab, false);
        showChildFragment(selectedTab);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_TAB, selectedTab);
    }

    public int getSelectedTab() {
        return selectedTab;
    }

    public void selectTab(int tabIndex) {
        if (tabIndex != TAB_BON_COMMANDE && tabIndex != TAB_FACTURES) {
            return;
        }
        boolean changed = (selectedTab != tabIndex);
        selectedTab = tabIndex;
        applyTabVisualState(tabIndex, changed);
        showChildFragment(tabIndex);

        if (changed && tabChangedListener != null) {
            tabChangedListener.onDocumentsHubTabChanged(tabIndex);
        }
        if (lastSearchQuery != null && !lastSearchQuery.isEmpty()) {
            Fragment active = getActiveChildFragment();
            if (active instanceof MainSectionFragment) {
                ((MainSectionFragment) active).onSearchQueryChanged(lastSearchQuery);
            }
        }
    }

    private void applyTabVisualState(int activeTab, boolean animate) {
        if (tabBon == null || tabFactures == null) return;

        boolean isBon = (activeTab == TAB_BON_COMMANDE);
        boolean isFactures = (activeTab == TAB_FACTURES);

        tabBon.setBackgroundResource(isBon
                ? R.drawable.bg_segmented_tab_active
                : R.drawable.bg_segmented_tab_inactive);
        tabFactures.setBackgroundResource(isFactures
                ? R.drawable.bg_segmented_tab_active
                : R.drawable.bg_segmented_tab_inactive);

        com.client.mystore.utils.ThemeManager.ThemePalette pal =
                com.client.mystore.utils.ThemeManager.getPalette(requireContext());
        int activeText = pal.onPrimary;
        int inactiveIcon = com.client.mystore.utils.ThemeManager.getThemeColor(
                requireContext(), R.attr.themePrimaryText);
        int inactiveText = androidx.core.content.ContextCompat.getColor(
                requireContext(), R.color.text_primary);

        ivBonIcon.setColorFilter(isBon ? activeText : inactiveIcon);
        tvBonLabel.setTextColor(isBon ? activeText : inactiveText);
        tvBonLabel.setTypeface(null, Typeface.BOLD);

        ivFacturesIcon.setColorFilter(isFactures ? activeText : inactiveIcon);
        tvFacturesLabel.setTextColor(isFactures ? activeText : inactiveText);
        tvFacturesLabel.setTypeface(null, Typeface.BOLD);

        if (animate) {
            View activeView = isBon ? tabBon : tabFactures;
            activeView.setAlpha(0.88f);
            activeView.animate().alpha(1f).setDuration(150).start();
        }
    }

    private void showChildFragment(int tabIndex) {
        if (!isAdded()) return;
        FragmentManager fm = getChildFragmentManager();
        String targetTag = (tabIndex == TAB_FACTURES) ? TAG_FACTURES : TAG_BON_COMMANDE;
        String otherTag = (tabIndex == TAB_FACTURES) ? TAG_BON_COMMANDE : TAG_FACTURES;

        Fragment target = fm.findFragmentByTag(targetTag);
        Fragment other = fm.findFragmentByTag(otherTag);

        FragmentTransaction tx = fm.beginTransaction();
        tx.setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out);

        if (other != null && !other.isHidden()) {
            tx.hide(other);
        }
        if (target == null) {
            target = (tabIndex == TAB_FACTURES)
                    ? new TaxInvoicesFragment()
                    : new SalesInvoicesFragment();
            tx.add(R.id.documents_tab_container, target, targetTag);
        } else {
            tx.show(target);
        }
        tx.commitAllowingStateLoss();
    }

    @Nullable
    private Fragment getActiveChildFragment() {
        if (!isAdded()) return null;
        String tag = (selectedTab == TAB_FACTURES) ? TAG_FACTURES : TAG_BON_COMMANDE;
        return getChildFragmentManager().findFragmentByTag(tag);
    }

    @Override
    public void onSearchQueryChanged(String query) {
        lastSearchQuery = query != null ? query : "";
        Fragment active = getActiveChildFragment();
        if (active instanceof MainSectionFragment) {
            ((MainSectionFragment) active).onSearchQueryChanged(lastSearchQuery);
        }
    }

    @Override
    public void onFabClicked() {
        Fragment active = getActiveChildFragment();
        if (active instanceof MainSectionFragment) {
            ((MainSectionFragment) active).onFabClicked();
        }
    }

    @Override
    public void onQuickAddCategoryClicked() {
        Fragment active = getActiveChildFragment();
        if (active instanceof MainSectionFragment) {
            ((MainSectionFragment) active).onQuickAddCategoryClicked();
        }
    }

    @Override
    public boolean handleBackPressed() {
        Fragment active = getActiveChildFragment();
        if (active instanceof MainSectionFragment) {
            return ((MainSectionFragment) active).handleBackPressed();
        }
        return false;
    }

    @Override
    public void onExternalDataRefresh() {
        if (!isAdded()) return;
        FragmentManager fm = getChildFragmentManager();
        Fragment factures = fm.findFragmentByTag(TAG_FACTURES);
        if (factures instanceof MainSectionFragment) {
            ((MainSectionFragment) factures).onExternalDataRefresh();
        }
        Fragment bon = fm.findFragmentByTag(TAG_BON_COMMANDE);
        if (bon instanceof MainSectionFragment) {
            ((MainSectionFragment) bon).onExternalDataRefresh();
        }
    }
}
