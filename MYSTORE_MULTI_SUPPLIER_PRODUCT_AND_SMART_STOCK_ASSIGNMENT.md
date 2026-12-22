# MyStore – Multi-Supplier Product & Smart Stock Assignment Report

## 1. Existing Single-Supplier Limitation
- Previously, `AddProductActivity` and `include_add_product_form.xml` exposed only a single `selectedSupplierId` field with a replace/clear control (`tv_selected_supplier_name` / `btn_clear_supplier`). Selecting a new supplier overwrote the previous one, and editing `etStockQuantity` silently overwrote `products.stock_quantity` without creating a supplier purchase batch or distinguishing increases from decreases.

## 2. Corrected Many-to-Many Database Relationship (`DatabaseHelper` v15)
- Added `product_suppliers` (`TABLE_PRODUCT_SUPPLIERS`) with `UNIQUE(product_id, supplier_id)` and `is_active` soft-unlink flag.
- Backfilled in `applyV15ProductSuppliersMigration` from both `products.supplier_id` and `supplier_product_purchases`.
- `SupplierPurchaseDao.linkProductSupplier` adds a supplier without replacing existing ones; `unlinkProductSupplier` sets `is_active = 0` after explicit confirmation while preserving all suppliers, historical purchases, stock batches, sales allocations, and payment records.

## 3. Edit Product Multi-Supplier UI (`include_add_product_form.xml`, `EditProductSupplierAdapter`)
- Replaced single-supplier UI with **"الموردون المرتبطون بهذا المنتج"** (`rv_prod_suppliers`), visible supplier count badge (`tv_prod_suppliers_count`), empty state (`tv_prod_no_suppliers`), **"+ إضافة مورّد"** (`SupplierPickerBottomSheet`), and **"+ مورد جديد"** (`AddSupplierActivity`).
- Each row shows supplier name, phone, payment method pill, latest purchase price, remaining stock quantity, and an explicit remove button with confirmation.

## 4. Smart Stock-Addition Supplier Selection (`AddProductActivity`)
Calculates `stockDelta = finalStockQty - previousStock` before saving:
- **`stockDelta == 0`:** Updates product metadata only; no purchase, movement, or balance change.
- **`stockDelta < 0`:** Calls `purchaseDao.subtractStockAdjustment(editProductId, -stockDelta, ...)` (stock adjustment only, no purchase or deferred payable created).
- **`stockDelta > 0`:**
  - **Case A (0 associated suppliers):** Prompts user via `SupplierPickerBottomSheet` to select/create a supplier before attributing `+stockDelta`; cancelling preserves the entered quantity and re-enables Save.
  - **Case B (1 associated supplier):** Automatically assigns `+stockDelta` to that supplier without any selection dialog and creates a new `supplier_product_purchases` batch.
  - **Case C (2+ associated suppliers):** Opens a BottomSheet asking **"من هو المورد الذي زودك بهذه الكمية؟"** listing all associated suppliers with phone, payment mode, previous price, and remaining qty. The entire `+stockDelta` is recorded as a new batch under the chosen supplier while preserving all other suppliers and historical batches.

## 5. Verification & Modified Files
- Modified: `DatabaseHelper.java`, `SupplierPurchaseDao.java`, `SupplierPickerBottomSheet.java`, `AddProductActivity.java`, `include_add_product_form.xml`.
- Created: `EditProductSupplierAdapter.java`, `item_edit_product_supplier.xml`.
- Verified compilation and unit tests via `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks`. No emulator, app installation, or Run/Debug session was executed.
