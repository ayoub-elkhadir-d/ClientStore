# Invoice UI Unification, Document Selector Popup & Legacy Template Migration Audit

## 1. Root Cause of Incomplete Factures UI
- Previously, the Factures history screen was implemented as a standalone `TaxInvoicesActivity` outside `MainActivity`'s shared shell (`activity_main.xml`). As a result, it lacked the global `WavyHeaderBackgroundView`, sidebar menu button (`btn_menu`), notification badge/button, global search bar, `BottomNavigationView` / `NavigationRailView`, and `PrimaryFabHelper` FAB.
- **Fix:** Created `TaxInvoicesFragment` (`fragment_tax_invoices.xml`) implementing `MainSectionFragment` and hosted inside `MainActivity` under `R.id.nav_factures`. It now shares the exact global header, search bar, bottom navigation, and primary FAB (`PrimaryFabHelper`), and reuses `view_empty_state.xml` + standard Material 3 filter/sort buttons matching `SalesInvoicesFragment`.

## 2. Bottom Navigation & Document Selector Popup
- Kept `Bon de commande` (`R.id.nav_sales`) in `bottom_nav_menu.xml` and `NavigationRailView`.
- Tapping (or reselecting) `R.id.nav_sales` in `MainActivity.setupPrimaryNavigation()` opens a compact floating `PopupWindow` (`popup_document_selector.xml`) positioned cleanly above the bottom navigation without overlapping system bars, supporting both RTL and LTR, and dismissing on outside touch without navigating.
- The popup offers two options:
  1. **سند الطلب (`Bon de commande`)** -> switches to `R.id.nav_sales` (`SalesInvoicesFragment`).
  2. **فاتورة ضريبية (`Facture`)** -> switches to `R.id.nav_factures` (`TaxInvoicesFragment`).
- `syncNavSelection(R.id.nav_factures)` keeps `R.id.nav_sales` highlighted in the bottom navigation while marking `row_drawer_facture` active in the sidebar.

## 3. Legacy Stamped Template Source & Migration Strategy
- **Identified Source:**
  1. `DatabaseHelper.seedDefaultInvoiceTemplate(db)` (called on fresh install via `applyV7Schema(db)`) inserted `"القالب الرسمي A4"` with `show_stamp = 1`, `editor_version = 0`, and `blocks_json = ["header","client-info","table","stamp","summary","rib","footer"]`.
  2. `InvoiceTemplate` default fields had `name = "القالب الرسمي A4"`, `showStamp = true`, `editorVersion = 0`.
  3. `TemplateDao.getDefaultTemplate()` fell back to `new InvoiceTemplate()` when empty.
- **Replacement Template Source:**
  - `FactureDefaultTemplateFactory.createApprovedFacture(PaperConfig.forPreset(PaperConfig.PRESET_A4))` (`"Facture Officielle (TVA)"`, `showStamp = false`, `editorVersion = 1`, no Cachet/stamp, no thank-you footer).
- **Fresh Installation & Migration (`DATABASE_VERSION` 10 -> 11):**
  - `TABLE_INVOICE_TEMPLATES` now defines `show_stamp INTEGER DEFAULT 0` and `editor_version INTEGER DEFAULT 1`.
  - `seedDefaultInvoiceTemplate(db)` seeds `"Facture Officielle (TVA)"` with `is_default = 1`, `show_stamp = 0`, `editor_version = 1`, and `FactureDefaultTemplateFactory` JSON.
  - `applyV11ApprovedTemplateMigration(db)` preserves any existing user-selected `editor_version >= 1` default template; otherwise it detects the legacy stamped template (`editor_version = 0` with `"stamp"` in `blocks_json` or `"القالب الرسمي A4"` + `show_stamp = 1`) and replaces its default assignment with `"Facture Officielle (TVA)"` (`is_default = 1`, `show_stamp = 0`, `editor_version = 1`) without deleting user custom templates or modifying historical `tax_invoices` (`template_json_snapshot` & `store_snapshot_json` remain intact).
  - `TemplateDao.getDefaultTemplate()` fallback also constructs the approved stamp-free `FactureDefaultTemplateFactory` template.

## 4. Modified & Added Files
- **Added:**
  - `app/src/main/java/com/client/mystore/fragments/TaxInvoicesFragment.java`
  - `app/src/main/res/layout/fragment_tax_invoices.xml`
  - `app/src/main/res/layout/popup_document_selector.xml`
  - `app/src/main/res/values/ids.xml`
- **Modified:**
  - `app/src/main/java/com/client/mystore/MainActivity.java`
  - `app/src/main/java/com/client/mystore/database/DatabaseHelper.java`
  - `app/src/main/java/com/client/mystore/database/TemplateDao.java`
  - `app/src/main/java/com/client/mystore/models/InvoiceTemplate.java`
  - `app/src/main/res/values/strings.xml`
  - `INVOICE_EDITOR_TASKS.md`

## 5. Verification & Unresolved Notes
- Static build and unit tests (`:app:assembleDebug :app:testDebugUnitTest --rerun-tasks`) completed with `Build finished successfully.` and **99 passed, 0 skipped, 0 failed**.
- Per instructions, the Android application was not run, installed, or launched on an emulator/device.
