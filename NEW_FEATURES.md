# New Features Specification

All features below are directly derived from the 14 inspected Google Stitch screens. No speculative features have been invented.

---

## NF-01: Analytics Executive Dashboard
- **Description:** Replaces the plain product list as the primary landing tab (`الرئيسية`) with real-time KPIs, period filtering, a sales vs. net profit spline chart, top 4 selling products, low-stock alerts, inventory valuation, supplier obligations, recent invoices, and stagnant product insights.
- **Stitch Screens:** `S-01` (`mystore_1`)
- **Models / DB Changes:** Aggregated read queries over `sales_invoices`, `sales_invoice_items`, `products`, `suppliers`, `supplier_transactions`. Optional `store_profile` for greeting/store name.
- **API Operations:** None (100% local SQLite).
- **Business Rules:**
  - Revenue = sum of completed/valid sales invoice totals for selected period.
  - COGS = sum of `(unit_cost_snapshot * quantity)` sold in period.
  - Net Profit = Revenue − COGS. Profit margin = `(Net Profit / Revenue) * 100` (handle divide-by-zero safely).
  - Deltas compare against the immediately preceding equivalent period (or selected year-over-year pair).
  - Stagnant products = active products with zero sales in a configurable window (e.g., 30 days).
  - Low stock = `stock_quantity > 0 && stock_quantity <= min_stock_alert`. Out of stock = `stock_quantity <= 0`.
- **Dependencies:** NF-02 (extended products/stock), NF-04 (suppliers), NF-05 (sales invoices), Design System.

---

## NF-02: Extended Product Catalog, Stock Tracking & Barcode
- **Description:** Expands existing `products` with inventory quantities, low-stock alert thresholds, barcode, SKU, brand, unit, linked supplier, wholesale/min price, TVA %, default discount %, storage location, expiry date, lot number, origin, material, and status flags (available in POS, returnable, 30-day expiry alert).
- **Stitch Screens:** `S-02` (`mystore_2`), `S-03` (`mystore_3`), `S-04` (`mystore_4`)
- **Models / DB Changes:**
  - `ALTER TABLE products` adding all optional extended columns + `stock_quantity`, `min_stock_alert`, `barcode`, `supplier_id` (nullable FK to `suppliers`).
  - New table `stock_movements`: `id`, `product_id`, `delta_qty`, `reason` (`ADJUSTMENT`, `SALE`, `GOODS_RECEIVED`, `RETURN`, `INITIAL`), `reference_id`, `note`, `created_at`.
  - Update `Product.java` model, `DatabaseHelper.java` (migration v6 → v7), and `LocalBackupManager` JSON/restore compatibility.
- **API Operations:** None (local SQLite; optional ML Kit Barcode Scanning on-device).
- **Business Rules:**
  - Stock cannot be decremented below 0 via quick stepper (warn user).
  - Editing stock in S-04 writes a `stock_movements` audit entry atomically.
  - Status pill derived dynamically: `0` → Out of Stock, `<= min_stock_alert` → Low Stock, else Available.
  - Unit profit = `selling_price - purchase_price` recalculated live in S-03.
  - Existing product fields (color, size, length/width/height, weight, volume, description, favorite, multi-image gallery, AI background removal) must remain intact.
- **Dependencies:** Database migration v7; NF-04 (optional `supplier_id` FK).

---

## NF-03: Barcode Scanning Integration
- **Description:** Camera-based barcode scanner triggered from Products search (`S-02`), Add/Edit Product barcode field (`S-03`), and Create Sales Invoice quick-add (`S-10`).
- **Stitch Screens:** `S-02`, `S-03`, `S-10`
- **Models / DB Changes:** Uses `products.barcode` index for instant lookup.
- **API Operations:** On-device ML Kit Barcode Scanning (new Gradle dependency required).
- **Business Rules:**
  - In `S-02`: populates search field and filters matching product.
  - In `S-03`: populates `barcode` field (warn if duplicate barcode exists on another product).
  - In `S-10`: immediately looks up product and adds/increments it as a line item (or notifies not found).
- **Dependencies:** NF-02 (`barcode` column), camera permission handling.

---

## NF-04: Supplier Management & Credit Payment Ledger
- **Description:** Full supplier directory, KPIs, supplier detail profile, linked products performance (stock/sold/remaining), transaction history ledger (goods received, linked sales, payments made), and record payment screen with quick amount chips, payment method, and optional receipt photo.
- **Stitch Screens:** `S-05` (`mystore_5`), `S-06` (`mystore_6`), `S-07` (`mystore_7`), `S-08` (`mystore_8`)
- **Models / DB Changes:**
  - New table `suppliers`: `id`, `full_name` (NOT NULL), `phone` (NOT NULL), `company_name`, `address`, `extra_contact`, `payment_term`, `notes`, `created_at`.
  - New table `supplier_transactions`: `id`, `supplier_id` (FK), `type` (`GOODS_RECEIVED`, `PAYMENT`, `LINKED_SALE_INFO`), `amount`, `payment_method` (`CASH`, `BANK_TRANSFER`, `CHECK`), `transaction_date`, `transaction_millis`, `note`, `receipt_image_path`, `running_balance`, `created_at`.
  - New POJOs: `Supplier.java`, `SupplierTransaction.java`.
- **API Operations:** None (local SQLite + internal storage for receipt photos + `tel:` dialer intent).
- **Business Rules:**
  - Outstanding balance = `SUM(GOODS_RECEIVED) - SUM(PAYMENT)`.
  - Payment status pill: `balance <= 0` → Paid, `paid > 0 && balance > 0` → Partial, `paid == 0 && balance > 0` → Unpaid.
  - Payment amount validation: `amount > 0` and `amount <= outstanding` (unless explicit confirmation for overpayment/advance).
  - Recording a payment atomically inserts a `supplier_transactions` row and recalculates supplier balance.
  - Receipt images stored in app-internal `supplier_receipts/` folder and included in `LocalBackupManager` ZIP.
- **Dependencies:** Database migration v7, Design System, shared Image Picker utility.

---

## NF-05: Sales Invoices & Quick POS Builder (Bon de Commande)
- **Description:** Creates, lists, searches, filters, views, shares, and exports line-item **sales invoices** (completely separate from existing photo-based purchase receipts in `invoices`). Supports pricing modes (Standard, Retail, Wholesale), fixed or percentage discounts scoped to all or selected items, live Bon de Commande preview, and automatic stock deduction.
- **Stitch Screens:** `S-09` (`mystore_9`), `S-10` (`mystore_10`), `S-12` (`mystore_bon_de_livreson`)
- **Models / DB Changes:**
  - New table `sales_invoices`: `id`, `invoice_number` (UNIQUE, e.g. `INV-2049`), `customer_name`, `customer_phone`, `customer_code`, `customer_ice`, `customer_address`, `status` (`PAID`, `PARTIAL`, `UNPAID`), `payment_method`, `pricing_mode` (`STANDARD`, `RETAIL`, `WHOLESALE`), `subtotal_original`, `discount_type` (`FIXED`, `PERCENT`), `discount_value`, `discount_amount`, `discount_scope` (`ALL`, `SELECTED`), `tax_rate`, `tax_amount`, `total_net`, `amount_paid`, `created_at_millis`, `created_at_label`, `notes`.
  - New table `sales_invoice_items`: `id`, `sales_invoice_id` (FK CASCADE), `product_id` (nullable FK), `product_name_snapshot`, `unit_price_standard`, `unit_price_applied`, `unit_cost_snapshot`, `quantity`, `line_total`, `discount_eligible`.
  - New POJOs: `SalesInvoice.java`, `SalesInvoiceItem.java`.
- **API Operations:** Android `PdfDocument` API (local PDF export) + Android `Intent.ACTION_SEND` + `FileProvider` (share) + `PrintManager` (print).
- **Business Rules:**
  - Creating an invoice runs inside a SQLite transaction: inserts `sales_invoices`, inserts `sales_invoice_items`, deducts `products.stock_quantity` for linked products, and appends `stock_movements` (`SALE`).
  - Subtotal, discount, tax, and net total recalculated deterministically using the same rules as `S-10`.
  - Saving a `unit_cost_snapshot` ensures historical profit/COGS on the Dashboard remains accurate even if a product's purchase price changes later.
  - Serial invoice numbering is auto-incremented from `store_profile` settings (e.g. `INV-XXXX` or `FAC-YYYY-XXXXX`).
- **Dependencies:** NF-02 (products & stock deduction), Store Profile settings, PDF/Print helper.

---

## NF-06: Moroccan A4 Legal Invoice Template Designer & Full Preview (`FACTURE`)
- **Description:** Visual editor and full-page A4 preview for Moroccan French-language legal invoices (`FACTURE`, `dir="ltr"`, `DH`) with customizable header, business name, columns (`TVA %`, `Réf`, `Remise`, `Description`), logo & rotated stamp upload, bank/RIB footer block, alignment/lock/reorder controls, undo/redo, saved templates, Print, PDF, and Share.
- **Stitch Screens:** `S-13` (`mystore_factur`), `S-14` (`mystore_facture`), `S-11` drawer links (`تصميم الفاتورة`, `القوالب المحفوظة`)
- **Models / DB Changes:**
  - New table `invoice_templates`: `id`, `name`, `is_default`, `paper_size` (`A4`), `theme_preset`, `show_logo`, `show_stamp`, `stamp_image_path`, `stamp_rotation`, `show_col_tva`, `show_col_ref`, `show_col_remise`, `show_col_desc`, `show_rib`, `bank_name`, `rib_number`, `blocks_json` (order, alignment, lock state), `updated_at`.
  - New POJO: `InvoiceTemplate.java`.
- **API Operations:** Android `PdfDocument` (A4 595×842 pt), `PrintManager`, `FileProvider` sharing.
- **Business Rules:**
  - A4 canvas renders strictly `LTR` with French legal labels (`FACTURE`, `Désignation`, `Qté`, `Prix TTC`, `Total TTC`, `Total H.T`, `Montant TVA`, `Total T.T.C`, `RC`, `IF`, `TP`, `ICE`, `RIB`).
  - Fixes Stitch prototype bug where `[data-block="rib"]` was omitted from the DOM.
  - Undo/Redo maintains an in-memory history stack of template state snapshots.
  - Default template is seeded on first launch.
- **Dependencies:** NF-05 (`SalesInvoice` data binding), NF-07 (`store_profile` legal details).

---

## NF-07: Store Profile, Legal Info & Invoice Settings
- **Description:** Central store identity powering the Dashboard greeting/badge (`S-01`), Navigation Drawer (`S-11`), Bon de Commande header (`S-10`, `S-12`), and Moroccan A4 `FACTURE` legal footer (`S-13`, `S-14`).
- **Stitch Screens:** `S-01`, `S-10`, `S-11`, `S-12`, `S-13`, `S-14`
- **Models / DB Changes:** New `store_profile` single-row table (or structured `SharedPreferences` via `StoreProfileManager`): `store_name`, `owner_name`, `tagline`, `address`, `phone`, `email`, `logo_path`, `ice`, `rc`, `if_number`, `tp_number`, `is_vat_registered`, `default_tva_rate`, `bank_name`, `rib_number`, `invoice_prefix`, `next_invoice_serial`.
- **API Operations:** None.
- **Business Rules:** Defaults safely to sensible empty/app-name values if not yet configured by the user.

---

## NF-08: Unified 5-Tab Bottom Navigation, Redesigned Drawer & More Hub
- **Description:** Transitions app navigation to the Stitch 5-tab bottom navigation (`الرئيسية`, `المبيعات`, `المنتجات`, `الموردون`, `المزيد`) plus the expandable RTL drawer (`S-11`), while keeping **all preserved existing features** (Credit Ledger, Purchase Receipts, Categories, Backup, Backup History, Settings, Security) cleanly reachable.
- **Stitch Screens:** `S-01`, `S-02`, `S-04`, `S-05`, `S-07`, `S-09`, `S-11`, `S-12`
- **Models / DB Changes:** None (uses existing counters from DB).
- **Business Rules:**
  - All primary screens extend `BaseActivity` so Auth & Mandatory Update gates stay enforced.
  - Wide-screen (`w600dp+`) devices swap the bottom bar for a `NavigationRailView` preserving existing tablet responsiveness.
  - Notification bell badge combines overdue/due-today credit reminders + low-stock/out-of-stock product alerts.
