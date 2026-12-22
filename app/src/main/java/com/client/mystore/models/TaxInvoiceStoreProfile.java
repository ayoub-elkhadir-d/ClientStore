package com.client.mystore.models;

import com.client.mystore.utils.StoreProfileManager;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Holds both a historical snapshot of the store profile and per-invoice visibility toggles
 * for the 13 optional store fields on a Tax Invoice.
 */
public class TaxInvoiceStoreProfile {

    // Snapshot values
    public String storeName = "MyStore";
    public String logoPath = "";
    public String ice = "";
    public String rc = "";
    public String ifNumber = "";
    public String tpNumber = "";
    public String cnss = "";
    public String capital = "";
    public String rib = "";
    public String banque = "";
    public String agence = "";
    public String tel = "";
    public String fax = "";
    public String email = "";
    public String adresse = "";

    // Visibility toggles
    public boolean showIce;
    public boolean showRc;
    public boolean showIf;
    public boolean showTp;
    public boolean showCnss;
    public boolean showCapital;
    public boolean showRib;
    public boolean showBanque;
    public boolean showAgence;
    public boolean showTel;
    public boolean showFax;
    public boolean showEmail;
    public boolean showAdresse;

    public static TaxInvoiceStoreProfile fromStoreProfile(StoreProfileManager mgr, boolean defaultBankOn) {
        TaxInvoiceStoreProfile p = new TaxInvoiceStoreProfile();
        p.refreshSnapshotFrom(mgr);
        p.showIce = !p.ice.isEmpty();
        p.showRc = !p.rc.isEmpty();
        p.showIf = !p.ifNumber.isEmpty();
        p.showTp = !p.tpNumber.isEmpty();
        p.showCnss = !p.cnss.isEmpty();
        p.showCapital = !p.capital.isEmpty();
        p.showRib = defaultBankOn && !p.rib.isEmpty();
        p.showBanque = defaultBankOn && !p.banque.isEmpty();
        p.showAgence = defaultBankOn && !p.agence.isEmpty();
        p.showTel = !p.tel.isEmpty();
        p.showFax = !p.fax.isEmpty();
        p.showEmail = !p.email.isEmpty();
        p.showAdresse = !p.adresse.isEmpty();
        return p;
    }

    public void refreshSnapshotFrom(StoreProfileManager mgr) {
        if (mgr == null) return;
        this.storeName = mgr.getStoreName();
        this.logoPath = mgr.getLogoPath();
        this.ice = mgr.getIce();
        this.rc = mgr.getRc();
        this.ifNumber = mgr.getIfNumber();
        this.tpNumber = mgr.getTpNumber();
        this.cnss = mgr.getCnss();
        this.capital = mgr.getCapital();
        this.rib = mgr.getRibNumber();
        this.banque = mgr.getBankName();
        this.agence = mgr.getBankAgence();
        this.tel = mgr.getPhone();
        this.fax = mgr.getFax();
        this.email = mgr.getEmail();
        this.adresse = mgr.getAddress();

        if (this.ice.isEmpty()) this.showIce = false;
        if (this.rc.isEmpty()) this.showRc = false;
        if (this.ifNumber.isEmpty()) this.showIf = false;
        if (this.tpNumber.isEmpty()) this.showTp = false;
        if (this.cnss.isEmpty()) this.showCnss = false;
        if (this.capital.isEmpty()) this.showCapital = false;
        if (this.rib.isEmpty()) this.showRib = false;
        if (this.banque.isEmpty()) this.showBanque = false;
        if (this.agence.isEmpty()) this.showAgence = false;
        if (this.tel.isEmpty()) this.showTel = false;
        if (this.fax.isEmpty()) this.showFax = false;
        if (this.email.isEmpty()) this.showEmail = false;
        if (this.adresse.isEmpty()) this.showAdresse = false;
    }

    public String toSnapshotJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("storeName", storeName);
            o.put("logoPath", logoPath);
            o.put("ice", ice);
            o.put("rc", rc);
            o.put("ifNumber", ifNumber);
            o.put("tpNumber", tpNumber);
            o.put("cnss", cnss);
            o.put("capital", capital);
            o.put("rib", rib);
            o.put("banque", banque);
            o.put("agence", agence);
            o.put("tel", tel);
            o.put("fax", fax);
            o.put("email", email);
            o.put("adresse", adresse);
        } catch (JSONException ignored) {
        }
        return o.toString();
    }

    public String toVisibilityJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("showIce", showIce);
            o.put("showRc", showRc);
            o.put("showIf", showIf);
            o.put("showTp", showTp);
            o.put("showCnss", showCnss);
            o.put("showCapital", showCapital);
            o.put("showRib", showRib);
            o.put("showBanque", showBanque);
            o.put("showAgence", showAgence);
            o.put("showTel", showTel);
            o.put("showFax", showFax);
            o.put("showEmail", showEmail);
            o.put("showAdresse", showAdresse);
        } catch (JSONException ignored) {
        }
        return o.toString();
    }

    public static TaxInvoiceStoreProfile fromJson(String snapshotJson, String visibilityJson) {
        TaxInvoiceStoreProfile p = new TaxInvoiceStoreProfile();
        try {
            if (snapshotJson != null && !snapshotJson.trim().isEmpty()) {
                JSONObject s = new JSONObject(snapshotJson);
                p.storeName = s.optString("storeName", "MyStore");
                p.logoPath = s.optString("logoPath", "");
                p.ice = s.optString("ice", "");
                p.rc = s.optString("rc", "");
                p.ifNumber = s.optString("ifNumber", "");
                p.tpNumber = s.optString("tpNumber", "");
                p.cnss = s.optString("cnss", "");
                p.capital = s.optString("capital", "");
                p.rib = s.optString("rib", "");
                p.banque = s.optString("banque", "");
                p.agence = s.optString("agence", "");
                p.tel = s.optString("tel", "");
                p.fax = s.optString("fax", "");
                p.email = s.optString("email", "");
                p.adresse = s.optString("adresse", "");
            }
            if (visibilityJson != null && !visibilityJson.trim().isEmpty()) {
                JSONObject v = new JSONObject(visibilityJson);
                p.showIce = v.optBoolean("showIce", false) && !p.ice.isEmpty();
                p.showRc = v.optBoolean("showRc", false) && !p.rc.isEmpty();
                p.showIf = v.optBoolean("showIf", false) && !p.ifNumber.isEmpty();
                p.showTp = v.optBoolean("showTp", false) && !p.tpNumber.isEmpty();
                p.showCnss = v.optBoolean("showCnss", false) && !p.cnss.isEmpty();
                p.showCapital = v.optBoolean("showCapital", false) && !p.capital.isEmpty();
                p.showRib = v.optBoolean("showRib", false) && !p.rib.isEmpty();
                p.showBanque = v.optBoolean("showBanque", false) && !p.banque.isEmpty();
                p.showAgence = v.optBoolean("showAgence", false) && !p.agence.isEmpty();
                p.showTel = v.optBoolean("showTel", false) && !p.tel.isEmpty();
                p.showFax = v.optBoolean("showFax", false) && !p.fax.isEmpty();
                p.showEmail = v.optBoolean("showEmail", false) && !p.email.isEmpty();
                p.showAdresse = v.optBoolean("showAdresse", false) && !p.adresse.isEmpty();
            }
        } catch (JSONException ignored) {
        }
        return p;
    }
}
