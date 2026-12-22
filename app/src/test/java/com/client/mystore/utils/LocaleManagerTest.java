package com.client.mystore.utils;

import org.junit.Test;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for LocaleManager language normalization, validation, RTL/LTR detection, and labels.
 */
public class LocaleManagerTest {

    @Test
    public void normalizeLanguageCode_handlesValidAndRegionCodes() {
        assertEquals("ar", LocaleManager.normalizeLanguageCode("ar"));
        assertEquals("ar", LocaleManager.normalizeLanguageCode("ar-MA"));
        assertEquals("fr", LocaleManager.normalizeLanguageCode("fr"));
        assertEquals("fr", LocaleManager.normalizeLanguageCode("fr_FR"));
        assertEquals("en", LocaleManager.normalizeLanguageCode("en"));
        assertEquals("en", LocaleManager.normalizeLanguageCode("en-US"));
    }

    @Test
    public void normalizeLanguageCode_fallsBackSafelyOnInvalidOrNull() {
        assertEquals("ar", LocaleManager.normalizeLanguageCode(null));
        assertEquals("ar", LocaleManager.normalizeLanguageCode(""));
        assertEquals("ar", LocaleManager.normalizeLanguageCode("es"));
        assertEquals("ar", LocaleManager.normalizeLanguageCode("de"));
    }

    @Test
    public void isValidLanguageCode_acceptsOnlySupportedExactCodes() {
        assertTrue(LocaleManager.isValidLanguageCode("ar"));
        assertTrue(LocaleManager.isValidLanguageCode("fr"));
        assertTrue(LocaleManager.isValidLanguageCode("en"));
        assertFalse(LocaleManager.isValidLanguageCode("de"));
        assertFalse(LocaleManager.isValidLanguageCode(""));
        assertFalse(LocaleManager.isValidLanguageCode(null));
    }

    @Test
    public void isRtl_returnsTrueOnlyForArabic() {
        assertTrue(LocaleManager.isRtl("ar"));
        assertFalse(LocaleManager.isRtl("fr"));
        assertFalse(LocaleManager.isRtl("en"));
    }

    @Test
    public void getNativeLanguageLabel_returnsNativeNames() {
        assertEquals("العربية", LocaleManager.getNativeLanguageLabel("ar"));
        assertEquals("Français", LocaleManager.getNativeLanguageLabel("fr"));
        assertEquals("English", LocaleManager.getNativeLanguageLabel("en"));
    }

    @Test
    public void arabicLocale_usesWesternArabicNumerals() {
        Locale ar = LocaleManager.localeForCode("ar");
        assertEquals("ar", ar.getLanguage());
        String formattedNum = NumberFormat.getNumberInstance(ar).format(123456.78);
        assertFalse("Must not contain Eastern Arabic digits: " + formattedNum,
                formattedNum.matches(".*[\\u0660-\\u0669\\u06F0-\\u06F9].*"));
        assertTrue(formattedNum.contains("123"));

        String formattedDate = new SimpleDateFormat("d MMMM yyyy", ar).format(new Date(1797897600000L));
        assertFalse("Date must not contain Eastern Arabic digits: " + formattedDate,
                formattedDate.matches(".*[\\u0660-\\u0669\\u06F0-\\u06F9].*"));
    }

    @Test
    public void toWesternDigits_convertsAllEasternAndExtendedArabicDigits() {
        assertEquals("0123456789", LocaleManager.toWesternDigits("٠١٢٣٤٥٦٧٨٩"));
        assertEquals("0123456789", LocaleManager.toWesternDigits("۰۱۲۳۴۵۶۷۸۹"));
        assertEquals("اليوم — 21 ديسمبر 2026", LocaleManager.toWesternDigits("اليوم — ٢١ ديسمبر ٢٠٢٦"));
        assertEquals("0612345678", LocaleManager.toWesternDigits("0612345678"));
        assertEquals("", LocaleManager.toWesternDigits(null));
    }
}
