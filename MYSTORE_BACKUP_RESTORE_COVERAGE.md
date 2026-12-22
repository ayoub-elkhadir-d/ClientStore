# MyStore Full-Application Backup & Restore Coverage Matrix

| Data Category | Backup | Restore | Verification & Implementation Evidence |
|---|---|---|---|
| **Products & Categories** (`products`, `categories`) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `database/main_database.db` via `LocalBackupManager.createBackupZip()` / `restoreFromZip()` |
| **Product Images** (`product_images`, `files/product_images/`) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `MediaBackupManager.collectAllMedia()` (`media/product_images/`), SHA-256 verified, paths rewritten on restore |
| **Deleted Products Archive** (`deleted_products` + images) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `database/main_database.db`, `deleted_products/deleted_products.json`, `media/deleted_product_images/` |
| **Customers** (`tax_customers`) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `database/main_database.db` + `TaxInvoiceDao` auto-backup trigger |
| **Suppliers & Transactions** (`suppliers`, `supplier_transactions`, `files/supplier_receipts/`) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `database/main_database.db` + `media/supplier_receipts/`, SHA-256 verified, receipt paths rewritten |
| **Factures (Tax Invoices)** (`tax_invoices`, `tax_invoice_items`) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `database/main_database.db` + `store_snapshot_json.logoPath` & `template_json_snapshot` image paths rewritten |
| **Bon de commande / Sales Invoices** (`sales_invoices`, `sales_invoice_items`) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `database/main_database.db` + `SalesInvoiceDao` / `DatabaseHelper.logChange()` trigger |
| **Bon de livraison** | **NOT APPLICABLE** | **NOT APPLICABLE** | No separate table exists (`tax_invoices.delivery_date` is backed up inside `tax_invoices`) |
| **Purchase Receipts & Credits** (`invoices`, `invoice_categories`, `credits`, `files/invoices/`) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `database/main_database.db` + `media/purchase_receipts/` & `media/credit_receipts/` with path rewrite |
| **Payments & Stock Movements** (`stock_movements`, payment columns) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `database/main_database.db` |
| **Store Information** (`mystore_profile` — all 23 fields + logo) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `settings/store_profile.json` via `SettingsBackupManager` + `media/store_logo/` via `MediaBackupManager` |
| **Invoice Templates & Custom Editor Designs** (`invoice_templates`, stamps, `ImageElement` images) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `database/main_database.db`, `invoice_templates/{templates.json,default_template.json,stamps/,images/}` |
| **Application Settings** (`mystore_settings`) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `settings/app_settings.json` via `SettingsBackupManager` |
| **Document & Paper Settings** (`PaperConfig`, `TaxInvoiceLayoutConfig`, recent colors) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `settings/document_settings.json` via `SettingsBackupManager` |
| **Security Policy Preferences** (biometric/mask/startup flags) | **BACKED UP AND RESTORED** | **BACKED UP AND RESTORED** | `settings/user_preferences.json` (excludes password hash/salt intentionally) |
| **Ephemeral Caches, PDFs, APKs, OAuth Tokens, Password Hash** | **NOT INCLUDED** | **NOT INCLUDED** | Intentionally excluded (reproducible or device-bound secrets) |
