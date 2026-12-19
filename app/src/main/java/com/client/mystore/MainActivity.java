package com.client.mystore;

import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.client.mystore.adapters.CategoryChipAdapter;
import com.client.mystore.adapters.CreditAdapter;
import com.client.mystore.adapters.CreditCategoryAdapter;
import com.client.mystore.adapters.InvoiceAdapter;
import com.client.mystore.adapters.InvoiceCategoryAdapter;
import com.client.mystore.adapters.ProductAdapter;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.Category;
import com.client.mystore.models.CreditRecord;
import com.client.mystore.models.Invoice;
import com.client.mystore.models.Product;
import com.client.mystore.utils.AuthHelper;
import com.client.mystore.utils.BackupManager;
import com.client.mystore.utils.CreditReminderHelper;
import com.client.mystore.utils.NetworkUtils;
import com.client.mystore.utils.SecurityManager;
import com.client.mystore.utils.SettingsManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Main Dashboard Activity:
 * - 3 Main Sections: Products (المنتجات), Credit & Debts (الكريدي والديون), Invoices (فواتير ومستندات الشراء).
 * - Navigation Drawer (Side menu) with clear Arabic RTL structure.
 * - Simplified, uncluttered top bar with Hamburger menu, App Branding, and Notification Bell.
 * - Permanent Favorites / Star feature across all three sections with dedicated filters.
 * - Independent purchase invoices management with camera/gallery, date, and full-screen viewer.
 */
public class MainActivity extends BaseActivity implements
        CategoryChipAdapter.OnCategorySelectedListener,
        ProductAdapter.OnProductClickListener,
        ProductAdapter.OnSelectionListener,
        CreditAdapter.OnCreditActionListener,
        InvoiceAdapter.OnInvoiceClickListener {

    private DatabaseHelper databaseHelper;

    // Adapters
    private CategoryChipAdapter categoryChipAdapter;
    private ProductAdapter productAdapter;
    private CreditAdapter creditAdapter;
    private CreditCategoryAdapter creditCategoryAdapter;
    private InvoiceAdapter invoiceAdapter;

    // Navigation Drawer
    private DrawerLayout drawerLayout;
    private NavigationView navView;

    // Header & Contextual Selection Toolbar
    private LinearLayout layoutHeader;
    private LinearLayout layoutSelectionToolbar;
    private ImageButton btnCloseSelection;
    private TextView tvSelectionCount;
    private MaterialButton btnSelectAll;
    private ImageButton btnDeleteSelected;
    private FloatingActionButton fabAddProduct;

    // Sections & Navigation (Products default; Products, Invoices & Credit in Sidebar Drawer)
    private static final String STATE_CURRENT_SECTION = "state_current_section";
    private LinearLayout layoutSectionProducts;
    private LinearLayout layoutSectionCredit;
    private LinearLayout layoutSectionInvoices;
    private int currentSection = R.id.nav_products;
    private final List<Integer> sectionBackStack = new ArrayList<>();

    // Notification Bell with Badge
    private FrameLayout flNotificationBell;
    private TextView tvNotificationBadge;

    // Search and Empty State UI Elements
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private LinearLayout layoutEmptyState;
    private TextView tvEmptyTitle;
    private TextView tvEmptyDesc;

    // Backup Warning Banner
    private View cardBackupWarning;
    private TextView tvBackupWarningText;
    private MaterialButton btnBannerBackupNow;

    // Filter states
    private long selectedCategoryId = CategoryChipAdapter.ID_ALL; // -1 represents All Products
    private String currentSearchQuery = "";
    private boolean isProductsFavoriteOnly = false;
    private boolean isViewingFavorites = false;
    private MaterialCardView layoutFavoritesBanner;
    private RecyclerView rvCategories;
    private RecyclerView rvProducts;
    private RecyclerView rvCredits;
    private RecyclerView rvInvoices;
    private RecyclerView rvCreditCategories;
    private MaterialButton btnAddCategoryQuick;

    // Credit Section UI Elements
    private TextView tvSummaryLentAmount;
    private TextView tvSummaryLentCount;
    private TextView tvSummaryBorrowedAmount;
    private TextView tvSummaryBorrowedCount;
    private LinearLayout layoutEmptyCredit;
    private int selectedCreditFilterId = CreditCategoryAdapter.FILTER_ALL;

    // Coordinated Scrolling Header Elements
    private AppBarLayout appBarLayout;
    private TextView tvHeaderTitle;
    private View layoutHeaderCategories;
    private View flHeaderSearch;
    private RecyclerView rvInvoiceCategories;
    private InvoiceCategoryAdapter invoiceCategoryAdapter;

    // Invoice Section UI Elements
    private LinearLayout layoutEmptyInvoices;
    private String selectedInvoiceCategory = null;
    private boolean isInvoiceFavoriteOnly = false;

    // Activity Result Launchers
    private final ActivityResultLauncher<Intent> addProductLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    refreshData();
                }
            });

    private final ActivityResultLauncher<Intent> addCreditLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    refreshCreditData();
                    refreshNotificationBadge();
                }
            });

    private final ActivityResultLauncher<Intent> addInvoiceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    refreshInvoiceData();
                }
            });

    private final ActivityResultLauncher<Intent> productDetailsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    long catId = -1;
                    if (result.getData() != null) {
                        catId = result.getData().getLongExtra(CategoriesActivity.EXTRA_SELECTED_CATEGORY_ID, -1);
                    }
                    if (catId > 0) {
                        selectCategoryById(catId);
                    } else {
                        refreshData();
                    }
                }
            });

    private final ActivityResultLauncher<Intent> categoriesLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    long catId = -1;
                    if (result.getData() != null) {
                        catId = result.getData().getLongExtra(CategoriesActivity.EXTRA_SELECTED_CATEGORY_ID, -1);
                    }
                    if (catId > 0) {
                        selectCategoryById(catId);
                    } else {
                        refreshData();
                    }
                }
            });

    private final ActivityResultLauncher<Intent> backupLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    refreshData();
                }
            });

    private final ActivityResultLauncher<Intent> settingsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                refreshData();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SettingsManager.applyTheme(SettingsManager.getInstance(this).getThemeMode());
        super.onCreate(savedInstanceState);
        if (isFinishing()) {
            return;
        }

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
        setupRecyclerViews();
        setupSearch();
        setupCreditSection();
        setupInvoiceSection();
        setupNotificationBell();
        setupBackPressHandler();

        int initialSection = R.id.nav_products;
        if (savedInstanceState != null) {
            initialSection = savedInstanceState.getInt(STATE_CURRENT_SECTION, R.id.nav_products);
        } else if (getIntent() != null) {
            String extraTab = getIntent().getStringExtra("extra_nav_tab");
            if ("credit".equals(extraTab)) {
                initialSection = R.id.nav_credit;
            } else if ("invoices".equals(extraTab)) {
                initialSection = R.id.nav_invoices;
            }
        }
        switchSectionInternal(initialSection, false);

        // Initial Data Load
        refreshData();
        refreshCreditData();
        refreshInvoiceData();
        refreshNotificationBadge();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CURRENT_SECTION, currentSection);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshData();
        refreshCreditData();
        refreshInvoiceData();
        refreshNotificationBadge();
    }

    private void initViews() {
        drawerLayout = findViewById(R.id.drawer_layout);
        navView = findViewById(R.id.nav_view);

        layoutHeader = findViewById(R.id.layout_header);
        layoutSelectionToolbar = findViewById(R.id.layout_selection_toolbar);
        btnCloseSelection = findViewById(R.id.btn_close_selection);
        tvSelectionCount = findViewById(R.id.tv_selection_count);
        btnSelectAll = findViewById(R.id.btn_select_all);
        btnDeleteSelected = findViewById(R.id.btn_delete_selected);
        fabAddProduct = findViewById(R.id.fab_add_product);
        ViewCompat.setOnApplyWindowInsetsListener(fabAddProduct, (v, insets) -> {
            androidx.core.graphics.Insets navBarInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            int baseBottomMargin = getResources().getDimensionPixelSize(R.dimen.fab_bottom_margin);
            lp.bottomMargin = baseBottomMargin + navBarInsets.bottom;
            v.setLayoutParams(lp);
            return insets;
        });

        layoutSectionProducts = findViewById(R.id.layout_section_products);
        layoutSectionCredit = findViewById(R.id.layout_section_credit);
        layoutSectionInvoices = findViewById(R.id.layout_section_invoices);

        // Coordinated Scrolling Header Views
        appBarLayout = findViewById(R.id.app_bar_layout);
        tvHeaderTitle = findViewById(R.id.tv_header_title);
        layoutHeaderCategories = findViewById(R.id.layout_header_categories);
        flHeaderSearch = findViewById(R.id.fl_header_search);
        rvInvoiceCategories = findViewById(R.id.rv_invoice_categories);
        rvCreditCategories = findViewById(R.id.rv_credit_categories);
        btnAddCategoryQuick = findViewById(R.id.btn_add_category_quick);

        ImageButton btnMenu = findViewById(R.id.btn_menu);
        btnMenu.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));

        fabAddProduct.setOnClickListener(v -> onFabClicked());

        etSearch = findViewById(R.id.et_search);
        btnClearSearch = findViewById(R.id.btn_clear_search);
        layoutEmptyState = findViewById(R.id.layout_empty_state);
        tvEmptyTitle = findViewById(R.id.tv_empty_title);
        tvEmptyDesc = findViewById(R.id.tv_empty_desc);

        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));

        // Favorites Mode Banner & Exit Button
        layoutFavoritesBanner = findViewById(R.id.layout_favorites_banner);
        MaterialButton btnExitFavorites = findViewById(R.id.btn_exit_favorites);
        if (btnExitFavorites != null) {
            btnExitFavorites.setOnClickListener(v -> exitFavoritesMode());
        }

        // Selection Toolbar buttons
        btnCloseSelection.setOnClickListener(v -> exitSelectionMode());

        btnSelectAll.setOnClickListener(v -> {
            if (productAdapter.getSelectedCount() == productAdapter.getTotalCount() && productAdapter.getTotalCount() > 0) {
                productAdapter.clearSelection();
            } else {
                productAdapter.selectAll();
            }
        });

        btnDeleteSelected.setOnClickListener(v -> handleBulkDelete());

        // Backup Warning Banner
        cardBackupWarning = findViewById(R.id.card_backup_warning);
        tvBackupWarningText = findViewById(R.id.tv_backup_warning_text);
        btnBannerBackupNow = findViewById(R.id.btn_banner_backup_now);
        if (btnBannerBackupNow != null) {
            btnBannerBackupNow.setOnClickListener(v -> handleBannerBackupNow());
        }
    }

    private void setupNavigationDrawer() {
        navView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            drawerLayout.closeDrawer(GravityCompat.START);

            if (id == R.id.nav_drawer_products) {
                if (isViewingFavorites) {
                    exitFavoritesMode();
                }
                setSelectedNavSection(R.id.nav_products);
                return true;
            } else if (id == R.id.nav_drawer_favorites) {
                enterFavoritesMode();
                return true;
            } else if (id == R.id.nav_drawer_credit) {
                setSelectedNavSection(R.id.nav_credit);
                return true;
            } else if (id == R.id.nav_drawer_invoices) {
                setSelectedNavSection(R.id.nav_invoices);
                return true;
            } else if (id == R.id.nav_drawer_categories) {
                Intent intent = new Intent(this, CategoriesActivity.class);
                categoriesLauncher.launch(intent);
                return true;
            } else if (id == R.id.nav_drawer_backup) {
                Intent intent = new Intent(this, BackupActivity.class);
                backupLauncher.launch(intent);
                return true;
            } else if (id == R.id.nav_drawer_backup_history) {
                Intent intent = new Intent(this, BackupHistoryActivity.class);
                startActivity(intent);
                return true;
            } else if (id == R.id.nav_drawer_settings) {
                Intent intent = new Intent(this, SettingsActivity.class);
                settingsLauncher.launch(intent);
                return true;
            } else if (id == R.id.nav_drawer_security) {
                Intent intent = new Intent(this, SettingsActivity.class);
                settingsLauncher.launch(intent);
                return true;
            }
            return false;
        });
    }

    private void enterFavoritesMode() {
        isViewingFavorites = true;
        isProductsFavoriteOnly = true;
        selectedCategoryId = CategoryChipAdapter.ID_FAVORITES;
        if (categoryChipAdapter != null) {
            categoryChipAdapter.setSelectedCategoryId(CategoryChipAdapter.ID_FAVORITES);
        }
        if (currentSection != R.id.nav_products) {
            setSelectedNavSection(R.id.nav_products);
        } else {
            if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.favorites_title);
            if (layoutFavoritesBanner != null) layoutFavoritesBanner.setVisibility(View.VISIBLE);
            syncNavSelection(R.id.nav_products);
            refreshProducts();
        }
    }

    private void exitFavoritesMode() {
        if (!isViewingFavorites) return;
        isViewingFavorites = false;
        isProductsFavoriteOnly = false;
        selectedCategoryId = CategoryChipAdapter.ID_ALL;
        if (layoutFavoritesBanner != null) layoutFavoritesBanner.setVisibility(View.GONE);
        if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.app_name);
        if (categoryChipAdapter != null) categoryChipAdapter.setSelectedCategoryId(CategoryChipAdapter.ID_ALL);
        syncNavSelection(R.id.nav_products);
        refreshProducts();
    }

    private void resetProductsToAll() {
        selectedCategoryId = CategoryChipAdapter.ID_ALL;
        isProductsFavoriteOnly = false;
        isViewingFavorites = false;
        if (layoutFavoritesBanner != null) layoutFavoritesBanner.setVisibility(View.GONE);
        if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.app_name);
        if (categoryChipAdapter != null) categoryChipAdapter.setSelectedCategoryId(CategoryChipAdapter.ID_ALL);
        refreshProducts();
    }

    private void resetCreditToAll() {
        selectedCreditFilterId = CreditCategoryAdapter.FILTER_ALL;
        if (creditCategoryAdapter != null) {
            creditCategoryAdapter.setSelectedFilterId(CreditCategoryAdapter.FILTER_ALL);
        }
        refreshCreditList();
    }

    private void resetInvoicesToAll() {
        selectedInvoiceCategory = null;
        isInvoiceFavoriteOnly = false;
        if (invoiceCategoryAdapter != null) {
            invoiceCategoryAdapter.setSelectedPosition(InvoiceCategoryAdapter.POSITION_ALL);
        }
        refreshInvoiceData();
    }

    private void resetCurrentSectionToAll() {
        if (currentSection == R.id.nav_products) {
            resetProductsToAll();
        } else if (currentSection == R.id.nav_credit) {
            resetCreditToAll();
        } else if (currentSection == R.id.nav_invoices) {
            resetInvoicesToAll();
        }
    }

    private void syncNavSelection(int sectionId) {
        if (navView != null) {
            int drawerItemId;
            if (sectionId == R.id.nav_credit) {
                drawerItemId = R.id.nav_drawer_credit;
            } else if (sectionId == R.id.nav_invoices) {
                drawerItemId = R.id.nav_drawer_invoices;
            } else if (isViewingFavorites) {
                drawerItemId = R.id.nav_drawer_favorites;
            } else {
                drawerItemId = R.id.nav_drawer_products;
            }
            navView.setCheckedItem(drawerItemId);
        }
    }

    private void setSelectedNavSection(int sectionId) {
        switchSectionInternal(sectionId, true);
    }

    private void switchSectionInternal(int sectionId, boolean recordHistory) {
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
        if (productAdapter != null && productAdapter.isSelectionMode()) {
            exitSelectionMode();
        }

        if (sectionId == R.id.nav_products) {
            layoutSectionProducts.setVisibility(View.VISIBLE);
            layoutSectionCredit.setVisibility(View.GONE);
            layoutSectionInvoices.setVisibility(View.GONE);
            if (flHeaderSearch != null) flHeaderSearch.setVisibility(View.VISIBLE);
            if (etSearch != null) etSearch.setHint(R.string.search_hint);
            if (layoutHeaderCategories != null) layoutHeaderCategories.setVisibility(View.VISIBLE);
            if (rvCategories != null) rvCategories.setVisibility(View.VISIBLE);
            if (rvCreditCategories != null) rvCreditCategories.setVisibility(View.GONE);
            if (rvInvoiceCategories != null) rvInvoiceCategories.setVisibility(View.GONE);
            if (btnAddCategoryQuick != null) btnAddCategoryQuick.setVisibility(View.VISIBLE);
            if (appBarLayout != null) appBarLayout.setExpanded(true, true);
            fabAddProduct.show();
            if (isViewingFavorites) {
                if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.favorites_title);
                if (layoutFavoritesBanner != null) layoutFavoritesBanner.setVisibility(View.VISIBLE);
                refreshProducts();
            } else {
                if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.app_name);
                if (layoutFavoritesBanner != null) layoutFavoritesBanner.setVisibility(View.GONE);
                resetProductsToAll();
            }
        } else if (sectionId == R.id.nav_credit) {
            layoutSectionProducts.setVisibility(View.GONE);
            layoutSectionCredit.setVisibility(View.VISIBLE);
            layoutSectionInvoices.setVisibility(View.GONE);
            if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.credit_management_title);
            if (flHeaderSearch != null) flHeaderSearch.setVisibility(View.VISIBLE);
            if (etSearch != null) etSearch.setHint(R.string.search_credit_hint);
            if (layoutHeaderCategories != null) layoutHeaderCategories.setVisibility(View.VISIBLE);
            if (rvCategories != null) rvCategories.setVisibility(View.GONE);
            if (rvCreditCategories != null) rvCreditCategories.setVisibility(View.VISIBLE);
            if (rvInvoiceCategories != null) rvInvoiceCategories.setVisibility(View.GONE);
            if (btnAddCategoryQuick != null) btnAddCategoryQuick.setVisibility(View.GONE);
            if (appBarLayout != null) appBarLayout.setExpanded(true, true);
            fabAddProduct.show();
            resetCreditToAll();
            refreshCreditData();
        } else if (sectionId == R.id.nav_invoices) {
            layoutSectionProducts.setVisibility(View.GONE);
            layoutSectionCredit.setVisibility(View.GONE);
            layoutSectionInvoices.setVisibility(View.VISIBLE);
            if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.invoices_title);
            if (flHeaderSearch != null) flHeaderSearch.setVisibility(View.VISIBLE);
            if (etSearch != null) etSearch.setHint(R.string.search_invoices_hint);
            if (layoutHeaderCategories != null) layoutHeaderCategories.setVisibility(View.VISIBLE);
            if (rvCategories != null) rvCategories.setVisibility(View.GONE);
            if (rvCreditCategories != null) rvCreditCategories.setVisibility(View.GONE);
            if (rvInvoiceCategories != null) rvInvoiceCategories.setVisibility(View.VISIBLE);
            if (btnAddCategoryQuick != null) btnAddCategoryQuick.setVisibility(View.VISIBLE);
            if (appBarLayout != null) appBarLayout.setExpanded(true, true);
            fabAddProduct.show();
            resetInvoicesToAll();
        }
    }

    private void onFabClicked() {
        if (currentSection == R.id.nav_products) {
            Intent intent = new Intent(this, AddProductActivity.class);
            addProductLauncher.launch(intent);
        } else if (currentSection == R.id.nav_credit) {
            showCreditTypeSelectionDialog();
        } else if (currentSection == R.id.nav_invoices) {
            Intent intent = new Intent(this, AddInvoiceActivity.class);
            addInvoiceLauncher.launch(intent);
        }
    }

    private void showCreditTypeSelectionDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_credit_type_selection, null);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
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
        Intent intent = new Intent(this, AddCreditActivity.class);
        intent.putExtra(AddCreditActivity.EXTRA_DEFAULT_TYPE, creditType);
        addCreditLauncher.launch(intent);
    }

    private void setupNotificationBell() {
        flNotificationBell = findViewById(R.id.fl_notification_bell);
        tvNotificationBadge = findViewById(R.id.tv_notification_badge);

        flNotificationBell.setOnClickListener(v -> {
            setSelectedNavSection(R.id.nav_credit);
            selectedCreditFilterId = CreditCategoryAdapter.FILTER_DUE;
            if (creditCategoryAdapter != null) {
                creditCategoryAdapter.setSelectedFilterId(CreditCategoryAdapter.FILTER_DUE);
            }
            refreshCreditList();
        });
    }

    private void refreshNotificationBadge() {
        if (tvNotificationBadge == null || databaseHelper == null) return;
        int dueCount = databaseHelper.getPendingRemindersCount();
        if (dueCount > 0) {
            tvNotificationBadge.setText(String.valueOf(dueCount));
            tvNotificationBadge.setVisibility(View.VISIBLE);
        } else {
            tvNotificationBadge.setVisibility(View.GONE);
        }
    }

    private void setupCreditSection() {
        tvSummaryLentAmount = findViewById(R.id.tv_summary_lent_amount);
        tvSummaryLentCount = findViewById(R.id.tv_summary_lent_count);
        tvSummaryBorrowedAmount = findViewById(R.id.tv_summary_borrowed_amount);
        tvSummaryBorrowedCount = findViewById(R.id.tv_summary_borrowed_count);

        MaterialCardView cardSummaryLent = findViewById(R.id.card_summary_lent);
        MaterialCardView cardSummaryBorrowed = findViewById(R.id.card_summary_borrowed);

        layoutEmptyCredit = findViewById(R.id.layout_empty_credit);

        if (cardSummaryLent != null) {
            cardSummaryLent.setOnClickListener(v -> {
                selectedCreditFilterId = CreditCategoryAdapter.FILTER_LENT;
                if (creditCategoryAdapter != null) {
                    creditCategoryAdapter.setSelectedFilterId(CreditCategoryAdapter.FILTER_LENT);
                }
                refreshCreditList();
            });
        }

        if (cardSummaryBorrowed != null) {
            cardSummaryBorrowed.setOnClickListener(v -> {
                selectedCreditFilterId = CreditCategoryAdapter.FILTER_BORROWED;
                if (creditCategoryAdapter != null) {
                    creditCategoryAdapter.setSelectedFilterId(CreditCategoryAdapter.FILTER_BORROWED);
                }
                refreshCreditList();
            });
        }
    }

    private void refreshCreditData() {
        if (databaseHelper == null) return;

        // 1. Update Financial Summaries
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

        TextView tvSummaryNetAmount = findViewById(R.id.tv_summary_net_amount);
        if (tvSummaryNetAmount != null) {
            if (netBalance >= 0) {
                tvSummaryNetAmount.setText(String.format(Locale.getDefault(), "+ %.2f درهم", netBalance));
                tvSummaryNetAmount.setTextColor(Color.parseColor("#10B981"));
            } else {
                tvSummaryNetAmount.setText(String.format(Locale.getDefault(), "- %.2f درهم", Math.abs(netBalance)));
                tvSummaryNetAmount.setTextColor(Color.parseColor("#D97706"));
            }
        }

        // 2. Refresh List based on selected filter
        refreshCreditList();
    }

    private void refreshCreditList() {
        if (databaseHelper == null || creditAdapter == null) return;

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
            // Default to All
            list = databaseHelper.getAllCredits(false);
        }

        // Apply real-time search filter if query is present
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

    private void setupInvoiceSection() {
        layoutEmptyInvoices = findViewById(R.id.layout_empty_invoices);
        populateInvoiceCategories();
    }

    private void populateInvoiceCategories() {
        if (invoiceCategoryAdapter != null && databaseHelper != null) {
            invoiceCategoryAdapter.setCategories(databaseHelper.getAllCategoriesForInvoices());
            if (isInvoiceFavoriteOnly) {
                invoiceCategoryAdapter.setSelectedPosition(InvoiceCategoryAdapter.POSITION_FAVORITES);
            } else if (selectedInvoiceCategory != null) {
                invoiceCategoryAdapter.setSelectedCategory(selectedInvoiceCategory);
            } else {
                invoiceCategoryAdapter.setSelectedPosition(InvoiceCategoryAdapter.POSITION_ALL);
            }
        }
    }

    private void refreshInvoiceData() {
        if (databaseHelper == null || invoiceAdapter == null) return;

        List<Invoice> invoices = databaseHelper.getAllInvoices(isInvoiceFavoriteOnly);

        if (selectedInvoiceCategory != null) {
            List<Invoice> filtered = new ArrayList<>();
            for (Invoice inv : invoices) {
                if (selectedInvoiceCategory.equalsIgnoreCase(inv.getCategoryName())) {
                    filtered.add(inv);
                }
            }
            invoices = filtered;
        }

        // Apply real-time search filter if query is present
        if (currentSearchQuery != null && !currentSearchQuery.trim().isEmpty()) {
            String query = currentSearchQuery.trim().toLowerCase(Locale.getDefault());
            List<Invoice> filtered = new ArrayList<>();
            for (Invoice inv : invoices) {
                boolean matchesSupplier = inv.getSupplierName() != null && inv.getSupplierName().toLowerCase(Locale.getDefault()).contains(query);
                boolean matchesNotes = inv.getNotes() != null && inv.getNotes().toLowerCase(Locale.getDefault()).contains(query);
                boolean matchesAmount = String.valueOf(inv.getAmount()).contains(query);
                if (matchesSupplier || matchesNotes || matchesAmount) {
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

    private void setupBackPressHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else if (productAdapter != null && productAdapter.isSelectionMode()) {
                    exitSelectionMode();
                } else if (currentSection == R.id.nav_products && (selectedCategoryId != CategoryChipAdapter.ID_ALL || isProductsFavoriteOnly)) {
                    resetProductsToAll();
                } else if (currentSection == R.id.nav_credit && selectedCreditFilterId != CreditCategoryAdapter.FILTER_ALL) {
                    resetCreditToAll();
                } else if (currentSection == R.id.nav_invoices && (selectedInvoiceCategory != null || isInvoiceFavoriteOnly)) {
                    resetInvoicesToAll();
                } else if (!sectionBackStack.isEmpty()) {
                    int previousSection = sectionBackStack.remove(sectionBackStack.size() - 1);
                    switchSectionInternal(previousSection, false);
                } else if (currentSection != R.id.nav_products) {
                    switchSectionInternal(R.id.nav_products, false);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void setupRecyclerViews() {
        // 1. Horizontal Categories 2-row RecyclerView
        rvCategories = findViewById(R.id.rv_categories);
        rvCategories.setLayoutManager(new GridLayoutManager(this, 2, GridLayoutManager.HORIZONTAL, false));
        categoryChipAdapter = new CategoryChipAdapter(this, this);
        rvCategories.setAdapter(categoryChipAdapter);

        // 2. Products Grid RecyclerView (Adaptive 2, 3, or 4 columns based on screen width)
        rvProducts = findViewById(R.id.rv_products);
        rvProducts.setLayoutManager(new GridLayoutManager(this, calculateSpanCount(180)));
        rvProducts.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int oldWidth = oldRight - oldLeft;
            int newWidth = right - left;
            if (oldWidth != newWidth && newWidth > 0) {
                updateGridColumns();
            }
        });
        productAdapter = new ProductAdapter(this, this);
        productAdapter.setOnSelectionListener(this);
        productAdapter.setOnCategoryBadgeClickListener((categoryId, categoryName) -> selectCategoryById(categoryId));
        productAdapter.setOnProductFavoriteListener(product -> {
            boolean newState = !product.isFavorite();
            product.setFavorite(newState);
            databaseHelper.setProductFavorite(product.getId(), newState);
            productAdapter.notifyDataSetChanged();
            Toast.makeText(this, newState ? R.string.added_to_favorites : R.string.removed_from_favorites, Toast.LENGTH_SHORT).show();
            if (isViewingFavorites && !newState) {
                refreshProducts();
            }
        });
        rvProducts.setAdapter(productAdapter);

        // 3. Credit List RecyclerView
        rvCredits = findViewById(R.id.rv_credits);
        rvCredits.setLayoutManager(new LinearLayoutManager(this));
        creditAdapter = new CreditAdapter(this, this);
        rvCredits.setAdapter(creditAdapter);

        // 4. Horizontal Credit Categories 2-row RecyclerView
        if (rvCreditCategories != null) {
            rvCreditCategories.setLayoutManager(new GridLayoutManager(this, 2, GridLayoutManager.HORIZONTAL, false));
            creditCategoryAdapter = new CreditCategoryAdapter(this, filterId -> {
                selectedCreditFilterId = filterId;
                refreshCreditList();
            });
            rvCreditCategories.setAdapter(creditCategoryAdapter);
        }

        // 5. Horizontal Invoice Categories 2-row RecyclerView
        if (rvInvoiceCategories != null) {
            rvInvoiceCategories.setLayoutManager(new GridLayoutManager(this, 2, GridLayoutManager.HORIZONTAL, false));
            invoiceCategoryAdapter = new InvoiceCategoryAdapter(this, (position, categoryName, isFavorites) -> {
                selectedInvoiceCategory = categoryName;
                isInvoiceFavoriteOnly = isFavorites;
                refreshInvoiceData();
            });
            rvInvoiceCategories.setAdapter(invoiceCategoryAdapter);
        }

        // 6. Invoices Grid RecyclerView (Adaptive 2, 3, or 4 columns based on screen width)
        rvInvoices = findViewById(R.id.rv_invoices);
        rvInvoices.setLayoutManager(new GridLayoutManager(this, calculateSpanCount(200)));
        invoiceAdapter = new InvoiceAdapter(this, this);
        rvInvoices.setAdapter(invoiceAdapter);

        // 7. Inline Quick Add Category Button
        if (btnAddCategoryQuick != null) {
            btnAddCategoryQuick.setOnClickListener(v -> showQuickAddCategoryDialog(currentSection == R.id.nav_invoices));
        }
    }

    private int calculateSpanCount(int minCardWidthDp) {
        int screenWidthDp = getResources().getConfiguration().screenWidthDp;
        if (screenWidthDp >= 1150) {
            return 5;
        } else if (screenWidthDp >= 840) {
            return 4;
        } else if (screenWidthDp >= 600) {
            return 3;
        } else {
            return 2;
        }
    }

    private void updateGridColumns() {
        int productColumns = calculateSpanCount(180);
        int invoiceColumns = calculateSpanCount(200);

        if (rvProducts != null) {
            RecyclerView.LayoutManager lm = rvProducts.getLayoutManager();
            if (lm instanceof GridLayoutManager) {
                ((GridLayoutManager) lm).setSpanCount(productColumns);
            } else {
                rvProducts.setLayoutManager(new GridLayoutManager(this, productColumns));
            }
        }

        if (rvInvoices != null) {
            RecyclerView.LayoutManager lm = rvInvoices.getLayoutManager();
            if (lm instanceof GridLayoutManager) {
                ((GridLayoutManager) lm).setSpanCount(invoiceColumns);
            } else {
                rvInvoices.setLayoutManager(new GridLayoutManager(this, invoiceColumns));
            }
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateGridColumns();
    }

    private void showQuickAddCategoryDialog(boolean isForInvoices) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_category_quick, null);
        EditText etCategoryName = dialogView.findViewById(R.id.et_quick_category_name);
        TextView tvDialogTitle = dialogView.findViewById(R.id.tv_quick_category_title);

        if (isForInvoices) {
            tvDialogTitle.setText(R.string.add_invoice_category_title);
            etCategoryName.setHint(R.string.invoice_category_name_hint);
        } else {
            tvDialogTitle.setText(R.string.add_category);
            etCategoryName.setHint(R.string.category_name_hint);
        }

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .create();

        dialogView.findViewById(R.id.btn_cancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btn_save).setOnClickListener(v -> {
            String name = etCategoryName.getText().toString().trim();
            if (name.isEmpty()) {
                etCategoryName.setError(getString(R.string.error_category_name_empty));
                return;
            }
            if (isForInvoices) {
                long id = databaseHelper.insertInvoiceCategory(name);
                if (id != -1) {
                    populateInvoiceCategories();
                    selectedInvoiceCategory = name;
                    if (invoiceCategoryAdapter != null) {
                        invoiceCategoryAdapter.setSelectedCategory(name);
                    }
                    refreshInvoiceData();
                    dialog.dismiss();
                    Toast.makeText(this, R.string.add_invoice_category_title, Toast.LENGTH_SHORT).show();
                } else {
                    etCategoryName.setError("هذا القسم موجود بالفعل");
                }
            } else {
                long id = databaseHelper.insertCategory(name);
                if (id != -1) {
                    refreshCategories();
                    selectCategoryById(id);
                    dialog.dismiss();
                    Toast.makeText(this, R.string.add_category, Toast.LENGTH_SHORT).show();
                } else {
                    etCategoryName.setError("هذا القسم موجود بالفعل");
                }
            }
        });

        dialog.show();
    }

    private void setupSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentSearchQuery = s.toString().trim();
                btnClearSearch.setVisibility(currentSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                if (currentSection == R.id.nav_products) {
                    refreshProducts();
                } else if (currentSection == R.id.nav_credit) {
                    refreshCreditList();
                } else if (currentSection == R.id.nav_invoices) {
                    refreshInvoiceData();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    /**
     * Refreshes categories, products, credits, invoices, and updates backup warning status.
     */
    private void refreshData() {
        resetCurrentSectionToAll();
        refreshCategories();
        refreshProducts();
        populateInvoiceCategories();
        refreshCreditData();
        refreshInvoiceData();
        updateBackupWarningBanner();
    }

    private void updateBackupWarningBanner() {
        if (cardBackupWarning == null) return;

        SettingsManager settings = SettingsManager.getInstance(this);
        if (!settings.isShowBackupWarningBanner()) {
            cardBackupWarning.setVisibility(View.GONE);
            return;
        }

        boolean isCloudEnabled = settings.isGoogleDriveBackupEnabled();
        boolean hasPending = settings.isCloudBackupPending();
        boolean hasError = settings.getLastCloudError() != null;
        boolean hasUnsynced = databaseHelper != null && databaseHelper.getUnsyncedChangesCount() > 0;
        int pendingCount = settings.getProductsAddedSinceBackup();

        boolean showBanner = isCloudEnabled && (hasPending || hasError || hasUnsynced || pendingCount > 0);

        if (showBanner) {
            cardBackupWarning.setVisibility(View.VISIBLE);
            if (!NetworkUtils.isNetworkAvailable(this)) {
                tvBackupWarningText.setText(R.string.backup_pending_no_internet);
            } else if (hasError) {
                tvBackupWarningText.setText(getString(R.string.backup_failed_warning) + ": " + settings.getLastCloudError());
            } else {
                tvBackupWarningText.setText(R.string.backup_pending_warning_title);
            }
        } else {
            cardBackupWarning.setVisibility(View.GONE);
        }
    }

    private void handleBannerBackupNow() {
        if (btnBannerBackupNow == null) return;
        btnBannerBackupNow.setEnabled(false);
        btnBannerBackupNow.setText(R.string.backup_in_progress);

        BackupManager.performManualBackup(this, new BackupManager.ManualBackupCallback() {
            @Override
            public void onStarted() {
            }

            @Override
            public void onLocalSuccess(File backupFile) {
            }

            @Override
            public void onCloudUploading() {
            }

            @Override
            public void onCloudSuccess(File backupFile, String driveFileId) {
                runOnUiThread(() -> {
                    btnBannerBackupNow.setEnabled(true);
                    btnBannerBackupNow.setText(R.string.backup_now);
                    cardBackupWarning.setVisibility(View.GONE);
                    Toast.makeText(MainActivity.this, R.string.backup_synced_success, Toast.LENGTH_SHORT).show();
                    refreshData();
                });
            }

            @Override
            public void onCloudFailed(File backupFile, String errorMessage) {
                runOnUiThread(() -> {
                    btnBannerBackupNow.setEnabled(true);
                    btnBannerBackupNow.setText(R.string.backup_now);
                    updateBackupWarningBanner();
                    Toast.makeText(MainActivity.this, errorMessage != null ? errorMessage : "فشل النسخ السحابي", Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    btnBannerBackupNow.setEnabled(true);
                    btnBannerBackupNow.setText(R.string.backup_now);
                    updateBackupWarningBanner();
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    /**
     * Loads categories into the horizontal chip list.
     */
    private void refreshCategories() {
        List<Category> categories = databaseHelper.getAllCategories();
        categoryChipAdapter.setCategories(categories);
    }

    /**
     * Searches and filters products according to active search query, category, and favorites state.
     */
    private void refreshProducts() {
        List<Product> products = databaseHelper.searchProducts(currentSearchQuery, selectedCategoryId, isProductsFavoriteOnly);
        productAdapter.setProducts(products);

        if (productAdapter.isSelectionMode()) {
            onSelectionChanged(productAdapter.getSelectedCount());
        }

        // Toggle Empty State View
        if (products.isEmpty()) {
            layoutEmptyState.setVisibility(View.VISIBLE);
            if (isProductsFavoriteOnly) {
                tvEmptyTitle.setText("لا توجد منتجات مفضلة");
                tvEmptyDesc.setText("اضغط على أيقونة النجمة في بطاقة أي منتج لإضافته إلى المفضلة");
            } else if (!currentSearchQuery.isEmpty() || selectedCategoryId > 0) {
                tvEmptyTitle.setText(R.string.empty_products_title);
                tvEmptyDesc.setText(R.string.empty_search_desc);
            } else {
                tvEmptyTitle.setText(R.string.empty_products_title);
                tvEmptyDesc.setText(R.string.empty_products_desc);
            }
        } else {
            layoutEmptyState.setVisibility(View.GONE);
        }
    }

    /**
     * Programmatically selects a category, updates the chip selector, scrolls it into view,
     * and filters the product grid.
     */
    public void selectCategoryById(long categoryId) {
        selectedCategoryId = categoryId;
        isProductsFavoriteOnly = false;
        isViewingFavorites = false;
        if (layoutFavoritesBanner != null) layoutFavoritesBanner.setVisibility(View.GONE);
        if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.app_name);
        if (categoryChipAdapter != null) {
            categoryChipAdapter.setSelectedCategoryId(categoryId);
            int pos = categoryChipAdapter.getPositionForCategoryId(categoryId);
            if (pos >= 0 && rvCategories != null) {
                rvCategories.smoothScrollToPosition(pos);
            }
        }
        refreshProducts();
    }

    /**
     * Callback when a category is selected from the horizontal chip list.
     */
    @Override
    public void onCategorySelected(Category category) {
        if (category.getId() == CategoryChipAdapter.ID_ALL) {
            selectedCategoryId = CategoryChipAdapter.ID_ALL;
            isProductsFavoriteOnly = false;
            isViewingFavorites = false;
            if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.app_name);
            if (layoutFavoritesBanner != null) layoutFavoritesBanner.setVisibility(View.GONE);
        } else if (category.getId() == CategoryChipAdapter.ID_FAVORITES) {
            selectedCategoryId = CategoryChipAdapter.ID_FAVORITES;
            isProductsFavoriteOnly = true;
            isViewingFavorites = true;
            if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.favorites_title);
            if (layoutFavoritesBanner != null) layoutFavoritesBanner.setVisibility(View.VISIBLE);
        } else {
            selectedCategoryId = category.getId();
            isProductsFavoriteOnly = false;
            isViewingFavorites = false;
            if (tvHeaderTitle != null) tvHeaderTitle.setText(R.string.app_name);
            if (layoutFavoritesBanner != null) layoutFavoritesBanner.setVisibility(View.GONE);
        }
        refreshProducts();
    }

    /**
     * Callback when a product card is clicked.
     */
    @Override
    public void onProductClick(Product product) {
        Intent intent = new Intent(this, ProductDetailsActivity.class);
        intent.putExtra(ProductDetailsActivity.EXTRA_PRODUCT_ID, product.getId());
        productDetailsLauncher.launch(intent);
    }

    /**
     * Multi-Selection Callbacks
     */
    @Override
    public void onSelectionModeStarted() {
        layoutHeader.setVisibility(View.GONE);
        if (flHeaderSearch != null) flHeaderSearch.setVisibility(View.GONE);
        if (layoutHeaderCategories != null) layoutHeaderCategories.setVisibility(View.GONE);
        layoutSelectionToolbar.setVisibility(View.VISIBLE);
        if (appBarLayout != null) appBarLayout.setExpanded(true, true);
        fabAddProduct.hide();
        onSelectionChanged(productAdapter.getSelectedCount());
    }

    @Override
    public void onSelectionChanged(int count) {
        tvSelectionCount.setText(getString(R.string.selected_count, count));
        if (count == productAdapter.getTotalCount() && count > 0) {
            btnSelectAll.setText(R.string.deselect_all);
        } else {
            btnSelectAll.setText(R.string.select_all);
        }
        btnDeleteSelected.setEnabled(count > 0);
        btnDeleteSelected.setAlpha(count > 0 ? 1.0f : 0.4f);
    }

    private void exitSelectionMode() {
        if (productAdapter != null) {
            productAdapter.setSelectionMode(false);
        }
        layoutSelectionToolbar.setVisibility(View.GONE);
        layoutHeader.setVisibility(View.VISIBLE);
        if (flHeaderSearch != null) flHeaderSearch.setVisibility(View.VISIBLE);
        if (layoutHeaderCategories != null) layoutHeaderCategories.setVisibility(View.VISIBLE);
        fabAddProduct.show();
    }

    private void handleBulkDelete() {
        int selectedCount = productAdapter.getSelectedCount();
        if (selectedCount == 0) {
            Toast.makeText(this, "يرجى تحديد منتجات للحذف", Toast.LENGTH_SHORT).show();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_bulk_delete_title)
                .setMessage(getString(R.string.confirm_bulk_delete_message, selectedCount))
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    AuthHelper.authenticate(MainActivity.this, getString(R.string.confirm_password_dialog_msg), this::executeBulkDelete);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void executeBulkDelete() {
        List<Long> idsToDelete = new ArrayList<>(productAdapter.getSelectedProductIds());
        int deleted = databaseHelper.bulkDeleteProducts(idsToDelete);
        if (deleted > 0) {
            BackupManager.onProductsBulkDeleted(MainActivity.this, deleted);
            Toast.makeText(MainActivity.this, getString(R.string.bulk_delete_success, deleted), Toast.LENGTH_SHORT).show();
        }
        exitSelectionMode();
        refreshProducts();
    }

    // ==============================================================
    // Credit Callbacks
    // ==============================================================

    @Override
    public void onCreditClick(CreditRecord credit) {
        Intent intent = new Intent(this, AddCreditActivity.class);
        intent.putExtra(AddCreditActivity.EXTRA_CREDIT_ID, credit.getId());
        addCreditLauncher.launch(intent);
    }

    @Override
    public void onInvoiceClick(CreditRecord credit) {
        if (credit.hasInvoice()) {
            openImageViewer(credit.getInvoiceImagePath());
        }
    }

    @Override
    public void onTogglePaid(CreditRecord credit) {
        boolean newPaidState = !credit.isPaid();
        databaseHelper.setCreditPaid(credit.getId(), newPaidState);
        if (newPaidState) {
            CreditReminderHelper.cancelReminder(this, credit.getId());
        } else if (credit.getDueDateMillis() > 0) {
            CreditReminderHelper.scheduleReminder(this, credit);
        }
        refreshCreditData();
        refreshNotificationBadge();
    }

    @Override
    public void onCreditFavoriteToggle(CreditRecord credit) {
        boolean newState = !credit.isFavorite();
        credit.setFavorite(newState);
        databaseHelper.setCreditFavorite(credit.getId(), newState);
        creditAdapter.notifyDataSetChanged();
        Toast.makeText(this, newState ? R.string.added_to_favorites : R.string.removed_from_favorites, Toast.LENGTH_SHORT).show();
        refreshCreditList();
    }

    @Override
    public void onEditCredit(CreditRecord credit) {
        onCreditClick(credit);
    }

    @Override
    public void onDeleteCredit(CreditRecord credit) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_delete_title)
                .setMessage(getString(R.string.confirm_delete_credit, credit.getPersonName()))
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    databaseHelper.deleteCredit(credit.getId());
                    CreditReminderHelper.cancelReminder(this, credit.getId());
                    refreshCreditData();
                    refreshNotificationBadge();
                    Toast.makeText(this, R.string.credit_deleted_success, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ==============================================================
    // Dedicated Invoice Callbacks
    // ==============================================================

    @Override
    public void onInvoiceClick(Invoice invoice) {
        Intent intent = new Intent(this, InvoiceViewerActivity.class);
        intent.putExtra(InvoiceViewerActivity.EXTRA_INVOICE_ID, invoice.getId());
        addInvoiceLauncher.launch(intent);
    }

    @Override
    public void onInvoiceLongClick(Invoice invoice) {
        Intent intent = new Intent(this, AddInvoiceActivity.class);
        intent.putExtra(AddInvoiceActivity.EXTRA_INVOICE_ID, invoice.getId());
        addInvoiceLauncher.launch(intent);
    }

    @Override
    public void onInvoiceFavoriteToggle(Invoice invoice) {
        boolean newState = !invoice.isFavorite();
        invoice.setFavorite(newState);
        databaseHelper.setInvoiceFavorite(invoice.getId(), newState);
        invoiceAdapter.notifyDataSetChanged();
        Toast.makeText(this, newState ? R.string.added_to_favorites : R.string.removed_from_favorites, Toast.LENGTH_SHORT).show();
    }

    private void openImageViewer(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return;
        Intent intent = new Intent(this, ImageViewerActivity.class);
        ArrayList<String> paths = new ArrayList<>();
        paths.add(imagePath);
        intent.putStringArrayListExtra(ImageViewerActivity.EXTRA_IMAGE_PATHS, paths);
        intent.putExtra(ImageViewerActivity.EXTRA_INITIAL_POSITION, 0);
        startActivity(intent);
    }
}
