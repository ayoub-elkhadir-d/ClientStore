# MyStore – Customer Form Simplification

## 1. Simplified Four-Field Customer Forms
All customer creation, editing, selection, and quick-creation UIs now expose **only 4 fields**:
1. **Customer Name** (required)
2. **Address** (optional)
3. **Phone Number** (optional; validated when provided)
4. **Email Address** (optional; validated when provided)

## 2. Files Modified
- [bottom_sheet_create_customer.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/bottom_sheet_create_customer.xml) & [CreateCustomerBottomSheet.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/dialogs/CreateCustomerBottomSheet.java): Removed ICE and IF inputs; added optional phone/email validation while preserving `customerDomain` separation.
- [view_tax_invoice_form.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/view_tax_invoice_form.xml) & [CreateTaxInvoiceActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/CreateTaxInvoiceActivity.java): Removed `et_tax_cust_ice`, `et_tax_cust_if`, and `et_tax_cust_code` from Step 1 customer inputs and removed ICE from the selected customer summary card.
- [TaxCustomerPickerBottomSheet.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/dialogs/TaxCustomerPickerBottomSheet.java) & [CustomerDetailsActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/CustomerDetailsActivity.java): Removed ICE/Code metadata display from customer rows and header summary.
- **Preserved**: Store Profile seller legal fields (ICE, IF, RC, TP, CNSS, Bank details) and historical SQLite columns on `tax_customers` and `tax_invoices` remain untouched.
