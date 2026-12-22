package com.client.mystore.utils;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.text.DateFormat;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Centralized application language & locale manager supporting Arabic (ar, RTL),
 * French (fr, LTR), and English (en, LTR).
 * Ensures the user's explicit in-app language choice overrides the device locale
 * and provides safe locale-aware display formatting without altering stored values.
 */
public final class LocaleManager {

    public static final String LANG_AR = "ar";
    public static final String LANG_FR = "fr";
    public static final String LANG_EN = "en";
    public static final String DEFAULT_LANG = LANG_AR;

    private LocaleManager() {
    }

    /**
     * Normalizes any raw language code to one of {"ar", "fr", "en"},
     * falling back safely to DEFAULT_LANG ("ar") when null or invalid.
     */
    @NonNull
    public static String normalizeLanguageCode(@Nullable String rawCode) {
        if (rawCode == null) return DEFAULT_LANG;
        String clean = rawCode.trim().toLowerCase(Locale.US);
        if (LANG_FR.equals(clean) || clean.startsWith("fr-") || clean.startsWith("fr_")) {
            return LANG_FR;
        }
        if (LANG_EN.equals(clean) || clean.startsWith("en-") || clean.startsWith("en_")) {
            return LANG_EN;
        }
        if (LANG_AR.equals(clean) || clean.startsWith("ar-") || clean.startsWith("ar_")) {
            return LANG_AR;
        }
        return DEFAULT_LANG;
    }

    public static boolean isValidLanguageCode(@Nullable String rawCode) {
        if (rawCode == null) return false;
        String clean = rawCode.trim().toLowerCase(Locale.US);
        return LANG_AR.equals(clean) || LANG_FR.equals(clean) || LANG_EN.equals(clean);
    }

    @NonNull
    public static String getLanguageCode(@NonNull Context context) {
        String stored = SettingsManager.getInstance(context).getLanguageCode();
        return normalizeLanguageCode(stored);
    }

    public static boolean isRtl(@NonNull Context context) {
        return isRtl(getLanguageCode(context));
    }

    public static boolean isRtl(@Nullable String langCode) {
        return LANG_AR.equals(normalizeLanguageCode(langCode));
    }

    @NonNull
    public static Locale getDisplayLocale(@NonNull Context context) {
        return localeForCode(getLanguageCode(context));
    }

    @NonNull
    public static Locale localeForCode(@Nullable String langCode) {
        String safe = normalizeLanguageCode(langCode);
        if (LANG_AR.equals(safe)) {
            return Locale.forLanguageTag("ar-MA-u-nu-latn");
        }
        return Locale.forLanguageTag(safe);
    }

    /**
     * Converts any Eastern Arabic-Indic (٠-٩) or Extended Arabic-Indic (۰-۹) digits
     * to Western Arabic numerals (0-9) while preserving all surrounding text and RTL order.
     */
    @NonNull
    public static String toWesternDigits(@Nullable String input) {
        if (input == null || input.isEmpty()) return "";
        StringBuilder sb = null;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            char mapped = ch;
            if (ch >= '\u0660' && ch <= '\u0669') {
                mapped = (char) ('0' + (ch - '\u0660'));
            } else if (ch >= '\u06F0' && ch <= '\u06F9') {
                mapped = (char) ('0' + (ch - '\u06F0'));
            }
            if (mapped != ch) {
                if (sb == null) {
                    sb = new StringBuilder(input.length());
                    sb.append(input, 0, i);
                }
            }
            if (sb != null) sb.append(mapped);
        }
        return sb != null ? sb.toString() : input;
    }

    @NonNull
    public static NumberFormat createWesternNumberFormat(@NonNull Context context) {
        NumberFormat nf = NumberFormat.getNumberInstance(getDisplayLocale(context));
        if (nf instanceof DecimalFormat) {
            DecimalFormat df = (DecimalFormat) nf;
            DecimalFormatSymbols syms = df.getDecimalFormatSymbols();
            syms.setZeroDigit('0');
            df.setDecimalFormatSymbols(syms);
        }
        return nf;
    }

    /**
     * Persists the selected language immediately and updates AppCompat & Application resources.
     */
    public static void setLanguage(@NonNull Context context, @Nullable String langCode) {
        String safe = normalizeLanguageCode(langCode);
        SettingsManager.getInstance(context).setLanguageCode(safe);
        applyToApplication(context.getApplicationContext());
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(safe));
    }

    /**
     * Applies a restored language from backup safely without failing if invalid.
     */
    public static void applyRestoredLanguage(@NonNull Context context, @Nullable String restoredCode) {
        if (!isValidLanguageCode(restoredCode)) return;
        setLanguage(context, restoredCode);
    }

    /**
     * Applies the persisted locale to the Application resources (used in MyStoreApp).
     */
    @SuppressWarnings("deprecation")
    public static void applyToApplication(@NonNull Context context) {
        String lang = getLanguageCode(context);
        Locale locale = localeForCode(lang);
        Locale.setDefault(locale);

        Resources res = context.getResources();
        Configuration config = new Configuration(res.getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        res.updateConfiguration(config, res.getDisplayMetrics());
    }

    /**
     * Wraps an Activity base context with the persisted application locale and layout direction.
     */
    @NonNull
    public static Context wrapContext(@NonNull Context base) {
        String lang = getLanguageCode(base);
        Locale locale = localeForCode(lang);
        Locale.setDefault(locale);

        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            return base.createConfigurationContext(config);
        }
        return base;
    }

    public static int getLayoutDirection(@NonNull Context context) {
        return isRtl(context) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR;
    }

    @NonNull
    public static String getNativeLanguageLabel(@Nullable String langCode) {
        String safe = normalizeLanguageCode(langCode);
        switch (safe) {
            case LANG_FR:
                return "Français";
            case LANG_EN:
                return "English";
            case LANG_AR:
            default:
                return "العربية";
        }
    }

    @NonNull
    public static String formatNumber(@NonNull Context context, double value, int maxFractionDigits) {
        NumberFormat nf = createWesternNumberFormat(context);
        nf.setMinimumFractionDigits(0);
        nf.setMaximumFractionDigits(maxFractionDigits);
        return toWesternDigits(nf.format(value));
    }

    @NonNull
    public static String formatCurrency(@NonNull Context context, double amount, @Nullable String currencySymbol) {
        String sym = (currencySymbol == null || currencySymbol.trim().isEmpty())
                ? SettingsManager.getInstance(context).getCurrencySymbol()
                : currencySymbol.trim();
        NumberFormat nf = createWesternNumberFormat(context);
        if (Math.abs(amount - Math.round(amount)) < 0.005) {
            nf.setMinimumFractionDigits(0);
            nf.setMaximumFractionDigits(0);
        } else {
            nf.setMinimumFractionDigits(2);
            nf.setMaximumFractionDigits(2);
        }
        return toWesternDigits(nf.format(amount)) + " " + sym;
    }

    @NonNull
    public static String formatDate(@NonNull Context context, long millis) {
        DateFormat df = DateFormat.getDateInstance(DateFormat.MEDIUM, getDisplayLocale(context));
        return toWesternDigits(df.format(new Date(millis)));
    }
}
