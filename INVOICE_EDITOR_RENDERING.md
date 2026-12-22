# CapCut-Inspired Invoice Design Editor — Rendering & Export Strategy

## 1. Single Unified Rendering Engine (`InvoiceCanvasRenderer`)
- One deterministic Java renderer draws an `InvoicePage` onto any `android.graphics.Canvas`:
  - **Editor Workspace (`InvoiceEditorCanvasView`)**: Applies zoom/pan `Matrix` to `Canvas`, draws white paper + drop shadow, calls `InvoiceCanvasRenderer.drawPage(...)`, then draws selection box, snap guides, and handles on top.
  - **Preview (`Bitmap`)**: Creates `Bitmap` at `pageWidthPt * scale` × `pageHeightPt * scale` (`2.2f` for A4/A5/A6, `3.0f` for thermal), draws onto `Canvas`.
  - **PDF (`PdfDocument`)**: Creates `PdfDocument.PageInfo(pageWidthPt, pageHeightPt, pageNum)` and calls `InvoiceCanvasRenderer.drawPage(...)` directly on `page.getCanvas()`.
  - **Print (`PrintManager`)**: `PrintDocumentAdapter` writes `PdfDocument` pages using the exact same `InvoiceCanvasRenderer.drawPage(...)` call.

## 2. Arabic RTL, French LTR & Mixed-Text Shaping
- All text elements (`TextElement`, `DynamicInvoiceElement`, `TableElement` cells) are rendered via `StaticLayout.Builder`:
  - `TextDirectionHeuristics.FIRSTSTRONG_RTL` determines RTL/LTR per paragraph automatically.
  - `setIncludePad(true)` accounts for Arabic ascenders/descenders and French accents.
  - `Paint.setAlpha((int) (opacity * 255))` and `Typeface` (`NORMAL`, `BOLD`, `ITALIC`, `BOLD_ITALIC`) + `Paint.UNDERLINE_TEXT_FLAG` are applied to `TextPaint`.
  - Element rotation is applied around the element center: `canvas.save(); canvas.rotate(rotation, cx, cy); ... canvas.restore();`.

## 3. Paper Scaling & Multi-Page Overflow
- Element coordinates are stored in **document points** relative to the template's base paper size (e.g., A4 `595 × 842 pt`).
- When rendering onto a different `PaperConfig` (A5, A6, Thermal 80mm/58mm, Custom):
  - Compute proportional width scale `sx = targetContentW / baseContentW`, while clamping rendered text sizes to a minimum readable threshold (`>= 7.5pt` standard, `>= 6.5pt` thermal 58mm) so characters never collapse or overlap.
  - `TableElement` adapts its height to the actual number of `TaxInvoiceItem` rows (no artificial empty rows) and triggers multi-page slicing in export/preview when rows exceed `pageHeightPt - marginPt`, repeating table headers on continuation pages.
- **Persistent Images:** `ImageElement` paths are copied into `LocalBackupManager.getStoreAssetsDirectory(context)` so images survive gallery/cache cleanup and work offline in PDF/Print.
