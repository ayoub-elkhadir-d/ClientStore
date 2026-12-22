# Implementation Plan — MyStore Stitch UI/UX Upgrade

> **Status:** Planning Phase Complete — **No source code modified yet.**
> **Strategy:** Incremental, milestone-driven upgrade preserving 100% of existing features (Auth Gate, Mandatory Update Gate, App Lock, Credit Ledger, Purchase Receipts, Multi-image/AI BG Removal, Local & Google Drive Backup, RTL, Tablet layouts).

---

## 1. Architectural Approach

Rather than a risky big-bang rewrite, we will upgrade `com.client.mystore` in **8 sequential milestones** while keeping the app compiling and runnable after each milestone:

1. **Preserve Java + Material 3 XML** (consistent with existing codebase, zero Kotlin/Compose migration overhead, full reuse of `BaseActivity`, `ThemeManager`, `DatabaseHelper`, and existing tests).
2. **Keep existing `invoices` table untouched** (photo-based purchase receipts) and add dedicated `sales_invoices` + `sales_invoice_items` tables for Stitch sales invoices.
3. **Add SQLite migration v6 → v7** with full backward compatibility for existing data and backups (`LocalBackupManager` updated alongside schema).
4. **Decompose `MainActivity`** into clean tab `Fragment`s (`DashboardFragment`, `SalesInvoicesFragment`, `ProductsFragment`, `SuppliersFragment`, `MoreHubFragment`) hosted inside a unified 5-tab navigation shell + redesigned RTL drawer (`S-11`).
5. **Isolate LTR Moroccan A4 legal invoice rendering** (`FACTURE`, `DH`, `dir="ltr"`) from the global Arabic RTL (`د.م`, `dir="rtl"`) application UI.

---

## 2. Milestones & Delivery Sequence

### Milestone 1 — Design System & Shared UI Foundation
- Add Stitch design tokens (`colors.xml`, `values-night/colors.xml`, `dimens.xml`, typography styles for Cairo / Tajawal / Spline Sans Mono or bundled fonts, button/card/chip/status-pill styles, colored KPI elevation drawables).
- Build reusable custom views / shared XML components (KPI card, status badge pill, empty state block, bottom nav bar style, expandable accordion header).
- Preserve Dark Mode and existing custom theme switcher compatibility.

### Milestone 2 — Database Schema v7, Models & Backup Continuity
- Add `StoreProfileManager` (store identity, ICE/RC/IF/TP, TVA, bank/RIB, invoice serial counter).
- Upgrade `DatabaseHelper` from **v6 → v7**:
  - Extend `products` table (barcode, stock_quantity, min_stock_alert, supplier_id, SKU, brand, unit, wholesale/min price, TVA, discount, storage, expiry, lot, origin, material, flags).
  - Create `stock_movements`, `suppliers`, `supplier_transactions`, `sales_invoices`, `sales_invoice_items`, `invoice_templates`.
- Add POJOs: `Supplier`, `SupplierTransaction`, `SalesInvoice`, `SalesInvoiceItem`, `StockMovement`, `InvoiceTemplate`.
- Update `LocalBackupManager` ZIP export/restore to include new tables and media folders (`supplier_receipts/`, `store_assets/`).
- Write unit tests for migration, balance math, stock movements, and backup round-trip.

### Milestone 3 — Unified Navigation Shell & Preserved Feature Hub
- Configure 5-tab `bottom_nav_menu.xml` (`الرئيسية`, `المبيعات`, `المنتجات`, `الموردون`, `المزيد`) + `w600dp` `NavigationRailView`.
- Redesign RTL Navigation Drawer (`S-11`) with store header, expandable `الفواتير` accordion, and preserved links (Credit Ledger, Purchase Receipts, Categories, Backup, Backup History, Settings, Security).
- Build `MoreHubFragment` hosting clean entry cards to all preserved features (`Credit`, `Purchase Receipts`, `Categories`, `Backup`, `Backup History`, `Settings`, `Security`, `Store Profile`, `Invoice Templates`).
- Keep `AuthGateActivity`, `MandatoryUpdateActivity`, `PasswordActivity`, and `BaseActivity` gate enforcement untouched.

### Milestone 4 — Products Module Redesign & Barcode Scanner (`S-02`, `S-03`, `S-04`)
- Add ML Kit Barcode Scanning dependency + `BarcodeScannerActivity`.
- Upgrade `ProductsFragment` (`S-02`) with barcode scan, status filter dropdown, sort dropdown, stock badges, supplier display, while preserving favorites & multi-select delete.
- Upgrade `AddProductActivity` (`S-03`) with Stitch card layout, barcode scan, initial stock & low-stock alert, supplier picker modal, live profit badge, and 4 collapsible optional detail accordions — preserving multi-image camera/gallery and AI background removal.
- Upgrade `ProductDetailsActivity` (`S-04`) with inline stock `-`/`+` adjustment stepper (recording `stock_movements`), extended specs accordions, supplier card, product sales summary — preserving purchase-price masking, zoom gallery, and promotional poster share.

### Milestone 5 — Suppliers Module & Credit Ledger (`S-05`, `S-06`, `S-07`, `S-08`)
- Build `SuppliersFragment` (`S-05`) with search, balance filter chips, KPI strip, supplier cards, and `tel:` call action.
- Build `AddSupplierActivity` (`S-06`) for create/edit supplier.
- Build `SupplierDetailsActivity` (`S-07`) with hero card, 4 KPIs, linked products stats, and financial transaction ledger (goods received, linked sales, payments).
- Build `RecordSupplierPaymentActivity` (`S-08`) with live remaining balance preview, quick amount chips, payment method selector, date picker, optional receipt image attach/preview, and payment history.

### Milestone 6 — Sales Invoices & Quick POS (`S-09`, `S-10`, `S-12`)
- Build `SalesInvoicesFragment` (`S-09`) with search, status chips, date range filter dropdown, 2×2 KPI strip, print/view actions, and FAB/button to create new invoice.
- Build `CreateSalesInvoiceActivity` (`S-10`) with auto serial number, optional client info, product search + barcode scan + inline add, editable line-item table, pricing mode (`STANDARD`/`RETAIL`/`WHOLESALE`), discount (`FIXED`/`PERCENT`, `ALL`/`SELECTED`), live Bon de Commande preview, sticky footer, and transactional stock deduction.
- Build `SalesInvoiceDetailsActivity` (`S-12`) with status hero, Bon de Commande document card, discount breakdown, Share, and PDF Export.
- Build shared `PdfDocument` + `PrintManager` + `FileProvider` helper.

### Milestone 7 — Moroccan A4 Legal Invoice Designer & Preview (`S-13`, `S-14`)
- Build `InvoiceSettingsActivity` & `SavedTemplatesActivity` (referenced by `S-11`).
- Build `InvoiceDesignerActivity` (`S-13`) with LTR A4 canvas (6 blocks + fixed `RIB` block), selection handles, lock/align/reorder controls, undo/redo stack, and 4-tab tool dock (Element, Columns, Logo & Stamp, RIB & Bank).
- Build `InvoiceFullPreviewActivity` (`S-14`) with clean LTR A4 rendering, Print, PDF Export, and Share actions.

### Milestone 8 — Executive Analytics Dashboard, Notifications & Polish (`S-01`)
- Build `DashboardFragment` (`S-01`) with manager header, notification bell badge (low-stock + credit due alerts), 7 period filter chips + custom range/year compare panel, 2×2 KPI cards, 2×2 quick actions, custom Canvas dual spline area chart (`يومي`/`أسبوعي`/`شهري`/`سنوي`), top 4 products, low-stock alerts with reorder jump, inventory value & supplier obligations cards, recent invoices, and stagnant products chips.
- Add `NotificationsSheet` / screen combining low-stock/out-of-stock alerts and existing credit due-date reminders.
- Final regression check: run all existing auth/update unit tests, new unit tests, verify dark mode, RTL/LTR isolation, tablet `w600dp` layouts, and backup/restore end-to-end.

---

## 3. Quality Gates & Verification Strategy

- Every milestone must compile cleanly (`:app:assembleDebug`) and pass existing unit tests (`:app:testDebugUnitTest`).
- Before starting Milestone 4+, verify migration from a real v6 SQLite database snapshot preserves all categories, products, images, credits, purchase receipts, and backup history without data loss.
- Manual QA checklist across: fresh install, returning authorized user, app lock enabled, dark mode, small phone, tablet (`w600dp`), offline mode.
