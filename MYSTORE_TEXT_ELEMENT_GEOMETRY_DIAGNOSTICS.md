# MyStore Text Element Geometry Diagnostics

Refer to [MYSTORE_TEXT_ELEMENT_BOUNDING_BOX_FIX.md](file:///C:/Users/safiy/Client/MYSTORE_TEXT_ELEMENT_BOUNDING_BOX_FIX.md) for the complete root-cause analysis, geometry calculations, and verification summary.

## Key Geometry Summary
- `TextElement` tracks `x`, `y`, `width`, `height`, `measuredTextWidth`, `measuredTextHeight`, and `autoWidth`.
- `FactureDefaultTemplateFactory` enables `autoWidth = true` on movable text/dynamic elements (`store.*`, `customer.*`, `invoice.*`, `totals.*`, `FACTURE`, `CLIENT`) while preserving `autoWidth = false` on full-width `footer.legal`.
- `InvoiceDesignEditorActivity.bindDocument()` invokes `TextElementBoundsHelper.recalculateDocumentTextBounds()` on load so selection rectangles and touch hit-test bounds match actual rendered text.
- `EditorGestureController` supports direct tap-and-drag on any unlocked element and switches `TextElement` to `autoWidth = false` when manually resized.
