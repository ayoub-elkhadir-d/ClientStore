# CapCut-Inspired Invoice Design Editor — Final Static Audit

> **Status:** Static implementation & code review complete. **Application has NOT been launched/run** (awaiting explicit user authorization for real-device testing).

## 1. Implemented Features
- **Document & Element System (`models/editor/`):**
  - `InvoiceDocument`, `InvoicePage`, `InvoiceElement`, `TextElement`, `DynamicInvoiceElement`, `ImageElement`, `ShapeElement`, `LineElement`, `TableElement`.
  - Document-relative coordinates in PDF points (`pt`), independent of phone screen resolution.
  - Multi-page support (`addPage`, `removePage`, `duplicatePage`, `movePage`).
- **Unified Rendering & Default Approved FACTURE (`utils/editor/`):**
  - `InvoiceCanvasRenderer`: Single shared renderer for `InvoiceEditorCanvasView`, PNG/JPEG export, `PdfDocument` vector/text export, and `PrintManager`.
  - `DynamicFieldResolver`: Resolves Store, Customer, Invoice, Financial Summary, and Legal Footer bindings; hides empty/disabled fields without leaving orphan labels.
  - `FactureDefaultTemplateFactory`: Reproduces the approved `FACTURE` layout as separate editable elements (no stamp, no thank-you footer).
  - `EditorViewportTransform`: Zoom (`0.25x..4.0x`) & pan math.
- **Direct Manipulation & Interaction (`controllers/editor/`, `views/editor/`):**
  - `InvoiceEditorCanvasView`, `EditorGestureController`, `EditorSelectionController`, `EditorSnapHelper`.
  - Tap select/deselect, rotation-aware hit-testing, drag-move with zoom-aware snapping guides, 8-handle resize (aspect-ratio preserved for `ImageElement` corners), rotation knob (`45°` snap), double-tap text edit, long-press context menu, lock guard, and out-of-bounds warning outline.
- **Design Tools & Properties (`dialogs/editor/`):**
  - `EditorTextEditDialog`, `EditorTextPropertiesSheet` (font family, size, B/I/U/S, alignment, `AUTO`/`RTL`/`LTR` direction, line spacing, opacity, text/background color), `EditorImagePropertiesSheet` (persistent storage via `LocalBackupManager.getStoreAssetsDirectory`, replace, `FIT_CENTER`/`CENTER_CROP`, corner radius, opacity), `EditorShapePropertiesSheet`, `EditorTablePropertiesSheet`, `EditorDynamicFieldPickerSheet`, `EditorColorPickerDialog` (presets, hex, alpha, recent colors).
- **Layers, Critical Protection & Undo/Redo:**
  - `EditorLayersBottomSheet` (z-order up/down, rename, duplicate, lock, visibility, delete).
  - `isCriticalFinancialElement` protects `TableElement`, `invoice.number`, `totals.ht`, `totals.tva_summary`, `totals.ttc`.
  - `EditorElementPropertiesSheet` (numeric `X`, `Y`, `Width`, `Height`, `Rotation`, `Opacity` + 6 page-alignment buttons).
  - `EditorUndoRedoManager` (40-state JSON snapshot stack, no bitmaps).
- **Templates, Database v10 & Export:**
  - `DatabaseHelper` v10 (`tax_invoices.template_json_snapshot`, `invoice_templates.editor_version`).
  - `TemplateDao` + `EditorTemplatesBottomSheet` (Save, Save As, Rename, Duplicate, Delete, Restore Default, Select).
  - `InvoiceEditorExporter` (vector `PdfDocument`, `PNG`/`JPEG`, `PrintManager`, `FileProvider` share).

## 2. Static Review Findings & Fixes Applied
- **Fixed `res/xml/file_paths.xml`:** Added missing `<cache-path name="tax_invoices" path="tax_invoices/" />` and `<cache-path name="editor_exports" path="editor_exports/" />` entries so `FileProvider.getUriForFile(...)` works for both Tax Invoice and Editor exports without throwing `IllegalArgumentException`.
- **Navigation Entry Point Note:** `InvoiceDesignEditorActivity` is registered in `AndroidManifest.xml`, and `MainActivity` / `CreateTaxInvoiceActivity` currently open the standard Tax Invoice creation & layout customization sheets; a dedicated drawer or button shortcut to launch `InvoiceDesignEditorActivity` directly can be wired during integration testing if desired.

## 3. Known Technical Limitations (Verified Statically)
- **Bundled Custom Fonts (`res/font/`):** `app/src/main/res/font/` is empty; `InvoiceCanvasRenderer` uses Android's built-in `Typeface` families (`DEFAULT`, `SANS_SERIF`, `SERIF`, `MONOSPACE`) with `StaticLayout` + `FIRSTSTRONG_RTL`.
- **Multi-Page Table Overflow in Free-Form Editor:** In `InvoiceCanvasRenderer.drawTable(...)`, `TableElement` grows dynamically on its assigned page; automatic multi-page table splitting is implemented in `TaxInvoiceDocumentGenerator`, whereas in the free-form editor users manage additional pages explicitly.
- **Single Selection Only:** Alignment tools align the selected element to the page; multi-element selection and group distribution are not implemented.

## 4. Items Requiring Real-Device Testing (After Explicit Authorization)
1. Pinch-zoom, pan, drag-move, 8-handle resize, and rotation touch feel on physical screen sizes.
2. Live Arabic/French mixed-text shaping and overflow warning rendering on Canvas & in exported `PdfDocument`.
3. `PrintManager` physical/PDF printer output across A4, A5, A6, Thermal 80mm, Thermal 58mm, and Custom dimensions.
4. `FileProvider` Share sheet intents for PDF, PNG, and JPEG.
5. `DatabaseHelper` v9 → v10 upgrade on an existing installation with historical `tax_invoices` and `invoice_templates`.
