# MyStore Google Drive Backup Folder Migration & Simplified Restore UX

## 1. Previous Backup Folder Names & Root Cause
- **Legacy Folder Name:** `"MyStore Backups"` (with a space) containing a single overwritten file `MyStore_Backup.zip`.
- **Official Folder Name:** `"MyStore_Backups"` (with an underscore) containing `backup_manifest.json`, `latest_backup.json`, and `backups/backup_yyyy-MM-dd_HHmmss_<id>.zip`.
- **Root Cause:**
  1. `GoogleDriveManager.getOrCreateFolderId()` did not detect duplicate folders with the same name and silently picked the first result.
  2. `GoogleDriveManager.uploadBackup()` fell back to `rootFolderId` or Drive root (`null`) when subfolder creation failed instead of failing with an error.
  3. `GoogleDriveManager.listDriveBackups()` queried globally across all of Google Drive (`name contains 'backup_' or name contains 'MyStore_Backup'`), mixing official `MyStore_Backups/backups/` archives with legacy `MyStore Backups/` files.
  4. `BackupActivity` still referenced `"MyStore Backups"` in its empty-state message and displayed an extra intermediate options dialog (`"استعادة"` / `"حذف"`) plus raw `tv_cloud_file_id`.

## 2. Official Folder & Centralized Configuration
- **Centralized Config:** `DriveBackupConfig.java` (`com.client.mystore.utils.backup.DriveBackupConfig`) defines the single source of truth:
  - `OFFICIAL_ROOT_FOLDER = "MyStore_Backups"`
  - `OFFICIAL_BACKUPS_SUBFOLDER = "backups"`
  - `BACKUP_MANIFEST_FILE = "backup_manifest.json"`
  - `LATEST_BACKUP_FILE = "latest_backup.json"`
  - `LEGACY_READONLY_FOLDER = "MyStore Backups"` (read-only compatibility only; never written to)
- **Strict Folder Resolution:** `GoogleDriveManager.resolveFolderStrict()` searches `'root' in parents` for `MyStore_Backups` (and `'<rootId>' in parents` for `backups`).
  - If `0` exist and `createIfMissing == true`: creates it once.
  - If `1` exists: reuses it.
  - If `>1` exist: aborts and reports an explicit duplicate-folder error without choosing arbitrarily.
- **No Legacy / Root Fallback:** `GoogleDriveManager.uploadBackup()` aborts with an explicit error if either `MyStore_Backups` or `MyStore_Backups/backups` cannot be resolved.

## 3. Legacy Compatibility Behavior
- Existing backups in `"MyStore Backups"` are never deleted, moved, or overwritten.
- `GoogleDriveManager.listDriveBackups()` lists **only** backups inside `MyStore_Backups/backups/`.
- `GoogleDriveManager.listLegacyDriveBackups()` is an explicit, opt-in read-only compatibility lookup triggered only when the user taps **"عرض النسخ القديمة (للتوافق فقط)"** in `RestoreBackupsBottomSheet`, with cards clearly labeled `"نسخة قديمة"`.

## 4. Simplified Backup & Restore Workflow
- **Backup Action:** Single primary button **"إنشاء نسخة احتياطية"** (`@string/backup_now`) automatically collects all persistent data, validates the ZIP, and uploads to `MyStore_Backups/backups/`.
- **Restore Action:** Single primary button **"استعادة نسخة احتياطية"** (`@string/restore_drive`) opens `RestoreBackupsBottomSheet`:
  1. Displays clean cards from `MyStore_Backups/backups/` showing only: formatted date & time, size, app version (if present), and status pill (`مكتملة ✓`, `غير مكتملة`, `غير مدعومة`).
  2. Incomplete or unsupported backups are blocked from restoration.
  3. Tapping a valid card opens **one** confirmation dialog showing date, size, and data-replacement warning (`استعادة` / `إلغاء`).
  4. After password/biometric auth, a single progress dialog displays live download → SHA-256 validation → DB/media/template/settings restoration stages.
  5. On completion, offers **"إعادة تشغيل التطبيق"** or **"حسناً"**; on failure, rolls back `mystore.db.safety` and preserves local data.
- **Removed Clutter:** Eliminated intermediate `showDriveBackupOptionsDialog()` screen and hid raw `tv_cloud_file_id` from normal UI.

## 5. Files Created & Modified
- Created: `app/src/main/java/com/client/mystore/utils/backup/DriveBackupConfig.java`
- Created: `app/src/main/java/com/client/mystore/dialogs/RestoreBackupsBottomSheet.java`
- Created: `app/src/main/res/layout/item_drive_backup_card.xml`
- Modified: `app/src/main/java/com/client/mystore/utils/GoogleDriveManager.java`
- Modified: `app/src/main/java/com/client/mystore/models/BackupRecord.java`
- Modified: `app/src/main/java/com/client/mystore/BackupActivity.java`
- Modified: `app/src/main/res/values/strings.xml`
- Modified: `app/src/test/java/com/client/mystore/utils/backup/BackupSystemTest.java`

## 6. Remaining Limitations
- Runtime execution and live Google Drive API operations were not performed in this static verification task.
- Backup ZIPs remain unencrypted at rest (HTTPS/TLS transport only).
