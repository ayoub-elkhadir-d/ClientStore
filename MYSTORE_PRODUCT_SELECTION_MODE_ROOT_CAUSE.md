# MyStore – Product Long-Press Selection Mode Root Cause & Fix

## Root Cause
1. **Nested Toolbar Clipping / Collapse:** `layout_selection_toolbar` was placed inside `CollapsingToolbarLayout` / `AppBarLayout` in `activity_main.xml` (and `layout-w600dp/activity_main.xml`). When the user scrolled down and long-pressed a product, `AppBarLayout` collapse/scroll state clipped or hid the contextual selection toolbar.
2. **ScrollingViewBehavior Top Offset:** When `appBarLayout` was hidden (`View.GONE`) during selection mode, `container_sections` inside `CoordinatorLayout` retained `AppBarLayout.ScrollingViewBehavior`, leaving a ~287px blank gap below the pinned selection toolbar.
3. **Low-Contrast Action Styling in Dark Mode / Themes:** `btn_select_all` and `btn_delete_selected` used low-contrast / non-theme-aware styling.

## Implemented Fix
- Moved `layout_selection_toolbar` out of `AppBarLayout` into the root `LinearLayout` directly above `main_coordinator` in [activity_main.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/activity_main.xml) and [activity_main.xml (w600dp)](file:///C:/Users/safiy/Client/app/src/main/res/layout-w600dp/activity_main.xml).
- Updated [MainActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/MainActivity.java#L836-L885) (`onSelectionModeStarted` / `onSelectionModeEnded`) to:
  - Toggle `appBarLayout` visibility (`GONE` / `VISIBLE`).
  - Clear `AppBarLayout.ScrollingViewBehavior` on `container_sections` during selection mode and restore it on exit.
- Applied theme-aware tonal pill styling (`?attr/themeButtonSecondaryBackground`, `?attr/themePrimaryText`) to `btn_select_all` and high-contrast error pill styling (`bg_status_pill_error`) to `btn_delete_selected`.

## Verification on Device (`R92WC0ZV05Z`)
- Verified in Arabic RTL Dark Mode (Slate Gray) & English LTR Dark Mode (Emerald):
  - `02_products_selection_dark.png`: Pinned toolbar at top with Close (`×`), `1 محددة`, `تحديد الكل`, and Delete icon; zero blank top gap.
  - `03_products_select_all_dark.png`: Select All toggles all 7 products and updates label to `إلغاء التحديد`.
  - `04_products_delete_dialog_dark.png`: Delete Confirmation dialog renders cleanly in Dark Mode; cancelled safely without deleting records.
  - `22_products_selection_english_light.png`: Verified English LTR layout (`1 selected`, `Select All`) with Emerald theme.
