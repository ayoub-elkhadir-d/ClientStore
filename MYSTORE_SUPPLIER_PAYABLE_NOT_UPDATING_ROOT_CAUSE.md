# MyStore – Root Cause Report: Supplier Payable Not Updating After Sales

## 1. Exact Root Cause
1. **Unbatched Product Creation & Editing (`DatabaseHelper.insertProduct` / `updateProduct`):**
   - Creating or editing a product in `AddProductActivity` linked `products.supplier_id` (making `Linked products: 1` appear on `SupplierDetailsActivity`) without creating a corresponding `supplier_product_purchases` batch row. Consequently, `total_supplied_qty`, `total_sold_qty`, `total_unsold_qty`, and `total_payable` queried from `supplier_product_purchases` all returned `0`.
2. **Tax Invoice Sales Did Not Deduct Stock or Allocate Batches (`TaxInvoiceDao.insertTaxInvoice`):**
   - Creating a `TaxInvoice` (`Facture avec TVA`) persisted `tax_invoices` and `tax_invoice_items` without deducting `products.stock_quantity` or calling `SupplierPurchaseDao.allocateSaleFifo(...)`.
3. **Legacy `v12` Migration Mode Mismatch:**
   - The initial `v12` backfill marked migrated product batches as `IMMEDIATE` + `PAID` instead of reading the supplier's `payment_mode` (`DEFERRED_ON_SALE` vs `IMMEDIATE`).

## 2. Affected Java Classes
- `app/src/main/java/com/client/mystore/database/DatabaseHelper.java`
- `app/src/main/java/com/client/mystore/database/SupplierPurchaseDao.java`
- `app/src/main/java/com/client/mystore/database/SupplierDao.java`
- `app/src/main/java/com/client/mystore/database/SalesInvoiceDao.java`
- `app/src/main/java/com/client/mystore/database/TaxInvoiceDao.java`
- `app/src/main/java/com/client/mystore/SupplierDetailsActivity.java`
- `app/src/main/java/com/client/mystore/AddStockPurchaseActivity.java`
- `app/src/main/java/com/client/mystore/ProductDetailsActivity.java`

## 3. Affected Database Tables & Columns (`v14`)
- `suppliers`: `payment_mode` (`IMMEDIATE` | `DEFERRED_ON_SALE`), `is_active`.
- `supplier_product_purchases`: `supplied_qty`, `remaining_qty`, `sold_qty`, `unit_cost`, `total_cost`, `payment_mode_snapshot`, `amount_paid`, `payable_generated`, `payment_status`, `purchase_millis`.
- `stock_sale_allocations`: added `source_type` (`SALES_INVOICE` | `TAX_INVOICE`) with `UNIQUE(source_type, sales_invoice_item_id, purchase_id)`, `qty_allocated`, `qty_returned`, `unit_cost_snapshot`, `payable_delta`.
- `supplier_payment_allocations`: `transaction_id`, `purchase_id`, `allocated_amount`.

## 4. Incorrect vs. Corrected Data Flow
- **Before (Broken):** `AddProductActivity` → `products.supplier_id = S` (no batch created) → `TaxInvoiceDao` / `SalesInvoiceDao` → `allocateSaleFifo` finds 0 batches → `SupplierDetailsActivity` shows `Linked products: 1`, `Supplied: 0`, `Sold: 0`, `Payable: 0 DH`.
- **After (Fixed):**
  1. `insertProduct` / `updateProduct` / `AddStockPurchaseActivity` always materialize a `supplier_product_purchases` batch with `payment_mode_snapshot` and `unit_cost`.
  2. Both `SalesInvoiceDao.createSalesInvoice` and `TaxInvoiceDao.insertTaxInvoice` call `SupplierPurchaseDao.allocateSaleFifo(db, sourceType, invoiceId, itemId, productId, soldQty, now)`.
  3. `allocateSaleFifo` also includes a safety net: if a product has `products.supplier_id > 0` and zero batches yet, it materializes the initial batch inside the transaction before FIFO allocation.

## 5. SQL Queries Used for Supplier Statistics (`SupplierDao`)
- `total_supplied_qty = COALESCE(SUM(sp.supplied_qty), 0)`
- `total_sold_qty = COALESCE(SUM(sp.sold_qty), 0)`
- `total_unsold_qty = COALESCE(SUM(sp.remaining_qty), 0)`
- `total_purchase_value = COALESCE(SUM(sp.total_cost), 0)`
- `total_payable = COALESCE(SUM(sp.payable_generated), 0)`
- `total_paid_batches = COALESCE(SUM(sp.amount_paid), 0)`
- `outstanding_balance = MAX(0, total_payable - total_paid_batches)`

## 6. Invoice-to-Stock-Batch Allocation & Payable Calculation Logic
- Batches are queried by `product_id = ? AND remaining_qty > 0 ORDER BY purchase_millis ASC, id ASC` (FIFO).
- For each consumed batch (`allocQty`): `remaining_qty -= allocQty`, `sold_qty += allocQty`.
- If `payment_mode_snapshot == DEFERRED_ON_SALE`: `payable_delta = BigDecimal(unit_cost).multiply(allocQty)` (scale 2, `HALF_UP`), added to `payable_generated`.
- If `payment_mode_snapshot == IMMEDIATE`: `payable_delta = 0.0` (already payable at purchase time).
- Duplicate prevention: `UNIQUE(source_type, sales_invoice_item_id, purchase_id)` + explicit `SELECT COUNT(*)` guard before allocation.
- Cancellation/return: `reverseSaleAllocations` restores `remaining_qty`, decrements `sold_qty`, and subtracts `payable_delta` from `payable_generated`.

## 7. Verification & Remaining Unverified Behavior
- Added and ran `SupplierPurchaseLogicTest` (testing 10-unit deferred supplier with 3-unit + 2-unit sales → `150 DH` → `250 DH`, and 2-supplier 12-unit FIFO → `500 DH` + `80 DH`) via `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks`.
- **Remaining unverified behavior:** Live Android SQLite integration and UI rendering on an emulator/device were not executed due to the static-verification-only restriction.
