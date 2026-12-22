package com.client.mystore.adapters;

import android.content.Context;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.models.Product;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Horizontal paged RecyclerView adapter supporting both Grid (Mode 3) and List (Mode 4)
 * with real page slicing and shared ProductAdapter interactions.
 */
public class ProductsPagedAdapter extends RecyclerView.Adapter<ProductsPagedAdapter.PageViewHolder> {

    private final Context context;
    private final ProductAdapter.OnProductClickListener clickListener;
    private final ProductAdapter.OnCategoryBadgeClickListener categoryListener;
    private final ProductAdapter.OnProductFavoriteListener favoriteListener;

    private final List<List<Product>> pages = new ArrayList<>();
    private final Set<Long> bestSellerIds = new HashSet<>();
    private boolean isGridMode = true;
    private int gridSpanCount = 2;

    public ProductsPagedAdapter(Context context,
                                ProductAdapter.OnProductClickListener clickListener,
                                ProductAdapter.OnCategoryBadgeClickListener categoryListener,
                                ProductAdapter.OnProductFavoriteListener favoriteListener) {
        this.context = context;
        this.clickListener = clickListener;
        this.categoryListener = categoryListener;
        this.favoriteListener = favoriteListener;
    }

    private static final int FIXED_PAGE_SIZE = 4;

    public void setData(List<Product> allProducts, boolean gridMode, int spanCount, Set<Long> bestIds) {
        this.isGridMode = gridMode;
        this.gridSpanCount = Math.max(2, Math.min(4, spanCount));
        this.bestSellerIds.clear();
        if (bestIds != null) {
            this.bestSellerIds.addAll(bestIds);
        }

        pages.clear();
        if (allProducts != null && !allProducts.isEmpty()) {
            for (int i = 0; i < allProducts.size(); i += FIXED_PAGE_SIZE) {
                int end = Math.min(i + FIXED_PAGE_SIZE, allProducts.size());
                pages.add(new ArrayList<>(allProducts.subList(i, end)));
            }
        }
        notifyDataSetChanged();
    }

    public int getPageCount() {
        return pages.size();
    }

    @NonNull
    @Override
    public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        RecyclerView rv = new RecyclerView(context);
        rv.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return new PageViewHolder(rv);
    }

    @Override
    public void onBindViewHolder(@NonNull PageViewHolder holder, int position) {
        List<Product> pageItems = position < pages.size() ? pages.get(position) : Collections.emptyList();
        int span = isGridMode ? gridSpanCount : 1;
        holder.rv.setLayoutManager(new GridLayoutManager(context, span));

        ProductAdapter adapter = new ProductAdapter(context, clickListener);
        adapter.setGridMode(isGridMode);
        adapter.setGridSpanCount(span);
        adapter.setBestSellerProductIds(bestSellerIds);
        adapter.setOnCategoryBadgeClickListener(categoryListener);
        adapter.setOnProductFavoriteListener(favoriteListener);
        adapter.setProducts(pageItems);
        holder.rv.setAdapter(adapter);
    }

    @Override
    public int getItemCount() {
        return pages.size();
    }

    static class PageViewHolder extends RecyclerView.ViewHolder {
        final RecyclerView rv;

        PageViewHolder(@NonNull RecyclerView itemView) {
            super(itemView);
            this.rv = itemView;
        }
    }
}
