package com.client.mystore.dialogs.editor;

import android.content.Context;

import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Categorized picker for inserting data-bound {@link DynamicInvoiceElement}s onto the invoice canvas.
 */
public final class EditorDynamicFieldPickerSheet {

    public interface OnFieldPickedListener {
        void onFieldPicked(DynamicInvoiceElement element);
    }

    private static final String[][] FIELDS = {
            {"store.name", "اسم المتجر", ""},
            {"store.address", "عنوان المتجر", ""},
            {"store.phone", "هاتف المتجر", "Tél : "},
            {"store.email", "البريد الإلكتروني للمتجر", "E-mail : "},
            {"store.ice", "ICE المتجر", "ICE : "},
            {"store.rc", "RC المتجر", "RC : "},
            {"store.if", "IF المتجر", "IF : "},
            {"store.tp", "TP المتجر", "TP : "},
            {"store.cnss", "CNSS المتجر", "CNSS : "},
            {"store.capital", "رأس المال (Capital)", "Capital : "},
            {"store.rib", "RIB المتجر", "RIB : "},
            {"store.banque", "البنك (Banque)", "Banque : "},
            {"customer.name", "اسم العميل", ""},
            {"customer.code", "رمز العميل", "Code : "},
            {"customer.ice", "ICE العميل", "ICE : "},
            {"customer.if", "IF العميل", "IF : "},
            {"customer.phone", "هاتف العميل", "Tél : "},
            {"customer.address", "عنوان العميل", ""},
            {"invoice.number", "رقم الفاتورة", "N° "},
            {"invoice.date", "تاريخ الفاتورة", "Date : "},
            {"invoice.due_date", "تاريخ الاستحقاق", "Échéance : "},
            {"invoice.payment_method", "طريقة الأداء", "Mode : "},
            {"invoice.order_ref", "مرجع الطلب", "Réf : "},
            {"totals.ht", "Total H.T", "Total H.T : "},
            {"totals.discount", "الخصم (Remise)", "Remise : "},
            {"totals.taxable_base", "Base imposable", "Base imposable : "},
            {"totals.tva_summary", "تفاصيل TVA", ""},
            {"totals.ttc", "Total T.T.C", "Total T.T.C : "},
            {"totals.paid", "المبلغ المؤدى", "Payé : "},
            {"totals.remaining", "الباقي للأداء", "Reste : "}
    };

    private EditorDynamicFieldPickerSheet() {
    }

    public static void show(Context context, OnFieldPickedListener listener) {
        String[] labels = new String[FIELDS.length];
        for (int i = 0; i < FIELDS.length; i++) {
            labels[i] = FIELDS[i][1] + "  (" + FIELDS[i][0] + ")";
        }

        new MaterialAlertDialogBuilder(context)
                .setTitle("إدراج حقل بيانات ديناميكي")
                .setItems(labels, (d, which) -> {
                    DynamicInvoiceElement el = new DynamicInvoiceElement();
                    el.setFieldKey(FIELDS[which][0]);
                    el.setLabel(FIELDS[which][1]);
                    el.setPrefix(FIELDS[which][2]);
                    el.setWidth(180f);
                    el.setHeight(20f);
                    el.setFontSizePt(9.5f);
                    if (listener != null) listener.onFieldPicked(el);
                })
                .show();
    }
}
