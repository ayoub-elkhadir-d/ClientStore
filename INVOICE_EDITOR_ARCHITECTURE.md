# CapCut-Inspired Invoice Design Editor — Architecture

## 1. Existing Project Architecture (Inspected)
- **Language & UI Stack:** Java 11, XML layouts (Material 3 DayNight), `BaseActivity` (RTL `ar` locale, `ThemeManager`, `AuthGateActivity`, `MandatoryUpdateActivity`). No Kotlin, Compose, Hilt, or Room.
- **Database:** Direct `SQLiteOpenHelper` (`DatabaseHelper`, currently `DATABASE_VERSION = 9`) with focused DAOs (`SalesInvoiceDao`, `TaxInvoiceDao`, `TemplateDao`, `SupplierDao`, `DashboardDao`, `AnalyticsDao`).
- **Invoices & Templates:**
  - `invoices`: Photo-based purchase receipts (`AddInvoiceActivity`, `InvoiceViewerActivity`).
  - `sales_invoices` + `sales_invoice_items`: Ordinary `Bon de livraison` / `Bon de commande` (`CreateSalesInvoiceActivity`, `SalesInvoiceDetailsActivity`, `InvoicePreviewActivity`, `InvoicePdfGenerator`).
  - `tax_invoices` + `tax_invoice_items` + `tax_customers`: `Facture avec TVA` (`CreateTaxInvoiceActivity`, `TaxInvoiceCalculator`, `TaxInvoiceDocumentGenerator`).
  - `invoice_templates` (`TemplateDao`, `InvoiceTemplate`, `InvoiceDesignerActivity`, `SavedTemplatesActivity`): Already stores `blocksJson`, `paperSize`, `themePreset`, `showLogo`, `showStamp`, `stampImagePath`, etc.
- **Store & Paper Config:**
  - `StoreProfileManager` (`SharedPreferences` `"mystore_profile"`): Store name, logo path, phone, fax, email, address, ICE, RC, IF, TP, CNSS, Capital, Bank, Agence, RIB, plus separate `INV-XXXX` and `FA-YYYY-XXXX` numbering.
  - `PaperConfig` + `PaperConfigBottomSheet`: A4, A5, A6, Thermal 80mm/58mm, and Custom dimensions with margins and orientation.
  - `LocalBackupManager.getStoreAssetsDirectory(context)`: Persistent local image storage.
  - `res/font/`: Currently empty; system `Typeface` is used with `StaticLayout` + `TextDirectionHeuristics.FIRSTSTRONG_RTL`.

## 2. Identified Technical Risks in Existing Rendering
- **Screen vs Document Coordinates:** Previously some blocks used fixed vertical offsets (`y += 74f * scale`), which caused overlap on narrow papers until `TaxInvoiceDocumentGenerator` switched to `StaticLayout` measurements.
- **Unification:** The CapCut-style editor must use a **single unified Canvas/PDF rendering engine** (`InvoiceCanvasRenderer`) for both interactive editing, live preview, PNG export, `PdfDocument` export, and `PrintManager` so WYSIWYG output matches export 1:1.
- **Dynamic Data Separation:** Design templates (`InvoiceDocument` JSON) must store **field keys** (e.g., `{{store.name}}`, `{{customer.ice}}`, `{{invoice.total_ttc}}`, `{{table.items}}`) rather than hardcoded invoice numbers or customer amounts, binding real `TaxInvoice` / `SalesInvoice` + `TaxInvoiceStoreProfile` data at render time.
- **Arabic Shaping & Fonts:** All text rendering must use `StaticLayout` + `TextDirectionHeuristics.FIRSTSTRONG_RTL` and bundled/resolved `Typeface` assets so Arabic ligatures and French accents render identically in Canvas preview and Android `PdfDocument`.

## 3. Proposed Editor Architecture
- **Document Coordinate System:** Normalized / point-based document space (`0..pageWidthPt`, `0..pageHeightPt` derived from `PaperConfig`, e.g., A4 = `595 × 842 pt`). Zoom and pan in `InvoiceEditorCanvasView` are pure viewport transforms (`Matrix` / scale + translation) and never mutate element document coordinates.
- **Core Layers:**
  1. **Model Layer (`models/editor/`):** `InvoiceDocument`, `InvoicePage`, `InvoiceElement` (abstract/base), `TextElement`, `ImageElement`, `ShapeElement`, `TableElement`, `DynamicInvoiceElement`.
  2. **Rendering Layer (`utils/editor/`):** `InvoiceCanvasRenderer` (renders any `InvoicePage` onto any `Canvas` — interactive editor view, `Bitmap` preview, `PdfDocument` page, or `PrintDocumentAdapter` page) + `DynamicFieldResolver` (resolves `DynamicInvoiceElement` keys against `TaxInvoice` & `TaxInvoiceStoreProfile`).
  3. **Interaction Layer (`views/editor/` & `controllers/editor/`):**
     - `InvoiceEditorCanvasView`: Custom `View` hosting zoom/pan, element rendering, selection handles (move, 8-point resize, rotation handle), and snap/alignment guides.
     - `GestureController`: Handles drag, pinch-zoom, resize, rotation, and tap hit-testing in document coordinates.
     - `SelectionController`: Tracks active `elementId`, notifies property toolbar & layer panel, respects `locked` and `visible` flags, and exposes `moveElementBy(...)` for precision directional nudging in document coordinates with boundary clamping.
     - `Precision D-Pad Controller`: Floating `card_editor_dpad` in `activity_invoice_design_editor.xml` (with `layoutDirection="ltr"`, 4 arrow buttons, and a central pixel-step input defaulting to `15` px) shown only when a single unlocked, visible element is selected in edit mode, routing through `EditorSelectionController.moveElementBy(...)` and `EditorUndoRedoManager`.
     - `PropertiesController`: Applies text, font size, color, bold/italic/underline, alignment, opacity, shape fill/stroke, and table column edits.
     - `LayersManager`: Reorders `zIndex`, toggles visibility/lock, duplicates/deletes elements.
     - `UndoRedoManager`: Command/snapshot stack (`Deque<String>` JSON snapshots or command objects) for instant undo/redo.
  4. **Persistence & Export Layer:**
     - `TemplateRepository` (extending/reusing `TemplateDao` + `TABLE_INVOICE_TEMPLATES` `blocksJson` / `editor_schema_version`).
     - `InvoiceEditorExporter`: Reuses `InvoiceCanvasRenderer` for multi-page `PdfDocument`, high-res PNG, `PrintManager`, and `FileProvider` sharing.
