# MyStore — Appearance Mode Settings & Persistence

## 1. Three-Option Appearance Selector (`activity_settings.xml`, `SettingsActivity.java`)
- Added `rb_theme_system` (`@string/appearance_mode_system`) alongside `rb_theme_light` (`@string/theme_light`) and `rb_theme_dark` (`@string/theme_dark`) inside `rg_theme`.
- Localized into English (`System Default`), French (`Système`), and Arabic (`تلقائي (النظام)`).
- Selecting any option persists the mode immediately via `ThemeManager.setAppearanceMode(this, newMode)`, sets `RESULT_OK`, and recreates the Activity while preserving the active `selected_theme_id`.

## 2. Lifecycle & Startup Application (`MyStoreApp.java`, `BaseActivity.java`, `SettingsManager.java`)
- `MyStoreApp.onCreate()` calls `ThemeManager.applySavedAppearanceMode(this)` before rendering any UI.
- `BaseActivity` tracks both `appliedThemeId` and `appliedAppearanceMode` in `onCreate()` and recreates back-stack activities in `onResume()` if either changed.
- `SettingsManager` persists `"appearance_mode"` (`light`, `dark`, `system`) and synchronizes legacy `KEY_THEME_MODE` (`0`, `1`, `2`).
