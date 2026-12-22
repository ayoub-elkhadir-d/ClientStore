# CapCut-Inspired Invoice Design Editor — Data Model

## 1. Document Hierarchy
- **`InvoiceDocument`**
  - `schemaVersion`: `int` (starting at `1`)
  - `templateId`: `long`
  - `name`: `String`
  - `paperPreset`: `String` (`A4`, `A5`, `A6`, `THERMAL_80`, `THERMAL_58`, `CUSTOM`)
  - `pageWidthPt`: `float`
  - `pageHeightPt`: `float`
  - `marginPt`: `float`
  - `pages`: `List<InvoicePage>`

- **`InvoicePage`**
  - `pageId`: `String` (UUID)
  - `pageIndex`: `int`
  - `backgroundColor`: `int` (default `#FFFFFF`)
  - `elements`: `List<InvoiceElement>` (sorted by `zIndex` ascending)

## 2. Base Element (`InvoiceElement`)
Every element uses **document-relative coordinates in PDF points (`pt`)**, independent of screen density:
- `id`: `String` (stable UUID)
- `type`: `TEXT | DYNAMIC_FIELD | IMAGE | SHAPE | TABLE`
- `label`: `String` (human-readable name shown in Layers panel)
- `x`: `float` (top-left X in document points)
- `y`: `float` (top-left Y in document points)
- `width`: `float` (in points)
- `height`: `float` (in points)
- `rotation`: `float` (degrees `0..360`)
- `visible`: `boolean`
- `locked`: `boolean`
- `zIndex`: `int`
- `opacity`: `float` (`0.0f..1.0f`)

## 3. Specialized Elements
- **`TextElement`** (free static text):
  - `text`, `fontSizePt`, `textColor`, `bold`, `italic`, `underline`, `alignment` (`START | LEFT | CENTER | RIGHT`), `backgroundColor`, `cornerRadiusPt`.
- **`DynamicInvoiceElement`** (bound to live invoice/store/customer data):
  - Extends `TextElement` styling properties + `fieldKey` (e.g. `store.name`, `store.ice`, `store.address`, `invoice.number`, `invoice.date`, `invoice.payment_method`, `customer.name`, `customer.ice`, `customer.phone`, `customer.address`, `totals.ht`, `totals.tva`, `totals.ttc`, `footer.legal`).
  - `prefix` / `suffix` (e.g., `"N° "`, `"ICE : "`), `hideIfEmpty`: `boolean` (default `true` so omitted fields leave no blank gaps).
- **`ImageElement`** (store logo or custom image):
  - `imageSource`: `STORE_LOGO | LOCAL_FILE`
  - `imagePath`: `String`
  - `scaleMode`: `FIT_CENTER | CENTER_CROP` (always preserves aspect ratio for `FIT_CENTER`)
  - `cornerRadiusPt`: `float`
- **`ShapeElement`** (rectangles, rounded cards, horizontal/vertical divider lines):
  - `shapeType`: `RECT | LINE | CIRCLE`
  - `fillColor`: `int`
  - `strokeColor`: `int`
  - `strokeWidthPt`: `float`
  - `cornerRadiusPt`: `float`
- **`TableElement`** (invoice line-items table):
  - `headerBgColor`, `headerTextColor`, `rowTextColor`, `borderColor`, `fontSizePt`
  - `showColQty`, `showColUnitPrice`, `showColVat`, `showColDiscount`, `showColTotal`
  - `colWeightDesc`, `colWeightQty`, `colWeightPrice`, `colWeightVat`, `colWeightTotal`
  - `autoGrowHeight`: `boolean` (adapts height to actual row count; triggers multi-page overflow when exceeding page bottom).

## 4. Database Persistence
- Reuse existing `TABLE_INVOICE_TEMPLATES` in `DatabaseHelper` (`TemplateDao`):
  - `blocks_json` (`COL_TPL_BLOCKS_JSON`) stores the serialized `InvoiceDocument` JSON (`schemaVersion: 1`).
  - `DatabaseHelper` (`DATABASE_VERSION = 10` when implemented): safely add `editor_version INTEGER DEFAULT 0` (`0` = legacy preset, `1` = CapCut `InvoiceDocument` JSON) via `safeAddColumn` so existing templates continue working untouched.
- Historical tax invoices in `tax_invoices` continue storing `store_snapshot_json` and `store_visibility_json`, and can optionally store `template_json_snapshot` (`TEXT`) so historical invoices preserve their exact layout even if the template is edited later.
