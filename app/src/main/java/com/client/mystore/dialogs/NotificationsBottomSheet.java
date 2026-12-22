package com.client.mystore.dialogs;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.client.mystore.ProductDetailsActivity;
import com.client.mystore.R;
import com.client.mystore.database.DashboardDao;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.fragments.MainShellHost;
import com.client.mystore.models.CreditRecord;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.List;
import java.util.Locale;

/**
 * Unified Notifications Center combining overdue/due-today Credit alerts
 * and low-stock/out-of-stock product alerts.
 */
public class NotificationsBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "NotificationsBottomSheet";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_notifications, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        LinearLayout container = view.findViewById(R.id.ll_notifications_container);
        TextView tvEmpty = view.findViewById(R.id.tv_notifications_empty);

        DatabaseHelper dbHelper = DatabaseHelper.getInstance(requireContext());
        DashboardDao dashboardDao = new DashboardDao(dbHelper);

        List<DashboardDao.LowStockItem> stockAlerts = dashboardDao.getLowStockProducts(20);
        List<CreditRecord> creditAlerts = dbHelper.getPendingDueReminders();

        if (stockAlerts.isEmpty() && creditAlerts.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            container.setVisibility(View.GONE);
            return;
        }

        tvEmpty.setVisibility(View.GONE);
        container.setVisibility(View.VISIBLE);

        if (!stockAlerts.isEmpty()) {
            addSectionHeader(container, getString(R.string.notifications_stock_section, stockAlerts.size()));
            for (DashboardDao.LowStockItem item : stockAlerts) {
                String subtitle = item.stockQty <= 0
                        ? getString(R.string.notifications_stock_out)
                        : getString(R.string.notifications_stock_low, item.stockQty, item.minAlert);
                addAlertRow(container, item.name, subtitle, R.color.stitch_error, v -> {
                    Intent intent = new Intent(requireContext(), ProductDetailsActivity.class);
                    intent.putExtra(ProductDetailsActivity.EXTRA_PRODUCT_ID, item.productId);
                    startActivity(intent);
                    dismiss();
                });
            }
        }

        if (!creditAlerts.isEmpty()) {
            addSectionHeader(container, getString(R.string.notifications_credit_section, creditAlerts.size()));
            for (CreditRecord rec : creditAlerts) {
                String title = rec.getPersonName().isEmpty() ? rec.getTitle() : rec.getPersonName();
                String subtitle = String.format(Locale.US, "%.2f %s • %s",
                        rec.getAmount(), rec.getCurrency(), rec.getDueDate());
                addAlertRow(container, title, subtitle, R.color.stitch_primary, v -> {
                    if (getActivity() instanceof MainShellHost) {
                        ((MainShellHost) getActivity()).navigateToSection(R.id.nav_credit);
                    }
                    dismiss();
                });
            }
        }
    }

    private void addSectionHeader(LinearLayout parent, String title) {
        TextView tv = new TextView(requireContext());
        tv.setText(title);
        tv.setTextAppearance(R.style.TextAppearance_Stitch_TitleMd);
        tv.setPadding(0, dp(10), 0, dp(4));
        parent.addView(tv);
    }

    private void addAlertRow(LinearLayout parent, String title, String subtitle, int accentColorRes,
                             View.OnClickListener clickListener) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));
        row.setClickable(true);
        row.setFocusable(true);
        android.graphics.drawable.GradientDrawable cardBg = new android.graphics.drawable.GradientDrawable();
        cardBg.setCornerRadius(dp(12));
        cardBg.setColor(requireContext().getColor(R.color.stitch_surface_container_lowest));
        cardBg.setStroke(dp(1), requireContext().getColor(R.color.stitch_outline_variant));
        row.setBackground(cardBg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);

        TextView tvTitle = new TextView(requireContext());
        tvTitle.setText(title);
        tvTitle.setTextSize(14);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(requireContext().getColor(R.color.stitch_on_surface));
        row.addView(tvTitle);

        TextView tvSub = new TextView(requireContext());
        tvSub.setText(subtitle);
        tvSub.setTextSize(12);
        tvSub.setTextColor(requireContext().getColor(accentColorRes));
        row.addView(tvSub);

        row.setOnClickListener(clickListener);
        parent.addView(row);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
