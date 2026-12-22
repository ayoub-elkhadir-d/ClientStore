package com.client.mystore.utils;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/**
 * Manages centralized store profile, Moroccan legal/tax identifiers (ICE, RC, IF, TP, RIB),
 * and auto-incrementing sales invoice serial numbering.
 */
public class StoreProfileManager {

    private static final String PREF_NAME = "mystore_profile";

    private static final String KEY_STORE_NAME = "store_name";
    private static final String KEY_OWNER_NAME = "owner_name";
    private static final String KEY_TAGLINE = "tagline";
    private static final String KEY_ADDRESS = "address";
    private static final String KEY_PHONE = "phone";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_LOGO_PATH = "logo_path";
    private static final String KEY_ICE = "ice";
    private static final String KEY_RC = "rc";
    private static final String KEY_IF_NUMBER = "if_number";
    private static final String KEY_TP_NUMBER = "tp_number";
    private static final String KEY_CNSS = "cnss";
    private static final String KEY_CAPITAL = "capital";
    private static final String KEY_VAT_REGISTERED = "vat_registered";
    private static final String KEY_DEFAULT_TVA_RATE = "default_tva_rate";
    private static final String KEY_BANK_NAME = "bank_name";
    private static final String KEY_BANK_AGENCE = "bank_agence";
    private static final String KEY_RIB_NUMBER = "rib_number";
    private static final String KEY_FAX = "fax";
    public static final String DESIGN_CLASSIC = "classic";
    public static final String DESIGN_BLUE = "blue";

    private static final String KEY_INVOICE_PREFIX = "invoice_prefix";
    private static final String KEY_NEXT_INVOICE_SERIAL = "next_invoice_serial";
    private static final String KEY_TAX_INVOICE_PREFIX = "tax_invoice_prefix";
    private static final String KEY_NEXT_TAX_INVOICE_SERIAL = "next_tax_invoice_serial";
    private static final String KEY_INVOICE_DESIGN_TEMPLATE = "invoice_design_template";

    private static StoreProfileManager instance;
    private final SharedPreferences prefs;

    private StoreProfileManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized StoreProfileManager getInstance(Context context) {
        if (instance == null) {
            instance = new StoreProfileManager(context);
        }
        return instance;
    }

    public String getStoreName() {
        return prefs.getString(KEY_STORE_NAME, "MyStore");
    }

    public void setStoreName(String value) {
        prefs.edit().putString(KEY_STORE_NAME, safe(value, "MyStore")).apply();
    }

    public String getOwnerName() {
        return prefs.getString(KEY_OWNER_NAME, "");
    }

    public void setOwnerName(String value) {
        prefs.edit().putString(KEY_OWNER_NAME, safe(value, "")).apply();
    }

    public String getTagline() {
        return prefs.getString(KEY_TAGLINE, "تجارة بالتجزئة والجملة");
    }

    public void setTagline(String value) {
        prefs.edit().putString(KEY_TAGLINE, safe(value, "")).apply();
    }

    public String getAddress() {
        return prefs.getString(KEY_ADDRESS, "");
    }

    public void setAddress(String value) {
        prefs.edit().putString(KEY_ADDRESS, safe(value, "")).apply();
    }

    public String getPhone() {
        return prefs.getString(KEY_PHONE, "");
    }

    public void setPhone(String value) {
        prefs.edit().putString(KEY_PHONE, safe(value, "")).apply();
    }

    public String getEmail() {
        return prefs.getString(KEY_EMAIL, "");
    }

    public void setEmail(String value) {
        prefs.edit().putString(KEY_EMAIL, safe(value, "")).apply();
    }

    public String getLogoPath() {
        return prefs.getString(KEY_LOGO_PATH, "");
    }

    public void setLogoPath(String value) {
        prefs.edit().putString(KEY_LOGO_PATH, safe(value, "")).apply();
    }

    public String getIce() {
        return prefs.getString(KEY_ICE, "");
    }

    public void setIce(String value) {
        prefs.edit().putString(KEY_ICE, safe(value, "")).apply();
    }

    public String getRc() {
        return prefs.getString(KEY_RC, "");
    }

    public void setRc(String value) {
        prefs.edit().putString(KEY_RC, safe(value, "")).apply();
    }

    public String getIfNumber() {
        return prefs.getString(KEY_IF_NUMBER, "");
    }

    public void setIfNumber(String value) {
        prefs.edit().putString(KEY_IF_NUMBER, safe(value, "")).apply();
    }

    public String getTpNumber() {
        return prefs.getString(KEY_TP_NUMBER, "");
    }

    public void setTpNumber(String value) {
        prefs.edit().putString(KEY_TP_NUMBER, safe(value, "")).apply();
    }

    public String getCnss() {
        return prefs.getString(KEY_CNSS, "");
    }

    public void setCnss(String value) {
        prefs.edit().putString(KEY_CNSS, safe(value, "")).apply();
    }

    public String getCapital() {
        return prefs.getString(KEY_CAPITAL, "");
    }

    public void setCapital(String value) {
        prefs.edit().putString(KEY_CAPITAL, safe(value, "")).apply();
    }

    public String getFax() {
        return prefs.getString(KEY_FAX, "");
    }

    public void setFax(String value) {
        prefs.edit().putString(KEY_FAX, safe(value, "")).apply();
    }

    public boolean isVatRegistered() {
        return prefs.getBoolean(KEY_VAT_REGISTERED, false);
    }

    public void setVatRegistered(boolean registered) {
        prefs.edit().putBoolean(KEY_VAT_REGISTERED, registered).apply();
    }

    public double getDefaultTvaRate() {
        return prefs.getFloat(KEY_DEFAULT_TVA_RATE, 20f);
    }

    public void setDefaultTvaRate(double rate) {
        prefs.edit().putFloat(KEY_DEFAULT_TVA_RATE, (float) Math.max(0, Math.min(100, rate))).apply();
    }

    public String getBankName() {
        return prefs.getString(KEY_BANK_NAME, "");
    }

    public void setBankName(String value) {
        prefs.edit().putString(KEY_BANK_NAME, safe(value, "")).apply();
    }

    public String getBankAgence() {
        return prefs.getString(KEY_BANK_AGENCE, "");
    }

    public void setBankAgence(String value) {
        prefs.edit().putString(KEY_BANK_AGENCE, safe(value, "")).apply();
    }

    public String getRibNumber() {
        return prefs.getString(KEY_RIB_NUMBER, "");
    }

    public void setRibNumber(String value) {
        prefs.edit().putString(KEY_RIB_NUMBER, safe(value, "")).apply();
    }

    public String getInvoicePrefix() {
        return prefs.getString(KEY_INVOICE_PREFIX, "INV");
    }

    public void setInvoicePrefix(String prefix) {
        prefs.edit().putString(KEY_INVOICE_PREFIX, safe(prefix, "INV").toUpperCase(Locale.US)).apply();
    }

    public int getNextInvoiceSerial() {
        return Math.max(1, prefs.getInt(KEY_NEXT_INVOICE_SERIAL, 1));
    }

    public void setNextInvoiceSerial(int serial) {
        prefs.edit().putInt(KEY_NEXT_INVOICE_SERIAL, Math.max(1, serial)).apply();
    }

    public String getTaxInvoicePrefix() {
        return prefs.getString(KEY_TAX_INVOICE_PREFIX, "FA");
    }

    public void setTaxInvoicePrefix(String prefix) {
        prefs.edit().putString(KEY_TAX_INVOICE_PREFIX, safe(prefix, "FA").toUpperCase(Locale.US)).apply();
    }

    public int getNextTaxInvoiceSerial() {
        return Math.max(1, prefs.getInt(KEY_NEXT_TAX_INVOICE_SERIAL, 1));
    }

    public void setNextTaxInvoiceSerial(int serial) {
        prefs.edit().putInt(KEY_NEXT_TAX_INVOICE_SERIAL, Math.max(1, serial)).apply();
    }

    public String getInvoiceDesignTemplate() {
        String val = prefs.getString(KEY_INVOICE_DESIGN_TEMPLATE, DESIGN_BLUE);
        return DESIGN_CLASSIC.equals(val) ? DESIGN_CLASSIC : DESIGN_BLUE;
    }

    public void setInvoiceDesignTemplate(String template) {
        String clean = DESIGN_CLASSIC.equals(template) ? DESIGN_CLASSIC : DESIGN_BLUE;
        prefs.edit().putString(KEY_INVOICE_DESIGN_TEMPLATE, clean).apply();
    }

    public String peekNextInvoiceNumber() {
        return formatInvoiceNumber(getInvoicePrefix(), getNextInvoiceSerial());
    }

    public synchronized String getAndIncrementInvoiceNumber() {
        int current = getNextInvoiceSerial();
        String formatted = formatInvoiceNumber(getInvoicePrefix(), current);
        prefs.edit().putInt(KEY_NEXT_INVOICE_SERIAL, current + 1).apply();
        return formatted;
    }

    public String peekNextTaxInvoiceNumber() {
        int year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        return formatTaxInvoiceNumber(getTaxInvoicePrefix(), year, getNextTaxInvoiceSerial());
    }

    public synchronized String getAndIncrementTaxInvoiceNumber() {
        int current = getNextTaxInvoiceSerial();
        int year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        String formatted = formatTaxInvoiceNumber(getTaxInvoicePrefix(), year, current);
        prefs.edit().putInt(KEY_NEXT_TAX_INVOICE_SERIAL, current + 1).apply();
        return formatted;
    }

    public static String formatInvoiceNumber(String prefix, int serial) {
        String cleanPrefix = (prefix == null || prefix.trim().isEmpty()) ? "INV" : prefix.trim().toUpperCase(Locale.US);
        int safeSerial = Math.max(1, serial);
        return String.format(Locale.US, "%s-%04d", cleanPrefix, safeSerial);
    }

    public static String formatTaxInvoiceNumber(String prefix, int year, int serial) {
        String cleanPrefix = (prefix == null || prefix.trim().isEmpty()) ? "FA" : prefix.trim().toUpperCase(Locale.US);
        int safeSerial = Math.max(1, serial);
        return String.format(Locale.US, "%s-%04d-%04d", cleanPrefix, year, safeSerial);
    }

    private static String safe(String value, String fallback) {
        if (value == null) return fallback;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }
}
