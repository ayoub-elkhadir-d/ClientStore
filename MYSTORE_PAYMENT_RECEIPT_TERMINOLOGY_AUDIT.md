# MyStore – Payment Receipt Terminology Audit

## Incorrect Labels Found
1. `values-ar/strings.xml`:
   - `create_sales_invoice_title`: `"إنشاء فاتورة جديدة"`
   - `pos_preview_card_title`: `"ملخص سند التسليم"`
   - `pos_save_invoice`: `"حفظ سند التسليم"`
   - `pos_invoice_saved_success`: `"تم حفظ سند التسليم وتحديث المخزون بنجاح"`
   - `sales_invoice_details_title`: `"تفاصيل سند التسليم"`
   - `bon_doc_title` / `bon_doc_subtitle`: `"سند التسليم"` (both rendered on Payment Receipts, causing duplicate titles)
   - `bon_doc_number_format`: `"رقم السند : %1$s"`
   - `bon_doc_continued_format`: `"تابع السند: %1$s"`
2. `SalesInvoiceDetailsActivity.java`: hardcoded `"تفاصيل الفاتورة • " + invoice.getInvoiceNumber()`.
3. `SalesInvoiceAdapter.java`: used `R.string.tab_bon_commande` instead of `R.string.receipt_doc_title` for Payment Receipt cards.

## Replacements & Preserved Unrelated Terminology
- Added dedicated Payment Receipt resources (`receipt_doc_title`, `receipt_doc_number_format`, `receipt_doc_continued_format`, `receipt_details_title`, `receipt_preview_title`) in `values-ar`, `values-fr`, and `values`.
- Arabic Payment Receipt labels now use **إيصال الدفع**, **رقم الإيصال**, **تفاصيل الإيصال**, **إنشاء إيصال جديد**, **معاينة الإيصال**.
- French uses **Reçu de paiement**, **N° du reçu**, **Détails du reçu**, **Créer un reçu**, **Aperçu du reçu**.
- English uses **Payment Receipt**, **Receipt No**, **Receipt Details**, **Create Payment Receipt**, **Payment Receipt Preview**.
- Preserved `bon_doc_*` / `bon_de_commande_title` / `dl_*` for **Bon de Livraison** (`DOC_TYPE_DELIVERY_NOTE`) and all **Tax Invoice** labels.
