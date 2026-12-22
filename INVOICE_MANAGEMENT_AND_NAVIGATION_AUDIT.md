# Invoice Management, Custom Templates, Navigation & Rendering Audit

## 1. Summary of Changes
1. **Dedicated Invoice History (`Factures`):** Added `TaxInvoicesActivity` + `TaxInvoiceAdapter` + `TaxInvoiceDetailsActivity` reading exclusively from `tax_invoices` (`TaxInvoiceDao`). Supports search by invoice number or customer name, payment status & date filtering, newest/oldest sorting, and Print/PDF/Image/Share actions.
2. **Historical Snapshot Isolation:** `TaxInvoiceDetailsActivity` renders saved invoices using their stored `store_snapshot_json`, `store_visibility_json`, `template_json_snapshot`, and `customer_*` columns so historical Factures remain unchanged when store settings or default templates change.
3. **Custom Invoice Templates Library (`Modèles de factures`):** Upgraded `SavedTemplatesActivity` and `TemplateDao` with thumbnail previews, paper format + modification timestamp metadata, default-first ordering, single-default enforcement, non-empty name validation, system template (`id = 1`) and default template deletion protection, and a **"استعادة الأصلي"** (Restore Default) action. `InvoiceDesignEditorActivity` now includes a `"تعيين كقالب افتراضي للفواتير الجديدة"` option when saving new templates.
4. **Facture vs. Bon de commande Separation & Sidebar Cleanup:**
   - Main bottom navigation retains `Bon de commande` (`nav_sales`, updated `strings.xml`).
   - Creating a document from `SalesInvoicesFragment` prompts an explicit choice between `Bon de commande` (`CreateSalesInvoiceActivity`) and `Facture (مع TVA)` (`CreateTaxInvoiceActivity`).
   - Sidebar (`layout_drawer_content.xml` + `MainActivity`) routes `Factures` (`row_drawer_facture`) to `TaxInvoicesActivity`, adds `Modèles de factures` (`row_drawer_invoice_templates`) to `SavedTemplatesActivity`, and removes the obsolete `row_drawer_invoice_design` and bottom `row_drawer_invoice_settings` entries.
5. **Removed Unnecessary Layout Button:** Removed `btn_preview_customize_layout` (`"تخطيط"`) from `view_tax_invoice_preview.xml` and `CreateTaxInvoiceActivity`.
6. **Footer Text Overlap Fix:**
   - `FactureDefaultTemplateFactory`: Increased `legalFooter` height (`44f` -> `60f`), `footerY` clearance (`h - m - 70f`), and `lineSpacingMult` (`1.25f`), and `totals.tva_summary` `lineSpacingMult` (`1.2f`).
   - `InvoiceCanvasRenderer.drawTextBox`: Enforced minimum `1.05f` line spacing and `Math.max(8, Math.round(innerW))` wrapping with `setIncludePad(true)`.
   - `TaxInvoiceDocumentGenerator`: Added `1.15f` line spacing in `buildLayout` and increased footer inter-line spacing in `drawOrMeasureFooter`.
7. **Safe Font-Size Controls & Crash Fix:**
   - Fixed `IllegalStateException` in `EditorTextPropertiesSheet` caused by passing fractional font sizes (e.g., `7.8f` on `footer.legal`) to a Material `Slider` with `stepSize="1"` by snapping all `Slider.setValue(...)` calls via `snapToStep(...)`.
   - Added `-` / `+` buttons and direct numeric `EditText` (`6`–`72` pt) in `bottom_sheet_editor_text_props.xml` & `EditorTextPropertiesSheet`, automatic `StaticLayout` bounding-box height recalculation (`recalculateTextBounds`), and Undo/Redo commit integration in `InvoiceDesignEditorActivity`.

## 2. Modified & Added Files
- **New Files:**
  - `app/src/main/java/com/client/mystore/TaxInvoicesActivity.java`
  - `app/src/main/java/com/client/mystore/TaxInvoiceDetailsActivity.java`
  - `app/src/main/java/com/client/mystore/adapters/TaxInvoiceAdapter.java`
  - `app/src/main/res/layout/activity_tax_invoices.xml`
  - `app/src/main/res/layout/activity_tax_invoice_details.xml`
  - `app/src/main/res/layout/item_tax_invoice.xml`
- **Modified Files:**
  - `app/src/main/AndroidManifest.xml`
  - `app/src/main/java/com/client/mystore/MainActivity.java`
  - `app/src/main/java/com/client/mystore/fragments/SalesInvoicesFragment.java`
  - `app/src/main/java/com/client/mystore/SavedTemplatesActivity.java`
  - `app/src/main/java/com/client/mystore/CreateTaxInvoiceActivity.java`
  - `app/src/main/java/com/client/mystore/InvoiceDesignEditorActivity.java`
  - `app/src/main/java/com/client/mystore/database/TemplateDao.java`
  - `app/src/main/java/com/client/mystore/dialogs/editor/EditorTextPropertiesSheet.java`
  - `app/src/main/java/com/client/mystore/utils/editor/FactureDefaultTemplateFactory.java`
  - `app/src/main/java/com/client/mystore/utils/editor/InvoiceCanvasRenderer.java`
  - `app/src/main/java/com/client/mystore/utils/TaxInvoiceDocumentGenerator.java`
  - `app/src/main/res/layout/layout_drawer_content.xml`
  - `app/src/main/res/layout/activity_saved_templates.xml`
  - `app/src/main/res/layout/view_tax_invoice_preview.xml`
  - `app/src/main/res/layout/bottom_sheet_editor_text_props.xml`
  - `app/src/main/res/values/strings.xml`
  - `app/src/test/java/com/client/mystore/dialogs/editor/EditorToolsTest.java`
  - `INVOICE_EDITOR_TASKS.md`

## 3. Database & Persistence Notes
- No destructive schema changes were required. Existing `tax_invoices`, `tax_invoice_items`, `sales_invoices`, `sales_invoice_items`, and `invoice_templates` tables and records remain intact.
- `TaxInvoiceDao` already persists `store_snapshot_json`, `store_visibility_json`, and `template_json_snapshot` per saved Facture.
- `TemplateDao` enforces single-default persistence (`COL_TPL_IS_DEFAULT DESC, COL_TPL_UPDATED_AT DESC`), non-empty names, and protection against deleting `id = 1` or the active default template.

## 4. Verification & Remaining Notes
- Static build & unit test command `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks` succeeded (`Build finished successfully.`, **99 passed, 0 skipped, 0 failed**).
- Per instructions, the Android application was not run, installed, or launched on an emulator/device; runtime UI verification remains for user-authorized testing.
