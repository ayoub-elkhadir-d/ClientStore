# MyStore – Supplier Payable Calculation, FIFO Allocation & Multi-Supplier Stock Management Report

## 1. Root Causes of Missing Supplier Balance Updates
1. **Tax Invoices (`TaxInvoiceDao.insertTaxInvoice`) did not deduct stock or allocate supplier batches:**
   - Creating a Tax Invoice (`Facture avec TVA`) previously inserted `tax_invoices` and `tax_invoice_items` without updating `products.stock_quantity`, logging `stock_movements`, or calling `SupplierPurchaseDao.allocateSaleFifo(...)`.
2. **Initial Product Creation (`DatabaseHelper.insertProduct`) did not create a purchase batch:**
   - Creating a new product in `AddProductActivity` with initial stock (e.g. `20` units) and a linked deferred-payment supplier only set `products.supplier_id` without inserting a `supplier_product_purchases` batch row. As a result, FIFO sale allocation found `0` batches when selling that product.
3. **Line Item ID Isolation (`source_type`):**
   - `stock_sale_allocations` needed `source_type` (`SALES_INVOICE` vs `TAX_INVOICE`) in its uniqueness constraint `UNIQUE(source_type, sales_invoice_item_id, purchase_id)` so tax invoices and sales invoices never collide or double-count payables.

## 2. Invoice-to-Supplier Transaction Flow & Concrete Example
- **Example (3-Unit Sale from a Deferred-Payment Supplier):**
  1. **Setup:** Supplier 1 (`payment_mode = DEFERRED_ON_SALE`) supplies `20` units of Product A at `50 DH` unit cost (`total_cost = 1,000 DH`). Initial batch state: `supplied_qty = 20`, `remaining_qty = 20`, `sold_qty = 0`, `payable_generated = 0.00 DH`.
  2. **Sale (`3` units via `SalesInvoiceDao.createSalesInvoice` or `TaxInvoiceDao.insertTaxInvoice`):**
     - Product stock decreases by `3` (`20 → 17`).
     - `SupplierPurchaseDao.allocateSaleFifo` selects the oldest open batch (`remaining_qty > 0`, ordered by `purchase_millis ASC, id ASC`), deducts `3` from `remaining_qty` (`17` left), increments `sold_qty` (`3`), and computes `payable_delta = BigDecimal(50.00) * 3 = 150.00 DH`.
     - `batch.payable_generated` updates from `0.00 DH` to `150.00 DH`, and `stock_sale_allocations` records `(source_type, invoice_id, item_id, product_id, purchase_id, supplier_id, qty_allocated=3, unit_cost_snapshot=50.00, payable_delta=150.00)`.
     - Invoice total remains based on the product's retail selling price, completely independent of the `150.00 DH` supplier payable.
     - `SupplierDetailsActivity` and `SupplierDao` immediately reflect `total_sold_qty = 3`, `total_unsold_qty = 17`, `total_payable = 150.00 DH`, and `outstanding_balance = 150.00 DH`.

## 3. FIFO Multi-Supplier Allocation, Immediate Payment & Reversals
- **Multi-Supplier FIFO:** Selling `12` units across Supplier 1 (`10 @ 50 DH`) and Supplier 2 (`15 @ 45 DH`) allocates `10` units (`500 DH`) to Supplier 1 and `2` units (`90 DH`) to Supplier 2.
- **Immediate Payment (`IMMEDIATE`):** `payable_generated = total_cost` at purchase time; selling units deducts `remaining_qty` and increments `sold_qty` without adding another payable (`payableDelta = 0.0`).
- **Cancellation / Return (`deleteSalesInvoice` / `deleteTaxInvoice`):** Calls `SupplierPurchaseDao.reverseSaleAllocations`, restoring `remaining_qty`, decrementing `sold_qty`, and subtracting `payable_delta` from `payable_generated` on `DEFERRED_ON_SALE` batches.
- **Duplicate Prevention:** Guarded by `UNIQUE(source_type, sales_invoice_item_id, purchase_id)` and an explicit pre-check in `allocateSaleFifo`.
- **Manual Stock Subtraction (`subtractStockAdjustment`):** Deducts `products.stock_quantity` (clamped at `0`), logs `StockMovement(REASON_ADJUSTMENT)`, and reduces `remaining_qty` FIFO without incrementing `sold_qty` or creating any payable.

## 4. Database Migration (`DatabaseHelper` v12 → v13) & UI Improvements
- **`DatabaseHelper` v13:** Added `source_type` to `stock_sale_allocations` with unique index `(source_type, sales_invoice_item_id, purchase_id)` and idempotently backfilled any un-batched `products.supplier_id` stock respecting the supplier's `payment_mode`. Auto-creates initial batch in `insertProduct`.
- **`AddStockPurchaseActivity`:** Supports both **Add Stock** (choosing from existing suppliers already linked to the product OR picking/creating another supplier) and **Subtract Stock** (with reason and zero false payables).
- **`ProductDetailsActivity` & `ProductSupplierAdapter`:** Displays all suppliers linked to the product with payment mode, supplied/sold/remaining quantities, unit cost, and outstanding payable.
- **`SupplierDetailsActivity` & `SupplierPurchaseAdapter`:** Displays full financial KPIs (supplied value, supplied/sold/unsold quantities, payable, paid, remaining) and separated Purchases & Payments histories.

## 5. Verification
- Verified with `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks`.
- No emulator launch, app installation, or Run/Debug session was executed.
