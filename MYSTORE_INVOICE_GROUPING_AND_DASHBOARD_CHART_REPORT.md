# MyStore – Invoice Grouping & Advanced Dashboard Statistics Report

## 1. Date-Grouped Invoices (`TaxInvoicesFragment` & `TaxInvoiceAdapter`)
- **Grouping Logic:** `TaxInvoicesFragment.buildDateGroupedRows()` groups filtered/sorted `TaxInvoice` records by their actual invoice date (`invoiceDateMillis`, falling back to parsing `invoiceDate` `"dd/MM/yyyy"`/`"yyyy-MM-dd"`/`"dd-MM-yyyy"`, then `createdAtMillis`, and gracefully handling missing dates as `"تاريخ غير محدد"` / `"Date non définie"`).
- **Localized Date Headers:**
  - Arabic: `اليوم – dd/MM/yyyy`, `أمس – dd/MM/yyyy`, `dd/MM/yyyy`
  - French: `Aujourd'hui – dd/MM/yyyy`, `Hier – dd/MM/yyyy`, `dd/MM/yyyy`
- **Two-Column Grid Preservation:** `TaxInvoiceAdapter` supports `TYPE_HEADER` (reusing `item_sales_invoice_date_header.xml`) and `TYPE_INVOICE` (`item_tax_invoice.xml`). `TaxInvoicesFragment` configures `GridLayoutManager(requireContext(), 2)` with `SpanSizeLookup` returning `2` for headers and `1` for invoice cards, maintaining grouping across search, status/date filters, and sort changes without empty groups.

## 2. Removed Home Quick-Action Buttons
- Removed `btn_qa_new_invoice`, `btn_qa_add_product`, `btn_qa_inventory`, and `btn_qa_suppliers` from `app/src/main/res/layout/fragment_dashboard.xml` and `setupQuickActions()` from `DashboardFragment.java`.
- All underlying Activities, Fragments, bottom navigation, and FAB actions remain intact.

## 3. Advanced Interactive Sales & Profit Statistics Chart
- **Chart Types (6):** Line (`CHART_LINE`), Smooth Line (`CHART_SMOOTH_LINE`), Area (`CHART_AREA`), Bar (`CHART_BAR`), Grouped Bar (`CHART_GROUPED_BAR`), and Stacked Bar (`CHART_STACKED_BAR`) rendered in `SalesProfitSplineChartView.java`.
- **Date Ranges (10):** Today, Last 7 days, This month, Last month, Last 30 days, Last 3 months, Last 6 months, This year, Last year, and Custom date range (`DatePickerDialog` start/end) via `ChartSettingsBottomSheet.java`.
- **Adaptive Grouping (`DashboardDao.getAdaptiveChartSeries`):**
  - Today / `<= 2` days: hourly buckets (`HH:00`)
  - `<= 35` days: daily buckets (`dd/MM`)
  - `<= 150` days: weekly buckets (`dd/MM`)
  - `> 150` days: monthly buckets (`MM/yy`)
  - Uses 2 bounded SQLite range queries (`sales_invoices` + `sales_invoice_items` in `[startMillis, endMillis]`) instead of per-bucket queries.
- **Toggleable Metrics (5):** Total Sales (`total_net`), Net Profit (`grossMargin - discount`), Number of Invoices, Amount Collected (`amount_paid`), and Outstanding Amount (`max(0, totalSales - amountCollected)`).
- **Currency Formatting & Tooltips:** Reads `SettingsManager.getCurrencySymbol()` (mapping `"درهم"` → `"DH"`), formats monetary axes and tap tooltips with `#,##0.## DH` (e.g. `1,250 DH`), and keeps invoice counts unformatted as integers.
- **Persistence:** `ChartSettingsConfig.java` persists date range, custom dates, chart type, and visible metrics in `SharedPreferences("mystore_dashboard_chart")`.

## 4. Limitations & Verification
- Static verification and Gradle build/unit tests (`:app:assembleDebug :app:testDebugUnitTest --rerun-tasks`) completed; no app/emulator runtime execution was performed.
