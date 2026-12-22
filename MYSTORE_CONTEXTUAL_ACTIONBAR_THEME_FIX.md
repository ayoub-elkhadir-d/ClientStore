# MyStore – Contextual Action Bar Theme Fix

## 1. Root Cause
- In `activity_main.xml` and `layout-w600dp/activity_main.xml`, `layout_selection_toolbar` used `android:textColor="?attr/colorPrimary"` on `btn_select_all` (low contrast in Dark Mode) and `@color/danger` on `btn_delete_selected` over `bg_action_button`.

## 2. Changes Applied
- [activity_main.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/activity_main.xml) & [layout-w600dp/activity_main.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout-w600dp/activity_main.xml):
  - Styled `btn_select_all` as a Material 3 `TonalButton` with `app:backgroundTint="?attr/themeButtonSecondaryBackground"` and `android:textColor="?attr/themePrimaryText"`.
  - Styled `btn_delete_selected` with `bg_status_pill_error` and `@color/stitch_on_error_container` icon tint.
  - Styled `btn_close_selection` with `bg_action_button` and `@color/text_primary` icon tint, and `tv_selection_count` with `@color/text_primary` and `textAlignment="viewStart"` for RTL/LTR.
