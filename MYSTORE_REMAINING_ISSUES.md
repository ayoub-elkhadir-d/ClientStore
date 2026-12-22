# MYSTORE REMAINING ISSUES & RECOMMENDED NEXT STEPS

## 1. Remaining Non-Critical Bottlenecks (Deferred to Preserve Stability)
1. **Secondary Screens Still Reading on the Main Thread**:
   - `DashboardFragment`, `TaxInvoicesFragment`, `PurchaseReceiptsFragment`, and `CreditsFragment` still invoke DAO queries synchronously on the UI thread. They are good candidates for incremental offloading to `AppExecutors.executeForFragment(...)` in a follow-up pass.
2. **Remaining `notifyDataSetChanged()` Adapters**:
   - `SalesInvoiceAdapter`, `TaxInvoiceAdapter`, `CreditAdapter`, and smaller dialog/chip adapters still call `notifyDataSetChanged()`. Migrating `SalesInvoiceAdapter` (date-grouped `ListItem` list) and `TaxInvoiceAdapter` to `DiffUtil` can be done incrementally.
3. **Additional `BitmapFactory.decodeFile` Call Sites**:
   - `DashboardFragment.refreshHeader()`, `MainActivity.refreshDrawerDynamicData()`, and PDF/document preview activities (`InvoiceDesignerActivity`, `InvoiceFullPreviewActivity`, `InvoiceSettingsActivity`, `StoreProfileActivity`) still decode store logos/stamps synchronously via `BitmapFactory.decodeFile`. Routing them through `Glide` or `ImageUtils.loadThumbnail` will further reduce UI stalls.
4. **PDF Print Layout Offloading**:
   - `InvoicePdfGenerator.PrintDocumentAdapter.onLayout(...)` still generates the `PdfDocument` synchronously inside the print callback; offloading multi-page PDF generation with a progress indicator would eliminate stalls on large invoices.
5. **SQL-Level Pagination (`LIMIT` / `OFFSET`)**:
   - `ProductsFragment`, `SalesInvoicesFragment`, `TaxInvoicesFragment`, and `SuppliersFragment` currently load filtered lists into memory in the background before binding. If catalogs or invoice histories grow beyond several thousand rows, adding cursor/SQLite `LIMIT`/`OFFSET` paging will cap peak memory usage.

## 2. Recommended Next Steps
1. When authorized by the user, run the application on a physical device or emulator and verify smooth scrolling, image loading, and offline/online behavior with **Android Studio Profiler**.
2. Address the remaining items above incrementally one screen/adapter at a time, running `:app:testDebugUnitTest` after each change.
