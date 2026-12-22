package com.client.mystore.dialogs;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import com.client.mystore.R;
import com.client.mystore.models.TaxInvoiceLayoutConfig;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.Locale;

/**
 * Live-updating BottomSheet for customizing Tax Invoice visual layout without altering invoice data.
 */
public final class TaxInvoiceLayoutBottomSheet {

    public interface OnLayoutChangedListener {
        void onLayoutChanged(TaxInvoiceLayoutConfig config);
    }

    private TaxInvoiceLayoutBottomSheet() {
    }

    public static void show(Context context, TaxInvoiceLayoutConfig config, OnLayoutChangedListener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View root = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_tax_invoice_layout, null);
        dialog.setContentView(root);

        ChipGroup cgLogoSize = root.findViewById(R.id.cg_logo_size);
        ChipGroup cgLogoAlign = root.findViewById(R.id.cg_logo_align);
        SwitchMaterial swShowStore = root.findViewById(R.id.sw_show_store_header);
        ChipGroup cgStorePos = root.findViewById(R.id.cg_store_pos);
        ChipGroup cgCustArr = root.findViewById(R.id.cg_cust_arr);
        ChipGroup cgFontSize = root.findViewById(R.id.cg_font_size);
        ChipGroup cgSecSpacing = root.findViewById(R.id.cg_sec_spacing);
        ChipGroup cgTableCols = root.findViewById(R.id.cg_table_cols);
        TextView tvMargin = root.findViewById(R.id.tv_layout_margin_label);
        Slider sliderMargin = root.findViewById(R.id.slider_layout_margin);

        final boolean[] syncing = {false};

        Runnable syncUi = () -> {
            syncing[0] = true;
            if (TaxInvoiceLayoutConfig.SIZE_SMALL.equals(config.logoSize)) cgLogoSize.check(R.id.chip_logo_small);
            else if (TaxInvoiceLayoutConfig.SIZE_LARGE.equals(config.logoSize)) cgLogoSize.check(R.id.chip_logo_large);
            else cgLogoSize.check(R.id.chip_logo_medium);

            if (TaxInvoiceLayoutConfig.ALIGN_LEFT.equals(config.logoAlignment)) cgLogoAlign.check(R.id.chip_logo_left);
            else if (TaxInvoiceLayoutConfig.ALIGN_CENTER.equals(config.logoAlignment)) cgLogoAlign.check(R.id.chip_logo_center);
            else cgLogoAlign.check(R.id.chip_logo_right);

            swShowStore.setChecked(config.showStoreInHeader);
            if (TaxInvoiceLayoutConfig.STORE_POS_BELOW.equals(config.storePosition)) cgStorePos.check(R.id.chip_store_below);
            else cgStorePos.check(R.id.chip_store_beside);

            if (TaxInvoiceLayoutConfig.CUST_STACKED.equals(config.customerArrangement)) cgCustArr.check(R.id.chip_cust_stacked);
            else cgCustArr.check(R.id.chip_cust_grid);

            if (TaxInvoiceLayoutConfig.SIZE_SMALL.equals(config.fontSize)) cgFontSize.check(R.id.chip_font_small);
            else if (TaxInvoiceLayoutConfig.SIZE_LARGE.equals(config.fontSize)) cgFontSize.check(R.id.chip_font_large);
            else cgFontSize.check(R.id.chip_font_medium);

            if (TaxInvoiceLayoutConfig.SPACING_COMPACT.equals(config.sectionSpacing)) cgSecSpacing.check(R.id.chip_space_compact);
            else if (TaxInvoiceLayoutConfig.SPACING_RELAXED.equals(config.sectionSpacing)) cgSecSpacing.check(R.id.chip_space_relaxed);
            else cgSecSpacing.check(R.id.chip_space_normal);

            if (TaxInvoiceLayoutConfig.COLS_WIDE_DESC.equals(config.tableColumns)) cgTableCols.check(R.id.chip_cols_wide_desc);
            else if (TaxInvoiceLayoutConfig.COLS_COMPACT_DESC.equals(config.tableColumns)) cgTableCols.check(R.id.chip_cols_compact_desc);
            else cgTableCols.check(R.id.chip_cols_balanced);

            float m = TaxInvoiceLayoutConfig.clampMargin(config.marginMm);
            sliderMargin.setValue(m);
            tvMargin.setText(String.format(Locale.US, "هوامش الصفحة: %.0f مم", m));
            syncing[0] = false;
        };

        Runnable emit = () -> {
            if (syncing[0]) return;
            config.save(context);
            if (listener != null) listener.onLayoutChanged(config);
        };

        syncUi.run();

        cgLogoSize.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            config.logoSize = id == R.id.chip_logo_small ? TaxInvoiceLayoutConfig.SIZE_SMALL
                    : (id == R.id.chip_logo_large ? TaxInvoiceLayoutConfig.SIZE_LARGE : TaxInvoiceLayoutConfig.SIZE_MEDIUM);
            emit.run();
        });
        cgLogoAlign.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            config.logoAlignment = id == R.id.chip_logo_left ? TaxInvoiceLayoutConfig.ALIGN_LEFT
                    : (id == R.id.chip_logo_center ? TaxInvoiceLayoutConfig.ALIGN_CENTER : TaxInvoiceLayoutConfig.ALIGN_RIGHT);
            emit.run();
        });
        swShowStore.setOnCheckedChangeListener((b, checked) -> {
            config.showStoreInHeader = checked;
            emit.run();
        });
        cgStorePos.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            config.storePosition = ids.get(0) == R.id.chip_store_below
                    ? TaxInvoiceLayoutConfig.STORE_POS_BELOW : TaxInvoiceLayoutConfig.STORE_POS_BESIDE;
            emit.run();
        });
        cgCustArr.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            config.customerArrangement = ids.get(0) == R.id.chip_cust_stacked
                    ? TaxInvoiceLayoutConfig.CUST_STACKED : TaxInvoiceLayoutConfig.CUST_GRID;
            emit.run();
        });
        cgFontSize.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            config.fontSize = id == R.id.chip_font_small ? TaxInvoiceLayoutConfig.SIZE_SMALL
                    : (id == R.id.chip_font_large ? TaxInvoiceLayoutConfig.SIZE_LARGE : TaxInvoiceLayoutConfig.SIZE_MEDIUM);
            emit.run();
        });
        cgSecSpacing.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            config.sectionSpacing = id == R.id.chip_space_compact ? TaxInvoiceLayoutConfig.SPACING_COMPACT
                    : (id == R.id.chip_space_relaxed ? TaxInvoiceLayoutConfig.SPACING_RELAXED : TaxInvoiceLayoutConfig.SPACING_NORMAL);
            emit.run();
        });
        cgTableCols.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            config.tableColumns = id == R.id.chip_cols_wide_desc ? TaxInvoiceLayoutConfig.COLS_WIDE_DESC
                    : (id == R.id.chip_cols_compact_desc ? TaxInvoiceLayoutConfig.COLS_COMPACT_DESC : TaxInvoiceLayoutConfig.COLS_BALANCED);
            emit.run();
        });
        sliderMargin.addOnChangeListener((slider, value, fromUser) -> {
            config.marginMm = TaxInvoiceLayoutConfig.clampMargin(value);
            tvMargin.setText(String.format(Locale.US, "هوامش الصفحة: %.0f مم", config.marginMm));
            if (fromUser) emit.run();
        });

        root.findViewById(R.id.btn_layout_reset).setOnClickListener(v -> {
            config.resetToDefaults();
            syncUi.run();
            emit.run();
        });
        root.findViewById(R.id.btn_layout_done).setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }
}
