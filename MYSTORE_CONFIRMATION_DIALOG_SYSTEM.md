# MyStore – Confirmation Dialog System

## 1. Reusable Component
- **[dialog_confirmation.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/dialog_confirmation.xml)** & **[ConfirmationDialogHelper.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/utils/ConfirmationDialogHelper.java)**:
  - Supports `Variant.DESTRUCTIVE`, `Variant.WARNING`, and `Variant.PRIMARY` with theme-aware Light/Dark surfaces (`@color/surface`, `@color/text_primary`, `@color/text_secondary`, `@color/card_stroke`), optional item/count badge (`tv_confirm_item_badge`), and semantic action styling.
  - Protects against double-tap via `AtomicBoolean acted` and ensures Cancel / Back / outside tap never executes the confirm callback.
  - Fully localized across [strings.xml](file:///C:/Users/safiy/Client/app/src/main/res/values/strings.xml), [values-fr/strings.xml](file:///C:/Users/safiy/Client/app/src/main/res/values-fr/strings.xml), and [values-ar/strings.xml](file:///C:/Users/safiy/Client/app/src/main/res/values-ar/strings.xml).
