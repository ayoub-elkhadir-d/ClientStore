# MyStore — Appearance Mode & Theme Backup/Restore Integration

## 1. Export (`SettingsBackupManager.exportAppSettings`)
- Exports both `"theme_id"` (`ocean_blue` .. `monochrome`) and `"appearance_mode"` (`light`, `dark`, `system`), along with legacy `"selected_theme_index"` and `"theme_mode"`, inside `settings/app_settings.json` in the official `MyStore_Backups` archive.

## 2. Restore & Backward Compatibility (`SettingsBackupManager.restoreAppSettings`)
- Restores `"theme_id"` (or maps legacy `"selected_theme_index"` if `"theme_id"` is absent).
- Restores `"appearance_mode"` via `ThemeManager.setAppearanceMode(context, restoredAppearance)` (preserving `"system"` as `"system"`, not flattening to light/dark).
- Falls back to legacy `"theme_mode"` (`0` -> `light`, `1` -> `dark`, `2` -> `system`) for older backups lacking `"appearance_mode"`, and calls `ThemeManager.applySavedAppearanceMode(context)`.
