package com.client.mystore.utils;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Color;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StyleRes;
import androidx.appcompat.app.AppCompatDelegate;

import com.client.mystore.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Centralized Theme & Appearance System managing 8 official themes across
 * Light Mode, Dark Mode, and System Default.
 */
public final class ThemeManager {

    public static final String THEME_OCEAN_BLUE = "ocean_blue";
    public static final String THEME_EMERALD_GREEN = "emerald_green";
    public static final String THEME_ROYAL_VIOLET = "royal_violet";
    public static final String THEME_TEAL = "teal";
    public static final String THEME_TERRACOTTA = "terracotta";
    public static final String THEME_RUBY = "ruby";
    public static final String THEME_SLATE = "slate";
    public static final String THEME_MONOCHROME = "monochrome";
    public static final String DEFAULT_THEME_ID = THEME_OCEAN_BLUE;

    public static final String APPEARANCE_LIGHT = "light";
    public static final String APPEARANCE_DARK = "dark";
    public static final String APPEARANCE_SYSTEM = "system";
    public static final String DEFAULT_APPEARANCE_MODE = APPEARANCE_LIGHT;

    public static final class ThemePalette {
        @ColorInt public final int primary;
        @ColorInt public final int primaryDark;
        @ColorInt public final int primaryDeep;
        @ColorInt public final int primaryLight;
        @ColorInt public final int primarySoft;
        @ColorInt public final int secondaryAccent;
        @ColorInt public final int onPrimary;
        @ColorInt public final int headerGradientStart;
        @ColorInt public final int headerGradientEnd;
        @ColorInt public final int waveOverlayLight;
        @ColorInt public final int waveOverlayDark;
        @ColorInt public final int chartStart;
        @ColorInt public final int chartEnd;
        @ColorInt public final int background;
        @ColorInt public final int surface;
        @ColorInt public final int cardBackground;
        @ColorInt public final int inputBackground;
        @ColorInt public final int textPrimary;
        @ColorInt public final int textSecondary;
        @ColorInt public final int border;

        public ThemePalette(@ColorInt int primary,
                            @ColorInt int primaryDark,
                            @ColorInt int primaryDeep,
                            @ColorInt int primaryLight,
                            @ColorInt int primarySoft,
                            @ColorInt int secondaryAccent,
                            @ColorInt int onPrimary,
                            @ColorInt int headerGradientStart,
                            @ColorInt int headerGradientEnd,
                            @ColorInt int waveOverlayLight,
                            @ColorInt int waveOverlayDark,
                            @ColorInt int chartStart,
                            @ColorInt int chartEnd,
                            @ColorInt int background,
                            @ColorInt int surface,
                            @ColorInt int cardBackground,
                            @ColorInt int inputBackground,
                            @ColorInt int textPrimary,
                            @ColorInt int textSecondary,
                            @ColorInt int border) {
            this.primary = primary;
            this.primaryDark = primaryDark;
            this.primaryDeep = primaryDeep;
            this.primaryLight = primaryLight;
            this.primarySoft = primarySoft;
            this.secondaryAccent = secondaryAccent;
            this.onPrimary = onPrimary;
            this.headerGradientStart = headerGradientStart;
            this.headerGradientEnd = headerGradientEnd;
            this.waveOverlayLight = waveOverlayLight;
            this.waveOverlayDark = waveOverlayDark;
            this.chartStart = chartStart;
            this.chartEnd = chartEnd;
            this.background = background;
            this.surface = surface;
            this.cardBackground = cardBackground;
            this.inputBackground = inputBackground;
            this.textPrimary = textPrimary;
            this.textSecondary = textSecondary;
            this.border = border;
        }
    }

    public static final class ThemeItem {
        public final int id;
        public final String key;
        public final int nameResId;
        public final String primaryHex;
        public final String secondaryHex;
        public final String backgroundHex;
        @StyleRes public final int styleResId;
        public final ThemePalette palette;
        public final ThemePalette darkPalette;

        public ThemeItem(int id, String key, int nameResId,
                         String primaryHex, String secondaryHex, String backgroundHex,
                         @StyleRes int styleResId, ThemePalette lightPalette, ThemePalette darkPalette) {
            this.id = id;
            this.key = key;
            this.nameResId = nameResId;
            this.primaryHex = primaryHex;
            this.secondaryHex = secondaryHex;
            this.backgroundHex = backgroundHex;
            this.styleResId = styleResId;
            this.palette = lightPalette;
            this.darkPalette = darkPalette;
        }
    }

    private static final List<ThemeItem> THEMES;

    static {
        List<ThemeItem> list = new ArrayList<>(8);
        list.add(new ThemeItem(
                0, THEME_OCEAN_BLUE, R.string.theme_ocean_blue,
                "#2563EB", "#60A5FA", "#DBEAFE", R.style.Theme_Drogri_OceanBlue,
                new ThemePalette(0xFF2563EB, 0xFF1746A2, 0xFF102B5C, 0xFFDBEAFE, 0xFFEFF6FF,
                        0xFF60A5FA, 0xFFFFFFFF, 0xFF2563EB, 0xFF102B5C,
                        0x2860A5FA, 0x22102B5C, 0x592563EB, 0x052563EB,
                        0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF8FAFC, 0xFF0F172A, 0xFF64748B, 0xFFE2E8F0),
                new ThemePalette(0xFF3B82F6, 0xFF1D4ED8, 0xFF102B5C, 0xFF1E3A8A, 0xFF172554,
                        0xFF60A5FA, 0xFFFFFFFF, 0xFF1D4ED8, 0xFF0F172A,
                        0x2860A5FA, 0x22102B5C, 0x593B82F6, 0x053B82F6,
                        0xFF121212, 0xFF1E222B, 0xFF1E222B, 0xFF262B36, 0xFFF1F5F9, 0xFF94A3B8, 0xFF334155)
        ));
        list.add(new ThemeItem(
                1, THEME_EMERALD_GREEN, R.string.theme_emerald_green,
                "#10B981", "#34D399", "#D1FAE5", R.style.Theme_Drogri_EmeraldGreen,
                new ThemePalette(0xFF10B981, 0xFF047857, 0xFF064E3B, 0xFFD1FAE5, 0xFFECFDF5,
                        0xFF34D399, 0xFFFFFFFF, 0xFF10B981, 0xFF064E3B,
                        0x2834D399, 0x22064E3B, 0x5910B981, 0x0510B981,
                        0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF8FAFC, 0xFF0F172A, 0xFF64748B, 0xFFE2E8F0),
                new ThemePalette(0xFF10B981, 0xFF047857, 0xFF064E3B, 0xFF065F46, 0xFF022C22,
                        0xFF34D399, 0xFFFFFFFF, 0xFF047857, 0xFF022C22,
                        0x2834D399, 0x22064E3B, 0x5910B981, 0x0510B981,
                        0xFF121212, 0xFF1B2320, 0xFF1B2320, 0xFF222C28, 0xFFF1F5F9, 0xFF94A3B8, 0xFF2D3F38)
        ));
        list.add(new ThemeItem(
                2, THEME_ROYAL_VIOLET, R.string.theme_royal_violet,
                "#8B5CF6", "#A78BFA", "#EDE9FE", R.style.Theme_Drogri_RoyalViolet,
                new ThemePalette(0xFF8B5CF6, 0xFF6D28D9, 0xFF3B0764, 0xFFEDE9FE, 0xFFF5F3FF,
                        0xFFA78BFA, 0xFFFFFFFF, 0xFF8B5CF6, 0xFF3B0764,
                        0x28A78BFA, 0x223B0764, 0x598B5CF6, 0x058B5CF6,
                        0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF8FAFC, 0xFF0F172A, 0xFF64748B, 0xFFE2E8F0),
                new ThemePalette(0xFF8B5CF6, 0xFF6D28D9, 0xFF3B0764, 0xFF4C1D95, 0xFF2E1065,
                        0xFFA78BFA, 0xFFFFFFFF, 0xFF6D28D9, 0xFF2E1065,
                        0x28A78BFA, 0x223B0764, 0x598B5CF6, 0x058B5CF6,
                        0xFF121212, 0xFF201D2A, 0xFF201D2A, 0xFF282435, 0xFFF1F5F9, 0xFF94A3B8, 0xFF38304D)
        ));
        list.add(new ThemeItem(
                3, THEME_TEAL, R.string.theme_teal,
                "#14B8A6", "#5EEAD4", "#CCFBF1", R.style.Theme_Drogri_Teal,
                new ThemePalette(0xFF14B8A6, 0xFF0F766E, 0xFF134E4A, 0xFFCCFBF1, 0xFFF0FDFA,
                        0xFF5EEAD4, 0xFFFFFFFF, 0xFF14B8A6, 0xFF134E4A,
                        0x285EEAD4, 0x22134E4A, 0x5914B8A6, 0x0514B8A6,
                        0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF8FAFC, 0xFF0F172A, 0xFF64748B, 0xFFE2E8F0),
                new ThemePalette(0xFF14B8A6, 0xFF0F766E, 0xFF134E4A, 0xFF115E59, 0xFF042F2E,
                        0xFF5EEAD4, 0xFFFFFFFF, 0xFF0F766E, 0xFF042F2E,
                        0x285EEAD4, 0x22134E4A, 0x5914B8A6, 0x0514B8A6,
                        0xFF121212, 0xFF192423, 0xFF192423, 0xFF212E2D, 0xFFF1F5F9, 0xFF94A3B8, 0xFF2C403E)
        ));
        list.add(new ThemeItem(
                4, THEME_TERRACOTTA, R.string.theme_terracotta,
                "#EA580C", "#FB923C", "#FFEDD5", R.style.Theme_Drogri_Terracotta,
                new ThemePalette(0xFFEA580C, 0xFFC2410C, 0xFF7C2D12, 0xFFFFEDD5, 0xFFFFF7ED,
                        0xFFFB923C, 0xFFFFFFFF, 0xFFEA580C, 0xFF7C2D12,
                        0x28FB923C, 0x227C2D12, 0x59EA580C, 0x05EA580C,
                        0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF8FAFC, 0xFF0F172A, 0xFF64748B, 0xFFE2E8F0),
                new ThemePalette(0xFFEA580C, 0xFFC2410C, 0xFF7C2D12, 0xFF9A3412, 0xFF431407,
                        0xFFFB923C, 0xFFFFFFFF, 0xFFC2410C, 0xFF431407,
                        0x28FB923C, 0x227C2D12, 0x59EA580C, 0x05EA580C,
                        0xFF121212, 0xFF241E1B, 0xFF241E1B, 0xFF2E2622, 0xFFF1F5F9, 0xFF94A3B8, 0xFF42342D)
        ));
        list.add(new ThemeItem(
                5, THEME_RUBY, R.string.theme_ruby,
                "#E11D48", "#FB7185", "#FFE4E6", R.style.Theme_Drogri_Ruby,
                new ThemePalette(0xFFE11D48, 0xFFBE123C, 0xFF881337, 0xFFFFE4E6, 0xFFFFF1F2,
                        0xFFFB7185, 0xFFFFFFFF, 0xFFE11D48, 0xFF881337,
                        0x28FB7185, 0x22881337, 0x59E11D48, 0x05E11D48,
                        0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF8FAFC, 0xFF0F172A, 0xFF64748B, 0xFFE2E8F0),
                new ThemePalette(0xFFE11D48, 0xFFBE123C, 0xFF881337, 0xFF9F1239, 0xFF4C0519,
                        0xFFFB7185, 0xFFFFFFFF, 0xFFBE123C, 0xFF4C0519,
                        0x28FB7185, 0x22881337, 0x59E11D48, 0x05E11D48,
                        0xFF121212, 0xFF241B1F, 0xFF241B1F, 0xFF2E2228, 0xFFF1F5F9, 0xFF94A3B8, 0xFF422E36)
        ));
        list.add(new ThemeItem(
                6, THEME_SLATE, R.string.theme_slate,
                "#64748B", "#94A3B8", "#E2E8F0", R.style.Theme_Drogri_Slate,
                new ThemePalette(0xFF64748B, 0xFF475569, 0xFF1E293B, 0xFFE2E8F0, 0xFFF8FAFC,
                        0xFF94A3B8, 0xFFFFFFFF, 0xFF64748B, 0xFF1E293B,
                        0x2894A3B8, 0x221E293B, 0x5964748B, 0x0564748B,
                        0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF8FAFC, 0xFF0F172A, 0xFF64748B, 0xFFE2E8F0),
                new ThemePalette(0xFF94A3B8, 0xFF475569, 0xFF1E293B, 0xFF334155, 0xFF0F172A,
                        0xFFCBD5E1, 0xFFFFFFFF, 0xFF475569, 0xFF0F172A,
                        0x2894A3B8, 0x221E293B, 0x5994A3B8, 0x0594A3B8,
                        0xFF121212, 0xFF1E2229, 0xFF1E2229, 0xFF262B33, 0xFFF1F5F9, 0xFF94A3B8, 0xFF334155)
        ));
        list.add(new ThemeItem(
                7, THEME_MONOCHROME, R.string.theme_monochrome,
                "#27272A", "#71717A", "#F4F4F5", R.style.Theme_Drogri_Monochrome,
                new ThemePalette(0xFF27272A, 0xFF18181B, 0xFF09090B, 0xFFF4F4F5, 0xFFFAFAFA,
                        0xFF71717A, 0xFFFFFFFF, 0xFF27272A, 0xFF09090B,
                        0x28A1A1AA, 0x2209090B, 0x5927272A, 0x0527272A,
                        0xFFF4F4F5, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFAFAFA, 0xFF09090B, 0xFF52525B, 0xFFE4E4E7),
                new ThemePalette(0xFFE4E4E7, 0xFF27272A, 0xFF09090B, 0xFF27272A, 0xFF18181B,
                        0xFFA1A1AA, 0xFFFFFFFF, 0xFF27272A, 0xFF09090B,
                        0x28A1A1AA, 0x2209090B, 0x59A1A1AA, 0x05A1A1AA,
                        0xFF09090B, 0xFF18181B, 0xFF18181B, 0xFF27272A, 0xFFFAFAFA, 0xFFA1A1AA, 0xFF27272A)
        ));
        THEMES = Collections.unmodifiableList(list);
    }

    private ThemeManager() {
    }

    @NonNull
    public static List<ThemeItem> getThemes() {
        return THEMES;
    }

    @NonNull
    public static String normalizeThemeId(@Nullable String rawId) {
        if (rawId == null) return DEFAULT_THEME_ID;
        String clean = rawId.trim().toLowerCase(Locale.US);
        switch (clean) {
            case THEME_EMERALD_GREEN:
            case "emerald":
            case "forest_green":
                return THEME_EMERALD_GREEN;
            case THEME_ROYAL_VIOLET:
            case "royal_purple":
            case "violet":
                return THEME_ROYAL_VIOLET;
            case THEME_TEAL:
                return THEME_TEAL;
            case THEME_TERRACOTTA:
            case "sunset_orange":
                return THEME_TERRACOTTA;
            case THEME_RUBY:
            case "rose_pink":
            case "burgundy":
                return THEME_RUBY;
            case THEME_SLATE:
            case "midnight":
                return THEME_SLATE;
            case THEME_MONOCHROME:
                return THEME_MONOCHROME;
            default:
                return THEME_OCEAN_BLUE;
        }
    }

    public static boolean isValidThemeId(@Nullable String rawId) {
        if (rawId == null) return false;
        String clean = rawId.trim().toLowerCase(Locale.US);
        return THEME_OCEAN_BLUE.equals(clean)
                || THEME_EMERALD_GREEN.equals(clean)
                || THEME_ROYAL_VIOLET.equals(clean)
                || THEME_TEAL.equals(clean)
                || THEME_TERRACOTTA.equals(clean)
                || THEME_RUBY.equals(clean)
                || THEME_SLATE.equals(clean)
                || THEME_MONOCHROME.equals(clean);
    }

    @NonNull
    public static String normalizeAppearanceMode(@Nullable String rawMode) {
        if (rawMode == null) return DEFAULT_APPEARANCE_MODE;
        String clean = rawMode.trim().toLowerCase(Locale.US);
        if (APPEARANCE_DARK.equals(clean)) return APPEARANCE_DARK;
        if (APPEARANCE_SYSTEM.equals(clean)) return APPEARANCE_SYSTEM;
        return APPEARANCE_LIGHT;
    }

    public static boolean isValidAppearanceMode(@Nullable String rawMode) {
        if (rawMode == null) return false;
        String clean = rawMode.trim().toLowerCase(Locale.US);
        return APPEARANCE_LIGHT.equals(clean)
                || APPEARANCE_DARK.equals(clean)
                || APPEARANCE_SYSTEM.equals(clean);
    }

    @NonNull
    public static String getAppearanceMode(@NonNull Context context) {
        return SettingsManager.getInstance(context).getAppearanceMode();
    }

    public static void setAppearanceMode(@NonNull Context context, @NonNull String mode) {
        String safe = normalizeAppearanceMode(mode);
        SettingsManager.getInstance(context).setAppearanceMode(safe);
    }

    public static void applySavedAppearanceMode(@NonNull Context context) {
        String mode = getAppearanceMode(context);
        if (APPEARANCE_DARK.equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else if (APPEARANCE_SYSTEM.equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }
    }

    public static boolean isDarkModeActive(@NonNull Context context) {
        String mode = getAppearanceMode(context);
        if (APPEARANCE_DARK.equals(mode)) return true;
        if (APPEARANCE_LIGHT.equals(mode)) return false;
        int nightMask = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return nightMask == Configuration.UI_MODE_NIGHT_YES;
    }

    @NonNull
    public static ThemeItem getThemeById(@Nullable String themeId) {
        String norm = normalizeThemeId(themeId);
        for (ThemeItem item : THEMES) {
            if (item.key.equals(norm)) return item;
        }
        return THEMES.get(0);
    }

    @NonNull
    public static ThemeItem getTheme(int index) {
        if (index >= 0 && index < THEMES.size()) {
            return THEMES.get(index);
        }
        return THEMES.get(0);
    }

    @NonNull
    public static String getActiveThemeId(@NonNull Context context) {
        return SettingsManager.getInstance(context).getSelectedThemeId();
    }

    @NonNull
    public static ThemeItem getActiveTheme(@NonNull Context context) {
        return getThemeById(getActiveThemeId(context));
    }

    @NonNull
    public static ThemePalette getPalette(@NonNull Context context) {
        ThemeItem item = getActiveTheme(context);
        return isDarkModeActive(context) ? item.darkPalette : item.palette;
    }

    public static boolean isMonochrome(@NonNull Context context) {
        return THEME_MONOCHROME.equals(getActiveThemeId(context));
    }

    public static void setTheme(@NonNull Context context, @NonNull String themeId) {
        String safe = normalizeThemeId(themeId);
        ThemeItem item = getThemeById(safe);
        SettingsManager.getInstance(context).setSelectedThemeId(item.key);
    }

    public static void applyTheme(@NonNull Activity activity) {
        applySavedAppearanceMode(activity);
        ThemeItem theme = getActiveTheme(activity);
        activity.setTheme(theme.styleResId);
    }

    @ColorInt
    public static int getThemeColor(@NonNull Context context, @AttrRes int attrRes) {
        return getThemeColor(context, attrRes, getPalette(context).primary);
    }

    @ColorInt
    public static int getThemeColor(@NonNull Context context, @AttrRes int attrRes, @ColorInt int fallback) {
        android.util.TypedValue tv = new android.util.TypedValue();
        if (context.getTheme().resolveAttribute(attrRes, tv, true)) {
            if (tv.resourceId != 0) {
                return androidx.core.content.ContextCompat.getColor(context, tv.resourceId);
            }
            if (tv.type >= android.util.TypedValue.TYPE_FIRST_COLOR_INT
                    && tv.type <= android.util.TypedValue.TYPE_LAST_COLOR_INT) {
                return tv.data;
            }
        }
        try (TypedArray a = context.obtainStyledAttributes(new int[]{attrRes})) {
            return a.getColor(0, fallback);
        }
    }

    @ColorInt public static int primary(@NonNull Context c) { return getPalette(c).primary; }
    @ColorInt public static int primaryDark(@NonNull Context c) { return getPalette(c).primaryDark; }
    @ColorInt public static int primaryDeep(@NonNull Context c) { return getPalette(c).primaryDeep; }
    @ColorInt public static int primaryLight(@NonNull Context c) { return getPalette(c).primaryLight; }
    @ColorInt public static int primarySoft(@NonNull Context c) { return getPalette(c).primarySoft; }
    @ColorInt public static int secondaryAccent(@NonNull Context c) { return getPalette(c).secondaryAccent; }
    @ColorInt public static int onPrimary(@NonNull Context c) { return getPalette(c).onPrimary; }
    @ColorInt public static int headerGradientStart(@NonNull Context c) { return getPalette(c).headerGradientStart; }
    @ColorInt public static int headerGradientEnd(@NonNull Context c) { return getPalette(c).headerGradientEnd; }
    @ColorInt public static int surface(@NonNull Context c) { return getPalette(c).surface; }
    @ColorInt public static int background(@NonNull Context c) { return getPalette(c).background; }
    @ColorInt public static int textPrimary(@NonNull Context c) { return getPalette(c).textPrimary; }
    @ColorInt public static int textSecondary(@NonNull Context c) { return getPalette(c).textSecondary; }
    @ColorInt public static int border(@NonNull Context c) { return getPalette(c).border; }

    @ColorInt
    public static int withAlpha(@ColorInt int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }
}
