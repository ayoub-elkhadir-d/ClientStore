# MyStore Invoice Editor – Text Element Geometry Diagnostics

## 1. Root Cause Analysis
1. **Default Template Oversized Widths (`FactureDefaultTemplateFactory.java`):**
   - `store.name`, `store.address`, and `store.ice` were created with `width = cw - 74f` (`~465pt` on A4 `595pt` page with `28pt` margins).
   - `invoice.number` used `200pt`; `customer.*`, `invoice.date`, and `invoice.payment_method` used `colW` (`~257pt`); `totals.*` used `230pt`.
   - None of them had `autoWidth = true`, and `bindDocument()` in `InvoiceDesignEditorActivity` never recalculated bounds on load.
2. **Alignment Anchor Drift Risk:**
   - For `ALIGN_RIGHT` elements (e.g. `store.name`, `totals.ttc`) or `ALIGN_CENTER` elements, shrinking `width` without shifting `x` would move the text away from its right/center edge.
3. **Direct Drag Hit-Testing (`EditorGestureController.java`):**
   - `ACTION_DOWN` previously only entered `DRAG_ELEMENT` if the *already selected* element was hit, causing direct drags on unselected elements to pan the canvas instead of selecting and dragging the element.

## 2. Geometry & Coordinate System
All coordinates are in **document points (pt)** (A4: `595.28pt × 841.89pt`, `margin = 28.35pt`, `cw = 538.58pt`):
- **Text Paint & Layout:** `TextElementBoundsHelper.createTextPaint()` matches `InvoiceCanvasRenderer.drawTextBox()` (`fontSizePt`, `fontFamily`, `bold`, `italic`, `letterSpacing`, `underline`, `strikethrough`).
- **Actual Text Bounds:**
  - `measuredTextWidth = max(tp.measureText(line))` across `\n`-split lines.
  - `measuredTextHeight = StaticLayout.getHeight()`.
- **Element Bounds (`autoWidth == true`):**
  - `width = min(cw, max(24pt, measuredTextWidth + 2 * paddingPt + 4pt))`
  - `height = max(14pt, measuredTextHeight + 2 * paddingPt)`
  - Anchoring when shrinking from `oldW` to `targetW`:
    - `ALIGN_RIGHT`: `x' = x + (oldW - targetW)`
    - `ALIGN_CENTER`: `x' = x + (oldW - targetW) / 2`
    - `ALIGN_LEFT` / `ALIGN_START`: `x' = x`
- **Selection Overlay (`InvoiceEditorCanvasView.drawSelectionOverlay()`):**
  - Draws strictly `[x, y, x + width, y + height]` (never `pageW` or parent container bounds), with 8 resize handles on the exact corners/midpoints.
- **Touch Hit-Test (`EditorGestureController.hitTestElementBox()`):**
  - Tests `[x - 4pt, y - 4pt, x + width + 4pt, y + height + 4pt]` in element-local rotated coordinates.

### Diagnostic Example: Short Text `"Fresh water"` at `12pt` (`paddingPt = 2pt`, A4 `cw = 538.58pt`)
| Metric | Before Fix | After Fix |
|---|---|---|
| `pageWidth` (Parent) | `595.28 pt` | `595.28 pt` |
| `measuredTextWidth` | *(not tracked)* | `~62.0 pt` |
| `element.width` | `180.0 pt` (or `465.0 pt` in template) | `~70.0 pt` (`62 + 4 + 4`) |
| `selectionRect` width | `180.0 pt` – `465.0 pt` | `~70.0 pt` |
| `hitTestBox` width | `188.0 pt` – `473.0 pt` | `~78.0 pt` (`70 + 8` tolerance) |

## 3. Manual Resize vs. Automatic Sizing
- Newly created `TextElement`s, `DynamicInvoiceElement`s, and movable template labels (`store.*`, `customer.*`, `invoice.*`, `totals.*`, `FACTURE`, `CLIENT`) use `autoWidth = true`.
- Full-width structured components (`footer.legal` centered across `cw`, `TableElement`, `ShapeElement`, `LineElement`) keep `autoWidth = false` so structured layouts remain intact.
- Dragging any horizontal/corner resize handle in `EditorGestureController.applyResize()` sets `te.setAutoWidth(false)` so the user's manual width is persisted in JSON and preserved across edits and template reloads.

## 4. Verification
- Verified via static code inspection, unit tests (`InvoiceDocumentTest.java`), and `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks`.
- No emulator/app runtime execution was performed.
