# MyStore Dark Mode & Theme Fixes Summary

All fixes were applied using the centralized night-aware color tokens (`@color/surface`, `@color/surface_variant`, `@color/surface_elevated`, `@color/card_stroke`, `@color/text_primary`, `@color/text_secondary`, `@color/danger_light`) and theme attributes (`?attr/themePrimaryText`, `?attr/themeIconAccent`).

## Modified Files

1. **`app/src/main/res/values/styles_stitch.xml`**
   - Updated `Widget.Stitch.PillFilterButton` from hardcoded `@color/white` and `#E2E8F0` to `@color/surface` and `@color/card_stroke`.
2. **`app/src/main/java/com/client/mystore/fragments/ProductsFragment.java`**
   - Updated `updateFilterBadge(...)` to use `ContextCompat.getColor(requireContext(), R.color.surface)` and `R.color.danger_light` instead of `Color.WHITE` and `#FEF2F2`.
3. **`app/src/main/res/layout/activity_main.xml`**
   - Updated header subtitle `textColor` to `#CCFFFFFF` for legibility across all dark/light headers (including Monochrome Dark).
   - Updated `card_floating_bottom_nav` from `@color/white` / `#E2E8F0` to `@color/surface` / `@color/card_stroke`.
4. **`app/src/main/res/layout/layout_drawer_content.xml`**
   - Updated drawer `ScrollView` background to `@color/surface`, submenu background to `@color/surface_variant`, and section dividers to `@color/card_stroke`.
5. **`app/src/main/res/layout/item_product_grid.xml`**
   - Updated `layout_product_info` background from `#FFFFFF` to `@color/surface`, divider to `@color/card_stroke`, and `tv_image_count_badge` text color to `?attr/themePrimaryText`.
6. **`app/src/main/res/drawable/bg_segmented_tabs_container.xml`**
   - Updated container fill from `#FFFFFF` to `@color/surface` and border to `@color/card_stroke`.
7. **`app/src/main/java/com/client/mystore/utils/ThemeManager.java`**
   - Fixed Monochrome `darkPalette` `onPrimary` from `0xFF09090B` to `0xFFFFFFFF` so active tabs and primary dark buttons render crisp white text.
8. **`app/src/main/java/com/client/mystore/fragments/DocumentsHubFragment.java`**
   - Updated `inactiveIcon` to `ThemeManager.getThemeColor(requireContext(), R.attr.themePrimaryText)` and `inactiveText` to `ContextCompat.getColor(requireContext(), R.color.text_primary)`.
9. **`app/src/main/res/layout/item_sales_invoice.xml`** & **`app/src/main/res/layout/item_tax_invoice.xml`**
   - Replaced hardcoded `#0F2D6B`, `#1E3A8A`, `#0F172A`, `#334155`, `#475569`, `#64748B`, `#E2E8F0`, `?attr/themePrimaryDeep`, and `?attr/themePrimaryDark` on card text/icons/buttons with `?attr/themePrimaryText`, `@color/text_primary`, `@color/text_secondary`, and `@color/card_stroke`.
10. **`app/src/main/res/layout/item_supplier.xml`**
    - Replaced `#0F172A`, `#64748B`, `#334155`, `#E2E8F0`, and `?attr/themePrimaryDeep` / `?attr/themePrimaryDark` on metrics, dividers, chevron, and `tv_supplier_mode_pill` with `@color/text_primary`, `@color/text_secondary`, `@color/card_stroke`, and `?attr/themePrimaryText`.
11. **`app/src/main/res/layout/activity_product_details.xml`**, **`include_product_details_body.xml`**, & **`item_product_spec_card.xml`**
    - Replaced `@color/white`, `#F8FAFC`, `#E2E8F0`, and `#FEF2F2` with `@color/surface`, `@color/surface_variant`, `@color/card_stroke`, and `@color/danger_light`; updated spec icon tint to `?attr/themeIconAccent`.
12. **`app/src/main/res/drawable/bg_select_box.xml`**
    - Replaced `#F1F5F9`, `#F8FAFC`, `#E2E8F0`, `#CBD5E1` with `@color/surface_variant` and `@color/card_stroke`.
13. **`app/src/main/java/com/client/mystore/utils/FormInputDecorator.java`**
    - Replaced hardcoded `Color.parseColor("#1E293B")` on floating field labels with `ContextCompat.getColor(ctx, R.color.text_primary)`.
14. **`app/src/main/res/layout/activity_backup.xml`**
    - Updated `btn_view_history` `app:backgroundTint` from `#F1F5F9` to `@color/surface_elevated`.
