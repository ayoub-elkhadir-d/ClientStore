package com.client.mystore.dialogs;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.R;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

/**
 * Compact BottomSheet for sorting Sales Invoices across 6 criteria.
 */
public class SalesInvoicesSortBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "SalesInvoicesSortBottomSheet";

    public static final int SORT_NEWEST = 0;
    public static final int SORT_OLDEST = 1;
    public static final int SORT_AMOUNT_DESC = 2;
    public static final int SORT_AMOUNT_ASC = 3;
    public static final int SORT_PAID_FIRST = 4;
    public static final int SORT_UNPAID_FIRST = 5;

    public interface OnSortSelectedListener {
        void onSortSelected(int sortMode);
    }

    private int currentSortMode = SORT_NEWEST;
    private OnSortSelectedListener listener;
    private boolean initializing = true;

    public static SalesInvoicesSortBottomSheet newInstance(int currentSortMode,
                                                           OnSortSelectedListener listener) {
        SalesInvoicesSortBottomSheet sheet = new SalesInvoicesSortBottomSheet();
        sheet.currentSortMode = currentSortMode;
        sheet.listener = listener;
        return sheet;
    }

    public static String getSortLabel(android.content.Context context, int sortMode) {
        switch (sortMode) {
            case SORT_OLDEST:
                return context.getString(R.string.sort_oldest);
            case SORT_AMOUNT_DESC:
                return context.getString(R.string.sort_highest_price);
            case SORT_AMOUNT_ASC:
                return context.getString(R.string.sort_lowest_price);
            case SORT_PAID_FIRST:
                return context.getString(R.string.sort_paid_first);
            case SORT_UNPAID_FIRST:
                return context.getString(R.string.sort_unpaid_first);
            case SORT_NEWEST:
            default:
                return context.getString(R.string.sort_newest);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_sales_invoices_sort, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        RadioGroup rg = view.findViewById(R.id.rg_si_sort_options);
        initializing = true;
        if (currentSortMode == SORT_OLDEST) {
            rg.check(R.id.rb_si_sort_oldest);
        } else if (currentSortMode == SORT_AMOUNT_DESC) {
            rg.check(R.id.rb_si_sort_amount_desc);
        } else if (currentSortMode == SORT_AMOUNT_ASC) {
            rg.check(R.id.rb_si_sort_amount_asc);
        } else if (currentSortMode == SORT_PAID_FIRST) {
            rg.check(R.id.rb_si_sort_paid_first);
        } else if (currentSortMode == SORT_UNPAID_FIRST) {
            rg.check(R.id.rb_si_sort_unpaid_first);
        } else {
            rg.check(R.id.rb_si_sort_newest);
        }
        initializing = false;

        rg.setOnCheckedChangeListener((group, checkedId) -> {
            if (initializing) return;
            int selected = SORT_NEWEST;
            if (checkedId == R.id.rb_si_sort_oldest) {
                selected = SORT_OLDEST;
            } else if (checkedId == R.id.rb_si_sort_amount_desc) {
                selected = SORT_AMOUNT_DESC;
            } else if (checkedId == R.id.rb_si_sort_amount_asc) {
                selected = SORT_AMOUNT_ASC;
            } else if (checkedId == R.id.rb_si_sort_paid_first) {
                selected = SORT_PAID_FIRST;
            } else if (checkedId == R.id.rb_si_sort_unpaid_first) {
                selected = SORT_UNPAID_FIRST;
            }
            if (listener != null) {
                listener.onSortSelected(selected);
            }
            dismiss();
        });
    }
}
