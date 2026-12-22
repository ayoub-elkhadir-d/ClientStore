# MYSTORE BACKGROUND EXECUTION ARCHITECTURE

## 1. Executor Configuration (`AppExecutors`)
`com.client.mystore.utils.concurrent.AppExecutors` provides three bounded pools and a main-thread dispatcher:

| Pool | Type & Bounds | Queue Capacity & Policy | Responsibility |
| --- | --- | --- | --- |
| `io()` | `ThreadPoolExecutor(2, 4, 30s)` | `LinkedBlockingQueue(64)`, `CallerRunsPolicy` | SQLite reads, list filtering/sorting, file & bitmap decoding, backup I/O |
| `dbWrite()` | `ThreadPoolExecutor(1, 1, 0ms)` | `LinkedBlockingQueue(64)`, `CallerRunsPolicy` | Ordered database writes (product save, stock & invoice mutations) to prevent race conditions |
| `pdf()` | `ThreadPoolExecutor(1, 1, 30s)` | `LinkedBlockingQueue(16)`, `DiscardOldestPolicy` | PDF/print document generation and heavy export tasks |
| `postToMain()` | `Handler(Looper.getMainLooper())` | Main Looper | Delivering UI updates and error callbacks safely on the Main Thread |

## 2. Thread Responsibilities & Lifecycle Safety
- **Cooperative Cancellation (`TaskHandle`)**: Every `executeIo`, `executeDbWrite`, `executeForFragment`, and `executeForActivity` call returns a `TaskHandle` backed by `AtomicBoolean` + `Future<?>`. Callers cancel previous handles when a new search/filter starts and in `onDestroyView()`.
- **Lifecycle Guards**: `executeForFragment` and `executeForActivity` hold `WeakReference<Fragment>` / `WeakReference<Activity>` and verify `isAdded() && !isDetached() && getContext() != null` (or `!isFinishing() && !isDestroyed()`) before invoking `TaskCallback.onSuccess` or `TaskCallback.onError` on the Main Thread.

## 3. Database Access & SQLite Optimizations
- **Non-Destructive Indexes (`DatabaseHelper` v16)**:
  - `idx_products_favorite` on `products(is_favorite)`
  - `idx_products_category` on `products(category_id)`
  - `idx_product_images_prod` on `product_images(product_id)`
  - `idx_supplier_tx_sup_type` on `supplier_transactions(supplier_id, type)`
  - `idx_sales_invoices_status` on `sales_invoices(status)`
  - `idx_sales_items_invoice` on `sales_invoice_items(invoice_id)`
  - `idx_tax_items_invoice` on `tax_invoice_items(tax_invoice_id)`
  - `idx_credits_paid_created` on `credits(is_paid, created_at)`
- **SQL Aggregation**: `SupplierDao.getTotalSupplierObligations()` now computes total outstanding supplier obligations directly via SQLite `SUM(MAX(0, ...))` instead of loading all `Supplier` objects into Java.

## 4. Error Handling
- `TaskCallback<T>` requires explicit `onSuccess(T)` and `onError(@NonNull Exception)`.
- Exceptions thrown inside background tasks are logged via `Log.e("AppExecutors", ...)` and delivered to the UI callback on the Main Thread (never silently swallowed and never crashing the background thread).

## 5. Files Created & Modified
- **Created**:
  - `app/src/main/java/com/client/mystore/utils/concurrent/AppExecutors.java`
  - `app/src/main/java/com/client/mystore/utils/concurrent/TaskCallback.java`
  - `app/src/main/java/com/client/mystore/utils/concurrent/TaskHandle.java`
  - `MYSTORE_BACKGROUND_EXECUTION_ARCHITECTURE.md`
- **Modified**:
  - `app/src/main/java/com/client/mystore/database/DatabaseHelper.java` (v16 non-destructive indexes)
  - `app/src/main/java/com/client/mystore/database/SupplierDao.java` (SQL `SUM` aggregation for `getTotalSupplierObligations`)
  - `app/src/main/java/com/client/mystore/fragments/ProductsFragment.java` (offloaded categories & products search/sort + cancellation)
  - `app/src/main/java/com/client/mystore/fragments/SuppliersFragment.java` (offloaded supplier list & KPI calculations + cancellation)
  - `app/src/main/java/com/client/mystore/fragments/SalesInvoicesFragment.java` (offloaded sales invoice list & KPI calculations + cancellation)
  - `app/src/main/java/com/client/mystore/MainActivity.java` (offloaded notification badge count query)
  - `app/src/main/java/com/client/mystore/AddProductActivity.java` (switched to `AppExecutors.dbWrite()`)
  - `app/src/main/java/com/client/mystore/ProductDetailsActivity.java` (switched to `AppExecutors.io()`)
  - `app/src/main/java/com/client/mystore/BackupActivity.java` (switched to `AppExecutors.io()`)
  - `app/src/main/java/com/client/mystore/dialogs/RestoreBackupsBottomSheet.java` (switched to `AppExecutors.io()`)
