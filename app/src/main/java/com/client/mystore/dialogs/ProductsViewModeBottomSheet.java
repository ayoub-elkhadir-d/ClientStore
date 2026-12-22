package com.client.mystore.dialogs;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.R;
import com.client.mystore.fragments.ProductsFragment;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.card.MaterialCardView;

/**
 * Compact Bottom Sheet for selecting Products display mode (3 modes)
 * and Products Per Row (2, 3, 4) independently for Grid views.
 */
public class ProductsViewModeBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "ProductsViewModeBottomSheet";

    public interface OnViewModeSelectedListener {
        void onViewModeSelected(int viewMode, int productsPerRow);
    }

    private int selectedMode = ProductsFragment.VIEW_MODE_GRID_SCROLL;
    private int selectedPerRow = 2;
    private OnViewModeSelectedListener listener;

    private MaterialCardView cardGridScroll;
    private MaterialCardView cardListScroll;
    private MaterialCardView cardGridPaged;
    private ImageView ivCheckGridScroll;
    private ImageView ivCheckListScroll;
    private ImageView ivCheckGridPaged;
    private LinearLayout layoutPerRowSection;
    private MaterialCardView cardPerRow2;
    private MaterialCardView cardPerRow3;
    private MaterialCardView cardPerRow4;

    public static ProductsViewModeBottomSheet newInstance(int currentMode, int currentPerRow,
                                                          OnViewModeSelectedListener listener) {
        ProductsViewModeBottomSheet sheet = new ProductsViewModeBottomSheet();
        sheet.selectedMode = currentMode;
        sheet.selectedPerRow = Math.max(2, Math.min(4, currentPerRow));
        sheet.listener = listener;
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_products_view_mode, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        cardGridScroll = view.findViewById(R.id.card_mode_grid_scroll);
        cardListScroll = view.findViewById(R.id.card_mode_list_scroll);
        cardGridPaged = view.findViewById(R.id.card_mode_grid_paged);
        ivCheckGridScroll = view.findViewById(R.id.iv_check_grid_scroll);
        ivCheckListScroll = view.findViewById(R.id.iv_check_list_scroll);
        ivCheckGridPaged = view.findViewById(R.id.iv_check_grid_paged);
        layoutPerRowSection = view.findViewById(R.id.layout_per_row_section);
        cardPerRow2 = view.findViewById(R.id.card_per_row_2);
        cardPerRow3 = view.findViewById(R.id.card_per_row_3);
        cardPerRow4 = view.findViewById(R.id.card_per_row_4);

        syncSelectionUi();

        cardGridScroll.setOnClickListener(v -> selectMode(ProductsFragment.VIEW_MODE_GRID_SCROLL));
        cardListScroll.setOnClickListener(v -> selectMode(ProductsFragment.VIEW_MODE_LIST_SCROLL));
        cardGridPaged.setOnClickListener(v -> selectMode(ProductsFragment.VIEW_MODE_GRID_PAGED));

        cardPerRow2.setOnClickListener(v -> selectPerRow(2));
        cardPerRow3.setOnClickListener(v -> selectPerRow(3));
        cardPerRow4.setOnClickListener(v -> selectPerRow(4));
    }

    private void selectMode(int mode) {
        selectedMode = mode;
        syncSelectionUi();
        if (listener != null) listener.onViewModeSelected(selectedMode, selectedPerRow);
        dismiss();
    }

    private void selectPerRow(int perRow) {
        selectedPerRow = perRow;
        syncSelectionUi();
        if (listener != null) listener.onViewModeSelected(selectedMode, selectedPerRow);
        dismiss();
    }

    private void syncSelectionUi() {
        styleOptionCard(cardGridScroll, ivCheckGridScroll, selectedMode == ProductsFragment.VIEW_MODE_GRID_SCROLL);
        styleOptionCard(cardListScroll, ivCheckListScroll, selectedMode == ProductsFragment.VIEW_MODE_LIST_SCROLL);
        styleOptionCard(cardGridPaged, ivCheckGridPaged, selectedMode == ProductsFragment.VIEW_MODE_GRID_PAGED);

        boolean isGrid = selectedMode != ProductsFragment.VIEW_MODE_LIST_SCROLL;
        layoutPerRowSection.setVisibility(isGrid ? View.VISIBLE : View.GONE);

        stylePerRowCard(cardPerRow2, selectedPerRow == 2);
        stylePerRowCard(cardPerRow3, selectedPerRow == 3);
        stylePerRowCard(cardPerRow4, selectedPerRow == 4);
    }

    private void styleOptionCard(MaterialCardView card, ImageView checkIcon, boolean selected) {
        int strokeColor = selected
                ? com.client.mystore.utils.ThemeManager.primaryDark(requireContext())
                : androidx.core.content.ContextCompat.getColor(requireContext(), R.color.card_stroke);
        int bgColor = selected
                ? com.client.mystore.utils.ThemeManager.primarySoft(requireContext())
                : androidx.core.content.ContextCompat.getColor(requireContext(), R.color.surface);
        int strokeWidthPx = Math.round((selected ? 2f : 1f) * getResources().getDisplayMetrics().density);
        card.setStrokeColor(strokeColor);
        card.setStrokeWidth(strokeWidthPx);
        card.setCardBackgroundColor(bgColor);
        checkIcon.setVisibility(selected ? View.VISIBLE : View.GONE);
    }

    private void stylePerRowCard(MaterialCardView card, boolean selected) {
        int strokeColor = selected
                ? com.client.mystore.utils.ThemeManager.primaryDark(requireContext())
                : androidx.core.content.ContextCompat.getColor(requireContext(), R.color.card_stroke);
        int bgColor = selected
                ? com.client.mystore.utils.ThemeManager.primarySoft(requireContext())
                : androidx.core.content.ContextCompat.getColor(requireContext(), R.color.surface);
        int strokeWidthPx = Math.round((selected ? 2f : 1f) * getResources().getDisplayMetrics().density);
        card.setStrokeColor(strokeColor);
        card.setStrokeWidth(strokeWidthPx);
        card.setCardBackgroundColor(bgColor);
    }
}
