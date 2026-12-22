# MyStore — Invoice Language, RTL/LTR, Product Cell Alignment & Store Header Fix Report

## 1. Root Cause Analysis
1. **Hardcoded Arabic & RTL in `InvoicePdfGenerator.java` (Bon de commande / Sales Invoice):**
   - `InvoicePdfGenerator` did not read `LocaleManager.isRtl(context)` or use `R.string.*` resources. All labels (`فاتورة الشراء`, `رقم الفاتورة`, `التاريخ`, `الوقت`, `الهاتف`, `المكان`, `معلومات العميل`, `المنتج`, `الكمية`, `سعر الوحدة`, `الإجمالي`, `المجموع الفرعي`, `الخصم`, `المجموع الكلي`, `د.م`) were hardcoded in Arabic, table columns were fixed in RTL order, and `buildStaticLayout` used `TextDirectionHeuristics.FIRSTSTRONG_RTL`.
2. **Product Name Alignment in Both Renderers:**
   - `TaxInvoiceDocumentGenerator.java` aligned the product description with `Layout.Alignment.ALIGN_NORMAL` and a fixed top offset (`y + 4f * m.docScale`).
   - `InvoicePdfGenerator.java` aligned the product name with `Layout.Alignment.ALIGN_OPPOSITE` instead of centering it.
3. **Crowded / Fixed-Y Store Header:**
   - `InvoicePdfGenerator.java` used fixed Y offsets (`+24f`, `+41f`, `+55f`) and `TextUtils.ellipsize` for store name and address, causing crowding/truncation on longer names or addresses.
   - `TaxInvoiceDocumentGenerator.java` stacked the store info above the document title and omitted the store email from the header.

## 2. Files Modified
- `app/src/main/res/values/strings.xml` (added `bon_doc_*` and `bon_print_*` English strings)
- `app/src/main/res/values-ar/strings.xml` (added `bon_doc_*` and `bon_print_*` Arabic strings)
- `app/src/main/res/values-fr/strings.xml` (added `bon_doc_*` and `bon_print_*` French strings)
- `app/src/main/java/com/client/mystore/utils/TaxInvoiceDocumentGenerator.java`
- `app/src/main/java/com/client/mystore/utils/InvoicePdfGenerator.java`

## 3. Product Cell Alignment Changes
- **`TaxInvoiceDocumentGenerator.java`**:
  - Product description header (`tax_doc_col_desc`) and every product row (`item.getDesignation()`) now use `Layout.Alignment.ALIGN_CENTER`.
  - `measureRowHeight` uses `Math.max(20f * m.docScale, sl.getHeight() + 10f * m.docScale)`.
  - All row cells (`descSl`, `qtySl`, `unitSl`, `vatSl`, `totalSl`) are vertically centered inside `rowH` via `y + Math.max(2f * m.docScale, (rowH - sl.getHeight()) / 2f)`.
- **`InvoicePdfGenerator.java`**:
  - Product name (`item.getProductNameSnapshot()`) now uses `Layout.Alignment.ALIGN_CENTER` and is vertically centered via `curY + Math.max(2f * s, (rh - nameLayout.getHeight()) / 2f)`.
  - Thermal receipt item names also use `Layout.Alignment.ALIGN_CENTER`.

## 4. Store Information Header Redesign
- **`TaxInvoiceDocumentGenerator.java` (`drawOrMeasureHeader`)**:
  - Replaced stacked header with a balanced two-section header (`twoColumn = m.contentW >= 260f`):
    - **Store Information Area** (`56%` width): Logo, Store name, Phone (if enabled/present), Address (if enabled/present), Email (if enabled/present), ICE (if enabled/present), all measured via `StaticLayout` so long values wrap cleanly without overlapping.
    - **Document Information Area** (`40%` width): Document title, Invoice number, Invoice date, Optional due date, Payment status label.
  - Separated from the Customer & Metadata box by a clean horizontal divider line.
- **`InvoicePdfGenerator.java` (Classic & Blue Identity templates)**:
  - Replaced fixed-Y `drawText` store header calls with `StaticLayout`-measured **Store Information Area** (Logo, Store name, Phone, Address, Email) and **Document Information Area** (Title + Subtitle), computing `rule1Y` / `infoBarY` dynamically from the measured heights so long store names or addresses never overlap.

## 5. RTL / LTR & Multi-Language Implementation
- Both `TaxInvoiceDocumentGenerator` and `InvoicePdfGenerator` read `LocaleManager.isRtl(context)` (`ar` -> RTL, `en`/`fr` -> LTR) and resolve all application-controlled labels from `context.getString(R.string.*)`.
- Both set explicit `TextDirectionHeuristics.RTL` or `TextDirectionHeuristics.LTR` in `StaticLayout.Builder` and wrap mixed-direction strings (phone, numbers, dates, currency) with `BidiFormatter.getInstance(rtl).unicodeWrap(...)`.
- Both mirror two-section headers, customer column order, product table column order (`Product | Qty | Unit Price | Total` in LTR vs `Total | Unit Price | Qty | Product` in RTL), and financial totals alignment according to `rtl`.

## 6. Preview / PDF / Image / Print Consistency
- `TaxInvoiceDocumentGenerator` renders Preview bitmaps, PDF export, PNG export, and Print through the single shared `drawPage(...)` pipeline.
- `InvoicePdfGenerator` renders Preview bitmaps (`renderPdfPagesToBitmaps`), PDF export, Image export (`renderPdfToImageFile`), and Print (`DynamicInvoicePrintAdapter`) from the single shared `generateBonDeCommandePdf(...)` pipeline.

## 7. Static Verification Results (`studio_analyze_file`)
- `TaxInvoiceDocumentGenerator.java`: **0 errors** (pre-existing style warnings only).
- `InvoicePdfGenerator.java`: **0 errors** (all newly introduced errors resolved; pre-existing warnings only).
- `values/strings.xml`, `values-ar/strings.xml`, `values-fr/strings.xml`: **0 errors** after all 3 files were updated.
- Note: Per user constraint, no application run, emulator launch, Run/Debug, or Gradle build was executed.
