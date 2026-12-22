# MyStore Global Input Design System Audit

## 1. Complete Application-Wide Input Inventory
Audited all XML layouts and dynamic Java inputs across the project:
- **Products:** `include_add_product_form.xml` (26 `TextInputEditText` / `AutoCompleteTextView` fields), `activity_categories.xml` (1), `dialog_add_category_quick.xml` (1), `dialog_category_edit.xml` (1), `activity_barcode_scanner.xml` (1 search/manual barcode `EditText`).
- **Invoices (Factures):** `view_tax_invoice_form.xml` (18 `TextInputEditText` fields + 1 `et_tax_product_search`), `item_tax_invoice_line.xml` (5 compact inline `EditText`s), `activity_tax_invoices.xml` (`et_tax_hist_search`), `bottom_sheet_tax_customer_picker.xml` (`et_customer_picker_search`), `bottom_sheet_paper_config.xml` (3 `TextInputEditText`s).
- **Bons (Bon de commande / livraison):** `activity_create_sales_invoice.xml` (5 `EditText`s), `item_invoice_line.xml` (1 compact inline `et_line_qty`), `CreateSalesInvoiceActivity.java` (2 dynamic dialog inputs).
- **Suppliers & Customers:** `activity_add_supplier.xml` (7 `TextInputEditText`s), `activity_record_supplier_payment.xml` (2 `TextInputEditText`s), `activity_add_credit.xml` (6 `TextInputEditText` / `AutoCompleteTextView`s), `bottom_sheet_supplier_picker.xml` (`et_supplier_picker_search`).
- **Store, Settings, Auth & Purchase Receipts:** `activity_store_profile.xml` (14 `TextInputEditText`s), `activity_invoice_settings.xml` (15 `TextInputEditText`s), `activity_settings.xml` (3), `activity_password.xml` (2), `dialog_change_password.xml` (3), `dialog_password_confirm.xml` (1), `dialog_promotional_customization.xml` (4), `activity_add_invoice.xml` (7) + `AddInvoiceActivity.java` (1 dynamic dialog input).
- **Main Search & Invoice Design Editor:** `activity_main.xml` (`et_search`), `activity_invoice_designer.xml` (2), `activity_invoice_design_editor.xml` (`et_dpad_step`), `bottom_sheet_editor_text_props.xml` (`et_prop_font_size`), `dialog_editor_color_picker.xml` (1), `SavedTemplatesActivity.java` (1), `EditorTextEditDialog.java` (1), `EditorElementPropertiesSheet.java` (1), `EditorLayersBottomSheet.java` (1), `EditorTemplatesBottomSheet.java` (1), `PaperToolbarHelper.java` (1).

## 2. Shared Input Component Architecture
- **XML Styles & Drawables:**
  - `selector_input_stroke.xml`: `@color/stitch_primary` (`1.8dp`) when focused, `#CBD5E1` (`1dp`) unfocused.
  - `bg_input_box.xml`: State-aware rounded (`12dp`) drawable with `#F8FAFC` default, `#FFFFFF` + blue border on focus, `#F1F5F9` + `#E2E8F0` border when disabled.
  - `styles_stitch.xml`: `TextAppearance.Stitch.FieldLabel`, `Widget.Stitch.FormInputBox`, `Widget.Stitch.CompactInput`.
- **Global Java Helper (`FormInputDecorator.java`):**
  - `FormInputDecorator.applyToRoot(View)` runs automatically in `BaseActivity.setContentView(...)`, plus explicitly in `CreateTaxInvoiceActivity` (`view_tax_invoice_form.xml`) and `PaperConfigBottomSheet`.
  - Automatically upgrades every `TextInputLayout` (preserving IDs, `TextWatcher`s, and layout weights—even inside horizontal `LinearLayout` rows) to `12dp` rounded `#F8FAFC` boxes with `errorEnabled=true`, `hintEnabled=false`, placeholder moved to the `EditText`, and a `[16dp field-specific blue icon] Localized Label` row inserted above it.
  - `FormInputDecorator.createLabeledInput(...)` provides the same labeled + icon input container for dynamic Java dialogs (`AddInvoiceActivity`, `CreateSalesInvoiceActivity`, `SavedTemplatesActivity`, `EditorTextEditDialog`).

## 3. Label, Icon Mapping & Localization
- `FormInputDecorator.resolveIconForField(...)` maps field IDs and localized Arabic/French labels to specific icons (`ic_person`, `ic_local_shipping`, `ic_call`, `ic_location_pin`, `ic_calendar`, `ic_payments`, `ic_receipt`, `ic_qr_code_scanner`, `ic_inventory_2`, `ic_category`, `ic_lock`, `ic_store`, `ic_tune`, `ic_edit`).
- Uses existing `@string` labels and `TEXT_ALIGNMENT_VIEW_START` / `marginStart` for full Arabic RTL and French LTR support.

## 4. Compact, Search & Excluded Controls
- **Compact Table / Stepper Inputs** (`item_invoice_line.xml`, `item_tax_invoice_line.xml`, `et_dpad_step`, `et_prop_font_size`): Intentionally kept compact without tall top label rows so dynamic product rows and D-pad/font steppers remain usable on mobile screens.
- **Search Inputs** (`et_search` in `activity_main.xml`, `et_tax_hist_search`, `et_supplier_picker_search`, `et_customer_picker_search`): Retain rounded pill search styling (`bg_input_box` / `bg_search_bar_modern`), search icon, and clear button.

## 5. Modified & Added Files
- **Added:**
  - `app/src/main/java/com/client/mystore/utils/FormInputDecorator.java`
  - `app/src/main/res/drawable/bg_input_box.xml`
  - `MYSTORE_GLOBAL_INPUT_DESIGN_AUDIT.md`
- **Modified:**
  - `app/src/main/java/com/client/mystore/BaseActivity.java`
  - `app/src/main/java/com/client/mystore/CreateTaxInvoiceActivity.java`
  - `app/src/main/java/com/client/mystore/dialogs/PaperConfigBottomSheet.java`
  - `app/src/main/java/com/client/mystore/AddInvoiceActivity.java`
  - `app/src/main/java/com/client/mystore/CreateSalesInvoiceActivity.java`
  - `app/src/main/java/com/client/mystore/SavedTemplatesActivity.java`
  - `app/src/main/java/com/client/mystore/dialogs/editor/EditorTextEditDialog.java`
  - `app/src/main/res/layout/bottom_sheet_supplier_picker.xml`
  - `app/src/main/res/layout/bottom_sheet_tax_customer_picker.xml`
  - `app/src/main/res/values/styles_stitch.xml`

## 6. Verification Notes
- `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks` executed after all edits; runtime UI verification on a live device was not performed per instructions.
