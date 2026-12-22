# MyStore Full-Application Backup & Restore Architecture (v2)

## 1. Complete Storage Architecture
- **SQLite Database:** `mystore.db` (`DatabaseHelper.getDatabaseVersion() == 11`), 18 tables with foreign-key enforcement (`PRAGMA foreign_keys=ON`).
- **Internal File Directories (`Context.getFilesDir()`):** `product_images/`, `invoices/` (purchase & credit receipt photos), `supplier_receipts/`, `store_assets/` (logo & template stamps), `template_images/` (editor `ImageElement` assets), `backups/`, `updates/`.
- **External SAF Backup:** User-selected directory URI (`KEY_SAF_BACKUP_TREE_URI`) storing `MyStore_Backup.zip`.
- **SharedPreferences (8 files):** `mystore_profile`, `mystore_settings`, `mystore_paper_config`, `mystore_tax_layout_config`, `mystore_security`, `mystore_editor_recent_colors`, `mystore_google_auth_session_prefs` (Android Keystore AES-GCM, excluded from backup), `mystore_mandatory_update` (device update gate, excluded from backup).

## 2. Persistent Data Sources Covered
- All 18 SQLite tables (`categories`, `products`, `product_images`, `deleted_products`, `backup_history`, `change_log`, `credits`, `invoices`, `invoice_categories`, `suppliers`, `supplier_transactions`, `stock_movements`, `sales_invoices`, `sales_invoice_items`, `tax_customers`, `tax_invoices`, `tax_invoice_items`, `invoice_templates`).
- All referenced media files across product images, deleted-product images, supplier receipts, purchase receipts, credit receipts, store logo, template stamps, and custom editor `ImageElement` assets.
- All 23 `StoreProfileManager` fields, all user-configurable `SettingsManager` keys, `PaperConfig`, `TaxInvoiceLayoutConfig`, editor recent colors, and non-secret `SecurityManager` policy flags.

## 3. Google Drive Folder Structure
```text
MyStore_Backups/
├── backup_manifest.json
├── latest_backup.json
└── backups/
    └── backup_yyyy-MM-dd_HHmmss_<shortId>.zip
```
Each backup creates a new versioned ZIP inside `MyStore_Backups/backups/` without overwriting prior valid backups. `GoogleDriveManager.listDriveBackups()` also remains backward-compatible with legacy `MyStore Backups/MyStore_Backup.zip` files.

## 4. Backup ZIP & Manifest Structure (`BackupManifest` v2)
- `manifest.json` — `backup_id`, `app_version`, `backup_format_version` (`2`), `database_schema_version` (`DatabaseHelper.getDatabaseVersion()`), `created_at`, `trigger_type`, `status`, `data_categories`, `entity_counts`, `files` (each with `zip_path`, `category`, `size_bytes`, `sha256`, `record_id`, `parent_id`, `is_primary`, `extra_key`), and `missing_files`.
- `checksums.json` — Map of `zip_path -> sha256`.
- `database/main_database.db` & `database/database_metadata.json`.
- `media/{product_images,deleted_product_images,supplier_receipts,purchase_receipts,credit_receipts,store_logo}/`.
- `invoice_templates/{templates.json,default_template.json,stamps/,images/}`.
- `settings/{store_profile.json,app_settings.json,document_settings.json,user_preferences.json}`.
- `deleted_products/deleted_products.json` & `backup_history.json`.

## 5. Backup Creation Workflow
1. `BackupActivity` / `BackupManager` / `BackupWorker` triggers `LocalBackupManager.createBackupZip(context, triggerType, progress)`.
2. Runs `PRAGMA wal_checkpoint(TRUNCATE)` on `mystore.db` so the SQLite file is standalone and consistent.
3. Copies `mystore.db` and writes `database_metadata.json`.
4. `MediaBackupManager.collectAllMedia()` copies all referenced files and computes SHA-256 checksums.
5. Exports `invoice_templates/templates.json` and `default_template.json`.
6. `SettingsBackupManager.exportAllSettingsFiles()` exports all 4 JSON settings files.
7. Writes `checksums.json` and `manifest.json` (`status = COMPLETED`), then `BackupValidator.validateZip()` verifies the archive before recording success.
8. Uploads versioned ZIP to `MyStore_Backups/backups/` via `GoogleDriveManager.uploadBackup()` (multipart `<= 5 MB`, resumable `> 5 MB`), then updates `latest_backup.json` and `backup_manifest.json`.

## 6. Restore Workflow & Safety Strategy
1. `BackupActivity` downloads the selected Drive backup to `getCacheDir()` (deleted in `finally` after restore) and prompts password/biometric confirmation via `AuthHelper.authenticate()`.
2. `LocalBackupManager.restoreFromZip()` runs `BackupValidator.validateZip()` (format & `databaseSchemaVersion <= currentAppDbVersion`).
3. Extracts ZIP safely (with zip-slip path-traversal protection) into `getCacheDir()/restore_staging_<ts>/`.
4. `BackupValidator.validateStagedV2()` verifies every file's size, SHA-256 checksum, and runs `PRAGMA integrity_check` on `database/main_database.db`.
5. Snapshots `mystore.db` to `mystore.db.safety`, closes `DatabaseHelper`, deletes stale `-wal` and `-shm` sidecar files, and replaces `mystore.db`.
6. `MediaBackupManager.restoreMediaAndRewritePaths()` restores media files to their new app-local directories and rewrites all SQLite and JSON (`blocks_json`, `template_json_snapshot`, `store_snapshot_json`) paths so fresh-install restores work across devices.
7. Restores all settings via `SettingsBackupManager`.
8. On any exception, rolls back `mystore.db.safety` and deletes the staging directory.

## 7. Security, Permissions & Exclusions
- **Google Drive Scope:** Least-privilege `https://www.googleapis.com/auth/drive.file`.
- **Excluded Intentionally:** Ephemeral `getCacheDir()` files (`camera/`, `shared_images/`, `pdf_invoices/`, `tax_invoices/`, `editor_exports/`), APK downloads (`updates/`), OAuth tokens (`AuthSessionStore`), and cryptographic password hashes/salts (`SecurityManager.sec_pwd_hash` / `sec_pwd_salt`).
- **Remaining Limitations:**
  - Backup ZIPs are not encrypted at rest with a user passphrase (transport uses HTTPS/TLS).
  - Password/PIN lock hash is device-local (`SecurityManager` policy flags are restored, but the user sets a new PIN/password if reinstalling on a new device).
  - No `PeriodicWorkRequest` is scheduled; backups are manual or event-driven via `BackupManager`.
  - No live Google Drive upload/restore was executed in this static verification task.

## 8. Files Created & Modified
- Created: `app/src/main/java/com/client/mystore/utils/backup/BackupManifest.java`
- Created: `app/src/main/java/com/client/mystore/utils/backup/MediaBackupManager.java`
- Created: `app/src/main/java/com/client/mystore/utils/backup/SettingsBackupManager.java`
- Created: `app/src/main/java/com/client/mystore/utils/backup/BackupValidator.java`
- Modified: `app/src/main/java/com/client/mystore/utils/LocalBackupManager.java`
- Modified: `app/src/main/java/com/client/mystore/utils/GoogleDriveManager.java`
- Modified: `app/src/main/java/com/client/mystore/utils/BackupManager.java`
- Modified: `app/src/main/java/com/client/mystore/utils/BackupWorker.java`
- Modified: `app/src/main/java/com/client/mystore/BackupActivity.java`
- Modified: `app/src/main/java/com/client/mystore/database/DatabaseHelper.java`
- Modified: `app/src/main/java/com/client/mystore/database/TaxInvoiceDao.java`
- Modified: `app/src/main/java/com/client/mystore/database/TemplateDao.java`
