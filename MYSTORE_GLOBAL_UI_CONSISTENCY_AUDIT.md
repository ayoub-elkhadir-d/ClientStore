# MyStore Global UI/UX Consistency Audit

## 1. Shared Header Consistency
- `MainActivity.configureHeaderForSection(...)` locks `layoutHeaderContainer` `paddingTop` to `0` across all sections and uses immediate `appBarLayout.setExpanded(true, false)` so switching between populated and empty screens never shifts the logo, title, menu button, or notification bell vertically.

## 2. Unified Empty-State Illustration Family & Layout
- Standardized all empty-state illustrations to a single semi-3D blue illustration family (`#E8F0FE` organic blob, `#D4E2FA` ground shadow, `#2563EB`/`#1D4ED8`/`#60A5FA`/`#93C5FD`/`#FFFFFF` palette, `148dp × 128dp`):
  - `ic_empty_suppliers_illustration.xml` (updated packages from warm tan to unified blue palette)
  - `ic_empty_products_illustration.xml`
  - `ic_empty_invoices_illustration.xml`
  - `ic_empty_bon_illustration.xml` (added for Bon / Purchase Receipts empty states)
- Unified layout hierarchy (`148dp × 128dp` illustration -> `TextAppearance.Stitch.TitleLg` -> `TextAppearance.Stitch.BodyMd` -> `Widget.Stitch.PrimaryPillButton`) across `fragment_products.xml`, `fragment_suppliers.xml`, `fragment_sales_invoices.xml`, `fragment_tax_invoices.xml`, and `fragment_purchase_receipts.xml`.

## 3. Bottom Navigation Label & Document Selector Popup
- Renamed `nav_sales` in `res/values/strings.xml` to `Bon / فاتورة` (`bottom_nav_menu.xml` & `navigation_rail`).
- Updated `popup_document_selector.xml` (shown above bottom navigation when tapping `Bon / فاتورة` in `MainActivity`):
  - Option 1: **إيصال الدفع** (`Bon`) -> navigates to `R.id.nav_sales` (`SalesInvoicesFragment`).
  - Option 2: **فاتورة ضريبية** (`Facture`) -> navigates to `R.id.nav_factures` (`TaxInvoicesFragment`).

## 4. Duplicate Document Selection Fix
- Removed the redundant `"اختر نوع الوثيقة"` dialog from `SalesInvoicesFragment.onFabClicked()`.
- Pressing the create FAB or empty-state CTA inside `SalesInvoicesFragment` (`Bon`) directly launches `CreateSalesInvoiceActivity`, and inside `TaxInvoicesFragment` (`Facture`) directly launches `CreateTaxInvoiceActivity`.

## 5. Horizontal Swipe Navigation Between Main Screens
- Added `SwipeableSectionContainer` (`app/src/main/java/com/client/mystore/views/SwipeableSectionContainer.java`) wrapping `fragment_container` in `activity_main.xml`.
- `onInterceptTouchEvent` checks vertical vs. horizontal slop (`dx > dy * 1.6f`) and recursively queries `canScrollHorizontally` on child views so vertical scrolling, horizontal `RecyclerView`s, and category chips are never interrupted.
- Respects RTL/LTR (`getLayoutDirection() == LAYOUT_DIRECTION_RTL`) and switches cleanly between `{nav_dashboard, nav_sales, nav_products, nav_suppliers}` in `MainActivity.handleHorizontalSectionSwipe(...)`, updating `BottomNavigationView` / `NavigationRailView` selection automatically.

## 6. Unified Statistical KPI Cards
- Used `fragment_sales_invoices.xml` KPI cards (`96dp` height, `bg_kpi_blue`/`bg_kpi_teal`/`bg_kpi_amber`/`bg_kpi_navy`, `elevation="3dp"`, `bg_kpi_icon_circle`, `alpha="0.14"` watermark icon, bold white value + tinted label) as the master reference.
- Updated `fragment_dashboard.xml` (4 KPI cards) and `fragment_suppliers.xml` (3 KPI cards) to use the exact same card system while preserving each screen's existing IDs and calculations.

## 7. Modified & Added Files
- **Added:**
  - `app/src/main/java/com/client/mystore/views/SwipeableSectionContainer.java`
  - `app/src/main/res/drawable/ic_empty_bon_illustration.xml`
- **Modified:**
  - `app/src/main/java/com/client/mystore/MainActivity.java`
  - `app/src/main/java/com/client/mystore/fragments/SalesInvoicesFragment.java`
  - `app/src/main/res/layout/activity_main.xml`
  - `app/src/main/res/layout/fragment_dashboard.xml`
  - `app/src/main/res/layout/fragment_suppliers.xml`
  - `app/src/main/res/layout/fragment_sales_invoices.xml`
  - `app/src/main/res/layout/fragment_purchase_receipts.xml`
  - `app/src/main/res/layout/popup_document_selector.xml`
  - `app/src/main/res/drawable/ic_empty_suppliers_illustration.xml`
  - `app/src/main/res/values/strings.xml`

## 8. Floating Bottom Navigation & Swipe Gesture Ownership (Updated)
- **Floating Bottom Navigation (`activity_main.xml`, `styles_stitch.xml`, `MainActivity.java`):**
  - Wrapped `BottomNavigationView` inside a `MaterialCardView` (`card_floating_bottom_nav`, `cardCornerRadius="28dp"`, `cardElevation="10dp"`, `strokeColor="#E2E8F0"`, `strokeWidth="1dp"`) inside `fl_bottom_nav_host` with `paddingHorizontal="16dp"`, `paddingTop="6dp"`, `paddingBottom="10dp"`.
  - Applied `WindowInsetsCompat.Type.systemBars()` bottom inset to `fl_bottom_nav_host` (and passed through `bottom_navigation` insets) so the floating bar never touches the bottom edge on either gesture-navigation or 3-button Android devices, and stays cleanly separated from `fab_add_product`.
  - Added `Widget.Stitch.BottomNavActiveIndicator` (`#DBEAFE` rounded pill behind the active icon) and `TextAppearance.Stitch.BottomNavActive` / `BottomNavInactive`.
- **Horizontal Swipe Navigation Root Cause & Fix (`SwipeableSectionContainer.java`, `MainActivity.java`):**
  - **Root Cause:** Previously, `SwipeableSectionContainer` relied on `onInterceptTouchEvent` and did not return `true` on `ACTION_DOWN` in `onTouchEvent`. When touching empty space, the touch stream ended at `ACTION_DOWN`; when touching `NestedScrollView` or `RecyclerView`, child `requestDisallowInterceptTouchEvent(true)` blocked parent interception.
  - **Gesture Ownership Strategy:** Moved detection to `dispatchTouchEvent` with `touchSlop` + `48dp` minimum swipe threshold + `250ms` debounce in `MainActivity.handleHorizontalSectionSwipe(...)`. Vertical gestures (`dy > dx`) belong to vertical scrolling; horizontal gestures over horizontally scrollable children (`canChildScrollHorizontally`) belong to the child (`RecyclerView` categories, `HorizontalScrollView`, `Slider`); horizontal gestures in main content trigger a single RTL/LTR-aware tab transition with `fade_in`/`fade_out` and synchronized `BottomNavigationView` / `NavigationRailView` selection.

## 9. Unified Button Interaction & Press Animation System (Updated)
- **Centralized Coordinator (`ButtonPressAnimator.java` + `BaseActivity.java`):**
  - `BaseActivity.dispatchTouchEvent` and `dispatchGenericMotionEvent` delegate to `ButtonPressAnimator` without consuming events or overwriting existing `OnClickListener` / `OnTouchListener` / long-press handlers.
  - **Press & Release (`60ms` / `75ms`, Updated):** Eligible enabled, clickable controls (`Button`, `ImageButton`, `MaterialCardView`, `NavigationBarItemView`/`BottomNavigationItemView`, clickable drawer/popup rows) use pure GPU `scaleX`/`scaleY` (`0.97f` / `0.95f` for icon buttons) with `60ms` press and `75ms` `DecelerateInterpolator` release (no `translationZ` shadow recomputation, no `alpha` fade, no `OvershootInterpolator`), ensuring zero perceived click delay while preserving native `RippleDrawable` feedback.
  - **State Preservation & Exclusions:** Never modifies background drawables, colors, or persistent `selected`/`checked` states; skips disabled views, `EditText`, `Slider`, `SwitchCompat`, `CheckBox`, `RadioButton`, and `InvoiceEditorCanvasView` so editor canvas gestures remain unaffected. Respects `ValueAnimator.areAnimatorsEnabled()`.
  - **Hover Feedback:** Mouse/trackpad `ACTION_HOVER_ENTER`/`EXIT` gently elevates (`+2dp` `translationZ`, `alpha = 0.95f`) without affecting mobile touch.
  - **Standalone Popup & Native Ripple:** `ButtonPressAnimator.attachToPopupRoot(...)` covers `PopupWindow` (`docSelectorPopup` in `MainActivity`), and `bg_btn_gradient_blue.xml` now wraps its gradient in `<ripple android:color="#33FFFFFF">`.

## 10. Static Verification Notes
- `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks` executed after all edits; runtime UI/gesture verification on a live device was not performed per instructions.
