# MyStore – Destructive Action Confirmations

## 1. Audited & Unified Operations
- **Bulk Product Deletion** ([ProductsFragment.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/fragments/ProductsFragment.java)): Uses `ConfirmationDialogHelper.showDestructive(...)` displaying selected item count.
- **Single Product Deletion** ([ProductDetailsActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/ProductDetailsActivity.java)): Uses `ConfirmationDialogHelper.showDestructive(...)` with product name badge before `AuthHelper` authentication.
- **Category Deletion** ([CategoriesActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/CategoriesActivity.java)): Preserves product-assignment safety check (`productCount > 0` blocks deletion) and uses `ConfirmationDialogHelper.showDestructive(...)` with category name badge.
- **Custom Template Deletion** ([SavedTemplatesActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/SavedTemplatesActivity.java)): Preserves default/system template protection and uses `ConfirmationDialogHelper.showDestructive(...)` with template name badge.
- **Google Drive Backup Restore** ([BackupActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/BackupActivity.java)): Uses `ConfirmationDialogHelper.show(...)` (`Variant.WARNING`) warning that local data will be replaced before `AuthHelper` authentication.
