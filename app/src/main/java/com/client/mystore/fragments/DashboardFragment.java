package com.client.mystore.fragments;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.client.mystore.AddProductActivity;
import com.client.mystore.CreateSalesInvoiceActivity;
import com.client.mystore.InvoiceSettingsActivity;
import com.client.mystore.ProductDetailsActivity;
import com.client.mystore.R;
import com.client.mystore.SalesInvoiceDetailsActivity;
import com.client.mystore.database.DashboardDao;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.SalesInvoiceDao;
import com.client.mystore.database.SupplierDao;
import com.client.mystore.models.SalesInvoice;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.views.SalesProfitSplineChartView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.tabs.TabLayout;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Executive Analytics Dashboard (Stitch S-01).
 */
public class DashboardFragment extends Fragment implements MainSectionFragment {

    private DashboardDao dashboardDao;
    private SalesInvoiceDao salesInvoiceDao;
    private SupplierDao supplierDao;
    private DatabaseHelper dbHelper;
    private StoreProfileManager storeProfile;
    private MainShellHost host;

    private ImageView ivAvatar;
    private TextView tvStoreName, tvOwnerName, tvBellBadge;
    private TextView tvKpiSales, tvKpiProfit, tvKpiInvoices, tvKpiCollection;
    private TextView tvInventoryValue, tvSupplierObligations, tvYearComparison, tvStagnantEmpty;
    private TextView tvProductTypes, tvStockUnits, tvPotentialProfit, tvCustomerDebt;
    private TextView tvLowOutBadge, tvPartnersCount, tvUnknownCostNote;
    private LinearLayout llCategoryDistribution;
    private final java.util.concurrent.ExecutorService analyticsExecutor =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private View cardCustomPanel;
    private MaterialButton btnCustomFrom, btnCustomTo;
    private SalesProfitSplineChartView chartView;
    private TextView tvChartPeriodLabel;
    private LinearLayout llChartLegend;
    private com.client.mystore.models.ChartSettingsConfig chartConfig;
    private LinearLayout llTopProducts, llStockAlerts, llRecentInvoices;
    private ChipGroup cgStagnant;

    private long periodStartMillis;
    private long periodEndMillis;
    private long customStartMillis;
    private long customEndMillis;
    private int currentChartTimeframe = DashboardDao.TIMEFRAME_DAILY;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        host = (getActivity() instanceof MainShellHost) ? (MainShellHost) getActivity() : null;
        dbHelper = DatabaseHelper.getInstance(requireContext());
        dashboardDao = new DashboardDao(dbHelper);
        salesInvoiceDao = new SalesInvoiceDao(dbHelper);
        supplierDao = new SupplierDao(dbHelper);
        storeProfile = StoreProfileManager.getInstance(requireContext());

        bindViews(view);
        initDefaultDates();
        setupPeriodChips(view);
        setupChartTabs(view);
        refreshAll();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshAll();
    }

    @Override
    public void onSearchQueryChanged(String query) {
    }

    @Override
    public void onFabClicked() {
        startActivity(new Intent(requireContext(), CreateSalesInvoiceActivity.class));
    }

    @Override
    public void onQuickAddCategoryClicked() {
    }

    @Override
    public boolean handleBackPressed() {
        return false;
    }

    @Override
    public void onExternalDataRefresh() {
        refreshAll();
    }

    private void bindViews(View v) {
        cardCustomPanel = v.findViewById(R.id.card_custom_date_panel);
        btnCustomFrom = v.findViewById(R.id.btn_custom_from);
        btnCustomTo = v.findViewById(R.id.btn_custom_to);
        tvYearComparison = v.findViewById(R.id.tv_year_comparison);

        tvKpiSales = v.findViewById(R.id.tv_kpi_sales);
        tvKpiProfit = v.findViewById(R.id.tv_kpi_profit);
        tvKpiInvoices = v.findViewById(R.id.tv_kpi_invoices);
        tvKpiCollection = v.findViewById(R.id.tv_kpi_collection);

        chartView = v.findViewById(R.id.chart_sales_profit);
        tvChartPeriodLabel = v.findViewById(R.id.tv_chart_period_label);
        llChartLegend = v.findViewById(R.id.ll_chart_legend);
        chartConfig = com.client.mystore.models.ChartSettingsConfig.load(requireContext());
        View btnChartSettings = v.findViewById(R.id.btn_chart_settings);
        if (btnChartSettings != null) {
            btnChartSettings.setOnClickListener(clicked ->
                    com.client.mystore.dialogs.ChartSettingsBottomSheet.show(
                            requireContext(), chartConfig, updated -> {
                                chartConfig = updated;
                                refreshChartSection();
                            }));
        }
        llTopProducts = v.findViewById(R.id.ll_top_products);
        llStockAlerts = v.findViewById(R.id.ll_stock_alerts);
        llRecentInvoices = v.findViewById(R.id.ll_recent_invoices);

        tvInventoryValue = v.findViewById(R.id.tv_inventory_value);
        tvSupplierObligations = v.findViewById(R.id.tv_supplier_obligations);
        tvProductTypes = v.findViewById(R.id.tv_dash_product_types);
        tvStockUnits = v.findViewById(R.id.tv_dash_stock_units);
        tvPotentialProfit = v.findViewById(R.id.tv_dash_potential_profit);
        tvCustomerDebt = v.findViewById(R.id.tv_dash_customer_debt);
        tvLowOutBadge = v.findViewById(R.id.tv_dash_low_out_badge);
        tvPartnersCount = v.findViewById(R.id.tv_dash_partners_count);
        tvUnknownCostNote = v.findViewById(R.id.tv_dash_unknown_cost_note);
        llCategoryDistribution = v.findViewById(R.id.ll_category_distribution);
        cgStagnant = v.findViewById(R.id.cg_stagnant_products);
        tvStagnantEmpty = v.findViewById(R.id.tv_stagnant_empty);

        v.findViewById(R.id.btn_dash_manage_inventory).setOnClickListener(clicked -> {
            if (host != null) host.navigateToSection(R.id.nav_products);
        });
        v.findViewById(R.id.btn_dash_all_invoices).setOnClickListener(clicked -> {
            if (host != null) host.navigateToSection(R.id.nav_sales);
        });
    }

    private void initDefaultDates() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        periodStartMillis = DashboardDao.startOfDay(cal);
        periodEndMillis = DashboardDao.endOfDay(Calendar.getInstance());
        customStartMillis = periodStartMillis;
        customEndMillis = periodEndMillis;
        updateCustomDateButtons();
    }

    private void setupPeriodChips(View v) {
        if (host != null) {
            java.util.List<com.client.mystore.adapters.HeaderQuickChipAdapter.ChipItem> chips = new java.util.ArrayList<>();
            chips.add(new com.client.mystore.adapters.HeaderQuickChipAdapter.ChipItem(0, getString(R.string.dash_period_today)));
            chips.add(new com.client.mystore.adapters.HeaderQuickChipAdapter.ChipItem(1, getString(R.string.dash_period_yesterday)));
            chips.add(new com.client.mystore.adapters.HeaderQuickChipAdapter.ChipItem(2, getString(R.string.dash_period_7d)));
            chips.add(new com.client.mystore.adapters.HeaderQuickChipAdapter.ChipItem(3, getString(R.string.dash_period_month)));
            chips.add(new com.client.mystore.adapters.HeaderQuickChipAdapter.ChipItem(4, getString(R.string.dash_period_last_month)));
            chips.add(new com.client.mystore.adapters.HeaderQuickChipAdapter.ChipItem(5, getString(R.string.dash_period_year)));
            chips.add(new com.client.mystore.adapters.HeaderQuickChipAdapter.ChipItem(6, getString(R.string.dash_period_custom)));
            host.setHeaderQuickChips(chips, 3, chipId -> {
                Calendar now = Calendar.getInstance();
                if (chipId == 0) {
                    cardCustomPanel.setVisibility(View.GONE);
                    periodStartMillis = DashboardDao.startOfDay(now);
                    periodEndMillis = DashboardDao.endOfDay(now);
                } else if (chipId == 1) {
                    cardCustomPanel.setVisibility(View.GONE);
                    Calendar y = (Calendar) now.clone();
                    y.add(Calendar.DAY_OF_YEAR, -1);
                    periodStartMillis = DashboardDao.startOfDay(y);
                    periodEndMillis = DashboardDao.endOfDay(y);
                } else if (chipId == 2) {
                    cardCustomPanel.setVisibility(View.GONE);
                    Calendar s = (Calendar) now.clone();
                    s.add(Calendar.DAY_OF_YEAR, -6);
                    periodStartMillis = DashboardDao.startOfDay(s);
                    periodEndMillis = DashboardDao.endOfDay(now);
                } else if (chipId == 3) {
                    cardCustomPanel.setVisibility(View.GONE);
                    Calendar s = (Calendar) now.clone();
                    s.set(Calendar.DAY_OF_MONTH, 1);
                    periodStartMillis = DashboardDao.startOfDay(s);
                    periodEndMillis = DashboardDao.endOfDay(now);
                } else if (chipId == 4) {
                    cardCustomPanel.setVisibility(View.GONE);
                    Calendar s = (Calendar) now.clone();
                    s.add(Calendar.MONTH, -1);
                    s.set(Calendar.DAY_OF_MONTH, 1);
                    periodStartMillis = DashboardDao.startOfDay(s);
                    s.set(Calendar.DAY_OF_MONTH, s.getActualMaximum(Calendar.DAY_OF_MONTH));
                    periodEndMillis = DashboardDao.endOfDay(s);
                } else if (chipId == 5) {
                    cardCustomPanel.setVisibility(View.GONE);
                    Calendar s = (Calendar) now.clone();
                    s.set(Calendar.MONTH, Calendar.JANUARY);
                    s.set(Calendar.DAY_OF_MONTH, 1);
                    periodStartMillis = DashboardDao.startOfDay(s);
                    periodEndMillis = DashboardDao.endOfDay(now);
                } else {
                    cardCustomPanel.setVisibility(View.VISIBLE);
                    periodStartMillis = customStartMillis;
                    periodEndMillis = customEndMillis;
                }
                refreshPeriodBoundData();
            });
        }

        btnCustomFrom.setOnClickListener(clicked -> pickDate(true));
        btnCustomTo.setOnClickListener(clicked -> pickDate(false));
        v.findViewById(R.id.btn_custom_apply).setOnClickListener(clicked -> {
            periodStartMillis = customStartMillis;
            periodEndMillis = customEndMillis;
            refreshPeriodBoundData();
        });
    }

    private void pickDate(boolean isStart) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(isStart ? customStartMillis : customEndMillis);
        new DatePickerDialog(requireContext(), (picker, year, month, day) -> {
            Calendar chosen = Calendar.getInstance();
            chosen.set(year, month, day);
            if (isStart) {
                customStartMillis = DashboardDao.startOfDay(chosen);
                if (customStartMillis > customEndMillis) customEndMillis = DashboardDao.endOfDay(chosen);
            } else {
                customEndMillis = DashboardDao.endOfDay(chosen);
                if (customEndMillis < customStartMillis) customStartMillis = DashboardDao.startOfDay(chosen);
            }
            updateCustomDateButtons();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateCustomDateButtons() {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        btnCustomFrom.setText(fmt.format(new Date(customStartMillis)));
        btnCustomTo.setText(fmt.format(new Date(customEndMillis)));
    }

    private void setupChartTabs(View v) {
        // Chart period, type, and metrics are controlled via ChartSettingsBottomSheet
    }

    private void refreshAll() {
        if (!isAdded()) return;
        refreshHeader();
        refreshPeriodBoundData();
        refreshChartSection();
        refreshStockAlerts();
        refreshInventoryAndSuppliers();
        refreshRecentInvoices();
        refreshStagnantProducts();
    }

    private void refreshChartSection() {
        if (!isAdded() || chartView == null) return;
        if (chartConfig == null) {
            chartConfig = com.client.mystore.models.ChartSettingsConfig.load(requireContext());
        }
        String currency = com.client.mystore.utils.SettingsManager.getInstance(requireContext()).getCurrencySymbol();
        chartView.setConfig(chartConfig, currency);
        chartView.setData(dashboardDao.getAdaptiveChartSeries(chartConfig));

        String lang = com.client.mystore.utils.LocaleManager.getLanguageCode(requireContext());
        if (tvChartPeriodLabel != null) {
            tvChartPeriodLabel.setText(buildPeriodSummaryLabel(chartConfig, lang));
        }
        if (llChartLegend != null) {
            rebuildChartLegend(llChartLegend, chartConfig, lang);
        }
    }

    private String buildPeriodSummaryLabel(com.client.mystore.models.ChartSettingsConfig cfg, String lang) {
        String[] rangeLabels;
        String[] typeLabels;
        if ("fr".equals(lang)) {
            rangeLabels = new String[]{"Aujourd'hui", "7 derniers jours", "Ce mois", "Mois dernier", "30 jours", "3 mois", "6 mois", "Cette année", "Année dernière", "Période personnalisée"};
            typeLabels = new String[]{"Ligne", "Ligne lissée", "Aire", "Barres", "Barres groupées", "Barres empilées"};
        } else if ("en".equals(lang)) {
            rangeLabels = new String[]{"Today", "Last 7 days", "This month", "Last month", "Last 30 days", "Last 3 months", "Last 6 months", "This year", "Last year", "Custom period"};
            typeLabels = new String[]{"Line", "Smooth line", "Area", "Bars", "Grouped bars", "Stacked bars"};
        } else {
            rangeLabels = new String[]{"اليوم", "آخر 7 أيام", "هذا الشهر", "الشهر الماضي", "آخر 30 يوماً", "آخر 3 أشهر", "آخر 6 أشهر", "هذه السنة", "السنة الماضية", "فترة مخصصة"};
            typeLabels = new String[]{"خطي", "منحنى ناعم", "مساحة", "أعمدة", "أعمدة مجمعة", "أعمدة مكدسة"};
        }
        int rIdx = Math.max(0, Math.min(rangeLabels.length - 1, cfg.dateRange));
        int tIdx = Math.max(0, Math.min(typeLabels.length - 1, cfg.chartType));
        String rLabel = rangeLabels[rIdx];
        if (cfg.dateRange == com.client.mystore.models.ChartSettingsConfig.RANGE_CUSTOM
                && cfg.customStartMillis > 0 && cfg.customEndMillis >= cfg.customStartMillis) {
            SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy", Locale.US);
            rLabel = df.format(new Date(cfg.customStartMillis)) + " – " + df.format(new Date(cfg.customEndMillis));
        }
        return rLabel + " • " + typeLabels[tIdx];
    }

    private void rebuildChartLegend(LinearLayout container, com.client.mystore.models.ChartSettingsConfig cfg, String lang) {
        container.removeAllViews();
        boolean fr = "fr".equals(lang);
        boolean en = "en".equals(lang);
        if (cfg.showSales) addLegendPill(container, fr ? "Ventes" : (en ? "Sales" : "المبيعات"), SalesProfitSplineChartView.getSalesColor(requireContext()));
        if (cfg.showProfit) addLegendPill(container, fr ? "Bénéfice" : (en ? "Net Profit" : "الربح الصافي"), SalesProfitSplineChartView.COLOR_PROFIT);
        if (cfg.showCollected) addLegendPill(container, fr ? "Encaissé" : (en ? "Collected" : "المحصل"), SalesProfitSplineChartView.COLOR_COLLECTED);
        if (cfg.showOutstanding) addLegendPill(container, fr ? "Reste" : (en ? "Remaining" : "المتبقي"), SalesProfitSplineChartView.COLOR_OUTSTANDING);
        if (cfg.showInvoices) addLegendPill(container, fr ? "Factures" : (en ? "Invoices" : "الفواتير"), SalesProfitSplineChartView.COLOR_INVOICES);
    }

    private void addLegendPill(LinearLayout container, String label, int color) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout item = new LinearLayout(requireContext());
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(android.view.Gravity.CENTER_VERTICAL);
        item.setPadding(Math.round(8 * d), Math.round(4 * d), Math.round(8 * d), Math.round(4 * d));
        item.setBackgroundResource(R.drawable.bg_status_pill_neutral);

        View dot = new View(requireContext());
        int dotSize = Math.round(8 * d);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dotSize, dotSize);
        dlp.setMarginEnd(Math.round(5 * d));
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        gd.setColor(color);
        dot.setBackground(gd);
        item.addView(dot, dlp);

        TextView tv = new TextView(requireContext());
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.stitch_on_surface));
        item.addView(tv);

        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.setMarginEnd(Math.round(6 * d));
        container.addView(item, ilp);
    }

    private void refreshHeader() {
        if (tvStoreName == null || tvOwnerName == null || ivAvatar == null) return;
        String storeName = storeProfile.getStoreName();
        String ownerName = storeProfile.getOwnerName();
        tvStoreName.setText(storeName.isEmpty() ? getString(R.string.app_name) : storeName);
        tvOwnerName.setText(ownerName.isEmpty() ? getString(R.string.invoice_settings_title) : ownerName);

        String logoPath = storeProfile.getLogoPath();
        if (!logoPath.isEmpty() && new File(logoPath).exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(logoPath);
            if (bmp != null) ivAvatar.setImageBitmap(bmp);
        }

        int alertCount = dashboardDao.getLowStockCount() + dbHelper.getPendingDueReminders().size();
        if (alertCount > 0) {
            tvBellBadge.setVisibility(View.VISIBLE);
            tvBellBadge.setText(String.valueOf(Math.min(alertCount, 99)));
        } else {
            tvBellBadge.setVisibility(View.GONE);
        }
    }

    private void refreshPeriodBoundData() {
        DashboardDao.DashboardKpis kpis = dashboardDao.getKpis(periodStartMillis, periodEndMillis);
        tvKpiSales.setText(formatDh(kpis.totalSales));
        tvKpiProfit.setText(formatDh(kpis.netProfit));
        tvKpiInvoices.setText(String.valueOf(kpis.invoiceCount));
        tvKpiCollection.setText(String.format(Locale.US, "%.0f%%", kpis.collectionRate));

        Calendar now = Calendar.getInstance();
        Calendar thisYearStart = (Calendar) now.clone();
        thisYearStart.set(Calendar.MONTH, Calendar.JANUARY);
        thisYearStart.set(Calendar.DAY_OF_MONTH, 1);
        double thisYearSales = dashboardDao.getKpis(DashboardDao.startOfDay(thisYearStart), DashboardDao.endOfDay(now)).totalSales;

        Calendar lastYearStart = (Calendar) thisYearStart.clone();
        lastYearStart.add(Calendar.YEAR, -1);
        Calendar lastYearEnd = (Calendar) now.clone();
        lastYearEnd.add(Calendar.YEAR, -1);
        double lastYearSales = dashboardDao.getKpis(DashboardDao.startOfDay(lastYearStart), DashboardDao.endOfDay(lastYearEnd)).totalSales;
        tvYearComparison.setText(getString(R.string.dash_year_compare, formatDh(thisYearSales), formatDh(lastYearSales)));

        llTopProducts.removeAllViews();
        List<DashboardDao.TopProductStat> top = dashboardDao.getTopProducts(periodStartMillis, periodEndMillis, 4);
        if (top.isEmpty()) {
            addEmptyText(llTopProducts, R.string.dash_no_data);
            return;
        }
        double maxRev = Math.max(1.0, top.get(0).revenue);
        LayoutInflater inf = LayoutInflater.from(requireContext());
        for (DashboardDao.TopProductStat item : top) {
            View row = inf.inflate(R.layout.item_top_product, llTopProducts, false);
            ((TextView) row.findViewById(R.id.tv_top_prod_name)).setText(item.name);
            ((TextView) row.findViewById(R.id.tv_top_prod_revenue)).setText(formatDh(item.revenue));
            ((TextView) row.findViewById(R.id.tv_top_prod_units)).setText(String.format(Locale.US, "%d", item.unitsSold));
            ProgressBar pb = row.findViewById(R.id.pb_top_prod_share);
            pb.setProgress((int) Math.round((item.revenue / maxRev) * 100.0));
            llTopProducts.addView(row);
        }
    }

    private void refreshStockAlerts() {
        llStockAlerts.removeAllViews();
        List<DashboardDao.LowStockItem> alerts = dashboardDao.getLowStockProducts(5);
        if (alerts.isEmpty()) {
            addEmptyText(llStockAlerts, R.string.dash_no_low_stock);
            return;
        }
        LayoutInflater inf = LayoutInflater.from(requireContext());
        for (DashboardDao.LowStockItem item : alerts) {
            View row = inf.inflate(R.layout.item_stock_alert, llStockAlerts, false);
            ((TextView) row.findViewById(R.id.tv_alert_prod_name)).setText(item.name);
            ((TextView) row.findViewById(R.id.tv_alert_stock_info)).setText(
                    String.format(Locale.US, "%d / %d", item.stockQty, item.minAlert));
            row.findViewById(R.id.btn_alert_reorder).setOnClickListener(clicked -> {
                Intent intent = new Intent(requireContext(), ProductDetailsActivity.class);
                intent.putExtra(ProductDetailsActivity.EXTRA_PRODUCT_ID, item.productId);
                startActivity(intent);
            });
            llStockAlerts.addView(row);
        }
    }

    private void refreshInventoryAndSuppliers() {
        analyticsExecutor.execute(() -> {
            DashboardDao.InventoryIntelligence intel = dashboardDao.getInventoryIntelligence();
            List<DashboardDao.CategoryStockStat> catStats = dashboardDao.getCategoryStockDistribution();
            double obligations = supplierDao.getTotalSupplierObligations();
            int suppliers = dashboardDao.getSupplierCount();
            int customers = dashboardDao.getCustomerCount();
            double custDebt = dashboardDao.getOutstandingCustomerDebt();

            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                if (!isAdded()) return;
                tvInventoryValue.setText(formatDh(intel.inventoryCapital));
                tvSupplierObligations.setText(formatDh(obligations));
                if (tvProductTypes != null) tvProductTypes.setText(String.valueOf(intel.distinctProductTypes));
                if (tvStockUnits != null) tvStockUnits.setText(String.valueOf(intel.totalStockUnits));
                if (tvPotentialProfit != null) tvPotentialProfit.setText(formatDh(intel.estimatedPotentialProfit));
                if (tvCustomerDebt != null) tvCustomerDebt.setText(formatDh(custDebt));
                if (tvLowOutBadge != null) {
                    tvLowOutBadge.setText(getString(R.string.dash_inv_low_out, intel.lowStockCount, intel.outOfStockCount));
                }
                if (tvPartnersCount != null) {
                    tvPartnersCount.setText(getString(R.string.dash_suppliers_customers, suppliers, customers));
                }
                if (tvUnknownCostNote != null) {
                    if (intel.unknownCostUnits > 0) {
                        tvUnknownCostNote.setVisibility(View.VISIBLE);
                        tvUnknownCostNote.setText(getString(R.string.dash_inv_unknown_cost,
                                intel.unknownCostUnits, intel.unknownCostProductCount));
                    } else {
                        tvUnknownCostNote.setVisibility(View.GONE);
                    }
                }
                if (llCategoryDistribution != null) {
                    llCategoryDistribution.removeAllViews();
                    if (catStats.isEmpty()) {
                        addEmptyText(llCategoryDistribution, R.string.dash_no_data);
                    } else {
                        int totalUnitsAll = Math.max(1, intel.totalStockUnits);
                        int primaryColor = com.client.mystore.utils.ThemeManager.primary(requireContext());
                        for (DashboardDao.CategoryStockStat cs : catStats) {
                            LinearLayout row = new LinearLayout(requireContext());
                            row.setOrientation(LinearLayout.VERTICAL);
                            row.setPadding(0, 6, 0, 10);

                            LinearLayout top = new LinearLayout(requireContext());
                            top.setOrientation(LinearLayout.HORIZONTAL);
                            TextView tvName = new TextView(requireContext());
                            tvName.setText(cs.categoryName.isEmpty()
                                    ? getString(R.string.dash_cat_uncategorized) : cs.categoryName);
                            tvName.setTextColor(androidx.core.content.ContextCompat.getColor(
                                    requireContext(), R.color.text_primary));
                            tvName.setTextSize(13f);
                            tvName.setTypeface(null, android.graphics.Typeface.BOLD);
                            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                            top.addView(tvName, nlp);

                            TextView tvMeta = new TextView(requireContext());
                            int share = Math.round((cs.totalUnits * 100f) / totalUnitsAll);
                            tvMeta.setText(getString(R.string.dash_cat_row_format, cs.productTypes, cs.totalUnits)
                                    + " (" + share + "%)");
                            tvMeta.setTextColor(androidx.core.content.ContextCompat.getColor(
                                    requireContext(), R.color.text_secondary));
                            tvMeta.setTextSize(12f);
                            top.addView(tvMeta);
                            row.addView(top);

                            android.widget.ProgressBar pb = new android.widget.ProgressBar(
                                    requireContext(), null, android.R.attr.progressBarStyleHorizontal);
                            pb.setMax(100);
                            pb.setProgress(share);
                            pb.setProgressTintList(android.content.res.ColorStateList.valueOf(primaryColor));
                            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    Math.round(6 * getResources().getDisplayMetrics().density));
                            plp.topMargin = Math.round(4 * getResources().getDisplayMetrics().density);
                            row.addView(pb, plp);

                            llCategoryDistribution.addView(row);
                        }
                    }
                }
            });
        });
    }

    private void refreshRecentInvoices() {
        llRecentInvoices.removeAllViews();
        List<SalesInvoice> all = salesInvoiceDao.getSalesInvoices("", null);
        if (all.isEmpty()) {
            addEmptyText(llRecentInvoices, R.string.dash_no_data);
            return;
        }
        LayoutInflater inf = LayoutInflater.from(requireContext());
        int count = Math.min(5, all.size());
        for (int i = 0; i < count; i++) {
            SalesInvoice inv = all.get(i);
            View row = inf.inflate(R.layout.item_recent_invoice, llRecentInvoices, false);
            ((TextView) row.findViewById(R.id.tv_recent_inv_number)).setText(inv.getInvoiceNumber());
            ((TextView) row.findViewById(R.id.tv_recent_inv_customer)).setText(inv.getCustomerName());
            ((TextView) row.findViewById(R.id.tv_recent_inv_total)).setText(formatDh(inv.getTotalNet()));

            TextView tvStatus = row.findViewById(R.id.tv_recent_inv_status);
            if (SalesInvoice.STATUS_PAID.equals(inv.getStatus())) {
                tvStatus.setText(R.string.supplier_status_paid);
                tvStatus.setBackgroundResource(R.drawable.bg_status_pill_success);
                tvStatus.setTextColor(requireContext().getColor(R.color.stitch_on_secondary_container));
            } else if (SalesInvoice.STATUS_PARTIAL.equals(inv.getStatus())) {
                tvStatus.setText(R.string.supplier_status_partial);
                tvStatus.setBackgroundResource(R.drawable.bg_status_pill_warning);
                tvStatus.setTextColor(requireContext().getColor(R.color.stitch_on_surface));
            } else {
                tvStatus.setText(R.string.supplier_status_unpaid);
                tvStatus.setBackgroundResource(R.drawable.bg_status_pill_error);
                tvStatus.setTextColor(requireContext().getColor(R.color.stitch_error));
            }

            row.setOnClickListener(clicked -> {
                Intent intent = new Intent(requireContext(), SalesInvoiceDetailsActivity.class);
                intent.putExtra(SalesInvoiceDetailsActivity.EXTRA_SALES_INVOICE_ID, inv.getId());
                startActivity(intent);
            });
            llRecentInvoices.addView(row);
        }
    }

    private void refreshStagnantProducts() {
        cgStagnant.removeAllViews();
        List<DashboardDao.StagnantItem> stagnant = dashboardDao.getStagnantProducts(30, 6);
        if (stagnant.isEmpty()) {
            tvStagnantEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvStagnantEmpty.setVisibility(View.GONE);
        for (DashboardDao.StagnantItem item : stagnant) {
            Chip chip = new Chip(requireContext());
            chip.setText(String.format(Locale.US, "%s (%d)", item.name, item.stockQty));
            chip.setOnClickListener(clicked -> {
                Intent intent = new Intent(requireContext(), ProductDetailsActivity.class);
                intent.putExtra(ProductDetailsActivity.EXTRA_PRODUCT_ID, item.productId);
                startActivity(intent);
            });
            cgStagnant.addView(chip);
        }
    }

    private void showManagerDialog() {
        String store = storeProfile.getStoreName().isEmpty() ? getString(R.string.app_name) : storeProfile.getStoreName();
        String owner = storeProfile.getOwnerName().isEmpty() ? getString(R.string.invoice_settings_title) : storeProfile.getOwnerName();
        new AlertDialog.Builder(requireContext())
                .setTitle(store)
                .setMessage(owner + (storeProfile.getPhone().isEmpty() ? "" : "\n" + storeProfile.getPhone()))
                .setPositiveButton(R.string.invoice_settings_title, (d, w) ->
                        startActivity(new Intent(requireContext(), InvoiceSettingsActivity.class)))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void openNotificationsSummary() {
        new com.client.mystore.dialogs.NotificationsBottomSheet()
                .show(getParentFragmentManager(), com.client.mystore.dialogs.NotificationsBottomSheet.TAG);
    }

    private void addEmptyText(LinearLayout parent, int textRes) {
        TextView tv = new TextView(requireContext());
        tv.setText(textRes);
        tv.setTextAppearance(R.style.TextAppearance_Stitch_BodySm);
        tv.setTextColor(requireContext().getColor(R.color.stitch_on_surface_variant));
        tv.setPadding(0, 8, 0, 8);
        parent.addView(tv);
    }

    private static String formatDh(double amount) {
        return String.format(Locale.US, "%.2f DH", amount);
    }
}
