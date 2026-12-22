package com.client.mystore;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.adapters.CreditCategoryAdapter;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.SalesInvoiceDao;
import com.client.mystore.database.TemplateDao;
import com.client.mystore.fragments.CreditsFragment;
import com.client.mystore.fragments.DashboardFragment;
import com.client.mystore.fragments.MainSectionFragment;
import com.client.mystore.fragments.MainShellHost;
import com.client.mystore.fragments.ProductsFragment;
import com.client.mystore.fragments.PurchaseReceiptsFragment;
import com.client.mystore.fragments.SalesInvoicesFragment;
import com.client.mystore.fragments.SuppliersFragment;
import com.client.mystore.utils.SecurityManager;
import com.client.mystore.utils.SettingsManager;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.utils.concurrent.AppExecutors;
import com.client.mystore.utils.concurrent.TaskCallback;
import com.client.mystore.utils.concurrent.TaskHandle;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.navigationrail.NavigationRailView;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Main navigation shell hosting 5 primary Stitch tabs and preserved module fragments.
 */
public class MainActivity extends BaseActivity implements MainShellHost,
        com.client.mystore.fragments.DocumentsHubFragment.OnTabChangedListener {

    private static final String STATE_CURRENT_SECTION = "state_current_section";
    private static final String STATE_BACK_STACK = "state_back_stack";
    private static final String STATE_FAVORITES_MODE = "state_favorites_mode";

    private DatabaseHelper databaseHelper;

    // Navigation Shell Views
    private DrawerLayout drawerLayout;
    private NavigationView navView;
    private BottomNavigationView bottomNav;
    private NavigationRailView navigationRail;
    private boolean isSyncingNavBar = false;

    // Header & Contextual Selection Toolbar
    private AppBarLayout appBarLayout;
    private TextView tvHeaderTitle;
    private LinearLayout layoutHeader;
    private LinearLayout layoutSelectionToolbar;
    private ImageButton btnCloseSelection;
    private TextView tvSelectionCount;
    private MaterialButton btnSelectAll;
    private ImageButton btnCreatePosterSelected;
    private ImageButton btnDeleteSelected;
    private FloatingActionButton fabAddProduct;

    // Shared Header Search & Category Bars
    private View flHeaderSearch;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private ImageButton btnHeaderScanBarcode;
    private View layoutHeaderContainer;
    private View layoutHeaderCategories;
    private RecyclerView rvCategories;
    private RecyclerView rvCreditCategories;
    private RecyclerView rvInvoiceCategories;
    private RecyclerView rvHeaderQuickChips;
    private com.client.mystore.adapters.HeaderQuickChipAdapter headerQuickChipAdapter;
    private com.client.mystore.adapters.HeaderQuickChipAdapter.OnChipSelectedListener headerQuickChipListener;
    private MaterialButton btnAddCategoryQuick;

    // Notification Bell
    private FrameLayout flNotificationBell;
    private TextView tvNotificationBadge;

    // Navigation State
    private int currentSection = R.id.nav_products;
    private final ArrayList<Integer> sectionBackStack = new ArrayList<>();
    private String currentSearchQuery = "";
    private boolean isViewingFavorites = false;

    // Activity Result Launchers for external tools
    private final ActivityResultLauncher<Intent> categoriesLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    long catId = result.getData() != null
                            ? result.getData().getLongExtra(CategoriesActivity.EXTRA_SELECTED_CATEGORY_ID, -1)
                            : -1;
                    Fragment current = getCurrentFragment();
                    if (catId > 0 && current instanceof ProductsFragment) {
                        ((ProductsFragment) current).selectCategoryById(catId);
                    } else if (current instanceof MainSectionFragment) {
                        ((MainSectionFragment) current).onExternalDataRefresh();
                    }
                }
            });

    private final ActivityResultLauncher<Intent> backupLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    notifyCurrentFragmentRefresh();
                }
            });

    private final ActivityResultLauncher<Intent> settingsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result ->
                    notifyCurrentFragmentRefresh());

    private final ActivityResultLauncher<Intent> headerBarcodeScannerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String scanned = result.getData().getStringExtra(BarcodeScannerActivity.EXTRA_SCANNED_BARCODE);
                    if (scanned != null && !scanned.trim().isEmpty()) {
                        setSearchQuery(scanned.trim());
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SettingsManager.applyTheme(SettingsManager.getInstance(this).getThemeMode());
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        SecurityManager securityManager = SecurityManager.getInstance(this);
        if (securityManager.isPasswordSet()
                && securityManager.isRequirePasswordOnStartup()
                && !SecurityManager.isAppUnlocked()) {
            Intent intent = new Intent(this, PasswordActivity.class);
            intent.putExtra(PasswordActivity.EXTRA_MODE, PasswordActivity.MODE_UNLOCK);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_main);
        databaseHelper = DatabaseHelper.getInstance(this);

        initViews();
        setupNavigationDrawer();
        setupSearch();
        setupNotificationBell();
        setupBackPressHandler();

        int initialSection = R.id.nav_products;
        if (savedInstanceState != null) {
            initialSection = savedInstanceState.getInt(STATE_CURRENT_SECTION, R.id.nav_products);
            isViewingFavorites = savedInstanceState.getBoolean(STATE_FAVORITES_MODE, false);
            ArrayList<Integer> savedStack = savedInstanceState.getIntegerArrayList(STATE_BACK_STACK);
            if (savedStack != null) {
                sectionBackStack.clear();
                sectionBackStack.addAll(savedStack);
            }
        } else if (getIntent() != null) {
            String extraTab = getIntent().getStringExtra("extra_nav_tab");
            if ("credit".equals(extraTab)) {
                initialSection = R.id.nav_credit;
            } else if ("invoices".equals(extraTab)) {
                initialSection = R.id.nav_invoices;
            }
        }

        switchSectionInternal(initialSection, false, CreditCategoryAdapter.FILTER_ALL);
        refreshNotificationBadge();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CURRENT_SECTION, currentSection);
        outState.putBoolean(STATE_FAVORITES_MODE, isViewingFavorites);
        outState.putIntegerArrayList(STATE_BACK_STACK, sectionBackStack);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshNotificationBadge();
        refreshDrawerDynamicData();
    }

    private void initViews() {
        drawerLayout = findViewById(R.id.drawer_layout);
        navView = findViewById(R.id.nav_view);
        bottomNav = findViewById(R.id.bottom_navigation);
        navigationRail = findViewById(R.id.navigation_rail);
        View flBottomNavHost = findViewById(R.id.fl_bottom_nav_host);
        if (flBottomNavHost != null) {
            final int baseBottomPad = Math.round(10 * getResources().getDisplayMetrics().density);
            ViewCompat.setOnApplyWindowInsetsListener(flBottomNavHost, (v, insets) -> {
                androidx.core.graphics.Insets navBarInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPaddingRelative(
                        v.getPaddingStart(),
                        v.getPaddingTop(),
                        v.getPaddingEnd(),
                        baseBottomPad + navBarInsets.bottom
                );
                return insets;
            });
        }
        if (bottomNav != null) {
            ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (v, insets) -> insets);
        }
        setupPrimaryNavigation();

        appBarLayout = findViewById(R.id.app_bar_layout);
        tvHeaderTitle = findViewById(R.id.tv_header_title);
        ImageView ivHeaderLogo = findViewById(R.id.iv_app_logo);
        if (ivHeaderLogo != null) {
            com.client.mystore.utils.GlobalHeaderHelper.applyStoreLogo(this, ivHeaderLogo);
        }
        layoutHeader = findViewById(R.id.layout_header);
        layoutSelectionToolbar = findViewById(R.id.layout_selection_toolbar);
        btnCloseSelection = findViewById(R.id.btn_close_selection);
        tvSelectionCount = findViewById(R.id.tv_selection_count);
        btnSelectAll = findViewById(R.id.btn_select_all);
        btnCreatePosterSelected = findViewById(R.id.btn_create_poster_selected);
        btnDeleteSelected = findViewById(R.id.btn_delete_selected);
        if (btnCreatePosterSelected != null) {
            btnCreatePosterSelected.setOnClickListener(v -> {
                Fragment current = getCurrentFragment();
                ProductsFragment pf = (current instanceof ProductsFragment) ? (ProductsFragment) current : null;
                if (pf != null && com.client.mystore.poster.PromotionalPosterEntryController
                        .openFromSelection(this, pf.getSelectedProductIds())) {
                    pf.exitSelectionMode();
                }
            });
        }
        fabAddProduct = findViewById(R.id.fab_add_product);

        ViewCompat.setOnApplyWindowInsetsListener(fabAddProduct, (v, insets) -> {
            androidx.core.graphics.Insets navBarInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            int baseBottomMargin = getResources().getDimensionPixelSize(R.dimen.fab_bottom_margin);
            lp.bottomMargin = bottomNav != null ? baseBottomMargin : (baseBottomMargin + navBarInsets.bottom);
            v.setLayoutParams(lp);
            return insets;
        });

        flHeaderSearch = findViewById(R.id.fl_header_search);
        etSearch = findViewById(R.id.et_search);
        btnClearSearch = findViewById(R.id.btn_clear_search);
        btnHeaderScanBarcode = findViewById(R.id.btn_header_scan_barcode);
        layoutHeaderContainer = findViewById(R.id.layout_header_container);
        layoutHeaderCategories = findViewById(R.id.layout_header_categories);
        rvCategories = findViewById(R.id.rv_categories);
        rvCreditCategories = findViewById(R.id.rv_credit_categories);
        rvInvoiceCategories = findViewById(R.id.rv_invoice_categories);
        rvHeaderQuickChips = findViewById(R.id.rv_header_quick_chips);
        btnAddCategoryQuick = findViewById(R.id.btn_add_category_quick);

        if (btnHeaderScanBarcode != null) {
            btnHeaderScanBarcode.setOnClickListener(v ->
                    headerBarcodeScannerLauncher.launch(new Intent(this, BarcodeScannerActivity.class)));
        }
        if (rvHeaderQuickChips != null) {
            rvHeaderQuickChips.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(
                    this, androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL, false));
            headerQuickChipAdapter = new com.client.mystore.adapters.HeaderQuickChipAdapter(this, chipId -> {
                if (headerQuickChipListener != null) {
                    headerQuickChipListener.onChipSelected(chipId);
                }
            });
            rvHeaderQuickChips.setAdapter(headerQuickChipAdapter);
        }

        ImageButton btnMenu = findViewById(R.id.btn_menu);
        btnMenu.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));

        fabAddProduct.setOnClickListener(v -> {
            Fragment current = getCurrentFragment();
            if (current instanceof MainSectionFragment) {
                ((MainSectionFragment) current).onFabClicked();
            }
        });

        if (btnAddCategoryQuick != null) {
            btnAddCategoryQuick.setOnClickListener(v -> {
                Fragment current = getCurrentFragment();
                if (current instanceof MainSectionFragment) {
                    ((MainSectionFragment) current).onQuickAddCategoryClicked();
                }
            });
        }

        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));

        btnCloseSelection.setOnClickListener(v -> {
            Fragment current = getCurrentFragment();
            if (current instanceof ProductsFragment) {
                ((ProductsFragment) current).exitSelectionMode();
            }
        });
        btnSelectAll.setOnClickListener(v -> {
            Fragment current = getCurrentFragment();
            if (current instanceof ProductsFragment) {
                ((ProductsFragment) current).toggleSelectAll();
            }
        });
        btnDeleteSelected.setOnClickListener(v -> {
            Fragment current = getCurrentFragment();
            if (current instanceof ProductsFragment) {
                ((ProductsFragment) current).handleBulkDelete();
            }
        });

        View containerSections = findViewById(R.id.container_sections);
        if (containerSections instanceof com.client.mystore.views.SwipeableSectionContainer) {
            ((com.client.mystore.views.SwipeableSectionContainer) containerSections)
                    .setOnHorizontalSwipeListener(this::handleHorizontalSectionSwipe);
        }
    }

    private long lastSwipeNavTimeMs = 0L;

    private void handleHorizontalSectionSwipe(int direction) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastSwipeNavTimeMs < 250L) {
            return;
        }
        if (layoutSelectionToolbar != null && layoutSelectionToolbar.getVisibility() == View.VISIBLE) {
            return;
        }
        int[] tabs = {R.id.nav_dashboard, R.id.nav_sales, R.id.nav_products, R.id.nav_suppliers};
        int activeTab = (currentSection == R.id.nav_factures) ? R.id.nav_sales : currentSection;
        int idx = -1;
        for (int i = 0; i < tabs.length; i++) {
            if (tabs[i] == activeTab) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return;
        int nextIdx = idx + direction;
        if (nextIdx >= 0 && nextIdx < tabs.length) {
            lastSwipeNavTimeMs = now;
            isViewingFavorites = false;
            switchSectionInternal(tabs[nextIdx], true, CreditCategoryAdapter.FILTER_ALL);
        }
    }

    private void setupPrimaryNavigation() {
        if (bottomNav != null) {
            bottomNav.setOnItemSelectedListener(item -> {
                if (isSyncingNavBar) return true;
                int id = item.getItemId();
                if (id == R.id.nav_sales) {
                    if (currentSection != R.id.nav_sales && currentSection != R.id.nav_factures) {
                        isViewingFavorites = false;
                        switchSectionInternal(R.id.nav_sales, true, CreditCategoryAdapter.FILTER_ALL);
                    }
                    return true;
                }
                if (id != currentSection) {
                    isViewingFavorites = false;
                    switchSectionInternal(id, true, CreditCategoryAdapter.FILTER_ALL);
                }
                return true;
            });
        }
        if (navigationRail != null) {
            navigationRail.setOnItemSelectedListener(item -> {
                if (isSyncingNavBar) return true;
                int id = item.getItemId();
                if (id == R.id.nav_sales) {
                    if (currentSection != R.id.nav_sales && currentSection != R.id.nav_factures) {
                        isViewingFavorites = false;
                        switchSectionInternal(R.id.nav_sales, true, CreditCategoryAdapter.FILTER_ALL);
                    }
                    return true;
                }
                if (id != currentSection) {
                    isViewingFavorites = false;
                    switchSectionInternal(id, true, CreditCategoryAdapter.FILTER_ALL);
                }
                return true;
            });
            View railHeader = navigationRail.getHeaderView();
            if (railHeader != null) {
                View railMenuBtn = railHeader.findViewById(R.id.btn_rail_menu);
                if (railMenuBtn != null) {
                    railMenuBtn.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));
                }
            }
        }
    }

    private void setupNavigationDrawer() {
        if (navView == null) return;

        View btnDrawerClose = navView.findViewById(R.id.btn_drawer_close);
        if (btnDrawerClose != null) {
            btnDrawerClose.setOnClickListener(v -> drawerLayout.closeDrawer(GravityCompat.START));
        }
        bindDrawerClick(R.id.btn_drawer_edit_store, () ->
                settingsLauncher.launch(new Intent(this, StoreProfileActivity.class)));

        bindDrawerClick(R.id.row_drawer_dashboard, () -> navigateToSection(R.id.nav_dashboard));
        bindDrawerClick(R.id.row_drawer_products, () -> {
            isViewingFavorites = false;
            Fragment current = getCurrentFragment();
            if (currentSection == R.id.nav_products && current instanceof ProductsFragment) {
                ((ProductsFragment) current).exitFavoritesMode();
                syncNavSelection(R.id.nav_products);
            } else {
                switchSectionInternal(R.id.nav_products, true, CreditCategoryAdapter.FILTER_ALL);
            }
        });

        View rowInvoicesHeader = navView.findViewById(R.id.row_drawer_invoices_header);
        View layoutInvoicesSubmenu = navView.findViewById(R.id.layout_drawer_invoices_submenu);
        ImageView ivInvoicesChevron = navView.findViewById(R.id.iv_drawer_invoices_chevron);
        android.view.ViewGroup drawerRoot = navView.findViewById(R.id.layout_drawer_root);
        if (rowInvoicesHeader != null && layoutInvoicesSubmenu != null) {
            rowInvoicesHeader.setOnClickListener(v -> {
                if (drawerRoot != null) {
                    androidx.transition.TransitionManager.beginDelayedTransition(drawerRoot);
                }
                boolean isExpanded = layoutInvoicesSubmenu.getVisibility() == View.VISIBLE;
                layoutInvoicesSubmenu.setVisibility(isExpanded ? View.GONE : View.VISIBLE);
                if (ivInvoicesChevron != null) {
                    ivInvoicesChevron.animate()
                            .rotation(isExpanded ? 0f : 180f)
                            .setDuration(200)
                            .start();
                }
            });
        }
        bindDrawerClick(R.id.row_drawer_bon_livraison, () -> navigateToSection(R.id.nav_sales));
        bindDrawerClick(R.id.row_drawer_facture, () -> navigateToSection(R.id.nav_factures));

        bindDrawerClick(R.id.row_drawer_credit, () -> navigateToSection(R.id.nav_credit));
        bindDrawerClick(R.id.row_drawer_suppliers, () -> navigateToSection(R.id.nav_suppliers));

        bindDrawerClick(R.id.row_drawer_invoice_templates, () ->
                startActivity(new Intent(this, SavedTemplatesActivity.class)));
        bindDrawerClick(R.id.row_drawer_poster_backgrounds, () ->
                startActivity(new Intent(this, com.client.mystore.poster.ui.BackgroundBrowserActivity.class)));
        bindDrawerClick(R.id.row_drawer_categories, this::launchCategories);
        bindDrawerClick(R.id.row_drawer_purchase_receipts, () -> navigateToSection(R.id.nav_invoices));
        bindDrawerClick(R.id.row_drawer_favorites, this::enterFavoritesMode);

        bindDrawerClick(R.id.row_drawer_settings, this::launchSettings);
        bindDrawerClick(R.id.row_drawer_backup, this::launchBackup);
        bindDrawerClick(R.id.row_drawer_about, this::showAboutDialog);

        if (drawerLayout != null) {
            drawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
                @Override
                public void onDrawerOpened(@NonNull View drawerView) {
                    refreshDrawerDynamicData();
                }
            });
        }
        refreshDrawerDynamicData();
    }

    private void bindDrawerClick(int viewId, Runnable action) {
        if (navView == null) return;
        View row = navView.findViewById(viewId);
        if (row != null) {
            row.setOnClickListener(v -> {
                if (drawerLayout != null) drawerLayout.closeDrawer(GravityCompat.START);
                action.run();
            });
        }
    }

    private void enterFavoritesMode() {
        isViewingFavorites = true;
        Fragment current = getCurrentFragment();
        if (currentSection == R.id.nav_products && current instanceof ProductsFragment) {
            ((ProductsFragment) current).enterFavoritesMode();
            syncNavSelection(R.id.nav_products);
        } else {
            switchSectionInternal(R.id.nav_products, true, CreditCategoryAdapter.FILTER_ALL);
        }
    }

    private void syncNavSelection(int sectionId) {
        if (navView != null) {
            int activeRowId;
            if (sectionId == R.id.nav_dashboard) {
                activeRowId = R.id.row_drawer_dashboard;
            } else if (sectionId == R.id.nav_sales) {
                activeRowId = R.id.row_drawer_bon_livraison;
            } else if (sectionId == R.id.nav_factures) {
                activeRowId = R.id.row_drawer_facture;
            } else if (sectionId == R.id.nav_suppliers) {
                activeRowId = R.id.row_drawer_suppliers;
            } else if (sectionId == R.id.nav_credit) {
                activeRowId = R.id.row_drawer_credit;
            } else if (sectionId == R.id.nav_invoices) {
                activeRowId = R.id.row_drawer_purchase_receipts;
            } else if (isViewingFavorites) {
                activeRowId = R.id.row_drawer_favorites;
            } else {
                activeRowId = R.id.row_drawer_products;
            }

            int[] rowIds = {
                    R.id.row_drawer_dashboard,
                    R.id.row_drawer_products,
                    R.id.row_drawer_bon_livraison,
                    R.id.row_drawer_facture,
                    R.id.row_drawer_suppliers,
                    R.id.row_drawer_credit,
                    R.id.row_drawer_purchase_receipts,
                    R.id.row_drawer_favorites
            };
            int activeColor = com.client.mystore.utils.ThemeManager.primary(this);
            int inactiveIconColor = ContextCompat.getColor(this, R.color.stitch_on_surface_variant);
            int inactiveTextColor = ContextCompat.getColor(this, R.color.stitch_on_surface);
            for (int rowId : rowIds) {
                View row = navView.findViewById(rowId);
                if (row instanceof android.view.ViewGroup) {
                    boolean active = rowId == activeRowId;
                    if (active) {
                        row.setBackgroundResource(R.drawable.bg_drawer_item_active);
                    } else {
                        row.setBackgroundColor(android.graphics.Color.TRANSPARENT);
                    }
                    android.view.ViewGroup group = (android.view.ViewGroup) row;
                    for (int i = 0; i < group.getChildCount(); i++) {
                        View child = group.getChildAt(i);
                        if (child instanceof ImageView) {
                            ((ImageView) child).setColorFilter(active ? activeColor : inactiveIconColor);
                        } else if (child instanceof TextView) {
                            TextView tv = (TextView) child;
                            tv.setTextColor(active ? activeColor : inactiveTextColor);
                            tv.setTypeface(null, active
                                    ? android.graphics.Typeface.BOLD
                                    : android.graphics.Typeface.NORMAL);
                        } else if (child instanceof android.view.ViewGroup) {
                            android.view.ViewGroup sub = (android.view.ViewGroup) child;
                            if (sub.getChildCount() > 0 && sub.getChildAt(0) instanceof TextView) {
                                TextView tv = (TextView) sub.getChildAt(0);
                                tv.setTextColor(active ? activeColor : inactiveTextColor);
                                tv.setTypeface(null, active
                                        ? android.graphics.Typeface.BOLD
                                        : android.graphics.Typeface.NORMAL);
                            }
                        }
                    }
                }
            }
        }

        int primaryTabId = (sectionId == R.id.nav_dashboard
                || sectionId == R.id.nav_sales
                || sectionId == R.id.nav_factures
                || sectionId == R.id.nav_products
                || sectionId == R.id.nav_suppliers)
                ? (sectionId == R.id.nav_factures ? R.id.nav_sales : sectionId)
                : R.id.nav_products;

        isSyncingNavBar = true;
        try {
            if (bottomNav != null && bottomNav.getSelectedItemId() != primaryTabId) {
                bottomNav.setSelectedItemId(primaryTabId);
            }
            if (navigationRail != null && navigationRail.getSelectedItemId() != primaryTabId) {
                navigationRail.setSelectedItemId(primaryTabId);
            }
        } finally {
            isSyncingNavBar = false;
        }
    }

    private void switchSectionInternal(int sectionId, boolean recordHistory, int creditFilterId) {
        if (recordHistory && sectionId != currentSection) {
            if (sectionId == R.id.nav_products) {
                sectionBackStack.clear();
            } else {
                sectionBackStack.remove(Integer.valueOf(sectionId));
                if (sectionBackStack.isEmpty() || sectionBackStack.get(sectionBackStack.size() - 1) != currentSection) {
                    sectionBackStack.add(currentSection);
                }
            }
        } else if (sectionId == R.id.nav_products) {
            sectionBackStack.clear();
        }

        currentSection = sectionId;
        syncNavSelection(sectionId);
        onSelectionModeEnded();

        View.OnClickListener fabClickListener = v -> {
            Fragment current = getCurrentFragment();
            if (current instanceof MainSectionFragment) {
                ((MainSectionFragment) current).onFabClicked();
            }
        };

        Fragment target;
        if (sectionId == R.id.nav_products) {
            configureHeaderForSection(
                    isViewingFavorites ? R.string.favorites_title : R.string.nav_products,
                    true, R.string.search_hint, true, true, true, false, false, false, true);
            com.client.mystore.utils.PrimaryFabHelper.configure(
                    fabAddProduct, true, R.string.add_product, fabClickListener);
            target = ProductsFragment.newInstance(isViewingFavorites);
        } else if (sectionId == R.id.nav_credit) {
            configureHeaderForSection(
                    R.string.credit_management_title,
                    true, R.string.search_credit_hint, false, true, false, true, false, false, false);
            com.client.mystore.utils.PrimaryFabHelper.configure(
                    fabAddProduct, true, R.string.add_credit, fabClickListener);
            target = CreditsFragment.newInstance(creditFilterId);
        } else if (sectionId == R.id.nav_invoices) {
            configureHeaderForSection(
                    R.string.invoices_title,
                    true, R.string.search_invoices_hint, false, true, false, false, true, false, true);
            com.client.mystore.utils.PrimaryFabHelper.configure(
                    fabAddProduct, true, R.string.add_invoice_title, fabClickListener);
            target = new PurchaseReceiptsFragment();
        } else if (sectionId == R.id.nav_sales || sectionId == R.id.nav_factures) {
            boolean isFactures = (sectionId == R.id.nav_factures);
            int targetTab = isFactures
                    ? com.client.mystore.fragments.DocumentsHubFragment.TAB_FACTURES
                    : com.client.mystore.fragments.DocumentsHubFragment.TAB_BON_COMMANDE;
            configureHeaderForSection(
                    isFactures ? R.string.nav_factures_title : R.string.nav_sales,
                    true,
                    isFactures ? R.string.factures_search_hint : R.string.sales_search_hint,
                    false, false, false, false, false, false, false);
            com.client.mystore.utils.PrimaryFabHelper.configure(
                    fabAddProduct, true,
                    isFactures ? R.string.factures_new_btn : R.string.sales_new_invoice_btn,
                    fabClickListener);
            Fragment existing = getCurrentFragment();
            if (existing instanceof com.client.mystore.fragments.DocumentsHubFragment) {
                ((com.client.mystore.fragments.DocumentsHubFragment) existing).selectTab(targetTab);
                return;
            }
            target = com.client.mystore.fragments.DocumentsHubFragment.newInstance(targetTab);
        } else if (sectionId == R.id.nav_suppliers) {
            configureHeaderForSection(
                    R.string.nav_suppliers,
                    true, R.string.suppliers_search_hint, false, false, false, false, false, false, false);
            com.client.mystore.utils.PrimaryFabHelper.configure(
                    fabAddProduct, true, R.string.suppliers_add_btn, fabClickListener);
            target = new SuppliersFragment();
        } else {
            configureHeaderForSection(
                    R.string.nav_dashboard,
                    true, R.string.search_hint, false, true, false, false, false, true, false);
            com.client.mystore.utils.PrimaryFabHelper.configure(
                    fabAddProduct, false, 0, null);
            target = new DashboardFragment();
        }

        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, target)
                .commit();
    }

    @Override
    public void onDocumentsHubTabChanged(int tabIndex) {
        boolean isFactures = (tabIndex == com.client.mystore.fragments.DocumentsHubFragment.TAB_FACTURES);
        currentSection = isFactures ? R.id.nav_factures : R.id.nav_sales;
        syncNavSelection(currentSection);

        if (tvHeaderTitle != null) {
            tvHeaderTitle.setText(isFactures ? R.string.nav_factures_title : R.string.nav_sales);
        }
        if (etSearch != null) {
            etSearch.setHint(isFactures ? R.string.factures_search_hint : R.string.sales_search_hint);
        }
        View.OnClickListener fabClickListener = v -> {
            Fragment current = getCurrentFragment();
            if (current instanceof MainSectionFragment) {
                ((MainSectionFragment) current).onFabClicked();
            }
        };
        com.client.mystore.utils.PrimaryFabHelper.configure(
                fabAddProduct, true,
                isFactures ? R.string.factures_new_btn : R.string.sales_new_invoice_btn,
                fabClickListener);
    }

    private void configureHeaderForSection(int titleRes, boolean showSearch, int searchHintRes,
                                           boolean showQrScanner, boolean showCategoriesBar,
                                           boolean showProdCats, boolean showCreditCats,
                                           boolean showInvCats, boolean showQuickChips,
                                           boolean showQuickAddCat) {
        if (tvHeaderTitle != null) tvHeaderTitle.setText(titleRes);
        if (flHeaderSearch != null) flHeaderSearch.setVisibility(showSearch ? View.VISIBLE : View.GONE);
        if (btnHeaderScanBarcode != null) btnHeaderScanBarcode.setVisibility(showQrScanner ? View.VISIBLE : View.GONE);
        if (etSearch != null && searchHintRes != 0) etSearch.setHint(searchHintRes);
        if (layoutHeaderCategories != null) {
            layoutHeaderCategories.setVisibility(showCategoriesBar ? View.VISIBLE : View.GONE);
        }
        if (layoutHeaderContainer != null) {
            int bottomPadPx = showCategoriesBar ? 0 : Math.round(24 * getResources().getDisplayMetrics().density);
            layoutHeaderContainer.setPaddingRelative(
                    layoutHeaderContainer.getPaddingStart(),
                    0,
                    layoutHeaderContainer.getPaddingEnd(),
                    bottomPadPx
            );
        }
        if (rvCategories != null) rvCategories.setVisibility(showProdCats ? View.VISIBLE : View.GONE);
        if (rvCreditCategories != null) rvCreditCategories.setVisibility(showCreditCats ? View.VISIBLE : View.GONE);
        if (rvInvoiceCategories != null) rvInvoiceCategories.setVisibility(showInvCats ? View.VISIBLE : View.GONE);
        if (rvHeaderQuickChips != null) rvHeaderQuickChips.setVisibility(showQuickChips ? View.VISIBLE : View.GONE);
        if (btnAddCategoryQuick != null) btnAddCategoryQuick.setVisibility(showQuickAddCat ? View.VISIBLE : View.GONE);
        if (appBarLayout != null) appBarLayout.setExpanded(true, false);
    }

    @Override
    public void setHeaderQuickChips(java.util.List<com.client.mystore.adapters.HeaderQuickChipAdapter.ChipItem> items,
                                    int selectedId,
                                    com.client.mystore.adapters.HeaderQuickChipAdapter.OnChipSelectedListener listener) {
        this.headerQuickChipListener = listener;
        if (headerQuickChipAdapter != null) {
            headerQuickChipAdapter.setItems(items, selectedId);
        }
    }

    private void setupSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentSearchQuery = s.toString().trim();
                btnClearSearch.setVisibility(currentSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                Fragment current = getCurrentFragment();
                if (current instanceof MainSectionFragment) {
                    ((MainSectionFragment) current).onSearchQueryChanged(currentSearchQuery);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void setupNotificationBell() {
        flNotificationBell = findViewById(R.id.fl_notification_bell);
        tvNotificationBadge = findViewById(R.id.tv_notification_badge);

        flNotificationBell.setOnClickListener(v ->
                new com.client.mystore.dialogs.NotificationsBottomSheet()
                        .show(getSupportFragmentManager(), com.client.mystore.dialogs.NotificationsBottomSheet.TAG));
    }

    private void setupBackPressHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                    return;
                }
                Fragment current = getCurrentFragment();
                if (current instanceof MainSectionFragment && ((MainSectionFragment) current).handleBackPressed()) {
                    return;
                }
                if (!sectionBackStack.isEmpty()) {
                    int previousSection = sectionBackStack.remove(sectionBackStack.size() - 1);
                    switchSectionInternal(previousSection, false, CreditCategoryAdapter.FILTER_ALL);
                } else if (currentSection != R.id.nav_products) {
                    switchSectionInternal(R.id.nav_products, false, CreditCategoryAdapter.FILTER_ALL);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private Fragment getCurrentFragment() {
        return getSupportFragmentManager().findFragmentById(R.id.fragment_container);
    }

    private void notifyCurrentFragmentRefresh() {
        Fragment current = getCurrentFragment();
        if (current instanceof MainSectionFragment) {
            ((MainSectionFragment) current).onExternalDataRefresh();
        }
    }

    @Override
    public String getCurrentSearchQuery() {
        return currentSearchQuery;
    }

    @Override
    public void setSearchQuery(String query) {
        if (etSearch != null) {
            etSearch.setText(query != null ? query : "");
        }
    }

    @Override
    public RecyclerView getHeaderCategoriesRecyclerView() {
        return rvCategories;
    }

    @Override
    public RecyclerView getHeaderCreditCategoriesRecyclerView() {
        return rvCreditCategories;
    }

    @Override
    public RecyclerView getHeaderInvoiceCategoriesRecyclerView() {
        return rvInvoiceCategories;
    }

    @Override
    public void setHeaderTitle(int titleRes) {
        if (tvHeaderTitle != null) tvHeaderTitle.setText(titleRes);
    }

    @Override
    public void onSelectionModeStarted(int count, int totalCount) {
        if (appBarLayout != null) appBarLayout.setVisibility(View.GONE);
        View containerSections = findViewById(R.id.container_sections);
        if (containerSections != null
                && containerSections.getLayoutParams() instanceof androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) {
            androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams lp =
                    (androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) containerSections.getLayoutParams();
            lp.setBehavior(null);
            containerSections.setLayoutParams(lp);
            containerSections.requestLayout();
        }
        layoutHeader.setVisibility(View.GONE);
        if (flHeaderSearch != null) flHeaderSearch.setVisibility(View.GONE);
        if (layoutHeaderCategories != null) layoutHeaderCategories.setVisibility(View.GONE);
        layoutSelectionToolbar.setVisibility(View.VISIBLE);
        fabAddProduct.hide();
        onSelectionCountChanged(count, totalCount);
    }

    @Override
    public void onSelectionCountChanged(int count, int totalCount) {
        tvSelectionCount.setText(getString(R.string.selected_count, count));
        btnSelectAll.setText((count == totalCount && count > 0) ? R.string.deselect_all : R.string.select_all);
        btnDeleteSelected.setEnabled(count > 0);
        btnDeleteSelected.setAlpha(count > 0 ? 1.0f : 0.4f);
        if (btnCreatePosterSelected != null) {
            btnCreatePosterSelected.setAlpha(count == 1 ? 1.0f : 0.4f);
        }
    }

    @Override
    public void onSelectionModeEnded() {
        if (layoutSelectionToolbar != null) layoutSelectionToolbar.setVisibility(View.GONE);
        if (appBarLayout != null) {
            appBarLayout.setVisibility(View.VISIBLE);
            appBarLayout.setExpanded(true, false);
        }
        View containerSections = findViewById(R.id.container_sections);
        if (containerSections != null
                && containerSections.getLayoutParams() instanceof androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) {
            androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams lp =
                    (androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) containerSections.getLayoutParams();
            lp.setBehavior(new com.google.android.material.appbar.AppBarLayout.ScrollingViewBehavior());
            containerSections.setLayoutParams(lp);
            containerSections.requestLayout();
        }
        if (layoutHeader != null) layoutHeader.setVisibility(View.VISIBLE);
        if (currentSection == R.id.nav_products || currentSection == R.id.nav_credit || currentSection == R.id.nav_invoices) {
            if (flHeaderSearch != null) flHeaderSearch.setVisibility(View.VISIBLE);
            if (layoutHeaderCategories != null) layoutHeaderCategories.setVisibility(View.VISIBLE);
            fabAddProduct.show();
        }
    }

    @Override
    public void navigateToSection(int sectionId) {
        isViewingFavorites = false;
        switchSectionInternal(sectionId, true, CreditCategoryAdapter.FILTER_ALL);
    }

    private TaskHandle badgeTaskHandle;

    @Override
    public void refreshNotificationBadge() {
        if (tvNotificationBadge == null || databaseHelper == null) return;
        if (badgeTaskHandle != null) badgeTaskHandle.cancel();
        badgeTaskHandle = AppExecutors.getInstance().executeForActivity(this, () -> {
            int dueCount = databaseHelper.getPendingRemindersCount();
            int stockCount = new com.client.mystore.database.DashboardDao(databaseHelper).getLowStockCount();
            return dueCount + stockCount;
        }, new TaskCallback<Integer>() {
            @Override
            public void onSuccess(Integer totalCount) {
                if (tvNotificationBadge == null) return;
                if (totalCount != null && totalCount > 0) {
                    tvNotificationBadge.setText(String.valueOf(Math.min(totalCount, 99)));
                    tvNotificationBadge.setVisibility(View.VISIBLE);
                } else {
                    tvNotificationBadge.setVisibility(View.GONE);
                }
            }

            @Override
            public void onError(@NonNull Exception error) {
                android.util.Log.e("MainActivity", "Failed to refresh notification badge", error);
            }
        });
    }

    @Override
    public void refreshDrawerDynamicData() {
        ImageView ivHeaderLogo = findViewById(R.id.iv_app_logo);
        if (ivHeaderLogo != null) {
            com.client.mystore.utils.GlobalHeaderHelper.applyStoreLogo(this, ivHeaderLogo);
        }
        if (navView == null) return;
        StoreProfileManager profile = StoreProfileManager.getInstance(this);

        TextView tvStoreName = navView.findViewById(R.id.tv_drawer_store_name);
        if (tvStoreName != null) {
            String name = profile.getStoreName();
            tvStoreName.setText(name == null || name.trim().isEmpty() ? "MyStore" : name.trim());
        }

        ImageView ivLogo = navView.findViewById(R.id.iv_drawer_logo);
        if (ivLogo != null) {
            String logoPath = profile.getLogoPath();
            if (!logoPath.isEmpty() && new java.io.File(logoPath).exists()) {
                android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeFile(logoPath);
                if (bmp != null) {
                    ivLogo.setImageTintList(null);
                    ivLogo.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    ivLogo.setImageBitmap(bmp);
                } else {
                    ivLogo.setImageResource(R.drawable.ic_store);
                }
            } else {
                ivLogo.setImageResource(R.drawable.ic_store);
            }
        }
    }

    private void showAboutDialog() {
        String version = "1.0";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("حول التطبيق")
                .setMessage("Client Store — MyStore\nالإصدار: " + version)
                .setPositiveButton("حسناً", null)
                .show();
    }

    @Override
    public void launchCategories() {
        categoriesLauncher.launch(new Intent(this, CategoriesActivity.class));
    }

    @Override
    public void launchBackup() {
        backupLauncher.launch(new Intent(this, BackupActivity.class));
    }

    @Override
    public void launchBackupHistory() {
        startActivity(new Intent(this, BackupHistoryActivity.class));
    }

    @Override
    public void launchSettings() {
        settingsLauncher.launch(new Intent(this, SettingsActivity.class));
    }
}
