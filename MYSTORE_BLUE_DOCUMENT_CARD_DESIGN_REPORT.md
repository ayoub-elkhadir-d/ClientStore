# MyStore – Premium Blue Document Card Design Report

## 1. Unified Blue-Only Visual Identity
Both document cards share a strict blue-only accent palette (zero orange, green, purple, or red accents):
- Deep Navy: `#0F2D6B`, `#1E3A8A`
- Royal Blue: `#1D4ED8`, `#2563EB`
- Light / Pale Blue: `#93C5FD`, `#DBEAFE`, `#EFF6FF`
- White surfaces (`#FFFFFF`) with neutral grey (`#64748B`, `#CBD5E1`) for secondary labels and dotted dividers.
- Shared status pills (`bg_doc_blue_pill_solid.xml`, `bg_doc_blue_pill_soft.xml`, `bg_doc_blue_pill_outline.xml`) distinguish Paid / Partial / Unpaid states within the blue palette.

## 2. Bon de commande (`item_sales_invoice.xml` + `SalesInvoiceAdapter.java`)
- **Identity:** Purchase-order ticket card with pale-blue top identity strip (`#EFF6FF`), circular royal-blue shopping cart badge (`@drawable/ic_shopping_cart`), `BON DE COMMANDE` title, order number, and subtle package watermark (`@drawable/ic_inventory_2`).
- **Hierarchy:** Customer name, blue status pill, 2-column split (`المنتجات` item count | `إجمالي الطلب` order total), exact date/time, outlined royal-blue View button (`btn_si_view`), and overflow menu (`btn_si_more`).
- **Preserved:** 2-column grid, full-width date headers, Print / Share Image / Share PDF menu actions, and `SalesInvoice` database workflow.

## 3. Tax Invoice (`item_tax_invoice.xml` + `TaxInvoiceAdapter.java`)
- **Identity:** Miniature official financial document with vertical royal-to-navy blue bookmark ribbon (`bg_facture_ribbon.xml`) containing `@drawable/ic_doc_tax_percent`, `FACTURE` title, invoice number, semi-transparent `FACTURE` stamp watermark (`ic_facture_stamp_watermark.xml`), and delicate dotted invoice divider (`bg_doc_dotted_divider.xml`).
- **Hierarchy:** Customer name, dynamic effective TVA rate pill (computed from actual `totalTva / taxableBase`, hidden when `0`), `HT` and `TVA` summary, prominent `Total TTC` in deep navy (`#0F2D6B`), issue date, payment method, solid royal-blue gradient View button (`btn_tax_inv_view`), and overflow menu (`btn_tax_inv_more`).
- **Preserved:** 2-column grid, full-width date headers (`TaxInvoicesFragment`), Print / PDF / Image / Share actions, and `TaxInvoice` database workflow.

## 4. Verification
- Verified with `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks` (static verification only; no app/emulator launched).
