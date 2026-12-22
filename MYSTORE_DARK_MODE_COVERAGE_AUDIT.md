# MyStore — Dark Mode & Remaining Blue Accent Coverage Audit

## 1. Fixes Applied Based on Visual Audit
- **Top Toolbars (`@color/header_bg` -> `@drawable/bg_header_gradient_flat`)**:
  - Fixed `activity_settings.xml`, `activity_categories.xml`, `activity_backup_history.xml`, `activity_add_credit.xml`, and `activity_add_invoice.xml` so top app bars follow the active theme gradient in both Light and Dark modes instead of remaining `#1E3A8A`.
- **Settings Language Cards (`activity_settings.xml`, `SettingsActivity.java`)**:
  - Replaced hardcoded `#1D4ED8`, `#F8FAFC`, and `#CBD5E1` with `?attr/themePrimaryText`, `@color/surface_variant`, `@color/card_stroke`, and `ThemeManager.getPalette(this)` (`pal.primarySoft` / `pal.inputBackground` / `pal.border`).
- **Bon / Facture Cards (`item_sales_invoice.xml`, `item_tax_invoice.xml`, `item_sales_invoice_date_header.xml`, `SerratedDocumentCardView.java`)**:
  - Replaced `#1D4ED8` / `#2563EB` / `#1E3A8A` on `Voir` button, overflow icon, payment method text, and date header icon/count with `?attr/theme*`.
  - Updated `SerratedDocumentCardView` to fill with `pal.cardBackground` and stroke with `pal.border` in Dark Mode.
- **Product Details (`include_product_details_body.xml`)**:
  - Replaced `@color/stitch_primary` and `#1D4ED8` on price, section headers, and icons with `?attr/themePrimary` / `?attr/themePrimaryDark`.
- **Categories (`item_category_manage.xml`)**:
  - Replaced `@color/primary` on category icon and edit pencil with `?attr/themeIconAccent`.
- **Home Top Sales (`item_top_product.xml`)**:
  - Replaced `@color/stitch_primary` on revenue text and `ProgressBar.progressTint` with `?attr/themePrimaryText` and `?attr/themeProgressIndicatorColor`.
- **Dark Mode Card & Input Surfaces**:
  - Updated `item_product_grid.xml`, `item_supplier.xml`, and `FormInputDecorator.java` (`pal.inputBackground`) to use Dark-Mode-aware surfaces and text colors.

## 2. Remaining Exceptions / Future Polish
- Printable A4/Thermal invoice documents (`TaxInvoiceDocumentGenerator`, `InvoicePdfGenerator`) intentionally remain white-paper (`#FFFFFF`) with dark ink for physical printing.
- Some secondary XML layouts (`activity_add_stock_purchase.xml`, `activity_store_profile.xml`, `activity_record_supplier_payment.xml`, `bottom_sheet_tax_invoice_layout.xml`) may still contain isolated Light-only `#FFFFFF` / `#F8FAFC` / `@color/stitch_primary` attributes that can be migrated incrementally.
