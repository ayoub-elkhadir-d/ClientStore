# MyStore — Light & Dark Theme Architecture

## 1. Effective Palette Resolution (`ThemeManager.java`)
- **Two Independent Axes**:
  1. `selected_theme_id` (`ocean_blue`, `emerald_green`, `royal_violet`, `teal`, `terracotta`, `ruby`, `slate`, `monochrome`).
  2. `appearance_mode` (`light`, `dark`, `system`).
- **Effective Dark Mode Detection**:
  - `ThemeManager.isDarkModeActive(Context)` returns `true` for `dark`, `false` for `light`, and inspects `Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES` when `system` is selected.
- **Coordinated Light & Dark Palettes**:
  - Each `ThemeItem` holds both `palette` (Light) and `darkPalette` (Dark) with distinct `background`, `surface`, `cardBackground`, `inputBackground`, `textPrimary`, `textSecondary`, `border`, `primary`, `primaryDark`, `primaryDeep`, `primaryLight`, `primarySoft`, `headerGradientStart`, `headerGradientEnd`, and chart/wave overlays.
  - `ThemeManager.getPalette(Context)` returns `darkPalette` when Dark Mode is active and `palette` when Light Mode is active.

## 2. Semantic Surface, Text, Border & Status Tokens (`attrs.xml`, `themes.xml`, `values-night/themes.xml`)
Added and mapped full Light & Dark tokens in `Base.Theme.Drogri` and all 8 `Theme.Drogri.*` styles:
- **Surfaces**: `themeBackground`, `themeSurface`, `themeSurfaceElevated`, `themeSurfaceSecondary`, `themeSurfaceTertiary`, `themeCardBackground`, `themeDialogBackground`, `themeBottomSheetBackground`, `themeNavigationBackground`, `themeInputBackground`, `themeDisabledSurface`.
- **Text**: `themeTextPrimary`, `themeTextSecondary`, `themeTextTertiary`, `themeTextOnPrimary`, `themeTextDisabled`, `themeTextOnCard`.
- **Borders & Effects**: `themeBorder`, `themeBorderSubtle`, `themeDivider`, `themeInputBorder`, `themeInputFocusedBorder`, `themeShadow`, `themeRipple`, `themeOverlay`.
- **Status**: `themeSuccess`, `themeWarning`, `themeError`, `themeInformation`, `themePositiveFinancial`, `themeNegativeFinancial`, `themePaid`, `themeUnpaid`, `themeLowStock`, `themeOutOfStock`.
