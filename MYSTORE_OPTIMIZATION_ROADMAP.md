# MYSTORE OPTIMIZATION ROADMAP

## 1. Guiding Principles
- Pure **Java 11 + XML** (no Kotlin, no Compose, no Room/Hilt rewrites).
- Zero UI/UX redesign or feature removal.
- Every optimization phase must compile cleanly (`:app:assembleDebug`) and pass all unit tests (`:app:testDebugUnitTest`).

---

## 2. Recommended Implementation Order

### Phase 2: Core Performance Infrastructure (Foundation)
**Dependencies**: None (prerequisite for Phases 3–5).
1. **Centralized `AppExecutors`**:
   - Fixed/bounded IO thread pool (for SQLite & file/bitmap decoding), dedicated PDF/export single-thread pool, and main-thread `Handler` helper.
   - Replace ad-hoc `Executors.newSingleThreadExecutor()` leaks in `BackupActivity`, `ProductDetailsActivity`, `AddProductActivity`, `RestoreBackupsBottomSheet`.
2. **Async Image Pipeline in `ImageUtils`**:
   - Keep `BITMAP_CACHE` (`LruCache`), add sampled `loadSampledBitmap(path, reqW, reqH)` for logos/headers/previews, and add `loadThumbnailAsync(imageView, path, reqW, reqH, placeholder)` with view-tag cancellation to eliminate Main-Thread `BitmapFactory.decodeFile` stalls.
3. **Search Debouncer Utility**:
   - Lightweight `Handler`-based debouncer (250 ms) for search boxes in `ProductsFragment`, `SalesInvoicesFragment`, `TaxInvoicesFragment`, `SuppliersFragment`.

### Phase 3: Database & Query Optimization
**Dependencies**: Phase 2 (`AppExecutors`).
1. **SQLite Indexes**:
   - Add targeted indexes in `DatabaseHelper` (with safe `CREATE INDEX IF NOT EXISTS` migration): `products(is_favorite)`, `products(category_id)`, `supplier_transactions(supplier_id, type)`, `credits(is_paid, created_at)`.
2. **Push Filtering & KPI Sums to SQL**:
   - Optimize `SalesInvoiceDao` date-range + KPI aggregation queries instead of scanning all rows in `SalesInvoicesFragment`.
   - Optimize `SupplierDao.getTotalSupplierObligations()` with a direct `SUM` query instead of loading all suppliers with correlated subqueries.
   - Cache or optimize `AnalyticsDao.getTopSellingProducts` usage in `ProductsFragment` so it isn't re-queried on every search keystroke.
3. **Offload Fragment & Activity DB Loads**:
   - Move `DashboardFragment`, `ProductsFragment`, `SalesInvoicesFragment`, `TaxInvoicesFragment`, `SuppliersFragment`, `PurchaseReceiptsFragment`, `CreditsFragment`, and `MainActivity.refreshNotificationBadge()` queries onto `AppExecutors.io()`.

### Phase 4: RecyclerView, Custom Views & Main-Thread UI Polish
**Dependencies**: Phase 2 (`AppExecutors`, `ImageUtils` async) & Phase 3.
1. **`DiffUtil` Adoption**:
   - Add `DiffUtil.Callback` to `ProductAdapter`, `SalesInvoiceAdapter`, `TaxInvoiceAdapter`, `SupplierAdapter`, `CreditAdapter` to replace full `notifyDataSetChanged()` refreshes.
2. **Async Thumbnail Binding in Adapters**:
   - Switch `ProductAdapter`, `SupplierDetailsActivity.LinkedProductAdapter`, and `TaxProductSuggestionAdapter` to async sampled image loading.
   - Pause `ProductAdapter` slideshow timers during fast scroll (`RecyclerView.OnScrollListener`).
3. **`onDraw()` Cleanup**:
   - Reuse member `Path` objects in `SalesProfitSplineChartView.onDraw()` instead of allocating `new Path()` per frame.

### Phase 5: PDF, Print & Export Offloading
**Dependencies**: Phase 2 (`AppExecutors`, `ImageUtils` sampled decoding).
1. **Sampled Logo/Stamp Loading**:
   - Decode store logos and stamps at bounded print/preview resolution in `InvoicePdfGenerator` and `TaxInvoiceDocumentGenerator`.
2. **Background PDF/Image Generation**:
   - Ensure export/share actions in `InvoicePdfGenerator`, `TaxInvoiceDocumentGenerator`, and `InvoiceEditorExporter` run on `AppExecutors.io()`/`pdf()` with safe main-thread callbacks.

### Phase 6: Verification & Optional Rust Benchmarking
**Dependencies**: Phases 2–5.
1. Verify cold start, scroll smoothness, and memory footprint using Android Studio Profiler.
2. Only if `BackgroundRemovalActivity` shows measurable CPU bottlenecks on high-res images, benchmark a JNI/Rust prototype against Java `Bitmap` loops.
