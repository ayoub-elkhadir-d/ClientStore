package com.client.mystore.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.client.mystore.models.InvoiceTemplate;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.utils.editor.FactureDefaultTemplateFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Focused DAO for Moroccan A4 invoice designer templates.
 */
public class TemplateDao {

    private final DatabaseHelper dbHelper;

    public TemplateDao(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    public TemplateDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public List<InvoiceTemplate> getAllTemplates() {
        List<InvoiceTemplate> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_INVOICE_TEMPLATES, null,
                null, null, null, null,
                DatabaseHelper.COL_TPL_IS_DEFAULT + " DESC, " + DatabaseHelper.COL_TPL_UPDATED_AT + " DESC");
        if (c != null) {
            while (c.moveToNext()) {
                list.add(parseTemplateCursor(c));
            }
            c.close();
        }
        return list;
    }

    public InvoiceTemplate getDefaultTemplate() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_INVOICE_TEMPLATES, null,
                DatabaseHelper.COL_TPL_IS_DEFAULT + " = 1", null,
                null, null, DatabaseHelper.COL_TPL_ID + " ASC", "1");
        InvoiceTemplate tpl = null;
        if (c != null) {
            if (c.moveToFirst()) {
                tpl = parseTemplateCursor(c);
            }
            c.close();
        }
        if (tpl == null) {
            List<InvoiceTemplate> all = getAllTemplates();
            if (!all.isEmpty()) {
                return all.get(0);
            }
            InvoiceTemplate fallback = new InvoiceTemplate();
            fallback.setName("Facture Officielle (TVA)");
            fallback.setShowStamp(false);
            fallback.setEditorVersion(1);
            fallback.setBlocksJson(FactureDefaultTemplateFactory.createApprovedFacture(
                    PaperConfig.forPreset(PaperConfig.PRESET_A4)).toJsonString());
            return fallback;
        }
        return tpl;
    }

    public InvoiceTemplate getTemplateById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_INVOICE_TEMPLATES, null,
                DatabaseHelper.COL_TPL_ID + " = ?", new String[]{String.valueOf(id)},
                null, null, null);
        InvoiceTemplate tpl = null;
        if (c != null) {
            if (c.moveToFirst()) {
                tpl = parseTemplateCursor(c);
            }
            c.close();
        }
        return tpl;
    }

    public long saveTemplate(InvoiceTemplate tpl) {
        if (tpl == null) return -1;
        if (tpl.getName() == null || tpl.getName().trim().isEmpty()) {
            tpl.setName("قالب فاتورة مخصص");
        } else {
            tpl.setName(tpl.getName().trim());
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        long id = tpl.getId();
        try {
            if (tpl.isDefault()) {
                ContentValues clear = new ContentValues();
                clear.put(DatabaseHelper.COL_TPL_IS_DEFAULT, 0);
                db.update(DatabaseHelper.TABLE_INVOICE_TEMPLATES, clear, null, null);
            }
            long now = System.currentTimeMillis();
            tpl.setUpdatedAt(now);

            ContentValues cv = buildValues(tpl);
            if (id > 0) {
                db.update(DatabaseHelper.TABLE_INVOICE_TEMPLATES, cv,
                        DatabaseHelper.COL_TPL_ID + " = ?", new String[]{String.valueOf(id)});
            } else {
                id = db.insert(DatabaseHelper.TABLE_INVOICE_TEMPLATES, null, cv);
                tpl.setId(id);
            }
            db.setTransactionSuccessful();
            dbHelper.logChange("SAVE_INVOICE_TEMPLATE", DatabaseHelper.TABLE_INVOICE_TEMPLATES, id, "حفظ قالب فاتورة: " + tpl.getName());
        } finally {
            db.endTransaction();
        }
        return id;
    }

    public boolean setDefaultTemplate(long templateId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        boolean updated = false;
        try {
            ContentValues clear = new ContentValues();
            clear.put(DatabaseHelper.COL_TPL_IS_DEFAULT, 0);
            db.update(DatabaseHelper.TABLE_INVOICE_TEMPLATES, clear, null, null);

            ContentValues set = new ContentValues();
            set.put(DatabaseHelper.COL_TPL_IS_DEFAULT, 1);
            set.put(DatabaseHelper.COL_TPL_UPDATED_AT, System.currentTimeMillis());
            int rows = db.update(DatabaseHelper.TABLE_INVOICE_TEMPLATES, set,
                    DatabaseHelper.COL_TPL_ID + " = ?", new String[]{String.valueOf(templateId)});
            if (rows > 0) {
                db.setTransactionSuccessful();
                updated = true;
                dbHelper.logChange("SET_DEFAULT_TEMPLATE", DatabaseHelper.TABLE_INVOICE_TEMPLATES, templateId, "تعيين قالب افتراضي");
            }
        } finally {
            db.endTransaction();
        }
        return updated;
    }

    public long duplicateTemplate(long sourceId, String newName) {
        InvoiceTemplate src = getTemplateById(sourceId);
        if (src == null) return -1;
        InvoiceTemplate copy = src.copy();
        copy.setId(0);
        copy.setDefault(false);
        copy.setName(newName != null && !newName.trim().isEmpty() ? newName.trim() : src.getName() + " (نسخة)");
        return saveTemplate(copy);
    }

    public boolean deleteTemplate(long templateId) {
        if (templateId == 1L) return false; // Protect original system template
        List<InvoiceTemplate> all = getAllTemplates();
        if (all.size() <= 1) return false;
        InvoiceTemplate target = getTemplateById(templateId);
        if (target != null && target.isDefault()) return false;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        int rows = db.delete(DatabaseHelper.TABLE_INVOICE_TEMPLATES,
                DatabaseHelper.COL_TPL_ID + " = ?", new String[]{String.valueOf(templateId)});
        return rows > 0;
    }

    private ContentValues buildValues(InvoiceTemplate t) {
        ContentValues cv = new ContentValues();
        cv.put(DatabaseHelper.COL_TPL_NAME, t.getName());
        cv.put(DatabaseHelper.COL_TPL_IS_DEFAULT, t.isDefault() ? 1 : 0);
        cv.put(DatabaseHelper.COL_TPL_PAPER_SIZE, t.getPaperSize());
        cv.put(DatabaseHelper.COL_TPL_THEME_PRESET, t.getThemePreset());
        cv.put(DatabaseHelper.COL_TPL_SHOW_LOGO, t.isShowLogo() ? 1 : 0);
        cv.put(DatabaseHelper.COL_TPL_SHOW_STAMP, t.isShowStamp() ? 1 : 0);
        cv.put(DatabaseHelper.COL_TPL_STAMP_PATH, t.getStampImagePath());
        cv.put(DatabaseHelper.COL_TPL_STAMP_ROTATION, t.getStampRotation());
        cv.put(DatabaseHelper.COL_TPL_SHOW_COL_TVA, t.isShowColTva() ? 1 : 0);
        cv.put(DatabaseHelper.COL_TPL_SHOW_COL_REF, t.isShowColRef() ? 1 : 0);
        cv.put(DatabaseHelper.COL_TPL_SHOW_COL_REMISE, t.isShowColRemise() ? 1 : 0);
        cv.put(DatabaseHelper.COL_TPL_SHOW_COL_DESC, t.isShowColDesc() ? 1 : 0);
        cv.put(DatabaseHelper.COL_TPL_SHOW_RIB, t.isShowRib() ? 1 : 0);
        cv.put(DatabaseHelper.COL_TPL_BANK_NAME, t.getBankName());
        cv.put(DatabaseHelper.COL_TPL_RIB_NUMBER, t.getRibNumber());
        cv.put(DatabaseHelper.COL_TPL_BLOCKS_JSON, t.getBlocksJson());
        cv.put("editor_version", t.getEditorVersion());
        cv.put(DatabaseHelper.COL_TPL_UPDATED_AT, t.getUpdatedAt());
        return cv;
    }

    private InvoiceTemplate parseTemplateCursor(Cursor c) {
        InvoiceTemplate t = new InvoiceTemplate();
        t.setId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_ID)));
        t.setName(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_NAME)));
        t.setDefault(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_IS_DEFAULT)) == 1);
        t.setPaperSize(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_PAPER_SIZE)));
        t.setThemePreset(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_THEME_PRESET)));
        t.setShowLogo(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_SHOW_LOGO)) == 1);
        t.setShowStamp(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_SHOW_STAMP)) == 1);
        t.setStampImagePath(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_STAMP_PATH)));
        t.setStampRotation(c.getFloat(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_STAMP_ROTATION)));
        t.setShowColTva(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_SHOW_COL_TVA)) == 1);
        t.setShowColRef(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_SHOW_COL_REF)) == 1);
        t.setShowColRemise(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_SHOW_COL_REMISE)) == 1);
        t.setShowColDesc(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_SHOW_COL_DESC)) == 1);
        t.setShowRib(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_SHOW_RIB)) == 1);
        t.setBankName(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_BANK_NAME)));
        t.setRibNumber(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_RIB_NUMBER)));
        t.setBlocksJson(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_BLOCKS_JSON)));
        int evIdx = c.getColumnIndex("editor_version");
        if (evIdx >= 0) {
            t.setEditorVersion(c.getInt(evIdx));
        }
        t.setUpdatedAt(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_TPL_UPDATED_AT)));
        return t;
    }
}
