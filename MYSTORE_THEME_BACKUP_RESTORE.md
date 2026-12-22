# MyStore — Theme Persistence & Backup/Restore (8 Themes)

## 1. Local Persistence (`SettingsManager.java`)
- Stores `selected_theme_id` (`ocean_blue`, `emerald_green`, `royal_violet`, `teal`, `terracotta`, `ruby`, `slate`, `monochrome`) in `mystore_settings` `SharedPreferences`.
- Synchronizes `KEY_SELECTED_THEME_INDEX` (`0..7`) and falls back to `ocean_blue` on fresh installs.

## 2. Official Backup & Restore Integration (`SettingsBackupManager.java`, `MyStore_Backups`)
- `exportAppSettings`: Writes `"theme_id": ThemeManager.getActiveThemeId(context)` into `settings/app_settings.json`.
- `restoreAppSettings`: Validates `"theme_id"` via `ThemeManager.isValidThemeId(...)` and applies it via `ThemeManager.setTheme(context, restoredTheme)`.
- **Backward Compatibility**: Older backups without `"theme_id"` map legacy `"selected_theme_index"` if present, or preserve the current/default selection without error.
