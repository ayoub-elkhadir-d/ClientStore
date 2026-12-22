# MyStore Storage & Google Drive Backup Technical Audit

**Audit Date:** 2026-12-20  
**Scope:** Static source-code inspection of `com.client.mystore` (Java + XML only; no code modified, no app/emulator executed, no live Google Drive operations performed).

---

## 1. Executive Summary

MyStore stores its core business data locally in a single SQLite database (`mystore.db`, `DATABASE_VERSION = 11`), internal app-private file directories under `Context.getFilesDir()`, and 8 `SharedPreferences` files.

The custom Google Drive backup system (`BackupManager` → `LocalBackupManager.createBackupZip()` → `GoogleDriveManager.uploadBackup()`) creates a **single unencrypted ZIP archive** (`MyStore_Backup.zip`) and uploads it to a dedicated `MyStore Backups` folder in Google Drive (updating the existing file in-place via `files.update` when found).

**Key Finding:** The Google Drive backup **does** export the entire `mystore.db` SQLite file, product images, deleted-product images, supplier payment receipt images, store logo, invoice template stamp images, and 16 core fields of `StoreProfileManager` (`store_profile.json`). However, it has **critical coverage and reliability gaps**:
1. **Purchase receipt photos (`TABLE_INVOICES` / `TABLE_CREDITS`) stored in `files/invoices/` are completely excluded** from the ZIP backup and cannot be recovered after uninstall.
2. **All `SharedPreferences` files (except 16 fields of `mystore_profile`) are excluded**, losing `SettingsManager`, `PaperConfig`, `TaxInvoiceLayoutConfig`, `SecurityManager` (app password), and 7 fields of `StoreProfileManager` (including `invoice_design_template`, `tax_invoice_prefix`, `next_tax_invoice_serial`, `cnss`, `capital`, `bank_agence`, `fax`).
3. **Custom `ImageElement` images inside `invoice_templates.blocks_json` / `tax_invoices.template_json_snapshot`** are not collected or path-rewritten during backup/restore.
4. **Hardcoded `database_version: 7` in `backup_info.json`** despite `DatabaseHelper.DATABASE_VERSION = 11`, with **zero schema version validation** during restore and **no cleanup of `-wal` / `-shm` files** when overwriting `mystore.db`.
5. **Auto-backup triggers only fire on Product and Category mutations** — creating or editing `sales_invoices`, `tax_invoices`, `tax_customers`, `suppliers`, `supplier_transactions`, `credits`, `invoices`, or `invoice_templates` **never triggers automatic local or Google Drive backup**.
6. **Backup ZIP files are unencrypted** (transported over HTTPS, but stored in plaintext inside the ZIP on local disk, SAF, and Google Drive).

---

## 2. Complete Local Storage Architecture

| Storage Mechanism | Exact Path / Name | Purpose | Writers | Readers | Survives Restart? | Survives Uninstall? | Included in Android Auto Backup? |
|---|---|---|---|---|---|---|---|
| **SQLite Database** | `context.getDatabasePath("mystore.db")` (`/data/data/com.client.mystore/databases/mystore.db`) | Core business data (17 tables, v11) | `DatabaseHelper`, `SupplierDao`, `SalesInvoiceDao`, `TaxInvoiceDao`, `TemplateDao` | Same + `AnalyticsDao`, `DashboardDao`, `LocalBackupManager` | Yes | No | Yes (default `allowBackup="true"`, empty rules, subject to 25 MB OS limit) |
| **Internal Files: Product Images** | `getFilesDir()/product_images/` | Product photos (WebP/AVIF) | `ImageUtils`, `LocalBackupManager` (restore) | `ImageUtils`, adapters, `LocalBackupManager` | Yes | No | Yes (default `allowBackup="true"`, subject to 25 MB OS limit) |
| **Internal Files: Purchase & Credit Receipts** | `getFilesDir()/invoices/` | Photo receipts for `invoices` and `credits` | `AddInvoiceActivity`, `AddCreditActivity` | Invoice/Credit detail & list views | Yes | No | Yes (default `allowBackup="true"`, subject to 25 MB OS limit) |
| **Internal Files: Supplier Receipts** | `getFilesDir()/supplier_receipts/` | Supplier payment receipt photos | `RecordSupplierPaymentActivity`, `LocalBackupManager` (restore) | Supplier detail views, `LocalBackupManager` | Yes | No | Yes (default `allowBackup="true"`) |
| **Internal Files: Store Assets** | `getFilesDir()/store_assets/` | Restored store logo & template stamps | `LocalBackupManager` (restore) | `StoreProfileManager`, `TemplateDao`, PDF generators | Yes | No | Yes (default `allowBackup="true"`) |
| **Internal Files: Local Backups** | `getFilesDir()/backups/` | Local ZIP backups (`MyStore_Backup_<ts>.zip`) | `LocalBackupManager.createBackupZip()` | `BackupActivity`, `BackupHistoryActivity` | Yes | No | Yes (default `allowBackup="true"`, subject to 25 MB OS limit) |
| **Internal Files: APK Updates** | `getFilesDir()/updates/` | Downloaded app update APKs | `ApkDownloadManager` | `ApkDownloadManager` | Yes | No | Yes (unless excluded; not excluded in XML) |
| **SAF Persistent Backup** | User-selected `Uri` (`KEY_SAF_BACKUP_TREE_URI`) → `MyStore_Backup.zip` | Persistent external backup copy | `LocalBackupManager.exportBackupToSaf()` | `LocalBackupManager.restoreFromSafUri()` | Yes | **Yes** (external/Documents) | No (outside app sandbox) |
| **Internal Cache** | `getCacheDir()/camera/`, `shared_images/`, `pdf_invoices/`, `tax_invoices/`, `editor_exports/`, root cache (`saf_restore_temp.zip`, downloaded Drive ZIP) | Temporary camera captures, exported PDFs/PNGs, temp restore ZIPs | `AddProductActivity`, `ProductDetailsActivity`, `InvoicePdfGenerator`, `TaxInvoiceDocumentGenerator`, `InvoiceEditorExporter`, `BackupActivity`, `LocalBackupManager` | Share/Print intents, `BackupActivity`, `LocalBackupManager` | Temporary (OS may clear) | No | No (cache excluded by Android Auto Backup) |
| **SharedPreferences (8 files)** | `/data/data/com.client.mystore/shared_prefs/*.xml` | App settings, store profile, security, paper/layout config, auth session, update state, editor colors | `SettingsManager`, `StoreProfileManager`, `SecurityManager`, `PaperConfig`, `TaxInvoiceLayoutConfig`, `AuthSessionStore`, `UpdatePreferences`, `EditorColorPickerDialog` | Same classes | Yes | No | Yes (default `allowBackup="true"`; note `AuthSessionStore` Keystore keys do not transfer across devices) |

**Android Auto Backup vs. Google Drive Backup:**  
`AndroidManifest.xml` (lines 20–22) sets `android:allowBackup="true"`, `android:fullBackupContent="@xml/backup_rules"`, and `android:dataExtractionRules="@xml/data_extraction_rules"`. Both XML files contain only commented-out `<include>`/`<exclude>` examples, so Android Auto Backup uses default OS rules (subject to Google's 25 MB app-data cap and device-transfer rules), completely independent of MyStore's manual/WorkManager Google Drive backup (`MyStore_Backup.zip`).

**Room / DataStore:** Not present in the project.

---

## 3. Database Inventory (`mystore.db`, Version `11`)

Defined in `app/src/main/java/com/client/mystore/database/DatabaseHelper.java` (`DATABASE_NAME = "mystore.db"`, `DATABASE_VERSION = 11`). Foreign keys are enabled via `db.setForeignKeyConstraintsEnabled(true)` in `onConfigure` (line 286) and `PRAGMA foreign_keys=ON;` in `onOpen` (line 292).

| # | Table Name | Primary Key | Foreign Keys / Relationships | Purpose & Business Data |
|---|---|---|---|---|
| 1 | `categories` | `id` (PK, AUTOINC) | Referenced by `products.category_id` (`ON DELETE RESTRICT`) | Product categories (`name` UNIQUE); 6 default Arabic categories seeded |
| 2 | `products` | `id` (PK, AUTOINC) | `category_id` → `categories(id)` (`ON DELETE RESTRICT`); `supplier_id` (no FK constraint) | Products: name, purchase/selling/wholesale/installment/min_sell prices, currency, color, size, description, `image_path`, measurements (length/width/height/weight/volume + units), barcode, SKU, brand, unit, `stock_quantity`, `min_stock_alert`, `tva_rate`, `default_discount`, `storage_location`, `expiry_date`, `lot_number`, `origin_country`, `material`, POS/returnable/expiry flags, `is_favorite` |
| 3 | `product_images` | `id` (PK, AUTOINC) | `product_id` → `products(id)` (`ON DELETE CASCADE`) | Multi-image gallery paths (`image_path`, `is_primary`) |
| 4 | `deleted_products` | `id` (PK, AUTOINC) | None (`original_product_id` integer) | Soft-archive of deleted products (`name`, prices, `image_path`, `category_name`, `measurements_json`, `images_json`, `deleted_at`) |
| 5 | `backup_history` | `id` (PK, AUTOINC) | None | Local & Google Drive backup log (`backup_name`, `backup_type`, `file_path`, `file_size`, `product_count`, `category_count`, `drive_file_id`, `is_cloud`) |
| 6 | `change_log` | `id` (PK, AUTOINC) | None | Sync tracking (`action_type`, `table_name`, `record_id`, `description`, `is_synced`) |
| 7 | `credits` | `id` (PK, AUTOINC) | None | Customer/supplier credits & debts (`type`, `title`, `person_name`, `amount`, `currency`, `credit_date`, `due_date`, `due_date_millis`, `invoice_image_path`, `is_paid`, `notes`, `is_favorite`) |
| 8 | `invoices` | `id` (PK, AUTOINC) | None | Legacy/dedicated photo purchase receipts (`supplier_name`, `title`, `amount`, `currency`, `invoice_date`, `invoice_date_millis`, `image_path` NOT NULL, `notes`, `category_name`, `is_favorite`) |
| 9 | `invoice_categories` | `id` (PK, AUTOINC) | None | Categories for `invoices` (`name` UNIQUE) |
| 10 | `suppliers` | `id` (PK, AUTOINC) | Referenced by `supplier_transactions.supplier_id` | Suppliers (`full_name`, `phone`, `company_name`, `address`, `extra_contact`, `payment_term`, `notes`) |
| 11 | `supplier_transactions` | `id` (PK, AUTOINC) | `supplier_id` → `suppliers(id)` (`ON DELETE CASCADE`) | Supplier purchases/payments (`type`, `amount`, `payment_method`, `transaction_date`, `transaction_millis`, `note`, `receipt_image_path`, `running_balance`) |
| 12 | `stock_movements` | `id` (PK, AUTOINC) | `product_id` → `products(id)` (`ON DELETE CASCADE`) | Inventory audit trail (`delta_qty`, `reason`, `reference_id`, `note`, `created_at`) |
| 13 | `sales_invoices` | `id` (PK, AUTOINC) | Referenced by `sales_invoice_items.invoice_id` | Line-item sales invoices / Bon de commande (`invoice_number` UNIQUE, customer snapshot `customer_name/phone/code/ice/address`, `status`, `payment_method`, `pricing_mode`, `subtotal_original`, discount fields, `tax_rate`, `tax_amount`, `total_net`, `amount_paid`, `created_at_millis`, `created_at_label`, `notes`) |
| 14 | `sales_invoice_items` | `id` (PK, AUTOINC) | `invoice_id` → `sales_invoices(id)` (`ON DELETE CASCADE`) | Line items (`product_id`, `product_name`, `unit_price_std`, `unit_price_app`, `unit_cost`, `qty`, `line_total`, `discount_eligible`) |
| 15 | `tax_customers` | `id` (PK, AUTOINC) | None (referenced logically by `tax_invoices.customer_id`) | Tax invoice customers (`name`, `ice`, `if_number`, `code`, `address`, `phone`, `email`) |
| 16 | `tax_invoices` | `id` (PK, AUTOINC) | Referenced by `tax_invoice_items.tax_invoice_id` | Moroccan Factures avec TVA (`invoice_number` UNIQUE, `invoice_date`, `payment_method`, `order_reference`, `delivery_date`, `payment_status`, `amount_paid`, `remaining_amount`, `payment_date`, `due_date`, `payment_reference`, `include_bank_on_transfer`, customer snapshot fields, `discount_type/value`, `total_ht`, `total_discount`, `taxable_base`, `total_tva`, `total_ttc`, `store_snapshot_json`, `store_visibility_json`, `template_json_snapshot`, `notes`) |
| 17 | `tax_invoice_items` | `id` (PK, AUTOINC) | `tax_invoice_id` → `tax_invoices(id)` (`ON DELETE CASCADE`) | Tax invoice lines (`product_id`, `designation`, `quantity`, `unit`, `unit_price`, `discount_type/value`, `vat_rate`, `is_exempt`, `line_ht/discount/net_ht/tva/ttc`) |
| 18 | `invoice_templates` | `id` (PK, AUTOINC) | None | Custom Facture templates (`name`, `is_default`, `paper_size`, `theme_preset`, `show_logo`, `show_stamp`, `stamp_image_path`, `stamp_rotation`, column visibility flags, `show_rib`, `bank_name`, `rib_number`, `blocks_json`, `editor_version`, `updated_at`) |

*(Note: 18 tables total in `DatabaseHelper.java`; `onUpgrade` covers versions `< 2` through `< 11`, plus `safeAddColumn` for `installment_price` in `onOpen`.)*

---

## 4. Local File Storage & SharedPreferences Inventory

### Internal & External Directories
- `getFilesDir()/product_images/`: Product photos (`prod_<uuid>_orig.webp` and processed WebP/AVIF). Written by `ImageUtils`, restored by `LocalBackupManager`.
- `getFilesDir()/invoices/`: Purchase receipt and credit photos. Written by `AddInvoiceActivity` (lines 265, 283) and `AddCreditActivity` (lines 279, 297). **Not backed up to ZIP/Drive.**
- `getFilesDir()/supplier_receipts/`: Supplier transaction receipt photos. Written by `RecordSupplierPaymentActivity`, restored by `LocalBackupManager`.
- `getFilesDir()/store_assets/`: Restored store logo and template stamp images (`LocalBackupManager.getStoreAssetsDirectory()`).
- `getFilesDir()/backups/`: Rolling local backup ZIPs (`MyStore_Backup_yyyyMMdd_HHmmss.zip`), pruned by `enforceLocalRetentionPolicy()` to `max_retained_backups`.
- `getFilesDir()/updates/`: Downloaded APK installers (`ApkDownloadManager`).
- `getCacheDir()/{camera,shared_images,pdf_invoices,tax_invoices,editor_exports}/`: Ephemeral camera photos, share images, and generated PDFs.
- **SAF Directory (`KEY_SAF_BACKUP_TREE_URI`):** External user-chosen folder storing a single overwriting `MyStore_Backup.zip` (`LocalBackupManager.exportBackupToSaf()`). Survives uninstall.

### SharedPreferences Files (8)
1. `mystore_settings` (`SettingsManager.java`): Theme mode, theme index, font size, card display toggles, currency symbol, backup settings, last backup metadata, SAF URI, sort order.
2. `mystore_profile` (`StoreProfileManager.java`): Store identity, Moroccan tax IDs (`ICE`, `RC`, `IF`, `TP`, `CNSS`, `Capital`), VAT settings, bank/RIB/agence/fax, invoice & tax-invoice prefixes/serials, `invoice_design_template`.
3. `mystore_security` (`SecurityManager.java`): App startup/action password/PIN state.
4. `mystore_paper_config` (`PaperConfig.java`): Selected paper size preset (A4/A5/A6/Thermal 80/58/Custom) & custom mm dimensions.
5. `mystore_tax_layout_config` (`TaxInvoiceLayoutConfig.java`): Visibility toggles for tax invoice store fields (ICE, RC, IF, TP, CNSS, Capital, RIB, Bank, Agence, Tél, Fax, Email, Address).
6. `mystore_editor_recent_colors` (`EditorColorPickerDialog.java`): Recent color swatches in the Invoice Design Editor.
7. `mystore_google_auth_session_prefs` (`AuthSessionStore.java`): Encrypted (Android Keystore AES-GCM) Google sign-in authorization session cache.
8. `mystore_mandatory_update` (`UpdatePreferences.java`): Mandatory update gate state.

---

## 5. Google Drive Integration Architecture

Implemented in `GoogleDriveManager.java` using **direct `HttpURLConnection` calls to Google Drive REST API v3** (no Drive Android SDK wrapper):
- **Auth & Scopes:** `GoogleSignInOptions.DEFAULT_SIGN_IN` with `Scope("https://www.googleapis.com/auth/drive.file")` (`GoogleDriveManager.getGoogleSignInClient()`, lines 61–67).
- **OAuth2 Token:** `GoogleAuthUtil.getToken(context, account.getAccount(), "oauth2:" + DRIVE_SCOPE)` (`getAccessToken()`, lines 80–98).
- **Destination Folder:** Dedicated folder named `MyStore Backups` (`mimeType = 'application/vnd.google-apps.folder'`), searched or created in `getOrCreateBackupFolderId()` (lines 136–205).
- **Single-File Overwrite Model:** `CLOUD_BACKUP_FILENAME = "MyStore_Backup.zip"`. `resolveSingleBackupFileId()` (lines 213–274) checks cached `last_cloud_backup_id`, verifies non-trashed status, or queries `MyStore Backups` for `name contains 'MyStore_Backup'`, keeping only the newest file and **deleting older duplicates**.
- **Upload Methods:**
  - `<= 5 MB`: `uploadMultipart()` (`POST` with `X-HTTP-Method-Override: PATCH` for `files.update`, or `POST` for `files.create`).
  - `> 5 MB` (`RESUMABLE_THRESHOLD = 5 * 1024 * 1024`): `uploadResumable()` (2-step resumable session init + `PUT` bytes).
- **Background Scheduling:** `BackupWorker` (`androidx.work.Worker`) enqueued via `WorkManager.enqueueUniqueWork("google_drive_backup_work", KEEP/REPLACE)` with `NetworkType.UNMETERED` (Wi-Fi only) or `CONNECTED`. Note: **no `PeriodicWorkRequest`** exists; triggers are strictly event-driven from `BackupManager` (product/category changes) or manual button clicks.

---

## 6. Exact Backup Upload Flow (UI → Cloud)

1. User taps **"نسخ احتياطي الآن"** (`btnBackupNow`) in `BackupActivity.initViews()` → `handleBackupNow()` (line 340).
2. Calls `BackupManager.performManualBackup(context, callback)` (line 135) on a single-thread executor.
3. Calls `LocalBackupManager.createBackupZip(context, "MANUAL")` (line 95):
   - Runs `PRAGMA wal_checkpoint(FULL);` on `mystore.db`.
   - Creates `getFilesDir()/backups/MyStore_Backup_<yyyyMMdd_HHmmss>.zip`.
   - Writes `database.sqlite`, product images, deleted product images + JSON, supplier receipt images, store logo, template stamps, `store_profile.json`, `backup_history.json`, and `backup_info.json`.
   - Inserts a `BackupRecord` into `backup_history`, updates `SettingsManager` local backup stats, exports to SAF if configured, and runs `enforceLocalRetentionPolicy()`.
4. If `settings.isGoogleDriveBackupEnabled() && GoogleDriveManager.isAccountConnected(context)`:
   - Calls `GoogleDriveManager.uploadBackup(context, zip, "Manual Google Drive Backup")` (line 283).
   - Acquires OAuth2 token, resolves `MyStore Backups` folder ID and existing `MyStore_Backup.zip` file ID, and uploads (in-place `PATCH` update if existing, else `files.create`).
   - On success: inserts `GOOGLE_DRIVE` `BackupRecord` into `backup_history`, calls `dbHelper.markAllChangesSynced()`, clears pending flag & resets `products_added_since_backup`.

---

## 7. Backup File Structure & Contents (`MyStore_Backup.zip`)

Verified in `LocalBackupManager.createBackupZip()` (lines 95–343):
- `database.sqlite` — Full copy of `mystore.db` after `PRAGMA wal_checkpoint(FULL);`.
- `images/product_<productId>/<filename>` — Files from `product_images` table that exist on disk.
- `deleted_products/deleted_products.json` — JSON export of `deleted_products` records.
- `deleted_products/images/<filename>` — Files from `deleted_products.image_path` that exist on disk.
- `supplier_receipts/<txId>_<filename>` — Files from `supplier_transactions.receipt_image_path`.
- `store_assets/logo_<filename>` — File from `StoreProfileManager.getLogoPath()`.
- `store_assets/stamp_<templateId>_<filename>` — Files from `invoice_templates.stamp_image_path`.
- `store_profile.json` — 16 fields from `StoreProfileManager`.
- `backup_history.json` — JSON export of `backup_history` rows.
- `backup_info.json` — Metadata (`app_name`, `database_version: 7` [hardcoded], counts, and manifests for images, deleted images, supplier receipts, and store assets).

---

## 8. Complete Backup Coverage Matrix

| Data Category | Stored Locally | Included in Google Drive Backup | Restored | Evidence (Source File & Method) |
|---|---|---|---|---|
| **Products & Categories** | **YES** (`products`, `categories`) | **YES** (inside `database.sqlite`) | **YES** | `DatabaseHelper.java`, `LocalBackupManager.createBackupZip()` L122, `restoreFromZip()` L388 |
| **Product Images** | **YES** (`files/product_images/` + `product_images`) | **YES** (`images/product_<id>/...` + manifest) | **YES** (extracted & SQLite paths updated) | `ImageUtils.java` L153, `LocalBackupManager.java` L128–160, L432–455 |
| **Deleted Products Archive** | **YES** (`deleted_products` + images) | **YES** (`database.sqlite`, JSON, `deleted_products/images/`) | **YES** | `LocalBackupManager.java` L163–198, L457–468 |
| **Customers (Tax)** | **YES** (`tax_customers`) | **YES** (inside `database.sqlite`) | **YES** | `DatabaseHelper.java` L666, `LocalBackupManager.java` L122, L388 |
| **Suppliers & Transactions** | **YES** (`suppliers`, `supplier_transactions`) | **YES** (inside `database.sqlite` + `supplier_receipts/`) | **YES** (receipt paths updated) | `DatabaseHelper.java` L741–795, `LocalBackupManager.java` L201–227, L471–485 |
| **Invoices (Tax / Factures)** | **YES** (`tax_invoices`, `tax_invoice_items`) | **YES** (inside `database.sqlite`) | **PARTIAL** (`store_snapshot_json.logoPath` & `ImageElement` paths not rewritten) | `DatabaseHelper.java` L678–738, `TaxInvoiceStoreProfile.java` L102, `LocalBackupManager.java` |
| **Bon de commande / Sales Invoices** | **YES** (`sales_invoices`, `sales_invoice_items`) | **YES** (inside `database.sqlite`) | **YES** | `DatabaseHelper.java` L809–852, `LocalBackupManager.java` L122, L388 |
| **Bon de livraison** | **NO** (no dedicated table/module found; `delivery_date` field exists on `tax_invoices`) | **NO** (only `tax_invoices.delivery_date` via `database.sqlite`) | **NO** | `DatabaseHelper.java` L685 |
| **Purchase Receipts (`invoices` & `credits`)** | **YES** (`invoices`, `invoice_categories`, `credits`, `files/invoices/`) | **PARTIAL** (SQLite rows YES; **receipt image files in `files/invoices/` NO**) | **PARTIAL** (rows restored, image paths broken) | `AddInvoiceActivity.java` L265, `AddCreditActivity.java` L279, `LocalBackupManager.java` (omits `invoices/`) |
| **Payments** | **YES** (`tax_invoices` payment cols, `sales_invoices.amount_paid`, `supplier_transactions`, `credits`) | **YES** (inside `database.sqlite` + `supplier_receipts/`) | **YES** (except `credits` receipt photos) | `DatabaseHelper.java`, `LocalBackupManager.java` |
| **Stock Movements** | **YES** (`stock_movements`) | **YES** (inside `database.sqlite`) | **YES** | `DatabaseHelper.java` L796, `LocalBackupManager.java` |
| **Store Information** | **YES** (`mystore_profile` SharedPreferences) | **PARTIAL** (16/23 fields in `store_profile.json` + logo file) | **PARTIAL** (7 fields omitted: `cnss`, `capital`, `bank_agence`, `fax`, `tax_invoice_prefix`, `next_tax_invoice_serial`, `invoice_design_template`) | `StoreProfileManager.java`, `LocalBackupManager.java` L264–283, L524–545 |
| **Invoice Templates & Custom Designs** | **YES** (`invoice_templates` + stamp files) | **PARTIAL** (DB rows + `stamp_image_path` files YES; editor `ImageElement.imagePath` files **NO**) | **PARTIAL** (stamps rewritten; custom `ImageElement` paths not rewritten) | `TemplateDao.java`, `ImageElement.java` L18, `LocalBackupManager.java` L243–262, L496–515 |
| **Settings & Preferences** | **YES** (`SettingsManager`, `PaperConfig`, `TaxInvoiceLayoutConfig`, `SecurityManager`, etc.) | **NO** | **NO** | `SettingsManager.java`, `PaperConfig.java`, `TaxInvoiceLayoutConfig.java`, `SecurityManager.java` |
| **Generated PDFs / Exported Images** | **YES** (ephemeral in `getCacheDir()`) | **NO** | **NO** | `InvoicePdfGenerator.java`, `TaxInvoiceDocumentGenerator.java`, `InvoiceEditorExporter.java` |

---

## 9. Product Image Backup Analysis

- **Storage:** `ImageUtils` saves product images as local files in `getFilesDir()/product_images/` (`prod_<uuid>_orig.webp` and compressed WebP/AVIF) and stores absolute paths in `products.image_path` and `product_images.image_path`.
- **Backup:** `LocalBackupManager.createBackupZip()` iterates `dbHelper.getAllProductImages()`, copies each existing file to `images/product_<productId>/<filename>`, and records `image_id`, `product_id`, `is_primary`, and `file_name` in `backup_info.json` (`images_manifest`).
- **Uninstall → Reinstall → Restore:** Even if the Android package user path or internal directory changes, `restoreFromZip()` extracts all `images/` entries into the new `getImagesDirectory(context)` and executes `updateProductImageRecordPath()` / `updateProductPrimaryImagePath()` using `images_manifest`.
- **Conclusion:** Product images **are** physically backed up and recoverable across uninstall/reinstall, provided the image files existed on disk when the backup was created.

---

## 10. Invoice and Document Backup Analysis

- **Factures (`tax_invoices` + `tax_invoice_items`):** Stored in `mystore.db` with full financial calculations (`total_ht`, `total_discount`, `taxable_base`, `total_tva`, `total_ttc`, `payment_status`, `amount_paid`, `remaining_amount`), customer snapshot, `store_snapshot_json`, `store_visibility_json`, and `template_json_snapshot`. Reconstructible after restore, **except** `store_snapshot_json` embeds the original `logoPath` string (which is not rewritten on restore if the path changed) and any `ImageElement` file paths inside `template_json_snapshot` are not backed up.
- **Sales Invoices / Bon de commande (`sales_invoices` + `sales_invoice_items`):** Fully backed up in `database.sqlite` and restored cleanly, including line items, customer snapshots, discounts, and TVA.
- **Bon de livraison:** No separate database table exists; `tax_invoices` stores `delivery_date`.
- **Legacy Purchase Receipts (`invoices`) & Credits (`credits`):** Database rows are restored, but their photo files in `getFilesDir()/invoices/` are **never added to the ZIP**, resulting in broken image paths after uninstall/reinstall.
- **Document Numbering:** `invoice_prefix` and `next_invoice_serial` are backed up in `store_profile.json`, but `tax_invoice_prefix` and `next_tax_invoice_serial` are **omitted** and reset to `FA` / `1` on a fresh install.
- **Generated PDFs / Images:** Stored only in `getCacheDir()` (`pdf_invoices/`, `tax_invoices/`, `editor_exports/`, `shared_images/`) and excluded from backups (reproducible on demand from DB records).

---

## 11. Custom Template Backup Analysis

- `invoice_templates` rows (ID, name, `is_default`, paper size, theme preset, visibility flags, RIB, `blocks_json` with all element positions/text/shapes/layers, `editor_version`, `updated_at`) are backed up inside `database.sqlite`.
- Template stamp images (`stamp_image_path`) are copied to `store_assets/stamp_<tplId>_<name>` and their paths are rewritten on restore (`LocalBackupManager.java` L496–515).
- **Gap:** Custom `ImageElement` blocks inside `blocks_json` store `imagePath` (`ImageElement.java` L18), which `LocalBackupManager` does **not** scan, copy into the ZIP, or rewrite on restore.

---

## 12. Restore Implementation Analysis

- **Entry Points:** `BackupActivity.showLocalBackupsDialog()`, `BackupActivity.showDriveBackupsDialog()`, `BackupHistoryActivity.onRestore()`, and `LocalBackupManager.restoreFromSafUri()`. All UI paths require password/auth confirmation via `AuthHelper.authenticate()`.
- **Type of Restore:** **Mixed restore (full SQLite database replacement + selected asset file extraction + partial `store_profile.json` import)**. It does **not** merge records; it overwrites `mystore.db` completely.
- **Steps in `LocalBackupManager.restoreFromZip()` (lines 364–565):**
  1. Validates ZIP contains `database.sqlite` and `backup_info.json` (`validateBackupZip()`).
  2. Copies current `mystore.db` to `mystore.db.safety`.
  3. Closes `DatabaseHelper` and extracts `database.sqlite`, `images/`, `deleted_products/images/`, `supplier_receipts/`, `store_assets/`.
  4. Rewrites SQLite paths for `product_images`, `products`, `deleted_products`, `supplier_transactions`, and `invoice_templates.stamp_image_path` using `backup_info.json`.
  5. Restores 16 fields of `StoreProfileManager` from `store_profile.json`.
  6. Deletes `mystore.db.safety` on success, or rolls back on exception.
- **Gaps Found:**
  - **No `database_version` check** before overwriting `mystore.db` (if an older backup is restored, `SQLiteOpenHelper` relies on `onUpgrade`; if a newer schema backup is restored onto an older app, `SQLiteOpenHelper.onDowngrade` is not overridden and will throw `SQLiteException`).
  - **Does not delete `mystore.db-wal` / `mystore.db-shm`** before overwriting `mystore.db`, risking stale WAL replay/corruption if WAL was active.
  - **Does not delete the temporary downloaded Drive ZIP** (`getCacheDir()/<backupName>`) in `BackupActivity.downloadAndRestoreDriveBackup()` (line 434).

---

## 13. Security and Reliability Audit

- **Encryption:** Backup ZIPs (`MyStore_Backup.zip`) are **NOT encrypted** (standard `ZipOutputStream`). Customer PII (names, phones, addresses, ICE/IF) and full financial/tax records are stored in plaintext inside the ZIP on local storage, SAF, and Google Drive. Transport to Google Drive uses HTTPS/TLS only.
- **OAuth Scope:** Uses `drive.file` (least-privilege scope: access only to files created/opened by the app).
- **Token Storage:** Managed by Google Play Services (`GoogleSignIn` / `GoogleAuthUtil`); `AuthSessionStore` encrypts session metadata with Android Keystore AES-256-GCM.
- **Integrity Validation:** `validateBackupZip()` only checks that `database.sqlite` and `backup_info.json` entries exist in the ZIP; there is **no checksum/hash** and no `PRAGMA integrity_check`.
- **Duplicate Prevention:** `GoogleDriveManager.resolveSingleBackupFileId()` actively prevents and cleans up duplicate `MyStore_Backup*` files in Drive.
- **Silent Failure Risk:** Background `BackupWorker` retries via WorkManager backoff and records `last_cloud_backup_error` in `SettingsManager`, but only surfaces errors when the user opens `BackupActivity` (no push notification on background failure).

---

## 14. Failure Scenario Analysis

| Scenario | Recoverable Data | Lost / At-Risk Data |
|---|---|---|
| **1. Uninstall & Reinstall (with Drive or SAF backup)** | All 18 SQLite tables (as of last backup), product/deleted-product images, supplier receipts, store logo, template stamps, 16 store profile fields | Purchase/credit receipt photos (`files/invoices/`), all `SharedPreferences` (`SettingsManager`, `PaperConfig`, `TaxInvoiceLayoutConfig`, `SecurityManager`), 7 `StoreProfileManager` fields (incl. tax invoice serials & design choice), editor `ImageElement` files, any invoices/suppliers/sales created since last product/category backup |
| **2. Phone Change / 3. Lost or Damaged Phone** | Same as Scenario 1 (if Google Drive backup ran after latest changes) | Same as Scenario 1 + any changes made after the last product/category-triggered or manual backup |
| **4. Clear App Data** | Same as Scenario 1 (via Google Drive or SAF) | Local `files/backups/` is wiped with app data; recovery depends on Drive or SAF |
| **5. Incomplete / Corrupted Drive Backup** | `validateBackupZip()` rejects ZIP if `database.sqlite` or `backup_info.json` is missing; local data untouched | If ZIP is valid-looking but `database.sqlite` is truncated, `safety` rollback protects local DB if exception occurs during restore, otherwise DB may fail on open |
| **6. Product Images Missing** | `createBackupZip()` logs missing paths in `backup_info.json` (`missing_images`) and continues | Missing image files cannot be recovered; DB rows remain |
| **7. Local DB Schema Changes After Update** | Upgrading older backup: `DatabaseHelper.onUpgrade()` migrates v1→v11 | Downgrading newer backup onto older app: `onDowngrade` not overridden → crash (`SQLiteException`) |
| **8. Custom Invoice Template Deleted Locally** | Recoverable if backup was taken before deletion (via DB restore) | If no backup was taken after template creation (since template edits do NOT trigger auto-backup), permanently lost |
| **9. Backup Has DB Without Image Files** | All SQLite text/numeric data restored | Image paths in DB point to missing files (broken images) |
| **10. Restore Older Backup Over Newer Local Data** | Restores older snapshot cleanly (with safety rollback on error) | All newer local records (sales, tax invoices, products, suppliers) are **overwritten and lost** unless a manual backup was made first |

---

## 15. Missing Backup Coverage (Prioritized)

### Critical
1. **No Auto-Backup Triggers for Sales, Tax Invoices, Suppliers, Credits, Purchase Receipts, or Templates:** `BackupManager` is only invoked on Product/Category changes (`AddProductActivity`, `ProductDetailsActivity`, `CategoriesActivity`, `BackupHistoryActivity`). A store can issue dozens of Factures/sales/payments without ever triggering a backup.
2. **Purchase & Credit Receipt Photos (`files/invoices/`) Excluded:** `TABLE_INVOICES` and `TABLE_CREDITS` image files are never added to `MyStore_Backup.zip`.

### High
3. **7 `StoreProfileManager` Fields Omitted from `store_profile.json`:** `tax_invoice_prefix`, `next_tax_invoice_serial` (risking duplicate Facture numbers after restore), `invoice_design_template`, `cnss`, `capital`, `bank_agence`, `fax`.
4. **Restore Does Not Delete `-wal` / `-shm` Files:** Overwriting `mystore.db` while stale WAL/SHM files exist can corrupt the restored database.
5. **Custom Editor `ImageElement` Files & `store_snapshot_json.logoPath` Not Backed Up / Rewritten.**
6. **Unencrypted Backup ZIPs:** Sensitive customer/financial data stored in plaintext inside ZIP.

### Medium
7. **All Other `SharedPreferences` Excluded:** `SettingsManager`, `PaperConfig`, `TaxInvoiceLayoutConfig`, `SecurityManager` (app password), `EditorColorPickerDialog` recent colors.
8. **Hardcoded `database_version: 7` in `backup_info.json`** (actual is `11`) and **no version compatibility check** on restore.

### Low
9. **Temp Cache Cleanup:** `BackupActivity.downloadAndRestoreDriveBackup()` leaves downloaded `MyStore_Backup.zip` in `getCacheDir()`.
10. **No Periodic Scheduled Backup:** Only event-driven `OneTimeWorkRequest` exists.

---

## 16. Questions That Cannot Be Answered From Source Code Alone

1. Whether the Google Cloud project (`383221348854` referenced in `GoogleDriveManager.parseGoogleApiError()`) currently has the Google Drive API enabled, OAuth consent screen verified/published, and valid SHA-1 signing fingerprints configured for release/debug builds.
2. Whether end-users have actually granted SAF folder permissions (`KEY_SAF_BACKUP_TREE_URI`) or connected a Google account on their devices.
3. Actual size of production `mystore.db` + `product_images/` on user devices (which determines whether Android Auto Backup's 25 MB limit is exceeded).
