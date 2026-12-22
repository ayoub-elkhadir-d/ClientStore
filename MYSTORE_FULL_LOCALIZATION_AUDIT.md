# MYSTORE FULL LOCALIZATION AUDIT

## 1. Root Causes Identified
1. **Hardcoded Arabic in XML Layouts**: `layout_drawer_content.xml`, `item_sales_invoice.xml`, `fragment_sales_invoices.xml`, `fragment_tax_invoices.xml`, `fragment_suppliers.xml`, `activity_create_sales_invoice.xml`, `activity_create_tax_invoice.xml`, `activity_add_invoice.xml`, `bottom_sheet_sales_invoices_filter.xml`, and `bottom_sheet_sales_invoices_sort.xml` contained literal Arabic `android:text` / `android:hint` attributes instead of `@string/...` references.
2. **Hardcoded Arabic & `Locale("ar")` in Java Adapters & Fragments**:
   - `SalesInvoiceAdapter` hardcoded `new SimpleDateFormat("d MMMM yyyy", new Locale("ar"))`, `"اليوم — "`, `"أمس — "`, `"تاريخ غير محدد"`, and PopupMenu strings.
   - `TaxInvoiceAdapter` hardcoded status pills (`"غير مدفوعة"`, `"مدفوعة جزئياً"`, `"مدفوعة"`) and PopupMenu items.
   - `TaxInvoicesFragment` and `DashboardFragment` checked only `"fr"` vs Arabic, falling back to Arabic when English (`"en"`) was selected.
   - `SuppliersFragment`, `SalesInvoicesFragment`, `ProductsFragment`, `SalesInvoicesFilterBottomSheet`, `SalesInvoicesSortBottomSheet`, `ProductAdapter`, `SupplierAdapter`, `InvoiceAdapter`, and `CreateSalesInvoiceActivity` contained inline Arabic strings.

## 2. Fixes Applied
- Added 65+ new localization keys across `res/values/strings.xml` (English), `res/values-ar/strings.xml` (Arabic), and `res/values-fr/strings.xml` (French).
- Replaced hardcoded XML text in the navigation drawer, invoice/receipt cards, filter/sort bottom sheets, and create-invoice/receipt forms with `@string/...` references.
- Updated `SalesInvoiceAdapter`, `TaxInvoiceAdapter`, `ProductAdapter`, `SupplierAdapter`, `InvoiceAdapter`, `SalesInvoicesFragment`, `TaxInvoicesFragment`, `SuppliersFragment`, `ProductsFragment`, `DashboardFragment`, `SalesInvoicesFilterBottomSheet`, `SalesInvoicesSortBottomSheet`, and `CreateSalesInvoiceActivity` to use localized resources and `LocaleManager.getDisplayLocale(...)`.

## 3. Remaining Localization Gaps (Honest Inventory)
- **Invoice Design Editor & Sub-Dialogs**: `activity_invoice_design_editor.xml` and `dialogs/editor/*` (`EditorTextPropertiesSheet`, `EditorShapePropertiesSheet`, `EditorTablePropertiesSheet`, `EditorElementPropertiesSheet`, `EditorDynamicFieldPickerSheet`, `EditorTemplatesBottomSheet`) still contain inline Arabic labels.
- **Secondary Forms / Activities**: `activity_add_credit.xml`, `activity_add_stock_purchase.xml`, `activity_store_profile.xml`, `activity_invoice_settings.xml`, `activity_tax_invoice_details.xml`, `activity_invoice_preview.xml`, `bottom_sheet_paper_config.xml`, `bottom_sheet_tax_customer_picker.xml`, and `RestoreBackupsBottomSheet.java` / `SupplierPurchaseAdapter.java` / `EditProductSupplierAdapter.java` still contain some inline Arabic strings that can be migrated to `@string/...` in a follow-up pass.
- **PDF Document Templates**: `InvoicePdfGenerator` and `TaxInvoiceDocumentGenerator` intentionally keep French/Arabic official Moroccan invoice headers (`FACTURE`, `Bon de commande`) unless customized by the user.
