# CapCut-Inspired Invoice Design Editor — Implementation Plan

## Execution Order & Dependencies
All stages follow `AGENTS.md`: Java 11 only, XML layouts only, `BaseActivity`, unit tests + `:app:assembleDebug` after each stage, and **no launching/running the app until explicitly authorized**.

1. **Stage 1 — Editor Data Model & Serialization (`Prompt 2` start):**
   - Create `InvoiceDocument`, `InvoicePage`, `InvoiceElement`, `TextElement`, `ImageElement`, `ShapeElement`, `TableElement`, `DynamicInvoiceElement`, and JSON serializer/deserializer.
   - Unit-test JSON round-trip serialization.
2. **Stage 2 — Unified Canvas Renderer & Default FACTURE Template (`Prompt 2` finish):**
   - Create `DynamicFieldResolver`, `InvoiceCanvasRenderer`, and `FactureDefaultTemplateFactory` (reproducing the approved FACTURE design).
   - Create `InvoiceEditorCanvasView` (zoom/pan + element rendering).
3. **Stage 3 — Gesture & Selection Controllers (`Prompt 3`):**
   - Implement `EditorSelectionController` and `EditorGestureController` (tap select, drag move, 8-handle resize, rotation handle, snap-to-center/edge guides, locked-element protection).
4. **Stage 4 — CapCut-Style Properties & Add-Element Toolbars (`Prompt 4`):**
   - Build `InvoiceDesignEditorActivity` + `activity_invoice_design_editor.xml` with contextual bottom toolbars (`Text`, `Image`, `Shape`, `Dynamic Field`, `Table`), `EditorTextEditDialog`, color/size/style/opacity controls.
5. **Stage 5 — Layers Panel & Undo/Redo (`Prompt 5`):**
   - Implement `EditorUndoRedoManager` (JSON snapshot stack) and `EditorLayersBottomSheet` (z-order up/down, hide/show, lock/unlock, duplicate, delete).
6. **Stage 6 — Template Repository & Database Integration (`Prompt 6`):**
   - Bump `DatabaseHelper` to `v10` (`editor_version`, `template_json_snapshot` on `tax_invoices`), extend `TemplateDao`, integrate with `SavedTemplatesActivity` & `CreateTaxInvoiceActivity` (`"تصميم الفاتورة"` selector).
7. **Stage 7 — Unified Export & Paper-Size Verification (`Prompt 7`):**
   - Wire `InvoiceEditorExporter` (PDF, PNG, `PrintManager`, Share) and unit tests for multi-page overflow, RTL/LTR text, and template persistence.
