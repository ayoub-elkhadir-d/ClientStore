# MyStore – Visual Regression Report

## Defects Identified & Fixed During QA
1. **Selection Mode Top Blank Gap (~287px):**
   - *Observed in:* Initial selection mode capture (`steps/7075/media_0.png`).
   - *Fix:* Cleared `AppBarLayout.ScrollingViewBehavior` on `container_sections` during `onSelectionModeStarted` and restored it in `onSelectionModeEnded` in [MainActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/MainActivity.java).
   - *Verified in:* `02_products_selection_dark.png`, `03_products_select_all_dark.png`, `22_products_selection_english_light.png`.
2. **Payment Receipt Total Net Low Contrast in Dark Mode:**
   - *Observed in:* `07_receipt_paid_with_item_dark.png` (`50 د.م` rendered in `?attr/themePrimary` against slate-tinted pill).
   - *Fix:* Changed `tv_pos_footer_net` `android:textColor` to `?attr/themePrimaryText` in [activity_create_sales_invoice.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/activity_create_sales_invoice.xml#L654).
   - *Verified in:* `16_receipt_paid_empty.png`, `16c_receipt_paid_with_item.png`.
3. **Payment Receipt Paid Input Visibility:**
   - *Observed in:* `07_receipt_paid_with_item_dark.png` (`et_pos_amount_paid` remained visible when `Paid` was selected).
   - *Fix:* Hid `layout_pos_amount_row` (`et_pos_amount_paid` + `tv_pos_remaining_amount`) when `STATUS_PAID` is selected.
   - *Verified in:* `16_receipt_paid_empty.png`, `16c_receipt_paid_with_item.png`, `17_receipt_partial_visible_input.png`, `18_receipt_unpaid_visible_input.png`.
