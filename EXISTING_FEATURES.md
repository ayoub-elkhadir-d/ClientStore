# Existing Features Inventory — Must Be Preserved

Every existing feature below is implemented in `C:/Users/safiy/Client` and **must be preserved** during the Stitch UI/UX upgrade. Do not delete or regress any of these workflows.

---

## 1. Access Control, Licensing & Mandatory Updates

| ID | Feature | Primary Classes | Status / Preservation Notes |
|---|---|---|---|
| EX-01 | **Google Sign-In & Credential Manager Gate** | `AuthGateActivity`, `AppAuthManager`, `GoogleCredentialHelper`, `GoogleIdTokenVerifier`, `AuthSessionStore` | Launcher entry point (`MAIN`/`LAUNCHER`). Silent returning-user check + interactive sign-in. Must remain active on app launch and resume. |
| EX-02 | **GitHub Email Allowlist Authorization** | `GitHubAuthRepository`, `GitHubEmailAllowlistParser`, `AuthCheckResult` | Verifies signed-in Google email against remote GitHub allowlist. Unauthorized screen supports retry & account switch. |
| EX-03 | **Mandatory Remote APK Update Gate** | `MandatoryUpdateActivity`, `AppLaunchCoordinator`, `UpdateManager`, `GitHubUpdateRepository`, `ApkDownloadManager`, `ApkVerifier`, `ApkInstallationManager`, `UpdateInstallResultReceiver` | Checks remote version metadata, blocks app until updated, verifies SHA-256 + package + signature, installs via `PackageInstaller`. |
| EX-04 | **Session Gate Enforcement in `BaseActivity`** | `BaseActivity` | Blocks opening/restoring any protected screen without authorized session + passed update gate. All new screens must extend `BaseActivity`. |
| EX-05 | **App Lock (Password & Biometric)** | `PasswordActivity`, `SecurityManager`, `PasswordDialog` | Salted SHA hash password setup/verify/change, optional biometric unlock (`BiometricPrompt`), startup lock toggle, protect sensitive operations toggle. |
| EX-06 | **Purchase Price Masking** | `SecurityManager`, `ProductAdapter`, `ProductDetailsActivity`, `SettingsActivity` | Optional hiding/revealing of purchase price and profit with eye toggle buttons; auto-resets on `onPause()`. |
| EX-07 | **Account Sign-Out** | `SettingsActivity`, `AppAuthManager` | Signs out without deleting local store data (products, invoices, credits, backups). |

---

## 2. Product Catalog & Inventory (Existing)

| ID | Feature | Primary Classes | Status / Preservation Notes |
|---|---|---|---|
| EX-08 | **Product CRUD (Create / View / Edit / Soft-Delete)** | `MainActivity`, `AddProductActivity`, `ProductDetailsActivity`, `DatabaseHelper` | Supports name, purchase price, selling price, currency, category, description, color, size (standard + custom), length/width/height + units, weight + unit, volume + unit, favorite flag. Soft-deletes copy snapshot JSON to `deleted_products`. |
| EX-09 | **Multi-Image Product Gallery** | `AddProductActivity`, `ProductDetailsActivity`, `ImageViewerActivity`, `SelectedImagesAdapter`, `ProductGalleryAdapter`, `ZoomImageView` | Multiple images per product, camera capture via `FileProvider`, gallery multi-pick, set primary image, delete image, full-screen pinch-to-zoom viewer. |
| EX-10 | **AI Background Removal (ML Kit)** | `BackgroundRemovalActivity`, `ImageUtils` | On-device ML Kit Subject Segmentation placing product on clean white padded background, compressed to target byte range (100–250 KB, max 1200px). User can accept processed or keep originals. |
| EX-11 | **Promotional Poster Generator & Share** | `ProductDetailsActivity`, `layout_promotional_poster.xml`, `dialog_promotional_customization.xml` | Generates shareable promotional image poster for a product with customizable text. |
| EX-12 | **Product Search, Category Chips & Favorites** | `MainActivity`, `CategoryChipAdapter`, `ProductAdapter` | Live search, horizontal category chips, "All" and "Favorites" filtering, empty states. |
| EX-13 | **Multi-Select Bulk Delete** | `MainActivity`, `ProductAdapter` | Contextual selection toolbar with select-all count and bulk delete (respecting confirm-delete & security settings). |
| EX-14 | **Product Category Management** | `CategoriesActivity`, `CategoryManageAdapter`, `DatabaseHelper` | Add/edit/delete categories, quick-add dialog from `MainActivity`, shows product count and blocks unsafe delete when products reference category. |

---

## 3. Credit / Debt Ledger (Existing — Not Yet in Stitch)

| ID | Feature | Primary Classes | Status / Preservation Notes |
|---|---|---|---|
| EX-15 | **Credit Records (`LENT` / `BORROWED`)** | `MainActivity` (Credit section), `AddCreditActivity`, `CreditAdapter`, `CreditCategoryAdapter`, `CreditRecord` | Tracks money lent to others and borrowed by store, person name, amount, currency, credit date, due date, paid/unpaid status, notes, favorite flag, optional attached invoice image. **Must remain accessible** (e.g., via "More" menu / Drawer or shortcut) since Stitch does not include a dedicated credit ledger screen. |
| EX-16 | **Credit Summary KPIs & Filters** | `MainActivity`, `CreditCategoryAdapter` | Displays total lent/borrowed amounts & counts, filter chips (All, Lent, Borrowed, Unpaid, Paid, Overdue, Favorites). |
| EX-17 | **Credit Due-Date Reminders** | `CreditReminderHelper`, `CreditReminderReceiver`, `MainActivity` notification bell | Exact alarm reminders on due dates, notification badge on `MainActivity` header, rescheduled after device reboot or app update. |

---

## 4. Purchase Receipt Invoices (Existing — Distinct from Stitch Sales Invoices)

| ID | Feature | Primary Classes | Status / Preservation Notes |
|---|---|---|---|
| EX-18 | **Photo-Based Purchase Receipt Invoices** | `MainActivity` (Invoices section), `AddInvoiceActivity`, `InvoiceViewerActivity`, `InvoiceAdapter`, `Invoice` | Records supplier purchase receipts with required photo, supplier name, date, amount, currency, title, notes, favorite flag. **Preserve separately from Stitch line-item Sales Invoices (`فواتير البيع`).** |
| EX-19 | **Dedicated Invoice Categories** | `AddInvoiceActivity`, `InvoiceCategoryAdapter`, `DatabaseHelper` (`invoice_categories`) | Independent category list for purchase receipts with quick-add dialog. |
| EX-20 | **Zoomable Invoice Receipt Viewer** | `InvoiceViewerActivity`, `ZoomImageView` | Pinch-to-zoom receipt photo, save to device gallery, favorite toggle, edit, delete. |

---

## 5. Backup, Restore & Data Recovery

| ID | Feature | Primary Classes | Status / Preservation Notes |
|---|---|---|---|
| EX-21 | **Local ZIP Backup & Restore** | `BackupActivity`, `LocalBackupManager`, `BackupManager` | Packages database + product images into validated ZIP. Supports retention policy and restore. Must be extended to cover new tables/media. |
| EX-22 | **SAF External Folder Export/Restore** | `SettingsActivity`, `LocalBackupManager` | User picks persistent Storage Access Framework folder for backup export and restore. |
| EX-23 | **Google Drive Cloud Backup & Restore** | `BackupActivity`, `GoogleDriveManager`, `BackupWorker` | OAuth sign-in (`drive.file`), multipart/resumable upload of `MyStore_Backup.zip`, list/download/delete cloud backups, WorkManager scheduling & Wi-Fi-only rule. |
| EX-24 | **Backup Warning Banner** | `MainActivity`, `SettingsManager` | Tracks changes since last backup against configurable threshold; shows warning banner with one-tap backup CTA. |
| EX-25 | **Backup History & Deleted Products Restore** | `BackupHistoryActivity`, `BackupRecordAdapter`, `DeletedProductAdapter` | Tabbed view of past backups (restorable) and soft-deleted products archive (restorable). |
| EX-26 | **Change Log Table** | `DatabaseHelper` (`change_log`) | Records insert/update/delete events with `is_synced` flag. |

---

## 6. Settings, Personalization & Adaptive Layout

| ID | Feature | Primary Classes | Status / Preservation Notes |
|---|---|---|---|
| EX-27 | **Light/Dark Theme & 10 Custom Accent Themes** | `SettingsActivity`, `SettingsManager`, `ThemeManager`, `ThemeAdapter`, `values/themes.xml` | Preserve DayNight mode switch and accent theming option in Settings. |
| EX-28 | **Product Card Customization** | `SettingsActivity`, `SettingsManager`, `ProductAdapter` | Compact card toggle + visibility checkboxes (image, selling price, purchase price, category, color, size). |
| EX-29 | **Configurable Currency Symbol** | `SettingsActivity`, `SettingsManager` | Default `د.م`, editable by user. |
| EX-30 | **Confirmation Dialogs & Safety Preferences** | `SettingsActivity`, `SettingsManager` | Confirm-on-delete toggle. |
| EX-31 | **Arabic Locale & RTL Enforcement** | `MyStoreApp`, `BaseActivity` | Global Arabic (`ar`) RTL layout direction across app (except LTR Moroccan A4 legal invoice paper). |
| EX-32 | **Wide-Screen / Tablet Responsive Support** | `res/layout-w600dp/*`, `values-w600dp/`, `values-w840dp/`, `MainActivity` | Adaptive grid column counts and nav rail layout for `w600dp+` devices. |
