# MyStore – Supplier, Product Stock Purchases & Payment Management Report

## 1. Existing Architecture Analysis
- **Previously:** `products` had a single nullable `supplier_id` column, `suppliers` used a free-text `payment_term`, `supplier_transactions` tracked flat `GOODS_RECEIVED` / `PAYMENT` entries without batch-level linkage, and `SalesInvoiceDao` deducted `products.stock_quantity` without tracing which supplier batch was sold.
- **Limitation:** Multiple suppliers per product, per-batch purchase costs, and deferred-on-sale consignment settlement could not be tracked accurately.

## 2. Database Changes (`DatabaseHelper` v11 → v12)
- **`suppliers` (`TABLE_SUPPLIERS`):**
  - Added `payment_mode` (`COL_SUP_PAYMENT_MODE`: `IMMEDIATE` or `DEFERRED_ON_SALE`).
  - Added `is_active` (`COL_SUP_IS_ACTIVE`: soft-deactivation flag preserving historical records).
- **`supplier_product_purchases` (`TABLE_SUPPLIER_PURCHASES`):**
  - Normalized batch table: `(id, supplier_id, product_id, supplied_qty, remaining_qty, sold_qty, unit_cost, total_cost, payment_mode_snapshot, payment_term_snapshot, amount_paid, payable_generated, payment_status, purchase_date, purchase_millis, note, created_at)`.
  - Indexed on `(product_id, purchase_millis, id)` for FIFO allocation and `(supplier_id, purchase_millis)` for supplier history.
- **`stock_sale_allocations` (`TABLE_STOCK_SALE_ALLOCATIONS`):**
  - Links each `sales_invoice_items` row to the exact `supplier_product_purchases` batch(es) deducted via FIFO, storing `qty_allocated`, `qty_returned`, `unit_cost_snapshot`, and `payable_delta` with `UNIQUE(sales_invoice_item_id, purchase_id)`.
- **`supplier_payment_allocations` (`TABLE_SUPPLIER_PAYMENT_ALLOCATIONS`):**
  - Links each `supplier_transactions` payment to settled `supplier_product_purchases` batches with `UNIQUE(transaction_id, purchase_id)`.

## 3. Payment Logic & How a Sale Affects Deferred-Payment Suppliers
- **Immediate Payment (`IMMEDIATE`):**
  - On purchase recording: `payable_generated = total_cost = round2(unit_cost * qty)`.
  - Immediate paid amount (`0 <= paid <= total_cost`) is recorded as a `TYPE_PAYMENT` transaction + `supplier_payment_allocations` row.
  - Batch status becomes `PAID`, `PARTIAL`, or `UNPAID`.
- **Deferred Payment Based on Sales (`DEFERRED_ON_SALE`):**
  - On purchase recording (e.g., 20 units @ 50 DH = 1,000 DH): `payable_generated = 0.00 DH`, `sold_qty = 0`, `remaining_qty = 20`. Unsold units do **not** become payable.
  - **When a sale occurs (`SalesInvoiceDao.createSalesInvoice` → `SupplierPurchaseDao.allocateSaleFifo`):**
    1. Open batches for the product (`remaining_qty > 0`) are scanned in **FIFO** order (`purchase_millis ASC, id ASC`).
    2. For each allocated batch (`allocQty` units): `remaining_qty -= allocQty`, `sold_qty += allocQty`.
    3. If the batch's `payment_mode_snapshot` is `DEFERRED_ON_SALE`, `payable_delta = round2(allocQty * batch.unit_cost)` is added to `batch.payable_generated` (using the batch's purchase unit cost, never retail price).
    4. Example: selling 5 units @ 50 DH cost increases `payable_generated` from `0` to `250 DH`. Paying `250 DH` leaves `0 DH` due. Selling 3 more units adds `150 DH` to `payable_generated` (`400 DH - 250 DH = 150 DH` remaining).
  - **When a sale is cancelled/returned (`SalesInvoiceDao.deleteSalesInvoice(id, true)` → `SupplierPurchaseDao.reverseSaleAllocations`):**
    - Restores `remaining_qty`, decrements `sold_qty`, subtracts `payable_delta` from `payable_generated` on `DEFERRED_ON_SALE` batches, and recomputes `payment_status`.

## 4. UI Changes
- **`AddSupplierActivity` / `activity_add_supplier.xml`:** Added `rg_supplier_payment_mode` to select `IMMEDIATE` vs `DEFERRED_ON_SALE`.
- **`AddStockPurchaseActivity` / `activity_add_stock_purchase.xml`:** Guided workflow (Product → Quantity → Custom searchable Supplier picker + inline Add Supplier → Unit Cost → Payment Mode & Immediate/Deferred preview → Purchase Summary → Confirm).
- **`SupplierDetailsActivity` / `activity_supplier_details.xml` & `SupplierPurchaseAdapter`:** Displays payment mode badge, supplied/sold/unsold quantities, purchase value, currently payable, total paid, remaining balance, dedicated Purchase History (`rv_supplier_purchases`), and separate Payment History (`rv_supplier_transactions`).
- **`RecordSupplierPaymentActivity`:** Validates payments against currently payable balance (`outstandingBalance > 0`) and allocates FIFO across open payable batches via `SupplierPurchaseDao.recordSupplierPayment`.
- **`ProductDetailsActivity` / `include_product_details_body.xml` & `ProductSupplierAdapter`:** Displays "إضافة مخزون من مورّد" button and all associated suppliers with supplied/sold/remaining quantities and unit costs.

## 5. Migration Strategy & Edge Cases
- `applyV12SupplierPurchasesSchema(db)` runs idempotently on both `onCreate` and `onUpgrade` (`oldVersion < 12`), preserving all existing data and backfilling legacy `products.supplier_id` stock into initial `supplier_product_purchases` rows.
- `SupplierDao.deleteSupplier` performs soft deactivation (`is_active = 0`) whenever purchase or transaction history exists, never deleting historical records.
- `BigDecimal` (`RoundingMode.HALF_UP`, scale 2) prevents floating-point drift; negative quantities and over-payments are guarded.

## 6. Static Verification & Remaining Limitations
- Verified compilation and unit tests (`SupplierPurchaseLogicTest` + full suite) via `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks`.
- **Remaining limitation:** Android UI/device runtime flows were not executed per the static-verification-only restriction.
