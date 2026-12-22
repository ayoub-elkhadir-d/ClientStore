# MYSTORE LOCALIZATION COVERAGE CHECKLIST

## 1. Resource Parity
- **`res/values/strings.xml` (English)**: Complete base resources + `<plurals>`.
- **`res/values-ar/strings.xml` (Arabic, RTL)**: 100% matching keys + Arabic `<plurals>`.
- **`res/values-fr/strings.xml` (French, LTR)**: 100% matching keys + French `<plurals>`.

## 2. Screen & Component Coverage Matrix

| Screen / Component | Arabic (`ar`) | French (`fr`) | English (`en`) | RTL / LTR | Status & Remaining Notes |
| --- | --- | --- | --- | --- | --- |
| **Settings & Language Selector** | Fully localized | Fully localized | Fully localized | Verified | `SettingsActivity` + `activity_settings.xml` |
| **Side Navigation Drawer** | Fully localized | Fully localized | Fully localized | Verified | `layout_drawer_content.xml` + `MainActivity` |
| **Bottom Navigation & Shared Header** | Fully localized | Fully localized | Fully localized | Verified | Uses `strings.xml` per locale |
| **Dashboard & Charts** | Fully localized | Fully localized | Fully localized | Verified | `DashboardFragment` legends & periods |
| **Products List & Cards** | Fully localized | Fully localized | Fully localized | Verified | `ProductsFragment` + `ProductAdapter` + popup |
| **Suppliers List & Cards** | Fully localized | Fully localized | Fully localized | Verified | `SuppliersFragment` + `SupplierAdapter` + popups |
| **Bon de Commande List & Cards** | Fully localized | Fully localized | Fully localized | Verified | `SalesInvoicesFragment` + `SalesInvoiceAdapter` + date headers + popup |
| **Tax Invoices (`Factures`) List & Cards** | Fully localized | Fully localized | Fully localized | Verified | `TaxInvoicesFragment` + `TaxInvoiceAdapter` + date headers + popup |
| **Sort & Filter Bottom Sheets** | Fully localized | Fully localized | Fully localized | Verified | `SalesInvoicesFilterBottomSheet`, `SalesInvoicesSortBottomSheet` |
| **Create Sales Invoice (`Bon`)** | Mostly localized | Mostly localized | Mostly localized | Verified | Form XML, summary & stock pills localized; validation Toasts still inline |
| **Create Tax Invoice (`Facture`)** | Mostly localized | Mostly localized | Mostly localized | Verified | Tabs & bottom bar localized |
| **Add Receipt (`AddInvoiceActivity`)** | Mostly localized | Mostly localized | Mostly localized | Verified | Form XML & `InvoiceAdapter` localized |
| **Invoice Design Editor & Sub-Sheets** | Arabic | Partial | Partial | Verified | Remaining hardcoded Arabic in `dialogs/editor/*` |
| **Store Profile / Paper Config / Credit Forms** | Arabic | Partial | Partial | Verified | Remaining hardcoded Arabic in secondary XMLs/Toasts |
