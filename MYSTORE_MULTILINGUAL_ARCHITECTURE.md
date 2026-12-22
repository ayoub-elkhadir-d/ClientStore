# MYSTORE MULTILINGUAL ARCHITECTURE

## 1. Supported Languages & Directionality
- **Arabic (`ar`)**: RTL (`View.LAYOUT_DIRECTION_RTL`), default fallback language.
- **French (`fr`)**: LTR (`View.LAYOUT_DIRECTION_LTR`).
- **English (`en`)**: LTR (`View.LAYOUT_DIRECTION_LTR`), default Android `res/values/strings.xml` base resource file.

## 2. Centralized Language Manager (`LocaleManager`)
- **`app/src/main/java/com/client/mystore/utils/LocaleManager.java`**:
  - Normalizes and validates language codes (`ar`, `fr`, `en`) with safe fallback to `ar`.
  - Persists user choice immediately in `SettingsManager` (`KEY_LANGUAGE_CODE = "app_language_code"` via synchronous `.commit()`).
  - Applies locale via `AppCompatDelegate.setApplicationLocales(...)` and `Configuration.setLocale(...)` + `Configuration.setLayoutDirection(...)`.
  - Provides `wrapContext(Context)` for `BaseActivity.attachBaseContext(...)` and `applyToApplication(Context)` for `MyStoreApp.onCreate()` / `onConfigurationChanged()`, ensuring the user's selected in-app language always overrides the device locale.
  - Exposes locale-aware display helpers (`formatNumber`, `formatCurrency`, `formatDate`) that format output for display only without altering stored database values.

## 3. Lifecycle & Activity Propagation
- **`MyStoreApp.java`**: Initializes `LocaleManager.applyToApplication(this)` on startup and configuration changes.
- **`BaseActivity.java`**:
  - Wraps base context via `LocaleManager.wrapContext(newBase)`.
  - Sets `decorView.setLayoutDirection(LocaleManager.getLayoutDirection(this))`.
  - Records `appliedLanguageCode` in `onCreate()` and automatically calls `recreate()` in `onResume()` if the persisted language changed (e.g., from `SettingsActivity` or `BackupActivity` restore).

## 4. Settings Language Selector UI
- **`app/src/main/res/layout/activity_settings.xml`** & **`SettingsActivity.java`**:
  - Added a dedicated **Language / Langue / اللغة** card displaying the current language badge (`tv_current_language_badge`) and three native-labeled option cards (`AR • العربية`, `FR • Français`, `EN • English`) with active blue border and checkmark (`ic_check_circle`).
  - Selecting a new language persists immediately, shows a confirmation toast, and recreates the screen cleanly without clearing data or requiring app reinstall.
