# MYSTORE LANGUAGE BACKUP & RESTORE INTEGRATION

## 1. Official Backup Integration (`SettingsBackupManager`)
- **File**: `app/src/main/java/com/client/mystore/utils/backup/SettingsBackupManager.java`
- **Backup (`exportAppSettings`)**:
  - Exports `"language_code": LocaleManager.getLanguageCode(context)` inside `settings/app_settings.json` alongside all existing application preferences.
  - Uses the existing official `LocalBackupManager` / `GoogleDriveManager` (`MyStore_Backups`) pipeline—no separate backup system or legacy folder is used.

## 2. Restore & Backward Compatibility (`restoreAppSettings`)
- Reads `"language_code"` (and also accepts `"languageCode"` for forward/external compatibility).
- Validates the restored code via `LocaleManager.isValidLanguageCode(...)` and applies it via `LocaleManager.applyRestoredLanguage(context, restoredLang)`.
- **Older Backups**: If an older backup does not contain `"language_code"` or `"languageCode"`, the restore succeeds normally and preserves the user's current language setting without failing or overwriting unrelated preferences.
- **UI Propagation**: `BaseActivity.onResume()` detects any language change after restore and recreates active screens cleanly.
