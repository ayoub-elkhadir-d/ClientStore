# MYSTORE PERFORMANCE AUDIT (READ-ONLY)

## 1. Executive Summary
MyStore (`com.client.mystore`) is a native Android application built in **Java 11** and **XML** (Material 3 DayNight) with **203+ Java classes** under `app/src/main/java/com/client/mystore/`. Persistence is backed by a direct `SQLiteOpenHelper` (`DatabaseHelper`, 2,726 lines) and domain-specific DAOs (`DashboardDao`, `AnalyticsDao`, `SalesInvoiceDao`, `SupplierDao`, `SupplierPurchaseDao`, `TaxInvoiceDao`, `TemplateDao`), alongside `SharedPreferences` managers (`StoreProfileManager`, `SettingsManager`, `UpdatePreferences`, `AuthSessionStore`).

The audit confirms that the codebase has clean modular separation at the DAO/model/adapter level, **but executes nearly all SQLite reads, list filtering/sorting, `BitmapFactory.decodeFile` image decoding, and several PDF/print rendering operations synchronously on the Android Main Thread**. As data volume grows (products, invoices, suppliers, high-resolution photos), these synchronous operations will directly cause frame drops, scroll jank, and ANR risks.

---

## 2. Current Architecture Overview

### 2.1 Application & Navigation Shell
- **Application & Base**: `MyStoreApp`, `BaseActivity` (RTL `ar` / LTR `fr` locale, `ThemeManager`, `AuthGateActivity`, `MandatoryUpdateActivity`).
- **Main Host**: `MainActivity` (949 lines) hosts a `ViewPager2` / `FragmentStateAdapter` with `MainSectionFragment` tabs:
  - `DashboardFragment` (539 lines)
  - `DocumentsHubFragment` (244 lines) hosting `SalesInvoicesFragment` (313 lines) & `TaxInvoicesFragment` (347 lines)
  - `ProductsFragment` (831 lines)
  - `SuppliersFragment` (225 lines)
  - Plus secondary sections: `PurchaseReceiptsFragment`, `CreditsFragment`, `MoreHubFragment`.
- **Lifecycle Behavior**: `MainActivity.onResume()` runs `refreshNotificationBadge()` and `refreshDrawerDynamicData()` on the Main Thread, decoding the store logo and querying pending reminders + low-stock counts on every resume.

### 2.2 Database & Persistence Layer
- **Core Helper**: `DatabaseHelper` (singleton `SQLiteOpenHelper`) manages products, categories, product images, stock movements, credits, purchase receipts (`invoices`), and change logs.
- **Specialized DAOs**:
  - `DashboardDao` (539 lines): KPI aggregations (`getKpis`), multi-bucket chart series (`getChartPoints`), top products (`getTopProducts`), and low-stock queries (`getLowStockProducts`).
  - `AnalyticsDao` (279 lines): Sales/COGS/top-selling product aggregations (`getTopSellingProducts`).
  - `SalesInvoiceDao` (333 lines): `Bon de commande` queries with aggregate subqueries (`getSalesInvoices`, `getSalesInvoiceById`).
  - `TaxInvoiceDao` (368 lines): `Facture avec TVA` queries (`getAllTaxInvoices`, `getTaxInvoiceById`).
  - `SupplierDao` (349 lines) & `SupplierPurchaseDao` (826 lines): Multi-supplier FIFO batch tracking, payments, and aggregate subqueries (`buildSupplierAggregateQuery`).
- **Indexing Status**: Several targeted indexes already exist (`idx_ps_product_active`, `idx_sp_product_fifo`, `idx_sp_supplier`, `idx_ssa_invoice`, `idx_ssa_purchase`, `idx_spa_tx`, `idx_spa_purchase`, `idx_tax_invoices_created`, `idx_products_barcode`, `idx_products_supplier`, `idx_sales_invoices_created`). However, `LIKE '%...%'` wildcard searches on product names/barcodes/SKUs and invoice numbers/customers bypass B-tree indexes.

### 2.3 UI, RecyclerViews & Custom Views
- **Adapters**: 20+ `RecyclerView.Adapter` implementations (`ProductAdapter`, `ProductsPagedAdapter`, `SalesInvoiceAdapter`, `TaxInvoiceAdapter`, `SupplierAdapter`, `CreditAdapter`, `InvoiceLineAdapter`, `TaxInvoiceItemAdapter`, etc.).
- **Refresh Pattern**: Confirmed via codebase search that **virtually every adapter uses `notifyDataSetChanged()`** rather than `DiffUtil` / `ListAdapter` or targeted `notifyItem*` calls.
- **Custom Views (`views/`)**:
  - `WavyHeaderBackgroundView`, `SerratedDocumentCardView`, `ShowcaseInfoWaveView`, `FloatingShowcaseBackgroundView`, `InvoiceEditorCanvasView` pre-allocate `Paint` and `Path` objects as fields.
  - `SalesProfitSplineChartView` pre-allocates `Paint` fields, though `onDraw()` creates `new Path()` instances (`path`, `area`) per draw pass.

### 2.4 Image Handling & Media
- **`ImageUtils`** (489 lines):
  - `loadThumbnail(filePath, reqWidth, reqHeight)` uses `inJustDecodeBounds` + `inSampleSize` and caches results in a static `LruCache<String, Bitmap>` (`maxMemory / 8`).
  - `loadBitmap(filePath)` decodes full-resolution bitmaps via `BitmapFactory.decodeFile(filePath)` with no downsampling or caching.
- **Direct `BitmapFactory.decodeFile` Call Sites**: Confirmed across `DashboardFragment`, `MainActivity`, `GlobalHeaderHelper`, `CreateTaxInvoiceActivity`, `InvoiceDesignerActivity`, `InvoiceFullPreviewActivity`, `InvoiceSettingsActivity`, `InvoiceViewerActivity`, `StoreProfileActivity`, `TaxProductSuggestionAdapter`, `InvoicePdfGenerator`, and `TaxInvoiceDocumentGenerator`.

### 2.5 PDF Generation, Printing & Backup
- **PDF & Document Engines**:
  - `InvoicePdfGenerator` (1,502 lines): Generates multi-page `PdfDocument`s for `Bon de commande`; its `PrintDocumentAdapter.onLayout()` invokes `generateBonDeCommandePdf(...)` directly inside the print layout callback (Main Thread).
  - `TaxInvoiceDocumentGenerator` (935 lines) & `InvoiceEditorExporter` (250 lines): Render `PdfDocument` and PNG/JPEG exports.
- **Background Threading**:
  - Single-thread `Executors.newSingleThreadExecutor()` is used ad-hoc in `BackupActivity`, `ProductDetailsActivity`, `AddProductActivity`, `RestoreBackupsBottomSheet`, `BackgroundRemovalActivity`, `AppAuthManager`, `UpdateManager`, `ApkDownloadManager`, and `BackupManager`.
  - **Missing shared thread-pool architecture**: Several places (`BackupActivity`, `ProductDetailsActivity`, `RestoreBackupsBottomSheet`) create a brand-new `Executors.newSingleThreadExecutor()` per action without shutting it down, leaking threads/executors over long sessions.
