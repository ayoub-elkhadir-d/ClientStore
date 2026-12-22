# MyStore – Unsaved Form Protection

## 1. Protected Workflows
- **[CreateTaxInvoiceActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/CreateTaxInvoiceActivity.java)**: Intercepts both `btn_back` and `OnBackPressedCallback`. Exits immediately when unchanged or already saved; shows `ConfirmationDialogHelper.showUnsavedChanges(...)` (`Stay` / `Exit Without Saving`) when items or customer/invoice fields have been entered.
- **[CreateSalesInvoiceActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/CreateSalesInvoiceActivity.java)**: Intercepts `btn_back` and `OnBackPressedCallback`, checking line items, customer fields, paid amount, and discount.
- **[AddProductActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/AddProductActivity.java)**: Intercepts `btn_back`, `btn_cancel_product`, and `OnBackPressedCallback`, comparing against empty state (create) or original product fields (edit).
- **[AddSupplierActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/AddSupplierActivity.java)**: Intercepts `btn_back`, `btn_cancel_supplier`, and `OnBackPressedCallback`, comparing against empty state (create) or original supplier fields (edit).
