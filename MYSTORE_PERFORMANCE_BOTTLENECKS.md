# MYSTORE PERFORMANCE BOTTLENECKS

Each item below is classified as **Confirmed** (directly observed in source code) or **Suspected** (architectural risk dependent on dataset size/device hardware). No synthetic timings are fabricated.

---

## 1. Critical & High-Severity Bottlenecks

### B-01: Synchronous SQLite Queries & In-Memory Sorting on the Main Thread
- **Status**: Confirmed
- **Severity**: High (ANR / frame-drop risk as database grows)
- **Affected Files / Classes**:
  - `ProductsFragment.refreshProducts()` & `refreshCategories()` (`searchProducts`, `getAllCategories`, `AnalyticsDao.getTopSellingProducts(..., 500)`)
  - `DashboardFragment.refreshHeader()`, `refreshPeriodBoundData()`, `refreshStockAlerts()` (`DashboardDao.getKpis` called 3× sequentially, `getTopProducts`, `getLowStockProducts`, `getLowStockCount`, `getPendingDueReminders`)
  - `SalesInvoicesFragment.refreshInvoices()` (`SalesInvoiceDao.getSalesInvoices`)
  - `TaxInvoicesFragment` (`TaxInvoiceDao.getAllTaxInvoices`)
  - `SuppliersFragment` (`SupplierDao.getAllSuppliers`)
  - `PurchaseReceiptsFragment` (`getAllInvoices`, `getAllCategoriesForInvoices`)
  - `CreditsFragment` (`getAllCredits`)
  - `MainActivity.refreshNotificationBadge()` (runs on every `onResume()`)
- **Impact**: Every tab switch, filter change, search keystroke, or `Activity.onResume()` blocks the UI thread while SQLite executes `JOIN`s / aggregate subqueries and Java sorts/filters the full result list.
- **Recommended Solution**: Introduce a shared background `ExecutorService` + main-thread `Handler` repository/dispatcher pattern (with cancellation/generation tokens for rapid search typing) so all DB queries and list transformations execute off the UI thread.
- **Regression Risk**: Medium (must guard UI callbacks with `isAdded()` / lifecycle checks and stale-request tokens).

### B-02: Synchronous Bitmap Decoding on the Main Thread (`onBindViewHolder` & UI Resume)
- **Status**: Confirmed
- **Severity**: High (Scroll jank & UI stalls)
- **Affected Files / Classes**:
  - `ProductAdapter` (`onBindViewHolder` / `bindImages` / `slideshowRunnable`) calling `ImageUtils.loadThumbnail(...)` on the Main Thread on cache miss.
  - `SupplierDetailsActivity.LinkedProductAdapter.onBindViewHolder()` calling `ImageUtils.loadThumbnail(img, 120, 120)` synchronously.
  - `TaxProductSuggestionAdapter` calling `BitmapFactory.decodeFile(imgPath)` without downsampling or caching inside adapter binding.
  - `MainActivity.refreshDrawerDynamicData()`, `GlobalHeaderHelper.applyStoreLogo()`, `DashboardFragment.refreshHeader()`, `StoreProfileActivity`, `InvoiceSettingsActivity`, `CreateTaxInvoiceActivity`, `InvoiceDesignerActivity`, `InvoiceFullPreviewActivity` calling raw `BitmapFactory.decodeFile(...)` on the Main Thread.
- **Impact**: Decoding uncached JPEG/PNG files from disk during `RecyclerView` scrolling or `onResume()` causes dropped frames; un-sampled `BitmapFactory.decodeFile` on high-res store logos or product images risks `OutOfMemoryError` or large GC pauses.
- **Recommended Solution**: Add an asynchronous image-loading pipeline in `ImageUtils` (bounded decode `ExecutorService`, `LruCache`, `ImageView` tag/generation check to prevent recycled-view flicker) and route all logo/thumbnail callers through sampled + cached decoding.
- **Regression Risk**: Low–Medium (requires proper view-holder recycling checks and placeholder handling).

### B-03: Unbounded Full-Table Loads & Repeated Scans in Fragments / DAOs
- **Status**: Confirmed
- **Severity**: High (scales linearly $O(N)$ with total records)
- **Affected Files / Classes**:
  - `ProductsFragment.refreshProducts()` loads **all** matching `Product` rows via `databaseHelper.searchProducts(...)` AND runs `AnalyticsDao.getTopSellingProducts(0L, ..., 500)` on every filter/sort/search refresh, then filters by stock status and sorts in Java.
  - `SalesInvoicesFragment.refreshInvoices()` loads all matching `SalesInvoice` rows and iterates over all of them in Java for date filtering and KPI summation.
  - `SupplierDao.getTotalSupplierObligations()` calls `getAllSuppliers(null, null)` (which runs 6+ correlated subqueries per supplier) just to sum outstanding balances in Java.
- **Impact**: Memory churn and query latency grow linearly with catalog and invoice history size.
- **Recommended Solution**: Push date/stock filtering and KPI sums into SQLite `WHERE` / `SUM` queries, cache best-seller IDs with invalidation on sale completion, and support SQL `LIMIT`/`OFFSET` or incremental loading where appropriate.
- **Regression Risk**: Medium (SQL filter/sort parity with existing Java logic must be covered by unit tests).

### B-04: `notifyDataSetChanged()` Across All Adapters & Full View Re-inflation
- **Status**: Confirmed
- **Severity**: Medium–High
- **Affected Files / Classes**:
  - `ProductAdapter` (8 call sites), `ProductsPagedAdapter`, `SalesInvoiceAdapter`, `TaxInvoiceAdapter`, `SupplierAdapter`, `CreditAdapter`, `InvoiceAdapter`, `CategoryChipAdapter`, `InvoiceLineAdapter`, `TaxInvoiceItemAdapter`, `EditorLayersBottomSheet` (9 call sites), etc.
  - `DashboardFragment` calls `llTopProducts.removeAllViews()` and `llStockAlerts.removeAllViews()` and re-inflates XML rows on every refresh.
- **Impact**: Forces `RecyclerView` to rebind and re-measure all visible `ViewHolder`s instead of animating/updating only changed items; in `ProductAdapter`, also restarts image slideshows unnecessarily.
- **Recommended Solution**: Adopt `DiffUtil.calculateDiff(...)` (computed on background thread for large lists) and `notifyItemChanged` for single-item toggles (favorite, selection checkbox).
- **Regression Risk**: Low–Medium (requires stable item IDs / `areItemsTheSame` & `areContentsTheSame` implementations).

---

## 2. Medium-Severity Bottlenecks

### B-05: Ad-Hoc `Executors.newSingleThreadExecutor()` Leaks
- **Status**: Confirmed
- **Severity**: Medium
- **Affected Files / Classes**:
  - `BackupActivity` (lines 417, 476), `ProductDetailsActivity` (line 1066), `AddProductActivity` (line 1044), `RestoreBackupsBottomSheet` (lines 104, 124).
- **Impact**: Each invocation allocates a new `ExecutorService` and OS thread that is never `shutdown()`, accumulating idle threads over the app's lifetime.
- **Recommended Solution**: Replace ad-hoc executors with a centralized application-wide `AppExecutors` (IO pool, CPU/PDF pool, Main-thread `Handler`).
- **Regression Risk**: Low.

### B-06: PDF Generation & Print Layout on the Main Thread
- **Status**: Confirmed
- **Severity**: Medium–High (during export/print of multi-page invoices)
- **Affected Files / Classes**:
  - `InvoicePdfGenerator` (`PrintDocumentAdapter.onLayout` calls `generateBonDeCommandePdf` synchronously; decodes logo/stamp via raw `BitmapFactory.decodeFile`).
  - `TaxInvoiceDocumentGenerator` (decodes `store.logoPath` via raw `BitmapFactory.decodeFile`).
  - `InvoiceEditorExporter` (renders `PdfDocument` and PNG/JPEG bitmaps).
- **Impact**: Multi-page PDF drawing and un-sampled logo decoding block the UI thread during print preview/export.
- **Recommended Solution**: Offload PDF/image generation to a dedicated background executor with progress feedback, and downsample/cache store logo & stamp bitmaps before drawing onto `PdfDocument` canvas.
- **Regression Risk**: Medium (Android `PrintManager` lifecycle callbacks must be respected).

### B-07: Unindexed Wildcard `LIKE '%...%'` Searches & Repeated Subqueries
- **Status**: Confirmed (with Suspected impact at >1,000 rows)
- **Severity**: Medium
- **Affected Files / Classes**:
  - `DatabaseHelper.searchProducts(...)` (`LIKE '%pattern%'` across `name`, `category_name`, `barcode`, `sku`).
  - `SalesInvoiceDao.getSalesInvoices(...)` (`LIKE '%pattern%'` across `invoice_number`, `customer_name`, `customer_phone`).
  - `SupplierDao.buildSupplierAggregateQuery()` (6 correlated subqueries per supplier row).
- **Impact**: Full table scans on search; repeated subquery evaluation per supplier.
- **Recommended Solution**: Debounce search inputs (200–300 ms) so queries don't fire on every keystroke, add missing indexes on frequently filtered columns (`products(is_favorite)`, `products(category_id)`, `supplier_transactions(supplier_id, type)`), and consider `GROUP BY` / pre-aggregated joins instead of 6 correlated subqueries.
- **Regression Risk**: Low–Medium.

### B-08: `onDraw()` Object Allocations in `SalesProfitSplineChartView` & Slideshow Handlers
- **Status**: Confirmed
- **Severity**: Low–Medium
- **Affected Files / Classes**:
  - `SalesProfitSplineChartView.onDraw()` allocates `new Path()` (`path`, `area`) on every draw/touch scrub.
  - `ProductAdapter.ViewHolder` creates a `new Handler(Looper.getMainLooper())` per `ViewHolder` for slideshows.
- **Impact**: Minor GC pressure during chart touch scrubbing and view-holder creation.
- **Recommended Solution**: Reuse member `Path` fields with `path.reset()` in `SalesProfitSplineChartView`, and share a single slideshow `Handler` or pause slideshows during scroll (`SCROLL_STATE_DRAGGING`/`SETTLING`).
- **Regression Risk**: Low.
