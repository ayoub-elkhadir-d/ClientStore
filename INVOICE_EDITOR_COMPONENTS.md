# CapCut-Inspired Invoice Design Editor — Components

## 1. Existing Classes to Reuse
- `BaseActivity`: All new editor/template activities extend `BaseActivity`.
- `WavyHeaderBackgroundView`: Consistent MyStore blue wave top bar.
- `StoreProfileManager` & `TaxInvoiceStoreProfile`: Source of store logo, name, legal IDs, banking, and contact info.
- `TaxInvoice`, `TaxInvoiceItem`, `TaxInvoiceCalculator`, `TaxInvoiceDao`: Real tax invoice data & `BigDecimal` calculations.
- `PaperConfig` & `PaperConfigBottomSheet`: Paper size, orientation, and margin configuration.
- `LocalBackupManager.getStoreAssetsDirectory(context)`: Persistent storage for user-added images/logos.
- `TemplateDao` & `InvoiceTemplate`: Existing SQLite template table (`invoice_templates`).

## 2. New Components to Create

### A. Editor Activity & XML Shell
- `InvoiceDesignEditorActivity` (`BaseActivity`) + `activity_invoice_design_editor.xml`
  - Top Bar: Back, Template Name, Undo/Redo buttons, Preview toggle, Save Template button.
  - Center: `InvoiceEditorCanvasView` (zoomable/pannable document workspace) + page switcher pills (`1/1`, `+ صفحة`).
  - Bottom CapCut-style Contextual Toolbar:
    - Default mode (no selection): `إضافة نص`, `إضافة صورة`, `إضافة شكل`, `حقل ديناميكي`, `الطبقات`, `إعدادات الورق`.
    - Text/Dynamic selected: `تعديل النص`, `حجم الخط`, `اللون`, `تنسيق (B/I/U)`, `المحاذاة`, `الشفافية`, `تدوير`, `حذف`.
    - Image/Shape selected: `تغيير الصورة / اللون`, `الحدود`, `الشفافية`, `تدوير`, `حذف`.
    - Table selected: `إظهار/إخفاء الأعمدة`, `لون الرأس`, `حجم الخط`, `الحدود`.

### B. Custom Canvas & Gesture Views
- `views/editor/InvoiceEditorCanvasView.java`: Draws paper shadow, `InvoicePage` via `InvoiceCanvasRenderer`, grid/snap guides, and selection bounding box (8 resize handles + rotation knob).
- `controllers/editor/EditorGestureController.java`: Translates screen touch events `(sx, sy)` through inverse viewport matrix to document coordinates `(dx, dy)` for hit-testing, dragging, resizing, and rotating.
- `controllers/editor/EditorSelectionController.java`: Manages selected element state and notifies `InvoiceDesignEditorActivity`.
- `controllers/editor/EditorUndoRedoManager.java`: Maintains undo/redo stacks (e.g., max 40 states) using lightweight `InvoiceDocument` JSON snapshots.

### C. Bottom Sheets & Panels
- `dialogs/editor/EditorLayersBottomSheet.java` (`bottom_sheet_editor_layers.xml`): Drag/up-down z-order reordering, visibility eye toggle, lock toggle, duplicate, delete.
- `dialogs/editor/EditorDynamicFieldPickerSheet.java`: Categorized picker for Store, Invoice, Customer, and Totals dynamic fields.
- `dialogs/editor/EditorPropertiesSheet.java` (or inline bottom bar panels): Color palette picker, font size slider, B/I/U & alignment toggles, shape fill/stroke controls.
- `dialogs/editor/EditorTextEditDialog.java`: Clean RTL/LTR text editor dialog for `TextElement`.

### D. Template Factory & Export
- `utils/editor/FactureDefaultTemplateFactory.java`: Builds the exact approved **FACTURE** design as an `InvoiceDocument` (preserving the approved FACTURE header, client/date/payment box, table, totals, and footer — no stamp, no thank-you footer) so users start from the approved design rather than a blank page.
- `utils/editor/InvoiceCanvasRenderer.java`: Shared renderer for `InvoiceEditorCanvasView`, PNG `Bitmap`, `PdfDocument`, and `PrintManager`.
