# MyStore — Dynamic App-Wide Theme System Architecture

## 1. Three Official Themes
1. **Ocean Blue (`ocean_blue`, Default)**
   - Primary: `#2563EB`, Primary Dark: `#1746A2`, Primary Deep: `#102B5C`, Primary Light: `#DBEAFE`, Primary Soft: `#EFF6FF`, Secondary Accent: `#60A5FA`, On Primary: `#FFFFFF`.
2. **Emerald Green (`emerald_green`)**
   - Primary: `#10B981`, Primary Dark: `#047857`, Primary Deep: `#064E3B`, Primary Light: `#D1FAE5`, Primary Soft: `#ECFDF5`, Secondary Accent: `#34D399`, On Primary: `#FFFFFF`.
3. **Royal Violet (`royal_violet`)**
   - Primary: `#8B5CF6`, Primary Dark: `#6D28D9`, Primary Deep: `#3B0764`, Primary Light: `#EDE9FE`, Primary Soft: `#F5F3FF`, Secondary Accent: `#A78BFA`, On Primary: `#FFFFFF`.

## 2. Semantic Color Tokens (`res/values/attrs.xml`, `themes.xml`, `values-night/themes.xml`)
Defined 33 semantic theme attributes (`?attr/theme*`), including:
- `themePrimary`, `themePrimaryDark`, `themePrimaryDeep`, `themePrimaryLight`, `themePrimarySoft`, `themeSecondaryAccent`, `themeOnPrimary`
- `themePrimaryText`, `themeSecondaryText`, `themeScreenAccent`, `themeCardAccent`, `themeBorderAccent`, `themeIconAccent`
- `themeButtonPrimaryBackground`, `themeButtonSecondaryBackground`, `themeSelectedItemBackground`, `themeSelectedItemText`
- `themeTabActiveBackground`, `themeTabActiveText`, `themeTabInactiveText`
- `themeHeaderGradientStart`, `themeHeaderGradientEnd`, `themeNavSelectedColor`, `themeProgressIndicatorColor`, `themeChartAccent`, `themeInputFocusedBorder`, `themeSwitchActiveColor`, `themeCheckboxActiveColor`, `themeRadioActiveColor`
- `themeWaveOverlayLight`, `themeWaveOverlayDark`, `themeChartStart`, `themeChartEnd`

## 3. Centralized Theme Application Strategy
- **`ThemeManager.java`**: Holds `ThemeItem` and `ThemePalette` for the 3 themes, `applyTheme(Activity)`, `setTheme(Context, String)`, `getPalette(Context)`, and typed attribute/palette accessors (`primary`, `primaryDark`, `primaryDeep`, `primarySoft`, `withAlpha`, etc.).
- **`BaseActivity.java`**: Applies `ThemeManager.applyTheme(this)` in `onCreate` before `super.onCreate`, records `appliedThemeId`, and automatically calls `recreate()` in `onResume` whenever the active theme ID changes so all back-stack Activities refresh immediately without losing navigation.
