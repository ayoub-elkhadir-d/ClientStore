# MYSTORE REGRESSION & DATA INTEGRITY AUDIT

## 1. Functional Integrity Verification
| Domain | Preserved Behavior & Static Checks | Status |
| --- | --- | --- |
| **Products** | Add/edit/delete, multi-images, categories, search, status filters, sorting, stock updates, and multi-supplier links remain intact. `AddProductActivity` saves execute sequentially via `AppExecutors.dbWrite()`. | Preserved |
| **Suppliers** | Directory KPIs, status pills, deferred (`دفع بعد البيع`) vs. immediate (`دفع فوري`) modes, multi-supplier FIFO batches, and payments remain intact. `SupplierDao.getTotalSupplierObligations()` preserves `Math.max(0.0, ...)` per-supplier balance semantics in SQL. | Preserved |
| **Customers & Invoices (`Factures`)** | Customer picker, VAT/TVA calculations, discounts, payment status, custom designs, and PDF/image generation remain untouched. | Preserved |
| **Bon de commande (`SalesInvoices`)** | Creation, editing, date-grouped 2-column grid, KPIs, payments, and PDF printing remain intact; `SalesInvoicesFragment` offloads list & KPI computation to `AppExecutors` with identical date-filter logic. | Preserved |
| **Dashboard** | KPIs, spline chart, top products, and low-stock alerts remain intact; `SalesProfitSplineChartView` produces identical visual output while reusing `Path` instances. | Preserved |
| **Backup & Restore** | Local ZIP + Google Drive folder structure, full-app coverage, and restore dialogs remain intact; `BackupActivity` and `RestoreBackupsBottomSheet` now share `AppExecutors.io()` without leaking threads. | Preserved |

## 2. Database & Migration Safety
- `DatabaseHelper` incremented `DATABASE_VERSION` from `15` to `16` and added only `CREATE INDEX IF NOT EXISTS` statements inside `ensurePerformanceIndexes(db)` (executed in both `onCreate` and `onUpgrade`).
- Zero destructive `DROP TABLE`, `ALTER TABLE` column drops, or data-rewriting migrations were performed.
- All existing SQLite records, foreign keys, and multi-supplier batch relationships remain 100% intact.

## 3. Build & Unit Test Verification
- `:app:assembleDebug` and `:app:testDebugUnitTest --rerun-tasks` completed after all changes with **`112 passed, 0 skipped, 0 failed`**.
