package com.client.mystore.dialogs;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.R;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.ChipGroup;

/**
 * Unified Products Filter & Sort Bottom Sheet.
 * Combines Date Sort, Sales Performance Sort, Stock Status Filter, and Price Sort.
 */
public class ProductsFilterBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "ProductsFilterBottomSheet";

    public static final int SORT_NEWEST = 0;
    public static final int SORT_OLDEST = 1;
    public static final int SORT_MOST_SOLD = 2;
    public static final int SORT_LEAST_SOLD = 3;
    public static final int SORT_PRICE_ASC = 4;
    public static final int SORT_PRICE_DESC = 5;

    public static final int STATUS_ALL = 0;
    public static final int STATUS_AVAILABLE = 1;
    public static final int STATUS_LOW = 2;
    public static final int STATUS_OUT = 3;

    public interface OnFilterAppliedListener {
        void onFilterApplied(int sortMode, int stockStatus);
    }

    private int pendingSortMode = SORT_NEWEST;
    private int pendingStockStatus = STATUS_ALL;
    private OnFilterAppliedListener listener;
    private boolean syncingSortChips = false;

    public static ProductsFilterBottomSheet newInstance(int currentSort, int currentStockStatus,
                                                        OnFilterAppliedListener listener) {
        ProductsFilterBottomSheet sheet = new ProductsFilterBottomSheet();
        sheet.pendingSortMode = currentSort;
        sheet.pendingStockStatus = currentStockStatus;
        sheet.listener = listener;
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_products_filter, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ChipGroup cgDate = view.findViewById(R.id.cg_filter_date);
        ChipGroup cgSales = view.findViewById(R.id.cg_filter_sales);
        ChipGroup cgStock = view.findViewById(R.id.cg_filter_stock);
        ChipGroup cgPrice = view.findViewById(R.id.cg_filter_price);

        syncSortSelection(cgDate, cgSales, cgPrice);
        syncStockSelection(cgStock);

        cgDate.setOnCheckedStateChangeListener((g, ids) -> {
            if (syncingSortChips || ids.isEmpty()) return;
            int id = ids.get(0);
            pendingSortMode = (id == R.id.chip_sort_oldest) ? SORT_OLDEST : SORT_NEWEST;
            syncSortSelection(cgDate, cgSales, cgPrice);
        });

        cgSales.setOnCheckedStateChangeListener((g, ids) -> {
            if (syncingSortChips || ids.isEmpty()) return;
            int id = ids.get(0);
            pendingSortMode = (id == R.id.chip_sort_least_sold) ? SORT_LEAST_SOLD : SORT_MOST_SOLD;
            syncSortSelection(cgDate, cgSales, cgPrice);
        });

        cgPrice.setOnCheckedStateChangeListener((g, ids) -> {
            if (syncingSortChips || ids.isEmpty()) return;
            int id = ids.get(0);
            pendingSortMode = (id == R.id.chip_sort_price_desc) ? SORT_PRICE_DESC : SORT_PRICE_ASC;
            syncSortSelection(cgDate, cgSales, cgPrice);
        });

        cgStock.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_stock_available) pendingStockStatus = STATUS_AVAILABLE;
            else if (id == R.id.chip_stock_low) pendingStockStatus = STATUS_LOW;
            else if (id == R.id.chip_stock_out) pendingStockStatus = STATUS_OUT;
            else pendingStockStatus = STATUS_ALL;
        });

        view.findViewById(R.id.btn_filter_reset).setOnClickListener(v -> {
            pendingSortMode = SORT_NEWEST;
            pendingStockStatus = STATUS_ALL;
            syncSortSelection(cgDate, cgSales, cgPrice);
            syncStockSelection(cgStock);
            if (listener != null) listener.onFilterApplied(pendingSortMode, pendingStockStatus);
            dismiss();
        });

        view.findViewById(R.id.btn_filter_apply).setOnClickListener(v -> {
            if (listener != null) listener.onFilterApplied(pendingSortMode, pendingStockStatus);
            dismiss();
        });
    }

    private void syncSortSelection(ChipGroup cgDate, ChipGroup cgSales, ChipGroup cgPrice) {
        syncingSortChips = true;
        cgDate.clearCheck();
        cgSales.clearCheck();
        cgPrice.clearCheck();
        switch (pendingSortMode) {
            case SORT_OLDEST:
                cgDate.check(R.id.chip_sort_oldest);
                break;
            case SORT_MOST_SOLD:
                cgSales.check(R.id.chip_sort_most_sold);
                break;
            case SORT_LEAST_SOLD:
                cgSales.check(R.id.chip_sort_least_sold);
                break;
            case SORT_PRICE_ASC:
                cgPrice.check(R.id.chip_sort_price_asc);
                break;
            case SORT_PRICE_DESC:
                cgPrice.check(R.id.chip_sort_price_desc);
                break;
            case SORT_NEWEST:
            default:
                cgDate.check(R.id.chip_sort_newest);
                break;
        }
        syncingSortChips = false;
    }

    private void syncStockSelection(ChipGroup cgStock) {
        switch (pendingStockStatus) {
            case STATUS_AVAILABLE:
                cgStock.check(R.id.chip_stock_available);
                break;
            case STATUS_LOW:
                cgStock.check(R.id.chip_stock_low);
                break;
            case STATUS_OUT:
                cgStock.check(R.id.chip_stock_out);
                break;
            case STATUS_ALL:
            default:
                cgStock.check(R.id.chip_stock_all);
                break;
        }
    }
}
