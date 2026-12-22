# MyStore — Advanced 8-Theme Design System Architecture

## 1. Eight Official Theme Presets (`ThemeManager.java`, `themes.xml`, `values-night/themes.xml`)
1. **Ocean Blue (`ocean_blue`, Default)**: `#2563EB` / `#1746A2` / `#102B5C` / `#DBEAFE` / `#60A5FA`
2. **Emerald Green (`emerald_green`)**: `#10B981` / `#047857` / `#064E3B` / `#D1FAE5` / `#34D399`
3. **Royal Violet (`royal_violet`)**: `#8B5CF6` / `#6D28D9` / `#3B0764` / `#EDE9FE` / `#A78BFA`
4. **Teal (`teal`)**: `#14B8A6` / `#0F766E` / `#134E4A` / `#CCFBF1` / `#5EEAD4`
5. **Terracotta (`terracotta`)**: `#EA580C` / `#C2410C` / `#7C2D12` / `#FFEDD5` / `#FB923C`
6. **Ruby (`ruby`)**: `#E11D48` / `#BE123C` / `#881337` / `#FFE4E6` / `#FB7185`
7. **Slate (`slate`)**: `#64748B` / `#475569` / `#1E293B` / `#E2E8F0` / `#94A3B8`
8. **Monochrome (`monochrome`)**: `#27272A` / `#18181B` / `#09090B` / `#F4F4F5` / `#71717A`

## 2. Separation of Theme Colors vs. Semantic Colors
- **Theme Colors (`?attr/theme*`)**: Control main header, wave gradients, primary/secondary buttons, active navigation, active tabs, focused input borders & input icons, product prices & favorite stars, Grid/List icons, supplier payment mode pills, FABs, and primary chart series.
- **Semantic Colors**: Remain independent of the active theme:
  - Success / Positive / Profit / Paid: Green (`accent_green`, `bg_kpi_teal`, `bg_status_pill_success`)
  - Warning / Low Stock / Remaining Due: Amber/Orange (`accent_orange`, `bg_kpi_amber`, `bg_status_pill_warning`)
  - Error / Danger / Out of Stock / Debt: Red/Rose (`danger`, `bg_kpi_rose`, `bg_status_pill_error`)
  - Info / Revenue / Sales: Blue (`bg_kpi_blue`)
  - Count / Inventory Metrics: Violet (`bg_kpi_violet`)

## 3. Centralized Architecture
- `ThemeManager.java` serves as the single source of truth (`getActiveThemeId`, `getPalette`, `getThemeColor`, `applyTheme`).
- `BaseActivity.java` applies `ThemeManager.applyTheme(this)` in `onCreate` and recreates back-stack activities in `onResume` when `appliedThemeId` changes.
- `SettingsActivity.java` displays all 8 themes in a responsive 2-column `GridLayoutManager` (`ThemeAdapter.java` + `item_theme_card.xml`) with Main, Dark, Light swatches, mini gradient header, button preview, and active badge.
