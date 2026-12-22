# Add Product Screen Redesign & Button Delay Fix Audit

## 1. Add Product Screen Structure & Sticky Save
- **Sticky Blue Wave Header (`activity_add_product.xml` & `layout-w600dp/activity_add_product.xml`):**
  - Replaced the flat white top bar with the shared `WavyHeaderBackgroundView` (`68dp` sticky header above `scroll_form_container`), featuring the back button (`btn_back`), screen title (`tv_screen_title`), and a high-contrast white pill Save button (`btn_save_product` with `ic_check` + `@string/save_product`) that stays accessible while scrolling.
  - `AddProductActivity` retains `android:windowSoftInputMode="adjustResize"` in `AndroidManifest.xml` so the form scrolls cleanly when the soft keyboard opens.
- **Logical Form Sections (`include_add_product_form.xml`):**
  1. **Images & General Info:** Multi-image gallery/camera cards, horizontal image preview carousel (`rv_selected_images`), Product Name, Category (`spinner_category`), Barcode + QR Scanner (`et_barcode` + `btn_scan_barcode`), and multiline Description (`et_product_description`).
  2. **Pricing & Inventory:** Purchase Price, Selling Price, Live Unit Profit pill (`tv_live_unit_profit`), Currency (`actv_product_currency`), Initial Stock Quantity (`et_stock_quantity`), and Minimum Stock Alert (`et_min_stock_alert`).
  3. **Linked Supplier:** Supplier selector (`btn_pick_supplier`, `card_selected_supplier`, `btn_clear_supplier`).
  4. **Collapsible Optional Accordions:** Identification/Units/Weight (`SKU`, `Brand`, `Unit`, `Weight`, `Volume`), Advanced Pricing (`Wholesale`, `Min Sell`, `Installment`, `Discount`), Storage & Expiry (`Location`, `Expiry`, `Lot`, `Origin`, POS/Returnable/Expiry flags), and Size/Color/Dimensions/Material.

## 2. Reusable Input Components & Validation
- Added `selector_input_stroke.xml` (`@color/stitch_primary` when focused, `#CBD5E1` unfocused), `TextAppearance.Stitch.FieldLabel`, and `Widget.Stitch.FormInputBox` (`12dp` rounded corners, `#F8FAFC` background, `hintEnabled="false"`, `errorEnabled="true"`) in `styles_stitch.xml`.
- Every input field now displays a `[16dp illustrative icon] Field Label` above the rounded input container with an appropriate keyboard type (`textCapSentences`, `textMultiLine`, `numberDecimal`, `number`, `monospace` for codes/dates).
- `AddProductActivity.handleSaveProduct()` preserves all existing validation, duplicate-submission guard (`isSaving` + `btnSaveProduct.setEnabled(false)`), and background image/database saving, and now scrolls smoothly to the first invalid field (`tilProductName`, `tilPurchasePrice`, `tilSellingPrice`, or `tilStockQuantity`).

## 3. Button Animation Delay Root Cause & Fix
- **Root Cause:** `ButtonPressAnimator` previously animated `translationZ` (causing per-frame hardware shadow/outline recomputations on elevated cards/buttons) and `alpha` over `110ms` press + `150ms` `OvershootInterpolator` release (`260ms` total visual cycle), making buttons feel sluggish when tapped.
- **Fix (`ButtonPressAnimator.java`):** Removed `translationZ`, `alpha`, and `OvershootInterpolator`; switched to pure GPU-composited `scaleX`/`scaleY` (`0.97f` / `0.95f`) at `60ms` press and `75ms` release (`DecelerateInterpolator`), paired with native `RippleDrawable` feedback. Click handlers continue to execute immediately via `super.dispatchTouchEvent(ev)` without waiting for any animation completion.

## 4. Modified & Added Files
- **Added:**
  - `app/src/main/res/color/selector_input_stroke.xml`
  - `ADD_PRODUCT_SCREEN_REDESIGN_AUDIT.md`
- **Modified:**
  - `app/src/main/java/com/client/mystore/utils/ButtonPressAnimator.java`
  - `app/src/main/java/com/client/mystore/AddProductActivity.java`
  - `app/src/main/res/layout/activity_add_product.xml`
  - `app/src/main/res/layout-w600dp/activity_add_product.xml`
  - `app/src/main/res/layout/include_add_product_form.xml`
  - `app/src/main/res/values/styles_stitch.xml`
  - `MYSTORE_GLOBAL_UI_CONSISTENCY_AUDIT.md`

## 5. Verification Notes
- `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks` executed after all edits; runtime UI verification on a live device was not performed per instructions.
