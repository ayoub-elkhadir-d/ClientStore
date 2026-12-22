package com.client.mystore.utils.editor;

import android.graphics.Color;

import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.client.mystore.models.editor.ImageElement;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.models.editor.LineElement;
import com.client.mystore.models.editor.ShapeElement;
import com.client.mystore.models.editor.TableElement;
import com.client.mystore.models.editor.TextElement;

/**
 * Creates the initial {@link InvoiceDocument} reproducing the approved FACTURE layout
 * with separate, editable, data-bound elements (no stamp, no thank-you footer).
 */
public final class FactureDefaultTemplateFactory {

    private static final int COLOR_NAVY = 0xFF1E3A8A;
    private static final int COLOR_DARK = 0xFF0F172A;
    private static final int COLOR_MUTED = 0xFF475569;
    private static final int COLOR_BORDER = 0xFFCBD5E1;
    private static final int COLOR_SOFT_BG = 0xFFF1F5F9;

    private FactureDefaultTemplateFactory() {
    }

    public static InvoiceDocument createApprovedFacture(PaperConfig paperConfig) {
        InvoiceDocument doc = new InvoiceDocument();
        doc.setName("Facture Officielle (TVA)");
        doc.applyPaperConfig(paperConfig != null ? paperConfig : PaperConfig.forPreset(PaperConfig.PRESET_A4));

        float w = doc.getPageWidthPt();
        float h = doc.getPageHeightPt();
        float m = doc.getMarginPt();
        float cw = Math.max(100f, w - 2f * m);

        InvoicePage page = doc.getPage(0);

        // 1. Store Logo (top-right reserved area)
        ImageElement logo = new ImageElement();
        logo.setLabel("شعار المتجر");
        logo.setImageSource(ImageElement.SOURCE_STORE_LOGO);
        logo.setX(w - m - 64f);
        logo.setY(m);
        logo.setWidth(64f);
        logo.setHeight(64f);
        page.addElement(logo);

        // 2. Store Name & Identity (top-left/center-right non-overlapping)
        DynamicInvoiceElement storeName = dyn("store.name", "اسم المتجر", m, m, cw - 74f, 22f, 15f, COLOR_DARK, true, TextElement.ALIGN_RIGHT);
        page.addElement(storeName);

        DynamicInvoiceElement storeAddr = dyn("store.address", "عنوان المتجر", m, m + 22f, cw - 74f, 16f, 8.5f, COLOR_MUTED, false, TextElement.ALIGN_RIGHT);
        page.addElement(storeAddr);

        DynamicInvoiceElement storeIce = dyn("store.ice", "ICE المتجر", m, m + 38f, cw - 74f, 14f, 8.5f, COLOR_MUTED, false, TextElement.ALIGN_RIGHT);
        storeIce.setPrefix("ICE : ");
        page.addElement(storeIce);

        // 3. FACTURE Title & Invoice Number
        TextElement title = new TextElement();
        title.setLabel("عنوان FACTURE");
        title.setText("FACTURE");
        title.setX(m);
        title.setY(m + 68f);
        title.setWidth(108f);
        title.setHeight(28f);
        title.setAutoWidth(true);
        title.setFontSizePt(22f);
        title.setTextColor(COLOR_NAVY);
        title.setBold(true);
        page.addElement(title);

        DynamicInvoiceElement invNum = dyn("invoice.number", "رقم الفاتورة", m, m + 96f, 200f, 18f, 10.5f, COLOR_DARK, false, TextElement.ALIGN_LEFT);
        invNum.setPrefix("N° ");
        page.addElement(invNum);

        LineElement accentBar = new LineElement();
        accentBar.setLabel("شريط فاصل");
        accentBar.setX(m);
        accentBar.setY(m + 116f);
        accentBar.setWidth(64f);
        accentBar.setHeight(4f);
        accentBar.setStrokeColor(COLOR_NAVY);
        accentBar.setStrokeWidthPt(2.2f);
        page.addElement(accentBar);

        // 4. Customer / Date / Payment Box
        float boxY = m + 128f;
        float boxH = 88f;
        ShapeElement clientBox = new ShapeElement();
        clientBox.setLabel("إطار معلومات العميل");
        clientBox.setX(m);
        clientBox.setY(boxY);
        clientBox.setWidth(cw);
        clientBox.setHeight(boxH);
        clientBox.setStrokeColor(COLOR_BORDER);
        clientBox.setStrokeWidthPt(0.9f);
        page.addElement(clientBox);

        TextElement clientLbl = new TextElement();
        clientLbl.setLabel("عنوان CLIENT");
        clientLbl.setText("CLIENT");
        clientLbl.setX(m + 8f);
        clientLbl.setY(boxY + 6f);
        clientLbl.setWidth(48f);
        clientLbl.setHeight(14f);
        clientLbl.setAutoWidth(true);
        clientLbl.setFontSizePt(8.5f);
        clientLbl.setTextColor(COLOR_NAVY);
        clientLbl.setBold(true);
        page.addElement(clientLbl);

        float colW = (cw - 24f) / 2f;
        page.addElement(dyn("customer.name", "اسم العميل", m + 8f, boxY + 22f, colW, 18f, 10.5f, COLOR_DARK, true, TextElement.ALIGN_START));
        DynamicInvoiceElement custIce = dyn("customer.ice", "ICE العميل", m + 16f + colW, boxY + 22f, colW, 16f, 9f, COLOR_DARK, false, TextElement.ALIGN_START);
        custIce.setPrefix("ICE : ");
        page.addElement(custIce);

        DynamicInvoiceElement custPhone = dyn("customer.phone", "هاتف العميل", m + 8f, boxY + 42f, colW, 16f, 9f, COLOR_DARK, false, TextElement.ALIGN_START);
        custPhone.setPrefix("Tél : ");
        page.addElement(custPhone);
        page.addElement(dyn("customer.address", "عنوان العميل", m + 16f + colW, boxY + 42f, colW, 16f, 9f, COLOR_DARK, false, TextElement.ALIGN_START));

        DynamicInvoiceElement invDate = dyn("invoice.date", "تاريخ الفاتورة", m + 8f, boxY + 66f, colW, 16f, 8.8f, COLOR_DARK, false, TextElement.ALIGN_LEFT);
        invDate.setPrefix("Date : ");
        page.addElement(invDate);

        DynamicInvoiceElement payMethod = dyn("invoice.payment_method", "طريقة الأداء", m + 16f + colW, boxY + 66f, colW, 16f, 8.8f, COLOR_DARK, false, TextElement.ALIGN_RIGHT);
        payMethod.setPrefix("Mode : ");
        page.addElement(payMethod);

        // 5. Structured Products Table
        float tableY = boxY + boxH + 14f;
        TableElement table = new TableElement();
        table.setLabel("جدول المنتجات");
        table.setX(m);
        table.setY(tableY);
        table.setWidth(cw);
        table.setHeight(110f);
        page.addElement(table);

        // 6. Financial Totals Block
        float sumY = tableY + 124f;
        float sumW = Math.min(cw, 230f);
        float sumX = w - m - sumW;

        DynamicInvoiceElement totalHt = dyn("totals.ht", "Total H.T", sumX, sumY, sumW, 18f, 9.5f, COLOR_DARK, false, TextElement.ALIGN_RIGHT);
        totalHt.setPrefix("Total H.T : ");
        page.addElement(totalHt);

        DynamicInvoiceElement totalTva = dyn("totals.tva_summary", "تفاصيل TVA", sumX, sumY + 20f, sumW, 26f, 9.2f, COLOR_DARK, false, TextElement.ALIGN_RIGHT);
        totalTva.setLineSpacingMult(1.2f);
        page.addElement(totalTva);

        DynamicInvoiceElement totalTtc = dyn("totals.ttc", "Total T.T.C", sumX, sumY + 48f, sumW, 26f, 11f, COLOR_DARK, true, TextElement.ALIGN_RIGHT);
        totalTtc.setPrefix("Total T.T.C : ");
        totalTtc.setBackgroundColor(COLOR_SOFT_BG);
        page.addElement(totalTtc);

        // 7. Legal Footer (generous height & line spacing to prevent multi-line overlap)
        float footerY = Math.max(sumY + 86f, h - m - 70f);
        LineElement footerDiv = new LineElement();
        footerDiv.setLabel("خط التذييل");
        footerDiv.setX(m);
        footerDiv.setY(footerY);
        footerDiv.setWidth(cw);
        footerDiv.setHeight(3f);
        footerDiv.setStrokeColor(COLOR_BORDER);
        page.addElement(footerDiv);

        DynamicInvoiceElement legalFooter = dyn("footer.legal", "المعلومات القانونية", m, footerY + 6f, cw, 60f, 8.0f, COLOR_MUTED, false, TextElement.ALIGN_CENTER);
        legalFooter.setAutoWidth(false);
        legalFooter.setLineSpacingMult(1.25f);
        page.addElement(legalFooter);

        return doc;
    }

    private static DynamicInvoiceElement dyn(String key, String label, float x, float y, float w, float h,
                                             float fontSize, int color, boolean bold, String align) {
        DynamicInvoiceElement el = new DynamicInvoiceElement();
        el.setFieldKey(key);
        el.setLabel(label);
        el.setX(x);
        el.setY(y);
        el.setWidth(w);
        el.setHeight(h);
        el.setAutoWidth(true);
        el.setFontSizePt(fontSize);
        el.setTextColor(color);
        el.setBold(bold);
        el.setAlignment(align);
        return el;
    }
}
