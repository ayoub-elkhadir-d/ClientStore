package com.client.mystore.dialogs;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.R;
import com.client.mystore.models.SalesInvoice;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Compact BottomSheet for filtering Sales Invoices by payment status and creation date/range.
 */
public class SalesInvoicesFilterBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "SalesInvoicesFilterBottomSheet";

    public static final int DATE_ALL = 0;
    public static final int DATE_SPECIFIC = 1;
    public static final int DATE_RANGE = 2;

    public interface OnFilterAppliedListener {
        void onFilterApplied(String statusFilter, int dateMode,
                             long specificDateMillis, long rangeStartMillis, long rangeEndMillis);
    }

    private String pendingStatus = "ALL";
    private int pendingDateMode = DATE_ALL;
    private long pendingSpecificDateMillis = 0L;
    private long pendingRangeStartMillis = 0L;
    private long pendingRangeEndMillis = 0L;
    private OnFilterAppliedListener listener;

    private final SimpleDateFormat displayDateFormat =
            new SimpleDateFormat("dd/MM/yyyy", Locale.US);

    public static SalesInvoicesFilterBottomSheet newInstance(String statusFilter, int dateMode,
                                                             long specificDateMillis,
                                                             long rangeStartMillis,
                                                             long rangeEndMillis,
                                                             OnFilterAppliedListener listener) {
        SalesInvoicesFilterBottomSheet sheet = new SalesInvoicesFilterBottomSheet();
        sheet.pendingStatus = statusFilter != null ? statusFilter : "ALL";
        sheet.pendingDateMode = dateMode;
        sheet.pendingSpecificDateMillis = specificDateMillis;
        sheet.pendingRangeStartMillis = rangeStartMillis;
        sheet.pendingRangeEndMillis = rangeEndMillis;
        sheet.listener = listener;
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_sales_invoices_filter, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ChipGroup cgStatus = view.findViewById(R.id.cg_si_filter_status);
        ChipGroup cgDateMode = view.findViewById(R.id.cg_si_filter_date_mode);
        MaterialButton btnSpecificDate = view.findViewById(R.id.btn_si_pick_specific_date);
        LinearLayout layoutDateRange = view.findViewById(R.id.layout_si_date_range_pickers);
        MaterialButton btnStartDate = view.findViewById(R.id.btn_si_pick_start_date);
        MaterialButton btnEndDate = view.findViewById(R.id.btn_si_pick_end_date);

        syncStatusChip(cgStatus);
        syncDateModeChip(cgDateMode);
        updateDateButtons(btnSpecificDate, layoutDateRange, btnStartDate, btnEndDate);

        cgStatus.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_si_status_paid) {
                pendingStatus = SalesInvoice.STATUS_PAID;
            } else if (id == R.id.chip_si_status_unpaid) {
                pendingStatus = SalesInvoice.STATUS_UNPAID;
            } else if (id == R.id.chip_si_status_partial) {
                pendingStatus = SalesInvoice.STATUS_PARTIAL;
            } else {
                pendingStatus = "ALL";
            }
        });

        cgDateMode.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_si_date_specific) {
                pendingDateMode = DATE_SPECIFIC;
                if (pendingSpecificDateMillis <= 0L) {
                    pendingSpecificDateMillis = normalizeStartOfDay(System.currentTimeMillis());
                }
            } else if (id == R.id.chip_si_date_range) {
                pendingDateMode = DATE_RANGE;
                long today = normalizeStartOfDay(System.currentTimeMillis());
                if (pendingRangeStartMillis <= 0L) pendingRangeStartMillis = today;
                if (pendingRangeEndMillis <= 0L) pendingRangeEndMillis = normalizeEndOfDay(today);
            } else {
                pendingDateMode = DATE_ALL;
            }
            updateDateButtons(btnSpecificDate, layoutDateRange, btnStartDate, btnEndDate);
        });

        btnSpecificDate.setOnClickListener(v -> showDatePicker(
                pendingSpecificDateMillis > 0L ? pendingSpecificDateMillis : System.currentTimeMillis(),
                picked -> {
                    pendingSpecificDateMillis = normalizeStartOfDay(picked);
                    updateDateButtons(btnSpecificDate, layoutDateRange, btnStartDate, btnEndDate);
                }));

        btnStartDate.setOnClickListener(v -> showDatePicker(
                pendingRangeStartMillis > 0L ? pendingRangeStartMillis : System.currentTimeMillis(),
                picked -> {
                    pendingRangeStartMillis = normalizeStartOfDay(picked);
                    if (pendingRangeEndMillis > 0L && pendingRangeStartMillis > pendingRangeEndMillis) {
                        pendingRangeEndMillis = normalizeEndOfDay(picked);
                    }
                    updateDateButtons(btnSpecificDate, layoutDateRange, btnStartDate, btnEndDate);
                }));

        btnEndDate.setOnClickListener(v -> showDatePicker(
                pendingRangeEndMillis > 0L ? pendingRangeEndMillis : System.currentTimeMillis(),
                picked -> {
                    pendingRangeEndMillis = normalizeEndOfDay(picked);
                    if (pendingRangeStartMillis > 0L && pendingRangeEndMillis < pendingRangeStartMillis) {
                        pendingRangeStartMillis = normalizeStartOfDay(picked);
                    }
                    updateDateButtons(btnSpecificDate, layoutDateRange, btnStartDate, btnEndDate);
                }));

        view.findViewById(R.id.btn_si_filter_reset).setOnClickListener(v -> {
            pendingStatus = "ALL";
            pendingDateMode = DATE_ALL;
            pendingSpecificDateMillis = 0L;
            pendingRangeStartMillis = 0L;
            pendingRangeEndMillis = 0L;
            if (listener != null) {
                listener.onFilterApplied(pendingStatus, pendingDateMode, 0L, 0L, 0L);
            }
            dismiss();
        });

        view.findViewById(R.id.btn_si_filter_apply).setOnClickListener(v -> {
            if (listener != null) {
                listener.onFilterApplied(
                        pendingStatus,
                        pendingDateMode,
                        pendingSpecificDateMillis,
                        pendingRangeStartMillis,
                        pendingRangeEndMillis
                );
            }
            dismiss();
        });
    }

    private void syncStatusChip(ChipGroup cgStatus) {
        if (SalesInvoice.STATUS_PAID.equals(pendingStatus)) {
            cgStatus.check(R.id.chip_si_status_paid);
        } else if (SalesInvoice.STATUS_UNPAID.equals(pendingStatus)) {
            cgStatus.check(R.id.chip_si_status_unpaid);
        } else if (SalesInvoice.STATUS_PARTIAL.equals(pendingStatus)) {
            cgStatus.check(R.id.chip_si_status_partial);
        } else {
            cgStatus.check(R.id.chip_si_status_all);
        }
    }

    private void syncDateModeChip(ChipGroup cgDateMode) {
        if (pendingDateMode == DATE_SPECIFIC) {
            cgDateMode.check(R.id.chip_si_date_specific);
        } else if (pendingDateMode == DATE_RANGE) {
            cgDateMode.check(R.id.chip_si_date_range);
        } else {
            cgDateMode.check(R.id.chip_si_date_all);
        }
    }

    private void updateDateButtons(MaterialButton btnSpecificDate,
                                   LinearLayout layoutDateRange,
                                   MaterialButton btnStartDate,
                                   MaterialButton btnEndDate) {
        btnSpecificDate.setVisibility(pendingDateMode == DATE_SPECIFIC ? View.VISIBLE : View.GONE);
        layoutDateRange.setVisibility(pendingDateMode == DATE_RANGE ? View.VISIBLE : View.GONE);

        if (pendingSpecificDateMillis > 0L) {
            btnSpecificDate.setText(getString(R.string.filter_date_selected_format,
                    displayDateFormat.format(new Date(pendingSpecificDateMillis))));
        } else {
            btnSpecificDate.setText(R.string.filter_pick_date);
        }

        if (pendingRangeStartMillis > 0L) {
            btnStartDate.setText(getString(R.string.filter_date_from_format,
                    displayDateFormat.format(new Date(pendingRangeStartMillis))));
        } else {
            btnStartDate.setText(R.string.filter_from_date);
        }

        if (pendingRangeEndMillis > 0L) {
            btnEndDate.setText(getString(R.string.filter_date_to_format,
                    displayDateFormat.format(new Date(pendingRangeEndMillis))));
        } else {
            btnEndDate.setText(R.string.filter_to_date);
        }
    }

    private interface OnDatePicked {
        void onPicked(long millis);
    }

    private void showDatePicker(long initialMillis, OnDatePicked callback) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(initialMillis);
        new DatePickerDialog(
                requireContext(),
                (dp, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth, 0, 0, 0);
                    picked.set(Calendar.MILLISECOND, 0);
                    callback.onPicked(picked.getTimeInMillis());
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private long normalizeStartOfDay(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    private long normalizeEndOfDay(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 999);
        return cal.getTimeInMillis();
    }
}
