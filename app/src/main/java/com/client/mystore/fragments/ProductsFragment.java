package com.client.mystore.fragments;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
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
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.AddProductActivity;
import com.client.mystore.CategoriesActivity;
import com.client.mystore.ProductDetailsActivity;
import com.client.mystore.R;
import com.client.mystore.adapters.CategoryChipAdapter;
import com.client.mystore.adapters.ProductAdapter;
import com.client.mystore.adapters.ProductsPagedAdapter;
import com.client.mystore.database.AnalyticsDao;
import com.client.mystore.database.DatabaseHelper;
import android.content.res.ColorStateList;
import com.client.mystore.dialogs.ProductsFilterBottomSheet;
import com.client.mystore.dialogs.ProductsViewModeBottomSheet;
import com.client.mystore.models.Category;
import com.client.mystore.models.Product;
import com.client.mystore.utils.BackupManager;
import com.client.mystore.utils.NetworkUtils;
import com.client.mystore.utils.SettingsManager;
import com.client.mystore.utils.concurrent.AppExecutors;
import com.client.mystore.utils.concurrent.TaskCallback;
import com.client.mystore.utils.concurrent.TaskHandle;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Products catalog section: unified Filter BottomSheet, 4 Display Modes (Grid/List x Scroll/Paged),
 * Gold Best-Seller card badges from real sales data, and shared global blue header + FAB.
 */
public class ProductsFragment extends Fragment implements
        MainSectionFragment,
        CategoryChipAdapter.OnCategorySelectedListener,
        ProductAdapter.OnProductClickListener,
        ProductAdapter.OnSelectionListener {

    private static final String ARG_FAVORITES_ONLY = "arg_favorites_only";

    public static final int VIEW_MODE_GRID_SCROLL = 0;
    public static final int VIEW_MODE_LIST_SCROLL = 1;
    public static final int VIEW_MODE_GRID_PAGED = 2;

    private DatabaseHelper databaseHelper;
    private MainShellHost host;

    private ProductAdapter productAdapter;
    private ProductsPagedAdapter pagedAdapter;
    private CategoryChipAdapter categoryChipAdapter;
    private RecyclerView rvProducts;
    private RecyclerView rvProductsPaged;
    private LinearLayoutManager pagedLayoutManager;
    private RecyclerView rvCategories;

    private MaterialCardView layoutFavoritesBanner;

    private View layoutEmptyState;
    private TextView tvEmptyTitle;
    private TextView tvEmptyDesc;
    private MaterialButton btnFilter;
    private TextView tvFilterActiveBadge;
    private MaterialButton btnViewMode;

    private View layoutPaginationBar;
    private LinearLayout llPageNumbers;
    private ImageButton btnPagePrev;
    private ImageButton btnPageNext;
    private TextView tvPageIndicator;
    private View rootProductsContainer;
    private AppBarLayout hostAppBarLayout;
    private AppBarLayout.OnOffsetChangedListener appBarOffsetListener;
    private View.OnLayoutChangeListener appBarLayoutChangeListener;
    private int lastAppBarOffset = 0;

    private long selectedCategoryId = CategoryChipAdapter.ID_ALL;
    private String currentSearchQuery = "";
    private int selectedStatusFilter = ProductsFilterBottomSheet.STATUS_ALL;
    private int selectedSortOrder = ProductsFilterBottomSheet.SORT_NEWEST;
    private int viewMode = VIEW_MODE_GRID_SCROLL;
    private int productsPerRow = 2;
    private int currentPage = 0;
    private boolean isProductsFavoriteOnly = false;
    private boolean isViewingFavorites = false;

    private final List<Product> lastFilteredProducts = new ArrayList<>();
    private final Set<Long> lastBestSellerIds = new HashSet<>();
    private TaskHandle categoriesTaskHandle;
    private TaskHandle productsTaskHandle;
    private boolean hasLoadedProducts = false;
    private boolean isLoadingProducts = false;
    private boolean pendingRefresh = false;
    private long productsLoadSeq = 0L;
    private long lastAddedProductId = -1L;

    private final ActivityResultLauncher<Intent> addProductLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    lastAddedProductId = result.getData() != null
                            ? result.getData().getLongExtra(AddProductActivity.EXTRA_PRODUCT_ID, -1L)
                            : -1L;
                    pendingRefresh = true;
                }
            });

    private final ActivityResultLauncher<Intent> productDetailsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    long catId = -1;
                    if (result.getData() != null) {
                        catId = result.getData().getLongExtra(CategoriesActivity.EXTRA_SELECTED_CATEGORY_ID, -1);
                    }
                    if (catId > 0) {
                        selectCategoryById(catId);
                    } else {
                        pendingRefresh = true;
                    }
                }
            });

    public static ProductsFragment newInstance(boolean favoritesOnly) {
        ProductsFragment fragment = new ProductsFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_FAVORITES_ONLY, favoritesOnly);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_products, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        databaseHelper = DatabaseHelper.getInstance(requireContext());
        host = (getActivity() instanceof MainShellHost) ? (MainShellHost) getActivity() : null;

        if (getArguments() != null && getArguments().getBoolean(ARG_FAVORITES_ONLY, false)) {
            isViewingFavorites = true;
            isProductsFavoriteOnly = true;
            selectedCategoryId = CategoryChipAdapter.ID_FAVORITES;
        }
        if (host != null) {
            currentSearchQuery = host.getCurrentSearchQuery();
        }

        bindViews(view);
        rootProductsContainer = view;
        hostAppBarLayout = requireActivity().findViewById(R.id.app_bar_layout);
        if (hostAppBarLayout != null) {
            appBarOffsetListener = (appBar, verticalOffset) -> {
                lastAppBarOffset = verticalOffset;
                updatePagedBottomInset();
            };
            appBarLayoutChangeListener = (v, l, t, r, b, ol, ot, or, ob) -> updatePagedBottomInset();
            hostAppBarLayout.addOnOffsetChangedListener(appBarOffsetListener);
            hostAppBarLayout.addOnLayoutChangeListener(appBarLayoutChangeListener);
            rootProductsContainer.post(this::updatePagedBottomInset);
        }
        SettingsManager settings = SettingsManager.getInstance(requireContext());
        viewMode = settings.getProductsViewMode();
        productsPerRow = settings.getProductsPerRow();

        setupScrollRecycler();
        setupPagedRecycler();
        setupToolbarControls();
        applyViewModeUi();
        updateFilterButtonIndicator();

        if (host != null) {
            rvCategories = host.getHeaderCategoriesRecyclerView();
            if (rvCategories != null) {
                rvCategories.setLayoutManager(new LinearLayoutManager(
                        requireContext(), LinearLayoutManager.HORIZONTAL, false));
                categoryChipAdapter = new CategoryChipAdapter(requireContext(), this);
                rvCategories.setAdapter(categoryChipAdapter);
            }
        }

        applyFavoritesBannerState();
        refreshCategories();
        if (categoryChipAdapter != null) {
            categoryChipAdapter.setSelectedCategoryId(selectedCategoryId);
        }
        refreshProducts();
    }

    private void bindViews(View view) {
        layoutFavoritesBanner = view.findViewById(R.id.layout_favorites_banner);
        MaterialButton btnExitFavorites = view.findViewById(R.id.btn_exit_favorites);
        if (btnExitFavorites != null) {
            btnExitFavorites.setOnClickListener(v -> exitFavoritesMode());
        }

        layoutEmptyState = view.findViewById(R.id.layout_empty_state);
        tvEmptyTitle = view.findViewById(R.id.tv_empty_title);
        tvEmptyDesc = view.findViewById(R.id.tv_empty_desc);
        View btnEmptyCreate = view.findViewById(R.id.btn_products_empty_create);
        if (btnEmptyCreate != null) btnEmptyCreate.setOnClickListener(v -> onFabClicked());
        btnFilter = view.findViewById(R.id.btn_products_filter);
        tvFilterActiveBadge = view.findViewById(R.id.tv_filter_active_badge);
        btnViewMode = view.findViewById(R.id.btn_toggle_view_mode);

        rvProducts = view.findViewById(R.id.rv_products);
        rvProductsPaged = view.findViewById(R.id.rv_products_paged);
        layoutPaginationBar = view.findViewById(R.id.layout_pagination_bar);
        llPageNumbers = view.findViewById(R.id.ll_page_numbers);
        btnPagePrev = view.findViewById(R.id.btn_page_prev);
        btnPageNext = view.findViewById(R.id.btn_page_next);
        tvPageIndicator = view.findViewById(R.id.tv_page_indicator);
    }

    private void setupScrollRecycler() {
        rvProducts.setLayoutManager(new GridLayoutManager(requireContext(), calculateSpanCount()));
        rvProducts.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int oldWidth = oldRight - oldLeft;
            int newWidth = right - left;
            if (oldWidth != newWidth && newWidth > 0) {
                updateGridColumns();
            }
        });

        productAdapter = new ProductAdapter(requireContext(), this);
        productAdapter.setOnSelectionListener(this);
        productAdapter.setOnCategoryBadgeClickListener((categoryId, categoryName) -> selectCategoryById(categoryId));
        productAdapter.setOnProductFavoriteListener(this::toggleProductFavorite);
        rvProducts.setAdapter(productAdapter);
    }

    private void setupPagedRecycler() {
        pagedLayoutManager = new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false);
        rvProductsPaged.setLayoutManager(pagedLayoutManager);
        PagerSnapHelper snapHelper = new PagerSnapHelper();
        snapHelper.attachToRecyclerView(rvProductsPaged);

        pagedAdapter = new ProductsPagedAdapter(
                requireContext(),
                this,
                (categoryId, categoryName) -> selectCategoryById(categoryId),
                this::toggleProductFavorite
        );
        rvProductsPaged.setAdapter(pagedAdapter);
        rvProductsPaged.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    View snapped = snapHelper.findSnapView(pagedLayoutManager);
                    if (snapped != null) {
                        int pos = pagedLayoutManager.getPosition(snapped);
                        if (pos >= 0 && pos != currentPage) {
                            currentPage = pos;
                            renderPaginationControls();
                        }
                    }
                }
            }
        });

        if (btnPagePrev != null) {
            btnPagePrev.setOnClickListener(v -> goToPage(currentPage - 1));
        }
        if (btnPageNext != null) {
            btnPageNext.setOnClickListener(v -> goToPage(currentPage + 1));
        }
    }

    private void setupToolbarControls() {
        if (btnFilter != null) {
            btnFilter.setOnClickListener(v ->
                    ProductsFilterBottomSheet.newInstance(selectedSortOrder, selectedStatusFilter, (sortMode, stockStatus) -> {
                        selectedSortOrder = sortMode;
                        selectedStatusFilter = stockStatus;
                        currentPage = 0;
                        updateFilterButtonIndicator();
                        refreshProducts();
                    }).show(getParentFragmentManager(), ProductsFilterBottomSheet.TAG));
        }

        if (btnViewMode != null) {
            btnViewMode.setOnClickListener(v -> showViewModeSheet());
        }
    }

    private void showViewModeSheet() {
        ProductsViewModeBottomSheet.newInstance(viewMode, productsPerRow, (newMode, newPerRow) -> {
            boolean modeChanged = newMode != viewMode;
            viewMode = newMode;
            productsPerRow = newPerRow;
            if (modeChanged) {
                currentPage = 0;
            }
            SettingsManager settings = SettingsManager.getInstance(requireContext());
            settings.setProductsViewMode(viewMode);
            settings.setProductsPerRow(productsPerRow);
            applyViewModeUi();
            renderCurrentProducts();
        }).show(getParentFragmentManager(), ProductsViewModeBottomSheet.TAG);
    }

    private void updateFilterButtonIndicator() {
        if (btnFilter == null || !isAdded()) return;
        int activeCount = 0;
        if (selectedSortOrder != ProductsFilterBottomSheet.SORT_NEWEST) activeCount++;
        if (selectedStatusFilter != ProductsFilterBottomSheet.STATUS_ALL) activeCount++;

        if (activeCount > 0) {
            if (tvFilterActiveBadge != null) {
                tvFilterActiveBadge.setText(String.valueOf(activeCount));
                tvFilterActiveBadge.setVisibility(View.VISIBLE);
            }
            btnFilter.setBackgroundTintList(ColorStateList.valueOf(
                    androidx.core.content.ContextCompat.getColor(requireContext(), R.color.danger_light)));
            btnFilter.setStrokeColor(ColorStateList.valueOf(Color.parseColor("#EF4444")));
            btnFilter.setIconTint(ColorStateList.valueOf(Color.parseColor("#DC2626")));
            btnFilter.setTextColor(Color.parseColor("#B91C1C"));
        } else {
            if (tvFilterActiveBadge != null) {
                tvFilterActiveBadge.setVisibility(View.GONE);
            }
            btnFilter.setBackgroundTintList(ColorStateList.valueOf(
                    androidx.core.content.ContextCompat.getColor(requireContext(), R.color.surface)));
            btnFilter.setStrokeColorResource(R.color.stitch_outline_variant);
            btnFilter.setIconTint(ColorStateList.valueOf(com.client.mystore.utils.ThemeManager.primary(requireContext())));
            btnFilter.setTextColor(requireContext().getColor(R.color.stitch_on_surface));
        }
    }

    private void toggleProductFavorite(Product product) {
        boolean newState = !product.isFavorite();
        product.setFavorite(newState);
        databaseHelper.setProductFavorite(product.getId(), newState);
        productAdapter.notifyDataSetChanged();
        if (pagedAdapter != null) pagedAdapter.notifyDataSetChanged();
        Toast.makeText(requireContext(),
                newState ? R.string.added_to_favorites : R.string.removed_from_favorites,
                Toast.LENGTH_SHORT).show();
        if (isViewingFavorites && !newState) {
            refreshProducts();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateFilterButtonIndicator();
        if (pendingRefresh || (!hasLoadedProducts && !isLoadingProducts)) {
            pendingRefresh = false;
            refreshCategories();
            refreshProducts();
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateGridColumns();
        if (isPagedMode()) {
            renderCurrentProducts();
        }
    }

    private boolean isGridStyle() {
        return viewMode == VIEW_MODE_GRID_SCROLL || viewMode == VIEW_MODE_GRID_PAGED;
    }

    private boolean isPagedMode() {
        return viewMode == VIEW_MODE_GRID_PAGED;
    }

    private void applyViewModeUi() {
        int spanCount = calculateSpanCount();
        if (productAdapter != null) {
            productAdapter.setGridMode(isGridStyle());
            productAdapter.setGridSpanCount(spanCount);
        }
        updateGridColumns();

        if (btnViewMode != null) {
            btnViewMode.setIconTint(ColorStateList.valueOf(com.client.mystore.utils.ThemeManager.primary(requireContext())));
            if (viewMode == VIEW_MODE_GRID_PAGED) {
                btnViewMode.setIconResource(R.drawable.ic_view_grid_paged);
            } else if (viewMode == VIEW_MODE_LIST_SCROLL) {
                btnViewMode.setIconResource(R.drawable.ic_view_list);
            } else {
                btnViewMode.setIconResource(R.drawable.ic_view_grid);
            }
        }
        if (rvProducts != null) {
            rvProducts.setVisibility(isPagedMode() ? View.GONE : View.VISIBLE);
        }
        if (rvProductsPaged != null) {
            rvProductsPaged.setVisibility(isPagedMode() ? View.VISIBLE : View.GONE);
        }
    }

    private int calculateSpanCount() {
        if (!isGridStyle()) return 1;
        return Math.max(2, Math.min(4, productsPerRow));
    }

    private void updateGridColumns() {
        if (rvProducts == null || !isAdded()) return;
        int cols = calculateSpanCount();
        RecyclerView.LayoutManager lm = rvProducts.getLayoutManager();
        if (lm instanceof GridLayoutManager) {
            ((GridLayoutManager) lm).setSpanCount(cols);
        } else {
            rvProducts.setLayoutManager(new GridLayoutManager(requireContext(), cols));
        }
    }

    public void enterFavoritesMode() {
        isViewingFavorites = true;
        isProductsFavoriteOnly = true;
        selectedCategoryId = CategoryChipAdapter.ID_FAVORITES;
        if (categoryChipAdapter != null) {
            categoryChipAdapter.setSelectedCategoryId(CategoryChipAdapter.ID_FAVORITES);
        }
        applyFavoritesBannerState();
        refreshProducts();
    }

    public void exitFavoritesMode() {
        if (!isViewingFavorites) return;
        resetProductsToAll();
    }

    private void applyFavoritesBannerState() {
        if (host != null) {
            host.setHeaderTitle(isViewingFavorites ? R.string.favorites_title : R.string.nav_products);
        }
        if (layoutFavoritesBanner != null) {
            layoutFavoritesBanner.setVisibility(isViewingFavorites ? View.VISIBLE : View.GONE);
        }
    }

    public void resetProductsToAll() {
        selectedCategoryId = CategoryChipAdapter.ID_ALL;
        isProductsFavoriteOnly = false;
        isViewingFavorites = false;
        applyFavoritesBannerState();
        if (categoryChipAdapter != null) {
            categoryChipAdapter.setSelectedCategoryId(CategoryChipAdapter.ID_ALL);
        }
        refreshProducts();
    }

    public void selectCategoryById(long categoryId) {
        selectedCategoryId = categoryId;
        isProductsFavoriteOnly = false;
        isViewingFavorites = false;
        applyFavoritesBannerState();
        if (categoryChipAdapter != null) {
            categoryChipAdapter.setSelectedCategoryId(categoryId);
            int pos = categoryChipAdapter.getPositionForCategoryId(categoryId);
            if (pos >= 0 && rvCategories != null) {
                rvCategories.smoothScrollToPosition(pos);
            }
        }
        refreshProducts();
    }

    private void refreshCategories() {
        if (databaseHelper == null || categoryChipAdapter == null || !isAdded()) return;
        if (categoriesTaskHandle != null) categoriesTaskHandle.cancel();
        categoriesTaskHandle = AppExecutors.getInstance().executeForFragment(this,
                () -> databaseHelper.getAllCategories(),
                new TaskCallback<List<Category>>() {
                    @Override
                    public void onSuccess(List<Category> cats) {
                        if (categoryChipAdapter != null) {
                            categoryChipAdapter.setCategories(cats);
                        }
                    }

                    @Override
                    public void onError(@NonNull Exception error) {
                        if (getContext() != null) {
                            Toast.makeText(getContext(), R.string.error_load_categories, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private static final class ProductsLoadResult {
        final List<Product> filtered;
        final Set<Long> bestSellerIds;

        ProductsLoadResult(List<Product> filtered, Set<Long> bestSellerIds) {
            this.filtered = filtered;
            this.bestSellerIds = bestSellerIds;
        }
    }

    private void refreshProducts() {
        if (databaseHelper == null || productAdapter == null || !isAdded()) return;
        if (productsTaskHandle != null) productsTaskHandle.cancel();
        isLoadingProducts = true;
        final long seq = ++productsLoadSeq;

        final String querySnapshot = currentSearchQuery;
        final long categorySnapshot = selectedCategoryId;
        final boolean favSnapshot = isProductsFavoriteOnly;
        final int statusSnapshot = selectedStatusFilter;
        final int sortSnapshot = selectedSortOrder;

        productsTaskHandle = AppExecutors.getInstance().executeForFragment(this, () -> {
            List<AnalyticsDao.TopProductStat> topSales = new AnalyticsDao(databaseHelper)
                    .getTopSellingProducts(0L, System.currentTimeMillis() + 86400000L, 500);
            Map<Long, Integer> soldMap = new HashMap<>();
            Set<Long> bestIds = new HashSet<>();
            int topBadgeLimit = 3;
            for (AnalyticsDao.TopProductStat stat : topSales) {
                soldMap.put(stat.productId, stat.unitsSold);
                if (stat.unitsSold > 0 && bestIds.size() < topBadgeLimit) {
                    bestIds.add(stat.productId);
                }
            }

            List<Product> raw = databaseHelper.searchProducts(querySnapshot, categorySnapshot, favSnapshot);
            List<Product> filtered = new ArrayList<>();
            for (Product p : raw) {
                if (statusSnapshot == ProductsFilterBottomSheet.STATUS_AVAILABLE && (p.isOutOfStock() || p.isLowStock())) continue;
                if (statusSnapshot == ProductsFilterBottomSheet.STATUS_LOW && !p.isLowStock()) continue;
                if (statusSnapshot == ProductsFilterBottomSheet.STATUS_OUT && !p.isOutOfStock()) continue;
                filtered.add(p);
            }

            switch (sortSnapshot) {
                case ProductsFilterBottomSheet.SORT_OLDEST:
                    Collections.reverse(filtered);
                    break;
                case ProductsFilterBottomSheet.SORT_MOST_SOLD:
                    Collections.sort(filtered, (a, b) -> {
                        int sa = soldMap.containsKey(a.getId()) ? soldMap.get(a.getId()) : 0;
                        int sb = soldMap.containsKey(b.getId()) ? soldMap.get(b.getId()) : 0;
                        return Integer.compare(sb, sa);
                    });
                    break;
                case ProductsFilterBottomSheet.SORT_LEAST_SOLD:
                    Collections.sort(filtered, (a, b) -> {
                        int sa = soldMap.containsKey(a.getId()) ? soldMap.get(a.getId()) : 0;
                        int sb = soldMap.containsKey(b.getId()) ? soldMap.get(b.getId()) : 0;
                        return Integer.compare(sa, sb);
                    });
                    break;
                case ProductsFilterBottomSheet.SORT_PRICE_ASC:
                    Collections.sort(filtered, (a, b) -> Double.compare(a.getSellingPrice(), b.getSellingPrice()));
                    break;
                case ProductsFilterBottomSheet.SORT_PRICE_DESC:
                    Collections.sort(filtered, (a, b) -> Double.compare(b.getSellingPrice(), a.getSellingPrice()));
                    break;
                case ProductsFilterBottomSheet.SORT_NEWEST:
                default:
                    break;
            }
            return new ProductsLoadResult(filtered, bestIds);
        }, new TaskCallback<ProductsLoadResult>() {
            @Override
            public void onSuccess(ProductsLoadResult res) {
                if (seq != productsLoadSeq) return;
                isLoadingProducts = false;
                hasLoadedProducts = true;
                pendingRefresh = false;
                lastBestSellerIds.clear();
                lastBestSellerIds.addAll(res.bestSellerIds);
                lastFilteredProducts.clear();
                lastFilteredProducts.addAll(res.filtered);
                renderCurrentProducts();
            }

            @Override
            public void onError(@NonNull Exception error) {
                if (seq != productsLoadSeq) return;
                isLoadingProducts = false;
                if (getContext() != null) {
                    Toast.makeText(getContext(), R.string.error_load_products, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void renderCurrentProducts() {
        if (!isAdded()) return;
        if (rvProducts != null && rvProducts.getItemAnimator() != null) {
            rvProducts.getItemAnimator().endAnimations();
        }
        productAdapter.setBestSellerProductIds(lastBestSellerIds, false);
        productAdapter.setProducts(lastFilteredProducts);

        int addedPos = -1;
        if (lastAddedProductId > 0) {
            for (int i = 0; i < lastFilteredProducts.size(); i++) {
                if (lastFilteredProducts.get(i).getId() == lastAddedProductId) {
                    addedPos = i;
                    break;
                }
            }
            lastAddedProductId = -1L;
        }

        int gridCols = calculateSpanCount();
        pagedAdapter.setData(lastFilteredProducts, true, gridCols, lastBestSellerIds);
        if (addedPos >= 0 && isPagedMode()) {
            currentPage = addedPos / 4;
        } else if (currentPage >= pagedAdapter.getPageCount()) {
            currentPage = Math.max(0, pagedAdapter.getPageCount() - 1);
        }

        if (isPagedMode()) {
            rvProducts.setVisibility(View.GONE);
            rvProductsPaged.setVisibility(lastFilteredProducts.isEmpty() ? View.GONE : View.VISIBLE);
            if (!lastFilteredProducts.isEmpty()) {
                rvProductsPaged.scrollToPosition(currentPage);
            }
            renderPaginationControls();
        } else {
            rvProducts.setVisibility(lastFilteredProducts.isEmpty() ? View.GONE : View.VISIBLE);
            rvProductsPaged.setVisibility(View.GONE);
            if (layoutPaginationBar != null) layoutPaginationBar.setVisibility(View.GONE);
            if (addedPos >= 0 && rvProducts != null) {
                final int targetPos = addedPos;
                rvProducts.post(() -> {
                    if (isAdded() && rvProducts != null) {
                        rvProducts.scrollToPosition(targetPos);
                    }
                });
            }
        }
        updatePagedBottomInset();

        if (productAdapter.isSelectionMode()) {
            onSelectionChanged(productAdapter.getSelectedCount());
        }

        if (layoutEmptyState != null) {
            if (lastFilteredProducts.isEmpty()) {
                layoutEmptyState.setVisibility(View.VISIBLE);
                View btnEmptyCreate = layoutEmptyState.findViewById(R.id.btn_products_empty_create);
                if (isProductsFavoriteOnly) {
                    tvEmptyTitle.setText(R.string.empty_favorites_title);
                    tvEmptyDesc.setText(R.string.empty_favorites_desc);
                    if (btnEmptyCreate != null) btnEmptyCreate.setVisibility(View.GONE);
                } else if (!currentSearchQuery.isEmpty() || selectedCategoryId > 0 || selectedStatusFilter > 0) {
                    tvEmptyTitle.setText(R.string.empty_products_title);
                    tvEmptyDesc.setText(R.string.empty_search_desc);
                    if (btnEmptyCreate != null) btnEmptyCreate.setVisibility(View.GONE);
                } else {
                    tvEmptyTitle.setText(R.string.empty_products_title);
                    tvEmptyDesc.setText(R.string.empty_products_desc);
                    if (btnEmptyCreate != null) btnEmptyCreate.setVisibility(View.VISIBLE);
                }
            } else {
                layoutEmptyState.setVisibility(View.GONE);
            }
        }
    }

    private void goToPage(int targetPage) {
        int total = pagedAdapter.getPageCount();
        if (total <= 0) return;
        int clamped = Math.max(0, Math.min(total - 1, targetPage));
        currentPage = clamped;
        rvProductsPaged.smoothScrollToPosition(clamped);
        renderPaginationControls();
    }

    private void renderPaginationControls() {
        if (layoutPaginationBar == null || llPageNumbers == null) return;
        int totalPages = pagedAdapter.getPageCount();
        if (!isPagedMode() || totalPages <= 0) {
            layoutPaginationBar.setVisibility(View.GONE);
            return;
        }
        layoutPaginationBar.setVisibility(View.VISIBLE);
        if (tvPageIndicator != null) {
            tvPageIndicator.setText(getString(R.string.products_page_indicator, currentPage + 1, totalPages));
        }
        if (btnPagePrev != null) {
            btnPagePrev.setEnabled(currentPage > 0);
            btnPagePrev.setAlpha(currentPage > 0 ? 1f : 0.4f);
        }
        if (btnPageNext != null) {
            btnPageNext.setEnabled(currentPage < totalPages - 1);
            btnPageNext.setAlpha(currentPage < totalPages - 1 ? 1f : 0.4f);
        }

        llPageNumbers.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int size = Math.round(32 * density);
        int margin = Math.round(4 * density);

        for (int i = 0; i < totalPages; i++) {
            final int pageIdx = i;
            TextView tv = new TextView(requireContext());
            tv.setText(String.valueOf(i + 1));
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(12f);
            tv.setTypeface(null, Typeface.BOLD);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, 0, margin, 0);
            tv.setLayoutParams(lp);

            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            if (i == currentPage) {
                circle.setColor(com.client.mystore.utils.ThemeManager.primaryDark(requireContext()));
                tv.setTextColor(Color.WHITE);
            } else {
                circle.setColor(Color.parseColor("#F1F5F9"));
                tv.setTextColor(Color.parseColor("#0F172A"));
            }
            tv.setBackground(circle);
            tv.setOnClickListener(v -> goToPage(pageIdx));
            llPageNumbers.addView(tv);
        }
    }

    private void updatePagedBottomInset() {
        if (rootProductsContainer == null) return;
        int bottomPad = 0;
        if (isPagedMode() && hostAppBarLayout != null) {
            int totalRange = hostAppBarLayout.getTotalScrollRange();
            if (totalRange <= 0) totalRange = hostAppBarLayout.getHeight();
            bottomPad = Math.max(0, totalRange + lastAppBarOffset);
        }
        if (rootProductsContainer.getPaddingBottom() != bottomPad) {
            rootProductsContainer.setPadding(
                    rootProductsContainer.getPaddingLeft(),
                    rootProductsContainer.getPaddingTop(),
                    rootProductsContainer.getPaddingRight(),
                    bottomPad);
        }
    }

    @Override
    public void onCategorySelected(Category category) {
        if (category == null) return;
        selectedCategoryId = category.getId();
        isProductsFavoriteOnly = (selectedCategoryId == CategoryChipAdapter.ID_FAVORITES);
        isViewingFavorites = isProductsFavoriteOnly;
        applyFavoritesBannerState();
        currentPage = 0;
        refreshProducts();
    }

    @Override
    public void onProductClick(Product product) {
        Intent intent = new Intent(requireContext(), ProductDetailsActivity.class);
        intent.putExtra(ProductDetailsActivity.EXTRA_PRODUCT_ID, product.getId());
        productDetailsLauncher.launch(intent);
    }

    @Override
    public void onSelectionModeStarted() {
        if (host != null) {
            host.onSelectionModeStarted(productAdapter.getSelectedCount(), productAdapter.getTotalCount());
        }
    }

    @Override
    public void onSelectionChanged(int count) {
        if (host != null) {
            host.onSelectionCountChanged(count, productAdapter.getTotalCount());
        }
    }

    public boolean isSelectionModeActive() {
        return productAdapter != null && productAdapter.isSelectionMode();
    }

    public void exitSelectionMode() {
        if (productAdapter != null) {
            productAdapter.setSelectionMode(false);
        }
        if (host != null) {
            host.onSelectionModeEnded();
        }
    }

    public Set<Long> getSelectedProductIds() {
        return productAdapter != null ? productAdapter.getSelectedProductIds() : new java.util.HashSet<>();
    }

    public void toggleSelectAll() {
        if (productAdapter == null) return;
        if (productAdapter.getSelectedCount() == productAdapter.getTotalCount()) {
            productAdapter.clearSelection();
        } else {
            productAdapter.selectAll();
        }
    }

    public void handleBulkDelete() {
        if (productAdapter == null) return;
        Set<Long> selectedIds = productAdapter.getSelectedProductIds();
        if (selectedIds.isEmpty()) return;

        com.client.mystore.utils.ConfirmationDialogHelper.showDestructive(
                requireContext(),
                getString(R.string.confirm_delete_products_title),
                getString(R.string.confirm_delete_products_msg, selectedIds.size()),
                getString(R.string.selected_count, selectedIds.size()),
                getString(R.string.delete),
                () -> {
                    int deleted = databaseHelper.bulkDeleteProducts(new ArrayList<>(selectedIds));
                    exitSelectionMode();
                    refreshCategories();
                    refreshProducts();
                    Toast.makeText(requireContext(), getString(R.string.bulk_delete_success, deleted), Toast.LENGTH_SHORT).show();
                    if (host != null) host.refreshDrawerDynamicData();
                });
    }

    @Override
    public void onSearchQueryChanged(String query) {
        currentSearchQuery = query != null ? query.trim() : "";
        currentPage = 0;
        refreshProducts();
    }

    @Override
    public void onFabClicked() {
        addProductLauncher.launch(new Intent(requireContext(), AddProductActivity.class));
    }

    @Override
    public void onQuickAddCategoryClicked() {
        android.widget.EditText etCatName = new android.widget.EditText(requireContext());
        etCatName.setHint(R.string.add_category);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        etCatName.setPadding(pad, pad, pad, pad);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.add_category)
                .setView(etCatName)
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    String catName = etCatName.getText().toString().trim();
                    if (catName.isEmpty()) {
                        Toast.makeText(requireContext(), R.string.add_category, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (databaseHelper.categoryExists(catName, -1)) {
                        Toast.makeText(requireContext(), R.string.categories_title, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    long newId = databaseHelper.insertCategory(catName);
                    if (newId != -1) {
                        Toast.makeText(requireContext(), R.string.success_category_added, Toast.LENGTH_SHORT).show();
                        refreshCategories();
                        selectCategoryById(newId);
                        if (host != null) host.refreshDrawerDynamicData();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public boolean handleBackPressed() {
        if (isSelectionModeActive()) {
            exitSelectionMode();
            return true;
        }
        if (isViewingFavorites) {
            exitFavoritesMode();
            return true;
        }
        if (selectedCategoryId != CategoryChipAdapter.ID_ALL) {
            resetProductsToAll();
            return true;
        }
        return false;
    }

    @Override
    public void onExternalDataRefresh() {
        refreshCategories();
        refreshProducts();
    }

    @Override
    public void onDestroyView() {
        hasLoadedProducts = false;
        isLoadingProducts = false;
        if (categoriesTaskHandle != null) {
            categoriesTaskHandle.cancel();
            categoriesTaskHandle = null;
        }
        if (productsTaskHandle != null) {
            productsTaskHandle.cancel();
            productsTaskHandle = null;
        }
        if (hostAppBarLayout != null) {
            if (appBarOffsetListener != null) {
                hostAppBarLayout.removeOnOffsetChangedListener(appBarOffsetListener);
            }
            if (appBarLayoutChangeListener != null) {
                hostAppBarLayout.removeOnLayoutChangeListener(appBarLayoutChangeListener);
            }
        }
        appBarOffsetListener = null;
        appBarLayoutChangeListener = null;
        hostAppBarLayout = null;
        rootProductsContainer = null;
        super.onDestroyView();
    }
}
