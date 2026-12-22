# MyStore Global Custom Select / Dropdown Component Audit

## 1. Audited Dropdown & Selection Locations
- **Add / Edit Product (`include_add_product_form.xml` + `AddProductActivity.java`):**
  - `spinner_category` (Category — full-width, searchable when >= 8 options)
  - `actv_product_currency` (Currency — compact/simple)
  - `spinner_size` (Size — simple)
  - `spinner_unit` (Sale Unit — simple)
  - `spinner_weight_unit`, `spinner_volume_unit`, `spinner_length_unit`, `spinner_width_unit`, `spinner_height_unit` (Compact unit selectors)
- **Credits (`activity_add_credit.xml` + `AddCreditActivity.java`):**
  - `actv_currency` (Currency dropdown)
- **Purchase Receipts (`activity_add_invoice.xml` + `AddInvoiceActivity.java`):**
  - `actv_category` (Invoice Category — searchable when >= 8 options)
  - `actv_currency` (Currency dropdown)
- **Tax Invoices / Factures (`CreateTaxInvoiceActivity.java` + `TaxInvoiceItemAdapter.java`):**
  - Payment Method selector (`showPaymentMethodMenu`)
  - Payment Status selector (`showPaymentStatusMenu`)
  - Per-line VAT Rate selector (`btnVat` in `TaxInvoiceItemAdapter`)
  - Customer Picker (`TaxCustomerPickerBottomSheet` — rich searchable BottomSheet with Name, ICE, Code, Phone)
- **Suppliers (`SuppliersFragment.java` + `SupplierPickerBottomSheet.java`):**
  - Filter selector (`showFilterMenu`)
  - Sort selector (`showSortMenu`)
  - Supplier Picker (`SupplierPickerBottomSheet` — rich searchable BottomSheet)

## 2. Shared Component Architecture
- **`bg_select_box.xml`:** Rounded (`12dp`) closed-state drawable with `#F8FAFC` background, `#CBD5E1` border (`@color/stitch_primary` on press, `#F1F5F9` when disabled), and trailing `ic_expand_more` dropdown arrow.
- **`popup_custom_select.xml` & `item_custom_select_option.xml`:** Rounded (`18dp`) floating `MaterialCardView` with `10dp` elevation, optional title, optional search box (`et_select_popup_search` shown automatically for `>= 8` items), scrollable `RecyclerView`, empty-results state, and option rows with icon, title, subtitle, `#EFF6FF` active pill highlight, primary-blue bold text, and `ic_check` checkmark.
- **`CustomSelectPopup.java`:** Smart width/position calculation (compact `192dp`–`236dp` for short lists like Currency/VAT/Unit/Filter/Sort; `matchAnchorWidth` for wide selectors like Category), opens below or above anchor based on available screen space, supports Arabic RTL and French LTR, and dismisses cleanly on outside tap without altering selection.
- **`CustomSelectDecorator.java`:** Invoked automatically via `FormInputDecorator.applyToRoot(...)` in `BaseActivity.setContentView(...)` and `CreateTaxInvoiceActivity`/`PaperConfigBottomSheet`:
  - Intercepts `Spinner` touch `ACTION_UP` to show `CustomSelectPopup` populated from `spinner.getAdapter()` and updates `spinner.setSelection(...)` natively.
  - Converts `AutoCompleteTextView` inside `ExposedDropdownMenu` to non-editable click/end-icon triggers opening `CustomSelectPopup` populated from `actv.getAdapter()`.

## 3. Controls Intentionally Preserved As-Is
- `SupplierPickerBottomSheet`, `TaxCustomerPickerBottomSheet`, `SalesInvoicesFilterBottomSheet`, `SalesInvoicesSortBottomSheet`, `ProductsViewModeBottomSheet`, `ProductsFilterBottomSheet`: Already custom BottomSheets with rich multi-field rows/search/date pickers.
- Overflow action `⋮` menus (`SalesInvoiceAdapter`, `TaxInvoiceAdapter`, `InvoiceDesignEditorActivity` more menu): Action menus rather than form selection fields.

## 4. Modified & Added Files
- **Added:**
  - `app/src/main/java/com/client/mystore/utils/CustomSelectPopup.java`
  - `app/src/main/java/com/client/mystore/utils/CustomSelectDecorator.java`
  - `app/src/main/res/layout/popup_custom_select.xml`
  - `app/src/main/res/layout/item_custom_select_option.xml`
  - `app/src/main/res/drawable/bg_select_box.xml`
  - `MYSTORE_GLOBAL_SELECT_COMPONENT_AUDIT.md`
- **Modified:**
  - `app/src/main/java/com/client/mystore/utils/FormInputDecorator.java`
  - `app/src/main/java/com/client/mystore/CreateTaxInvoiceActivity.java`
  - `app/src/main/java/com/client/mystore/adapters/TaxInvoiceItemAdapter.java`
  - `app/src/main/java/com/client/mystore/fragments/SuppliersFragment.java`

## 5. Visual Refinement & Chevron Animation (Updated)
- **Custom Stroked Chevron (`ic_select_chevron.xml`):** Replaced the baked-in static `ic_expand_more` arrow with a `20dp` rounded-cap stroked vector chevron tinted `@color/stitch_primary`.
- **Dedicated Rotatable Arrow Area (`CustomSelectDecorator.java` & `bg_select_box.xml`):**
  - Wraps every `Spinner` in a `FrameLayout` (`bg_select_box`) with `paddingRelative(12dp, 0, 40dp, 0)` and a dedicated `34dp × 34dp` end-aligned chevron `ImageView` (`marginEnd="6dp"`), preventing the arrow from touching the outer border or overlapping selected text in both Arabic RTL and French LTR.
  - Smoothly rotates the chevron `180°` (`120ms` `DecelerateInterpolator`) and activates the blue border when `CustomSelectPopup` opens, then rotates back to `0°` on `onDismiss`. Same `ic_select_chevron` + `180°` rotation applied to `AutoCompleteTextView` `ExposedDropdownMenu`s.
- **Compact & Measurement Sizing (`include_add_product_form.xml`):**
  - `spinner_unit` and `spinner_size` use `wrap_content` (`minWidth="148dp"`) instead of stretching full-width.
  - Measurement unit selectors (`spinner_weight_unit`, `spinner_volume_unit`, `spinner_length_unit`, `spinner_width_unit`, `spinner_height_unit`) use `wrap_content` (`minWidth="92dp"`) and `52dp` height matching `Widget.Stitch.FormInputBox` with `8dp` gap.

## 6. Verification Notes
- `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks` executed after all edits; runtime UI verification on a live device was not performed per instructions.
