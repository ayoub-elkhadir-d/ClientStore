# Project Audit — Client Store (`com.client.mystore`)

> **Audit Scope:** Read-only technical audit of the existing Android application at `C:/Users/safiy/Client`. No source code was modified.
> **Application Version:** `versionCode = 1`, `versionName = "1.0"`
> **SDK & Toolchain:** `compileSdk = 37`, `targetSdk = 37`, `minSdk = 24`, Java 11, AGP `9.5.3`
> **Language:** Java (100% of production and test code) with XML View layouts (Material 3 DayNight).

---

## 1. Architecture & Package Structure

The app follows a traditional **Activity-centric MVC / direct-SQLite** architecture with singleton manager/helper classes and no DI framework (no Hilt/Dagger), no Jetpack ViewModel/LiveData/Room, and no Jetpack Navigation Component runtime usage (note: `navigation-fragment` and `navigation-ui` exist in `gradle/libs.versions.toml` but are unused in `app/build.gradle.kts`).

### Package Layout (`app/src/main/java/com/client/mystore/`)

| Package | Responsibility | Key Files |
|---|---|---|
| `(root)` | `Application`, `BaseActivity`, and 15 feature/gate `Activity` classes | `MyStoreApp.java`, `BaseActivity.java`, `MainActivity.java`, `AuthGateActivity.java`, `MandatoryUpdateActivity.java`, `PasswordActivity.java`, `AddProductActivity.java`, `ProductDetailsActivity.java`, `CategoriesActivity.java`, `AddCreditActivity.java`, `AddInvoiceActivity.java`, `InvoiceViewerActivity.java`, `BackupActivity.java`, `BackupHistoryActivity.java`, `SettingsActivity.java`, `ImageViewerActivity.java`, `BackgroundRemovalActivity.java` |
| `adapters/` | 13 `RecyclerView` / `ViewPager2` adapters | `ProductAdapter`, `CategoryChipAdapter`, `CategoryManageAdapter`, `CreditAdapter`, `CreditCategoryAdapter`, `InvoiceAdapter`, `InvoiceCategoryAdapter`, `BackupRecordAdapter`, `DeletedProductAdapter`, `BackgroundRemovalAdapter`, `ProductGalleryAdapter`, `SelectedImagesAdapter`, `ThemeAdapter` |
| `auth/` | Google Credential Manager auth + GitHub email allowlist verification | `AppAuthManager`, `AuthCheckResult`, `AuthConfig`, `AuthSessionStore`, `GitHubAuthRepository`, `GitHubEmailAllowlistParser`, `GoogleCredentialHelper`, `GoogleIdTokenVerifier`, `SimpleJsonParser`, `VerifiedGoogleAccount` |
| `database/` | Raw `SQLiteOpenHelper` database (`mystore.db`, schema v6) | `DatabaseHelper.java` (1,696 lines) |
| `dialogs/` | Reusable modal dialog helpers | `PasswordDialog.java` |
| `models/` | 7 plain Java model POJOs | `Product`, `ProductImage`, `Category`, `CreditRecord`, `Invoice`, `BackupRecord`, `DeletedProduct` |
| `update/` | Mandatory remote APK update gate via GitHub metadata | `AppLaunchCoordinator`, `UpdateManager`, `UpdateConfig`, `UpdateMetadata`, `UpdatePreferences`, `UpdateCheckResult`, `GitHubUpdateRepository`, `ApkDownloadManager`, `ApkVerifier`, `ApkInstallationManager`, `UpdateInstallResultReceiver` |
| `utils/` | Cross-cutting utilities (backup, Drive, security, reminders, imaging, settings, themes) | `SettingsManager`, `SecurityManager`, `ThemeManager`, `AuthHelper`, `BackupManager`, `BackupWorker`, `LocalBackupManager`, `GoogleDriveManager`, `ImageUtils`, `CreditReminderHelper`, `CreditReminderReceiver`, `CategoryIconHelper`, `NetworkUtils` |
| `views/` | Custom views | `ZoomImageView.java` |

### Application Entry & Gate Flow

- `MyStoreApp.onCreate()`: Forces Arabic (`ar`) locale + RTL, applies theme mode via `SettingsManager`, registers `AppLaunchCoordinator` lifecycle monitor.
- `BaseActivity`: Enforces Arabic RTL context, applies selected custom theme (`ThemeManager`), and runs **mandatory session-level gates** on `onCreate()` and `onStart()`:
  1. `AppAuthManager.isSessionAuthorized()` → redirects to `AuthGateActivity`
  2. `UpdateManager.isMandatoryUpdatePending()` → redirects to `MandatoryUpdateActivity`
  3. `AppLaunchCoordinator.isLaunchGatePassed()` → redirects to `AuthGateActivity`
- **Launcher Activity:** `AuthGateActivity` (`MAIN`/`LAUNCHER`, `singleTask`).

---

## 2. Dependencies (`app/build.gradle.kts` & `gradle/libs.versions.toml`)

| Library | Version | Purpose |
|---|---|---|
| `androidx.activity:activity-ktx` | `1.13.0` | Activity Result APIs / edge-to-edge helpers |
| `androidx.appcompat:appcompat` | `1.6.1` | `AppCompatActivity`, DayNight theming |
| `androidx.constraintlayout:constraintlayout` | `2.1.4` | XML layouts |
| `com.google.android.material:material` | `1.10.0` | Material 3 UI components |
| `androidx.biometric:biometric` | `1.1.0` | Biometric unlock |
| `androidx.documentfile:documentfile` | `1.1.0` | SAF folder backup export/restore |
| `androidx.work:work-runtime` | `2.10.0` | Scheduled & immediate cloud backups (`BackupWorker`) |
| `com.google.android.gms:play-services-auth` | `20.7.0` | Google Drive backup OAuth sign-in |
| `com.google.android.gms:play-services-mlkit-subject-segmentation` | `16.0.0-beta1` | On-device AI background removal |
| `androidx.credentials:credentials` | `1.6.0` | App auth gate (Credential Manager) |
| `androidx.credentials:credentials-play-services-auth` | `1.6.0` | Google credential provider |
| `com.google.android.libraries.identity.googleid:googleid` | `1.2.1` | Google ID token option |
| `junit:junit` / `ext-junit` / `espresso-core` | `4.13.2` / `1.3.0` / `3.7.0` | Testing |

> **Notable Build Observation:** `release` signing config is referenced by both `debug` and `release` build types in `app/build.gradle.kts` (values should be managed carefully and never committed to public repos).

---

## 3. Activities Inventory (15 Activities)

1. **`AuthGateActivity`** — Launcher gate: silent returning-user check, interactive Google Sign-In, GitHub email allowlist check, blocked/unauthorized retry screen.
2. **`MandatoryUpdateActivity`** — Blocking remote APK update screen with download progress, SHA-256/signature/package verification, and `PackageInstaller` session flow.
3. **`PasswordActivity`** — Local app lock setup (`MODE_SETUP`) and unlock (`MODE_UNLOCK`) with password or biometric auth.
4. **`MainActivity`** (1,369 lines) — Main dashboard hosting 3 in-place sections via `DrawerLayout` + `NavigationView` (and responsive `layout-w600dp` nav rail):
   - Products section (`layoutSectionProducts`): categories chip bar, search, product grid, favorites filter, multi-select delete toolbar, backup warning banner.
   - Credit section (`layoutSectionCredit`): lent/borrowed KPI summary cards, filter chips, credit records list.
   - Invoices section (`layoutSectionInvoices`): dedicated purchase receipt invoices list with invoice category chips and favorites toggle.
   - Contextual `FAB` launching `AddProductActivity`, credit type dialog → `AddCreditActivity`, or `AddInvoiceActivity`.
5. **`AddProductActivity`** (766 lines) — Create/edit product with multi-image picker/camera, optional AI background removal (`BackgroundRemovalActivity`), expandable sections (basic info, properties, dimensions, weight/volume), currency dropdown.
6. **`ProductDetailsActivity`** (726 lines) — Product gallery (`ViewPager2`), price reveal/mask toggles, profit calculation, specifications, add more images, edit/delete, promotional poster generator & share dialog.
7. **`CategoriesActivity`** (192 lines) — CRUD management for product categories with product count warnings.
8. **`AddCreditActivity`** (406 lines) — Create/edit lent or borrowed credit record with person, amount, currency, credit date, due date (schedules reminder alarm), optional invoice image attachment.
9. **`AddInvoiceActivity`** (405 lines) — Create/edit independent **purchase receipt** invoice with supplier name, date, dedicated invoice category (with quick-add), amount, currency, title, notes, required receipt photo.
10. **`InvoiceViewerActivity`** (212 lines) — Zoomable viewer for purchase receipt image with favorite toggle, save to gallery, edit, delete.
11. **`BackgroundRemovalActivity`** (227 lines) — Batch ML Kit Subject Segmentation preview screen allowing user to accept processed white-background images or keep originals.
12. **`ImageViewerActivity`** (139 lines) — Full-screen pinch-to-zoom gallery viewer (`ViewPager2` + `ZoomImageView`).
13. **`BackupActivity`** (469 lines) — Backup dashboard showing local backup status, Google Drive connection/status, backup now, restore from local/Drive, delete Drive backups.
14. **`BackupHistoryActivity`** (190 lines) — Two-tab screen: Backup Records history (with restore) and Deleted Products archive (with restore).
15. **`SettingsActivity`** (585 lines) — Account sign-out, password/biometric/masking security toggles, light/dark theme & compact card toggles, card field visibility checkboxes, currency symbol, auto local/Drive backup rules, SAF backup folder picker, confirm-delete toggle.

---

## 4. XML Layouts & Responsive Resources

- **15 Activity layouts** in `res/layout/`
- **7 tablet/wide-screen overrides** in `res/layout-w600dp/`: `activity_main`, `activity_add_product`, `activity_product_details`, `activity_add_credit`, `activity_add_invoice`, `activity_backup`, `activity_settings`
- **6 dialog layouts**: `dialog_add_category_quick`, `dialog_category_edit`, `dialog_change_password`, `dialog_credit_type_selection`, `dialog_password_confirm`, `dialog_promotional_poster` (`dialog_promotional_customization`)
- **13 item layouts**: `item_product`, `item_category_chip`, `item_category_manage`, `item_credit`, `item_invoice`, `item_deleted_product`, `item_backup_record`, `item_background_removal_card`, `item_gallery_image`, `item_gallery_carousel_image`, `item_gallery_grid_image`, `item_selected_image`, `item_theme_card`, `item_viewer_page`
- **Chrome/Navigation**: `nav_header_main`, `layout_nav_rail_header`, `layout_promotional_poster`, `menu/nav_drawer_menu.xml`, `menu/bottom_nav_menu.xml` (currently only 1 item: `nav_products`)
- **Theming**: `res/values/colors.xml` + `values-night/colors.xml`, `res/values/themes.xml` + `values-night/themes.xml` (base `Theme.Drogri` + 10 custom accent themes: OceanBlue, ForestGreen, RoyalPurple, SunsetOrange, GoldenYellow, RosePink, Teal, Midnight, Burgundy, Emerald).
- **Dimensions/Integers**: `values/`, `values-w600dp/`, `values-w840dp/`.

---

## 5. Database Schema (`mystore.db` — Version 6)

Managed in `DatabaseHelper.java` with foreign keys enabled (`PRAGMA foreign_keys=ON`):

| Table | Purpose | Key Columns |
|---|---|---|
| `categories` | Product categories | `id`, `name` (UNIQUE). Seeded with 6 Arabic defaults. |
| `products` | Product catalog | `id`, `name`, `purchase_price`, `selling_price`, `currency`, `color`, `size`, `description`, `image_path`, `category_id` (FK), `length/width/height/weight/volume` + `_unit`, `is_favorite`, `created_at` |
| `product_images` | Multi-image gallery per product | `id`, `product_id`, `image_path`, `is_primary`, `created_at` |
| `deleted_products` | Soft-deleted product archive | `id`, `original_product_id`, `name`, `purchase_price`, `selling_price`, `color`, `size`, `image_path`, `category_name`, `measurements_json`, `images_json`, `deleted_at` |
| `backup_history` | Local & Drive backup log | `id`, `backup_name`, `backup_type`, `file_path`, `file_size`, `product_count`, `category_count`, `created_at`, `drive_file_id`, `is_cloud` |
| `change_log` | Mutation audit log for sync awareness | `id`, `action_type`, `table_name`, `record_id`, `description`, `timestamp`, `is_synced` |
| `credits` | Lent/Borrowed debt ledger | `id`, `type` (`LENT`/`BORROWED`), `title`, `person_name`, `amount`, `currency`, `credit_date`, `due_date`, `due_date_millis`, `invoice_image_path`, `is_paid`, `notes`, `is_favorite`, `created_at` |
| `invoices` | **Purchase receipts** (photo-based supplier invoices) | `id`, `supplier_name`, `title`, `amount`, `currency`, `invoice_date`, `invoice_date_millis`, `image_path`, `notes`, `category_name`, `is_favorite`, `created_at` |
| `invoice_categories` | Dedicated categories for `invoices` table | `id`, `name` (UNIQUE), `created_at` |

**Crucial Gaps Relative to Stitch Design:**
No tables exist yet for:
- `suppliers` (structured supplier directory)
- `supplier_transactions` / `supplier_payments` (credit ledger & receipts)
- `sales_invoices` / `sales_invoice_items` (line-item POS/sales invoices, distinct from existing photo-based purchase receipts!)
- `stock_movements` (stock adjustments, sales deductions, goods received)
- `invoice_templates` (custom Moroccan A4 `FACTURE` designer layouts, business legal info, logo/stamp paths, RIB)
- `store_profile` (store name, address, phone, ICE, RC, IF, TP, TVA registration)

And `products` currently lacks: `barcode`, `sku`, `brand`, `unit`, `stock_quantity`, `min_stock_alert`, `supplier_id`, `wholesale_price`, `min_sell_price`, `tva_rate`, `default_discount`, `storage_location`, `expiry_date`, `lot_number`, `origin_country`, `material`, `available_in_pos`, `returnable`, `expiry_alert_enabled`.

---

## 6. External API & System Integrations

1. **Google Credential Manager + Google ID Token Verification** (`auth/`): Authenticates user and verifies JWT signature/claims locally.
2. **GitHub Email Allowlist** (`GitHubAuthRepository`, `GitHubEmailAllowlistParser`): Fetches authorized emails list from GitHub to gate app access.
3. **GitHub Remote Update Feed** (`GitHubUpdateRepository`, `ApkDownloadManager`, `ApkVerifier`, `ApkInstallationManager`): Checks for mandatory updates, downloads APK, verifies SHA-256 + signing certificate, installs via `PackageInstaller`.
4. **Google Drive REST API** (`GoogleDriveManager`): Uses `play-services-auth` with scope `drive.file` for multipart/resumable upload, list, download, and delete of `MyStore_Backup.zip`.
5. **Android WorkManager** (`BackupWorker`): Background scheduling & immediate execution of cloud backups.
6. **Storage Access Framework (SAF)** (`LocalBackupManager`, `SettingsActivity`): Exports/restores ZIP backups to user-chosen folder.
7. **ML Kit Subject Segmentation** (`BackgroundRemovalActivity`, `ImageUtils`): On-device AI product photo cutout onto white padded background.
8. **AlarmManager + Notifications** (`CreditReminderHelper`, `CreditReminderReceiver`): Exact-alarm due-date reminders for credit records, rescheduled on `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED`.
9. **Android BiometricPrompt** (`SecurityManager`, `PasswordActivity`): Local app unlock and sensitive operation protection.
10. **FileProvider**: Secure camera capture URIs (`${applicationId}.fileprovider`).

---

## 7. Existing Tests

Located in `app/src/test/java/com/client/mystore/`:
- `ExampleUnitTest.java`
- `ProductModelTest.java` (122 lines)
- `auth/`: `AppAuthFlowEndToEndTest.java`, `AuthTestFactory.java`, `GitHubEmailAllowlistParserTest.java`, `GoogleCredentialHelperTest.java`, `GoogleIdTokenVerifierTest.java`
- `update/`: `ApkDownloadAndVerifierTest.java`, `UpdateConfigAndMetadataTest.java`, `UpdateFlowAndLaunchCoordinatorEndToEndTest.java`

Instrumented: `app/src/androidTest/java/com/client/mystore/ExampleInstrumentedTest.java`.

---

## 8. Key Technical Risks & Architectural Recommendations

1. **Naming Collision Warning (`invoices` table):** The existing `invoices` table stores **photo-based purchase receipts** from suppliers. The Stitch design introduces **line-item sales invoices** (`فواتير البيع` / `Bon de Commande` / `FACTURE A4`). Do **NOT** overwrite or break the existing `invoices` table; keep purchase receipts preserved and create distinct `sales_invoices` / `sales_invoice_items` tables.
2. **`MainActivity` Complexity:** Already 1,369 lines handling 3 sections in one Activity. Before adding the Stitch 5-tab architecture (Dashboard, Sales, Products, Suppliers, More), refactor navigation into clean `Fragment`s (or modular controllers) with a shared navigation shell.
3. **Preserving Mandatory Gates & Security:** All new Activities/screens **must** continue extending `BaseActivity` so `AuthGateActivity`, `MandatoryUpdateActivity`, and RTL locale enforcement remain intact.
4. **Backup Schema Continuity:** `LocalBackupManager.createBackupZip()` and `restoreFromZip()` must be updated to include any new SQLite tables (and new image directories like supplier payment receipts and invoice logos/stamps) while maintaining backward compatibility with v6 backups.
5. **RTL vs. LTR Dual-Mode Documents:** The app is globally Arabic RTL (`ar`). The Stitch Moroccan A4 `FACTURE` designer/preview explicitly uses `dir="ltr"` and currency `DH`, whereas the rest of the app uses `dir="rtl"` and `د.م`. Isolate LTR rendering to the A4 legal invoice canvas/PDF renderer only.
6. **Hardcoded Sample Data & Existing Theme System:** The existing app supports Light/Dark mode + 10 custom accent themes. Stitch uses a single cohesive light palette (Deep Navy `#172B4D`, Primary Blue `#2563EB`, Teal `#14B8A6`/`#006B5F`, Amber `#F59E0B`). Establish a **default Stitch design system theme** while preserving Dark Mode tokens and existing custom theme support in Settings.
