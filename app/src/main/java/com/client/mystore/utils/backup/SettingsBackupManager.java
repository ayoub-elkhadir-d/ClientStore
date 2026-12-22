package com.client.mystore.utils.backup;

import android.content.Context;
import android.content.SharedPreferences;

import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.TaxInvoiceLayoutConfig;
import com.client.mystore.utils.LocaleManager;
import com.client.mystore.utils.SecurityManager;
import com.client.mystore.utils.SettingsManager;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.utils.ThemeManager;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exports and restores all persistent user-configurable application settings,
 * store profile fields, document/paper configs, and non-secret security preferences.
 * Explicitly excludes ephemeral caches, OAuth tokens, and cryptographic password hashes/salts.
 */
public class SettingsBackupManager {

    private static final String PREF_PROFILE = "mystore_profile";
    private static final String PREF_SETTINGS = "mystore_settings";
    private static final String PREF_SECURITY = "mystore_security";
    private static final String PREF_EDITOR_COLORS = "mystore_editor_recent_colors";

    public static Map<String, byte[]> exportAllSettingsFiles(Context context) throws Exception {
        Map<String, byte[]> out = new LinkedHashMap<>();

        // 1. Store Profile (all 23 persistent business fields; logo_path handled by MediaBackupManager)
        out.put("settings/store_profile.json",
                exportStoreProfile(context).toString(2).getBytes(StandardCharsets.UTF_8));

        // 2. App Settings (all user-configurable preferences; excludes device-local Drive/SAF/cache state)
        out.put("settings/app_settings.json",
                exportAppSettings(context).toString(2).getBytes(StandardCharsets.UTF_8));

        // 3. Document & Paper Settings (PaperConfig + TaxInvoiceLayoutConfig + editor recent colors)
        out.put("settings/document_settings.json",
                exportDocumentSettings(context).toString(2).getBytes(StandardCharsets.UTF_8));

        // 4. User Preferences (non-secret security/display policies; excludes password hash/salt & tokens)
        out.put("settings/user_preferences.json",
                exportUserPreferences(context).toString(2).getBytes(StandardCharsets.UTF_8));

        return out;
    }

    public static JSONObject exportStoreProfile(Context context) throws Exception {
        StoreProfileManager p = StoreProfileManager.getInstance(context);
        JSONObject j = new JSONObject();
        j.put("store_name", p.getStoreName());
        j.put("owner_name", p.getOwnerName());
        j.put("tagline", p.getTagline());
        j.put("address", p.getAddress());
        j.put("phone", p.getPhone());
        j.put("email", p.getEmail());
        j.put("fax", p.getFax());
        j.put("ice", p.getIce());
        j.put("rc", p.getRc());
        j.put("if_number", p.getIfNumber());
        j.put("tp_number", p.getTpNumber());
        j.put("cnss", p.getCnss());
        j.put("capital", p.getCapital());
        j.put("vat_registered", p.isVatRegistered());
        j.put("default_tva_rate", p.getDefaultTvaRate());
        j.put("bank_name", p.getBankName());
        j.put("bank_agence", p.getBankAgence());
        j.put("rib_number", p.getRibNumber());
        j.put("invoice_prefix", p.getInvoicePrefix());
        j.put("next_invoice_serial", p.getNextInvoiceSerial());
        j.put("tax_invoice_prefix", p.getTaxInvoicePrefix());
        j.put("next_tax_invoice_serial", p.getNextTaxInvoiceSerial());
        j.put("invoice_design_template", p.getInvoiceDesignTemplate());
        return j;
    }

    public static JSONObject exportAppSettings(Context context) throws Exception {
        SettingsManager s = SettingsManager.getInstance(context);
        JSONObject j = new JSONObject();
        j.put("theme_mode", s.getThemeMode());
        j.put("appearance_mode", ThemeManager.getAppearanceMode(context));
        j.put("selected_theme_index", s.getSelectedThemeIndex());
        j.put("theme_id", ThemeManager.getActiveThemeId(context));
        j.put("font_size", s.getFontSize());
        j.put("card_compact", s.isCardCompact());
        j.put("show_card_image", s.showCardImage());
        j.put("show_card_name", context.getApplicationContext()
                .getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE)
                .getBoolean(SettingsManager.KEY_SHOW_NAME, true));
        j.put("show_card_selling_price", s.showCardSellingPrice());
        j.put("show_card_purchase_price", s.showCardPurchasePrice());
        j.put("show_card_category", s.showCardCategory());
        j.put("show_card_color", s.showCardColor());
        j.put("show_card_size", s.showCardSize());
        j.put("show_card_stock_qty", s.showCardStockQty());
        j.put("show_card_barcode", s.showCardBarcode());
        j.put("show_card_qr_code", s.showCardQrCode());
        j.put("show_card_favorite", s.showCardFavorite());
        j.put("show_card_stock_status", s.showCardStockStatus());
        j.put("show_card_most_sold", s.showCardMostSold());
        j.put("show_card_description", s.showCardDescription());
        j.put("currency_symbol", s.getCurrencySymbol());
        j.put("auto_local_backup", s.isAutoLocalBackupEnabled());
        j.put("google_drive_backup", s.isGoogleDriveBackupEnabled());
        j.put("new_products_threshold", s.getNewProductsThreshold());
        j.put("backup_on_edit", s.isBackupOnEdit());
        j.put("backup_on_delete", s.isBackupOnDelete());
        j.put("max_retained_backups", s.getMaxRetainedBackups());
        j.put("backup_notifications", s.isBackupNotificationsEnabled());
        j.put("show_backup_warning_banner", s.isShowBackupWarningBanner());
        j.put("backup_wifi_only", s.isBackupWifiOnly());
        j.put("confirm_on_delete", s.isConfirmOnDelete());
        j.put("default_sort", s.getDefaultSort());
        j.put("language_code", LocaleManager.getLanguageCode(context));
        return j;
    }

    public static JSONObject exportDocumentSettings(Context context) throws Exception {
        JSONObject root = new JSONObject();

        PaperConfig pc = PaperConfig.load(context);
        JSONObject paper = new JSONObject();
        paper.put("preset", pc.getPreset());
        paper.put("width_mm", pc.getWidthMm());
        paper.put("height_mm", pc.getHeightMm());
        paper.put("landscape", pc.isLandscape());
        paper.put("roll_paper", pc.isRollPaper());
        paper.put("margin_mm", pc.getMarginMm());
        root.put("paper_config", paper);

        TaxInvoiceLayoutConfig tc = TaxInvoiceLayoutConfig.load(context);
        JSONObject tax = new JSONObject();
        tax.put("logo_size", tc.logoSize);
        tax.put("logo_align", tc.logoAlignment);
        tax.put("store_align", tc.storeAlignment);
        tax.put("store_pos", tc.storePosition);
        tax.put("show_store_header", tc.showStoreInHeader);
        tax.put("cust_align", tc.customerAlignment);
        tax.put("cust_arr", tc.customerArrangement);
        tax.put("cust_spacing", tc.customerSpacing);
        tax.put("font_size", tc.fontSize);
        tax.put("sec_spacing", tc.sectionSpacing);
        tax.put("table_cols", tc.tableColumns);
        tax.put("margin_mm", tc.marginMm);
        root.put("tax_layout_config", tax);

        SharedPreferences colorsSp = context.getApplicationContext()
                .getSharedPreferences(PREF_EDITOR_COLORS, Context.MODE_PRIVATE);
        root.put("editor_recent_colors", colorsSp.getString("recent_colors", ""));
        return root;
    }

    public static JSONObject exportUserPreferences(Context context) throws Exception {
        SharedPreferences sec = context.getApplicationContext()
                .getSharedPreferences(PREF_SECURITY, Context.MODE_PRIVATE);
        JSONObject j = new JSONObject();
        j.put("sec_auth_method", sec.getInt("sec_auth_method", SecurityManager.AUTH_METHOD_PASSWORD));
        j.put("sec_protect_sensitive", sec.getBoolean("sec_protect_sensitive", true));
        j.put("sec_mask_purchase_price", sec.getBoolean("sec_mask_purchase_price", false));
        j.put("sec_require_pwd_startup", sec.getBoolean("sec_require_pwd_startup", false));
        return j;
    }

    public static void restoreStoreProfile(Context context, String jsonStr) throws Exception {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return;
        JSONObject sp = new JSONObject(jsonStr);
        StoreProfileManager p = StoreProfileManager.getInstance(context);
        if (sp.has("store_name")) p.setStoreName(sp.optString("store_name"));
        if (sp.has("owner_name")) p.setOwnerName(sp.optString("owner_name"));
        if (sp.has("tagline")) p.setTagline(sp.optString("tagline"));
        if (sp.has("address")) p.setAddress(sp.optString("address"));
        if (sp.has("phone")) p.setPhone(sp.optString("phone"));
        if (sp.has("email")) p.setEmail(sp.optString("email"));
        if (sp.has("fax")) p.setFax(sp.optString("fax"));
        if (sp.has("ice")) p.setIce(sp.optString("ice"));
        if (sp.has("rc")) p.setRc(sp.optString("rc"));
        if (sp.has("if_number")) p.setIfNumber(sp.optString("if_number"));
        if (sp.has("tp_number")) p.setTpNumber(sp.optString("tp_number"));
        if (sp.has("cnss")) p.setCnss(sp.optString("cnss"));
        if (sp.has("capital")) p.setCapital(sp.optString("capital"));
        if (sp.has("vat_registered")) p.setVatRegistered(sp.optBoolean("vat_registered", false));
        if (sp.has("default_tva_rate")) p.setDefaultTvaRate(sp.optDouble("default_tva_rate", 20.0));
        if (sp.has("bank_name")) p.setBankName(sp.optString("bank_name"));
        if (sp.has("bank_agence")) p.setBankAgence(sp.optString("bank_agence"));
        if (sp.has("rib_number")) p.setRibNumber(sp.optString("rib_number"));
        if (sp.has("invoice_prefix")) p.setInvoicePrefix(sp.optString("invoice_prefix"));
        if (sp.has("next_invoice_serial")) p.setNextInvoiceSerial(sp.optInt("next_invoice_serial", 1));
        if (sp.has("tax_invoice_prefix")) p.setTaxInvoicePrefix(sp.optString("tax_invoice_prefix"));
        if (sp.has("next_tax_invoice_serial")) p.setNextTaxInvoiceSerial(sp.optInt("next_tax_invoice_serial", 1));
        if (sp.has("invoice_design_template")) p.setInvoiceDesignTemplate(sp.optString("invoice_design_template"));
    }

    public static void restoreAppSettings(Context context, String jsonStr) throws Exception {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return;
        JSONObject j = new JSONObject(jsonStr);
        SharedPreferences.Editor ed = context.getApplicationContext()
                .getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE).edit();
        if (j.has("theme_mode")) ed.putInt(SettingsManager.KEY_THEME_MODE, j.optInt("theme_mode", 0));
        if (j.has("selected_theme_index")) ed.putInt(SettingsManager.KEY_SELECTED_THEME_INDEX, j.optInt("selected_theme_index", 0));
        if (j.has("font_size")) ed.putString(SettingsManager.KEY_FONT_SIZE, j.optString("font_size", "medium"));
        if (j.has("card_compact")) ed.putBoolean(SettingsManager.KEY_CARD_COMPACT, j.optBoolean("card_compact", false));
        if (j.has("show_card_image")) ed.putBoolean(SettingsManager.KEY_SHOW_IMAGE, j.optBoolean("show_card_image", true));
        if (j.has("show_card_name")) ed.putBoolean(SettingsManager.KEY_SHOW_NAME, j.optBoolean("show_card_name", true));
        if (j.has("show_card_selling_price")) ed.putBoolean(SettingsManager.KEY_SHOW_SELLING_PRICE, j.optBoolean("show_card_selling_price", true));
        if (j.has("show_card_purchase_price")) ed.putBoolean(SettingsManager.KEY_SHOW_PURCHASE_PRICE, j.optBoolean("show_card_purchase_price", true));
        if (j.has("show_card_category")) ed.putBoolean(SettingsManager.KEY_SHOW_CATEGORY, j.optBoolean("show_card_category", true));
        if (j.has("show_card_color")) ed.putBoolean(SettingsManager.KEY_SHOW_COLOR, j.optBoolean("show_card_color", true));
        if (j.has("show_card_size")) ed.putBoolean(SettingsManager.KEY_SHOW_SIZE, j.optBoolean("show_card_size", true));
        if (j.has("show_card_stock_qty")) ed.putBoolean(SettingsManager.KEY_SHOW_STOCK_QTY, j.optBoolean("show_card_stock_qty", true));
        if (j.has("show_card_barcode")) ed.putBoolean(SettingsManager.KEY_SHOW_BARCODE, j.optBoolean("show_card_barcode", false));
        if (j.has("show_card_qr_code")) ed.putBoolean(SettingsManager.KEY_SHOW_QR_CODE, j.optBoolean("show_card_qr_code", false));
        if (j.has("show_card_favorite")) ed.putBoolean(SettingsManager.KEY_SHOW_FAVORITE, j.optBoolean("show_card_favorite", true));
        if (j.has("show_card_stock_status")) ed.putBoolean(SettingsManager.KEY_SHOW_STOCK_STATUS, j.optBoolean("show_card_stock_status", true));
        if (j.has("show_card_most_sold")) ed.putBoolean(SettingsManager.KEY_SHOW_MOST_SOLD, j.optBoolean("show_card_most_sold", true));
        if (j.has("show_card_description")) ed.putBoolean(SettingsManager.KEY_SHOW_DESCRIPTION, j.optBoolean("show_card_description", false));
        if (j.has("currency_symbol")) ed.putString(SettingsManager.KEY_CURRENCY_SYMBOL, j.optString("currency_symbol", "درهم"));
        if (j.has("auto_local_backup")) ed.putBoolean(SettingsManager.KEY_AUTO_LOCAL_BACKUP, j.optBoolean("auto_local_backup", true));
        if (j.has("google_drive_backup")) ed.putBoolean(SettingsManager.KEY_GOOGLE_DRIVE_BACKUP, j.optBoolean("google_drive_backup", false));
        if (j.has("new_products_threshold")) ed.putInt(SettingsManager.KEY_NEW_PRODUCTS_THRESHOLD, j.optInt("new_products_threshold", 10));
        if (j.has("backup_on_edit")) ed.putBoolean(SettingsManager.KEY_BACKUP_ON_EDIT, j.optBoolean("backup_on_edit", false));
        if (j.has("backup_on_delete")) ed.putBoolean(SettingsManager.KEY_BACKUP_ON_DELETE, j.optBoolean("backup_on_delete", false));
        if (j.has("max_retained_backups")) ed.putInt(SettingsManager.KEY_MAX_RETAINED_BACKUPS, j.optInt("max_retained_backups", 10));
        if (j.has("backup_notifications")) ed.putBoolean(SettingsManager.KEY_BACKUP_NOTIFICATIONS, j.optBoolean("backup_notifications", true));
        if (j.has("show_backup_warning_banner")) ed.putBoolean(SettingsManager.KEY_SHOW_BACKUP_WARNING_BANNER, j.optBoolean("show_backup_warning_banner", true));
        if (j.has("backup_wifi_only")) ed.putBoolean(SettingsManager.KEY_BACKUP_WIFI_ONLY, j.optBoolean("backup_wifi_only", false));
        if (j.has("confirm_on_delete")) ed.putBoolean(SettingsManager.KEY_CONFIRM_DELETE, j.optBoolean("confirm_on_delete", true));
        if (j.has("default_sort")) ed.putString(SettingsManager.KEY_DEFAULT_SORT, j.optString("default_sort", "newest"));
        String restoredLang = null;
        if (j.has("language_code")) {
            restoredLang = j.optString("language_code", null);
        } else if (j.has("languageCode")) {
            restoredLang = j.optString("languageCode", null);
        }
        ed.apply();
        if (j.has("theme_id")) {
            String restoredTheme = j.optString("theme_id", "");
            if (ThemeManager.isValidThemeId(restoredTheme)) {
                ThemeManager.setTheme(context, restoredTheme);
            }
        } else if (j.has("selected_theme_index")) {
            int legacyIdx = j.optInt("selected_theme_index", 0);
            String mapped = (legacyIdx == 1 || legacyIdx == 9) ? ThemeManager.THEME_EMERALD_GREEN
                    : (legacyIdx == 2 ? ThemeManager.THEME_ROYAL_VIOLET : ThemeManager.THEME_OCEAN_BLUE);
            ThemeManager.setTheme(context, mapped);
        }
        if (j.has("appearance_mode")) {
            String restoredAppearance = j.optString("appearance_mode", "");
            if (ThemeManager.isValidAppearanceMode(restoredAppearance)) {
                ThemeManager.setAppearanceMode(context, restoredAppearance);
            }
        } else if (j.has("theme_mode")) {
            int legacyMode = j.optInt("theme_mode", 0);
            String mappedAppearance = legacyMode == 1 ? ThemeManager.APPEARANCE_DARK
                    : (legacyMode == 2 ? ThemeManager.APPEARANCE_SYSTEM : ThemeManager.APPEARANCE_LIGHT);
            ThemeManager.setAppearanceMode(context, mappedAppearance);
        }
        ThemeManager.applySavedAppearanceMode(context);
        if (LocaleManager.isValidLanguageCode(restoredLang)) {
            LocaleManager.applyRestoredLanguage(context, restoredLang);
        }
    }

    public static void restoreDocumentSettings(Context context, String jsonStr) throws Exception {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return;
        JSONObject root = new JSONObject(jsonStr);

        JSONObject paper = root.optJSONObject("paper_config");
        if (paper != null) {
            PaperConfig pc = new PaperConfig(
                    paper.optString("preset", PaperConfig.PRESET_A4),
                    (float) paper.optDouble("width_mm", 210.0),
                    (float) paper.optDouble("height_mm", 297.0),
                    paper.optBoolean("landscape", false),
                    paper.optBoolean("roll_paper", false),
                    (float) paper.optDouble("margin_mm", 8.0)
            );
            pc.save(context);
        }

        JSONObject tax = root.optJSONObject("tax_layout_config");
        if (tax != null) {
            TaxInvoiceLayoutConfig tc = new TaxInvoiceLayoutConfig();
            tc.logoSize = tax.optString("logo_size", TaxInvoiceLayoutConfig.SIZE_MEDIUM);
            tc.logoAlignment = tax.optString("logo_align", TaxInvoiceLayoutConfig.ALIGN_RIGHT);
            tc.storeAlignment = tax.optString("store_align", TaxInvoiceLayoutConfig.ALIGN_LEFT);
            tc.storePosition = tax.optString("store_pos", TaxInvoiceLayoutConfig.STORE_POS_BESIDE);
            tc.showStoreInHeader = tax.optBoolean("show_store_header", true);
            tc.customerAlignment = tax.optString("cust_align", TaxInvoiceLayoutConfig.ALIGN_START);
            tc.customerArrangement = tax.optString("cust_arr", TaxInvoiceLayoutConfig.CUST_GRID);
            tc.customerSpacing = tax.optString("cust_spacing", TaxInvoiceLayoutConfig.SPACING_NORMAL);
            tc.fontSize = tax.optString("font_size", TaxInvoiceLayoutConfig.SIZE_MEDIUM);
            tc.sectionSpacing = tax.optString("sec_spacing", TaxInvoiceLayoutConfig.SPACING_NORMAL);
            tc.tableColumns = tax.optString("table_cols", TaxInvoiceLayoutConfig.COLS_BALANCED);
            tc.marginMm = TaxInvoiceLayoutConfig.clampMargin((float) tax.optDouble("margin_mm", 10.0));
            tc.save(context);
        }

        if (root.has("editor_recent_colors")) {
            context.getApplicationContext()
                    .getSharedPreferences(PREF_EDITOR_COLORS, Context.MODE_PRIVATE)
                    .edit()
                    .putString("recent_colors", root.optString("editor_recent_colors", ""))
                    .apply();
        }
    }

    public static void restoreUserPreferences(Context context, String jsonStr) throws Exception {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return;
        JSONObject j = new JSONObject(jsonStr);
        SharedPreferences.Editor ed = context.getApplicationContext()
                .getSharedPreferences(PREF_SECURITY, Context.MODE_PRIVATE).edit();
        if (j.has("sec_auth_method")) ed.putInt("sec_auth_method", j.optInt("sec_auth_method", SecurityManager.AUTH_METHOD_PASSWORD));
        if (j.has("sec_protect_sensitive")) ed.putBoolean("sec_protect_sensitive", j.optBoolean("sec_protect_sensitive", true));
        if (j.has("sec_mask_purchase_price")) ed.putBoolean("sec_mask_purchase_price", j.optBoolean("sec_mask_purchase_price", false));
        if (j.has("sec_require_pwd_startup")) ed.putBoolean("sec_require_pwd_startup", j.optBoolean("sec_require_pwd_startup", false));
        ed.apply();
    }
}
