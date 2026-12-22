# MyStore — Tax Invoice Document Redesign & RTL/LTR Engine

## Overview
Updated `app/src/main/java/com/client/mystore/utils/TaxInvoiceDocumentGenerator.java` so that Preview, PDF export, PNG Image export, Print, and Share all use a unified commercial invoice layout engine that dynamically adapts to the active locale (`ar`, `fr`, `en`) and layout direction (RTL/LTR).

## Key Structural & Rendering Changes
1. **Dynamic RTL/LTR Detection (`DocMetrics`)**
   - Added `rtl` (`TextUtils.getLayoutDirectionFromLocale(locale) == View.LAYOUT_DIRECTION_RTL`), `locale`, and `showVat` to `DocMetrics`.
   - `buildLayout(...)` now explicitly sets `TextDirectionHeuristics.RTL` or `TextDirectionHeuristics.LTR` based on `m.rtl` instead of relying on `FIRSTSTRONG_RTL`.
   - Added `wrapBidi(String, boolean rtl)` using `BidiFormatter.getInstance(rtl).unicodeWrap(...)` for mixed Arabic/French/numeric fields (ICE, Tel, Ref, Dates, Footer metadata).

2. **Header & Store Block (`drawOrMeasureHeader`)**
   - Supports dynamic RTL/LTR placement for the store logo, store details, invoice title, invoice number, and localized payment status badge (`resolvePaymentStatusLabel`).

3. **Separated Customer & Meta Box (`drawOrMeasureClientBox`)**
   - Omits empty customer fields automatically and falls back to `@string/tax_doc_cash_customer`.
   - Mirrors 2-column grid coordinates (`col1X` / `col2X`) in RTL mode while keeping single-column stacking for thermal presets.

4. **Adaptive Products Table (`computeMetrics`, `measureTableHeaderHeight`, `drawPage`)**
   - Dynamically hides the VAT (`TVA`) column when `m.showVat` is false (no line-level VAT and `totalTva <= 0.001`), redistributing column width to Designation.
   - Reverses column horizontal order (`xDesc`, `xQty`, `xUnit`, `xTva`, `xTotal`) in RTL mode so Description starts on the right and Totals appear on the left.

5. **Financial Summary & Footer (`drawOrMeasureTotals`, `drawOrMeasureFooter`)**
   - Aligns the summary box to the left margin in RTL mode and right margin in LTR mode, with mirrored label/value columns.
   - Preserves all existing financial calculations (`Total HT`, `Remise`, `Base imposable`, `TVA`, `Total TTC`, `Montant payé`, `Reste à payer`) and optional business footer lines.
