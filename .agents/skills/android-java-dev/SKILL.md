---
name: android-java-dev
description: >-
  Project-specific conventions for Java, XML layouts, BaseActivity, DatabaseHelper,
  and existing utilities in com.client.mystore. Use when implementing or modifying
  Android Java/XML code in this project.
---

# Android Java Development (`com.client.mystore`)

## Architecture & Entry Points
- **Activities**: Extend `BaseActivity` (enforces auth/update gates, Arabic RTL, and `ThemeManager`).
- **Database**: `DatabaseHelper` (`mystore.db`, `PRAGMA foreign_keys=ON`). Keep `invoices` for photo purchase receipts; use `sales_invoices` / `sales_invoice_items` for sales.
- **Preferences**: Use `SettingsManager` and `StoreProfileManager` for persisted settings/store info.
- **Backup**: When adding DB tables or image directories, update `LocalBackupManager` (`createBackupZip` / `restoreFromZip`) while preserving backward compatibility.

## UI & Resources
- Place layouts in `res/layout/` (check `res/layout-w600dp/` if a tablet override exists).
- Reuse `styles_stitch.xml` styles, `stitch_*` color tokens (`colors.xml`, `values-night/colors.xml`), `dimens.xml`, `view_kpi_card.xml`, `view_empty_state.xml`, and `bg_status_pill_*.xml`.
- Keep all code in Java 11 and XML Views; do not add Kotlin or Jetpack Compose.

## Verification
- Run `:app:assembleDebug` and `:app:testDebugUnitTest` after changes.
