package com.client.mystore.dialogs;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.R;
import com.client.mystore.models.PaperConfig;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.ChipGroup;

import java.util.Locale;

/**
 * Paper Size & Print Configuration BottomSheet supporting A4, A5, A6,
 * Thermal 80mm/58mm, and validated Custom dimensions + orientation & margins.
 */
public class PaperConfigBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "PaperConfigBottomSheet";

    public interface OnPaperConfiguredListener {
        void onPaperConfigured(PaperConfig config);
    }

    private PaperConfig workingConfig;
    private OnPaperConfiguredListener listener;
    private boolean syncing = false;

    public static PaperConfigBottomSheet newInstance(PaperConfig current,
                                                     OnPaperConfiguredListener listener) {
        PaperConfigBottomSheet sheet = new PaperConfigBottomSheet();
        sheet.workingConfig = new PaperConfig(
                current.getPreset(),
                current.getWidthMm(),
                current.getHeightMm(),
                current.isLandscape(),
                current.isRollPaper(),
                current.getMarginMm()
        );
        sheet.listener = listener;
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_paper_config, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        com.client.mystore.utils.FormInputDecorator.applyToRoot(view);

        TextView tvPreview = view.findViewById(R.id.tv_paper_preview_dims);
        TextView tvError = view.findViewById(R.id.tv_paper_error);
        ChipGroup cgPreset = view.findViewById(R.id.cg_paper_preset);
        View layoutCustom = view.findViewById(R.id.layout_custom_paper_dims);
        View tilCustomHeight = view.findViewById(R.id.til_custom_height);
        EditText etWidth = view.findViewById(R.id.et_custom_width_mm);
        EditText etHeight = view.findViewById(R.id.et_custom_height_mm);
        CheckBox cbRoll = view.findViewById(R.id.cb_custom_roll_paper);
        View layoutOrient = view.findViewById(R.id.layout_paper_orientation);
        ChipGroup cgOrient = view.findViewById(R.id.cg_paper_orientation);
        EditText etMargin = view.findViewById(R.id.et_paper_margin_mm);

        syncUiFromConfig(cgPreset, layoutCustom, tilCustomHeight, etWidth, etHeight, cbRoll,
                layoutOrient, cgOrient, etMargin, tvPreview);

        cgPreset.setOnCheckedStateChangeListener((g, ids) -> {
            if (syncing || ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_paper_a5) {
                workingConfig = PaperConfig.forPreset(PaperConfig.PRESET_A5);
            } else if (id == R.id.chip_paper_a6) {
                workingConfig = PaperConfig.forPreset(PaperConfig.PRESET_A6);
            } else if (id == R.id.chip_paper_thermal_80) {
                workingConfig = PaperConfig.forPreset(PaperConfig.PRESET_THERMAL_80);
            } else if (id == R.id.chip_paper_thermal_58) {
                workingConfig = PaperConfig.forPreset(PaperConfig.PRESET_THERMAL_58);
            } else if (id == R.id.chip_paper_custom) {
                workingConfig.setPreset(PaperConfig.PRESET_CUSTOM);
                if (workingConfig.getHeightMm() <= 0) workingConfig.setHeightMm(297f);
            } else {
                workingConfig = PaperConfig.forPreset(PaperConfig.PRESET_A4);
            }
            tvError.setVisibility(View.GONE);
            syncUiFromConfig(cgPreset, layoutCustom, tilCustomHeight, etWidth, etHeight, cbRoll,
                    layoutOrient, cgOrient, etMargin, tvPreview);
        });

        cgOrient.setOnCheckedStateChangeListener((g, ids) -> {
            if (syncing || ids.isEmpty()) return;
            workingConfig.setLandscape(ids.get(0) == R.id.chip_orient_landscape);
            updatePreviewLabel(tvPreview);
        });

        cbRoll.setOnCheckedChangeListener((btn, checked) -> {
            if (syncing) return;
            workingConfig.setRollPaper(checked);
            if (checked) workingConfig.setLandscape(false);
            tilCustomHeight.setVisibility(checked ? View.GONE : View.VISIBLE);
            layoutOrient.setVisibility(checked ? View.GONE : View.VISIBLE);
            updatePreviewLabel(tvPreview);
        });

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (syncing) return;
                tvError.setVisibility(View.GONE);
                if (PaperConfig.PRESET_CUSTOM.equals(workingConfig.getPreset())) {
                    workingConfig.setWidthMm(parseFloatOrZero(etWidth.getText().toString()));
                    workingConfig.setHeightMm(parseFloatOrZero(etHeight.getText().toString()));
                }
                workingConfig.setMarginMm(parseFloatOrZero(etMargin.getText().toString()));
                updatePreviewLabel(tvPreview);
            }
        };
        etWidth.addTextChangedListener(watcher);
        etHeight.addTextChangedListener(watcher);
        etMargin.addTextChangedListener(watcher);

        view.findViewById(R.id.btn_paper_apply).setOnClickListener(v -> {
            if (PaperConfig.PRESET_CUSTOM.equals(workingConfig.getPreset())) {
                workingConfig.setWidthMm(parseFloatOrZero(etWidth.getText().toString()));
                workingConfig.setHeightMm(parseFloatOrZero(etHeight.getText().toString()));
            }
            workingConfig.setMarginMm(parseFloatOrZero(etMargin.getText().toString()));

            String err = PaperConfig.validate(
                    workingConfig.getWidthMm(),
                    workingConfig.getHeightMm(),
                    workingConfig.isRollPaper(),
                    workingConfig.getMarginMm()
            );
            if (err != null) {
                tvError.setText(err);
                tvError.setVisibility(View.VISIBLE);
                return;
            }
            workingConfig.save(requireContext());
            if (listener != null) {
                listener.onPaperConfigured(workingConfig);
            }
            dismiss();
        });
    }

    private void syncUiFromConfig(ChipGroup cgPreset, View layoutCustom, View tilCustomHeight,
                                  EditText etWidth, EditText etHeight, CheckBox cbRoll,
                                  View layoutOrient, ChipGroup cgOrient, EditText etMargin,
                                  TextView tvPreview) {
        syncing = true;
        String p = workingConfig.getPreset();
        if (PaperConfig.PRESET_A5.equals(p)) {
            cgPreset.check(R.id.chip_paper_a5);
        } else if (PaperConfig.PRESET_A6.equals(p)) {
            cgPreset.check(R.id.chip_paper_a6);
        } else if (PaperConfig.PRESET_THERMAL_80.equals(p)) {
            cgPreset.check(R.id.chip_paper_thermal_80);
        } else if (PaperConfig.PRESET_THERMAL_58.equals(p)) {
            cgPreset.check(R.id.chip_paper_thermal_58);
        } else if (PaperConfig.PRESET_CUSTOM.equals(p)) {
            cgPreset.check(R.id.chip_paper_custom);
        } else {
            cgPreset.check(R.id.chip_paper_a4);
        }

        boolean isCustom = PaperConfig.PRESET_CUSTOM.equals(p);
        layoutCustom.setVisibility(isCustom ? View.VISIBLE : View.GONE);
        etWidth.setText(String.format(Locale.US, "%.0f", workingConfig.getWidthMm()));
        etHeight.setText(String.format(Locale.US, "%.0f",
                workingConfig.getHeightMm() > 0 ? workingConfig.getHeightMm() : 297f));
        cbRoll.setChecked(workingConfig.isRollPaper());
        tilCustomHeight.setVisibility(workingConfig.isRollPaper() ? View.GONE : View.VISIBLE);

        boolean showOrient = !workingConfig.isThermal() && !workingConfig.isRollPaper();
        layoutOrient.setVisibility(showOrient ? View.VISIBLE : View.GONE);
        cgOrient.check(workingConfig.isLandscape() ? R.id.chip_orient_landscape : R.id.chip_orient_portrait);

        etMargin.setText(String.format(Locale.US, "%.1f", workingConfig.getMarginMm()));
        updatePreviewLabel(tvPreview);
        syncing = false;
    }

    private void updatePreviewLabel(TextView tvPreview) {
        if (workingConfig.isRollPaper()) {
            tvPreview.setText(String.format(Locale.US, "المقاس: %s (%d نقطة عرض • طول تلقائي)",
                    workingConfig.getDisplayLabel(), workingConfig.getPageWidthPt()));
        } else {
            tvPreview.setText(String.format(Locale.US, "المقاس: %s (%d × %d نقطة)",
                    workingConfig.getDisplayLabel(),
                    workingConfig.getPageWidthPt(), workingConfig.getPageHeightPt()));
        }
    }

    private float parseFloatOrZero(String s) {
        if (s == null || s.trim().isEmpty()) return 0f;
        try {
            return Float.parseFloat(s.trim());
        } catch (NumberFormatException e) {
            return 0f;
        }
    }
}
