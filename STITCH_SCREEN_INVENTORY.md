# Stitch Design Screen Inventory

> **Source Archive:** `C:\Users\safiy\Downloads\stitch_mystore.zip`
> **Extracted Root:** `stitch_mystore_android_retail_dashboard/`
> **Total HTML Screens:** 14 (`code.html` files) — **all 14 inspected line-by-line**
> **Reference Images:** 3 PNG mockups (`image_1e9d1a.png`, `image_6ad6e1.png`, `image_7dbd54.png`)

---

## 1. Shared Design System Tokens (Across All 14 Screens)

- **Direction & Locale:** `lang="ar" dir="rtl"` (A4 legal invoice paper explicitly uses `dir="ltr"`).
- **Fonts:**
  - Display / Headline / Title: **Cairo** (600, 700)
  - Body / Label: **Tajawal** (500, 700)
  - Monospace (barcodes, IDs, phone numbers): **Spline Sans Mono** (500)
  - Icons: **Material Symbols Outlined**
- **Color Palette:**
  - Deep Navy: `#172B4D`
  - Primary Blue: `#2563EB` (`primary-container`: `#DBE1FF`, `on-primary-container`: `#00174B`)
  - Teal / Secondary: `#14B8A6` / `#006B5F` (`secondary-container`: `#B4FFF1`, `on-secondary-container`: `#00201C`)
  - Amber / Tertiary: `#F59E0B` / `#855300` (`tertiary-container`: `#FFEEDE`, `on-tertiary-container`: `#2A1700`)
  - Error: `#BA1A1A` (`error-container`: `#FFDAD6`, `on-error-container`: `#410002`)
  - Neutrals: `surface` `#F1F5F9`, `surface-container-lowest` `#FFFFFF`, `surface-container-low` `#F8FAFC`, `surface-container` `#EDF0FF`, `surface-container-high` `#E2E8F0`, `on-surface` `#172B4D`, `on-surface-variant` `#4C5E83`, `outline` `#7E91B9`, `outline-variant` `#DFE1F4`
- **Corner Radius:** `sm` 8px, `md` 12px, `lg` 16px, `xl` 20px, `full` 9999px.
- **Shared Bottom Navigation Bar (5 Tabs):**
  1. `الرئيسية` (Dashboard — `dashboard`)
  2. `المبيعات` (Sales — `receipt_long`)
  3. `المنتجات` (Products — `inventory_2`)
  4. `الموردون` (Suppliers — `local_shipping`)
  5. `المزيد` (More — `menu`)
- **Currency Note:** Arabic screens use `د.م`; Moroccan French A4 legal invoice screens (`mystore_factur`, `mystore_facture`) use `DH`.

---

## 2. Reference PNG Assets in Archive

| File | Description |
|---|---|
| `image_1e9d1a.png/screen.png` | Sample **Bon de Commande** (Purchase Order) layout reference: company header, order number badge, job/date/reference box, ruled Description + Qté table. |
| `image_6ad6e1.png/screen.png` | Sample Moroccan **FACTURE** (A4 French invoice): `MAISON ATLAS`, client code/ICE/address/phone, date, payment mode, Désignation/Qté/Prix TTC/Total TTC, rotated company stamp, Total H.T., TVA 20%, Total T.T.C., legal footer (RC/IF/TP/ICE/email/tel). |
| `image_7dbd54.png/screen.png` | Sample smooth spline area chart ("Working Progress") with dropdown selector and peak vertical marker dot. |

---

## 3. Complete Screen-by-Screen Inventory (14 / 14)

### S-01: `mystore_1` — Main Dashboard (`لوحة التحكم الرئيسية`)
- **Purpose:** Executive store overview with sales/profit analytics, quick actions, chart, top products, inventory alerts, supplier obligations, recent invoices, and stagnant items.
- **Type:** **New screen** (replaces current product-list-only launch landing).
- **Bottom Nav:** Yes (`الرئيسية` active).
- **UI Sections:**
  - Sticky header: manager avatar, greeting (`مرحباً، أمين`), store badge (`متجر النور`), formatted date, notifications bell with unread badge (`5`).
  - Horizontal period filter chips: `اليوم`, `أمس`, `هذا الأسبوع`, `هذا الشهر`, `هذه السنة`, `فترة مخصصة`, `بين سنتين`.
  - Expandable `#custom-range-panel`: date range inputs (`من تاريخ`, `إلى تاريخ`) and year comparison selects (`السنة الأولى`, `السنة الثانية`).
  - 2×2 color-coded KPI grid: Revenue (`primary`), Net Profit + margin % (`secondary`), COGS (`deep-navy`), Completed Sales Count (`amber`), each with delta badge.
  - 2×2 Quick Actions: `بيع جديد` (primary), `إضافة منتج`, `عرض المنتجات`, `إضافة مورد`.
  - Sales & Profit dual smooth spline area chart card (`يومي`, `أسبوعي`, `شهري`, `سنوي` tabs + peak indicator + legend).
  - Best-selling products card (top 4 ranked list with progress bars).
  - Low-stock & inventory alerts card (badge count, `إدارة المخزون` link, 3 severity summary pills: out of stock / low stock / reorder, 3 item rows with `إعادة طلب` CTA).
  - Store insights section: Total Inventory Value card, Supplier Obligations card, Recent Sales & Invoices card (`كل الفواتير` link, 3 rows), Stagnant Products (no sales) chips + activity summary.
- **Interactive Elements:** Avatar button, notification bell, 7 period filter chips, custom date/year inputs, 4 quick actions, 4 chart tabs, `إدارة المخزون`, `إعادة طلب`, `كل الفواتير`, 5 bottom nav tabs.
- **Prototype Bugs/Notes:** JS assigns non-existent `#kpi-avg` and `#kpi-avg-delta` DOM IDs. Custom date/year inputs have no submit/change listener in prototype.

---

### S-02: `mystore_2` — Products List (`المنتجات`)
- **Purpose:** Browse, search, filter, and sort the product catalog; launch add product or barcode scanner.
- **Type:** **Redesign of existing** `MainActivity` Products section + new barcode/stock/supplier fields.
- **Bottom Nav:** Yes (`المنتجات` active).
- **UI Sections:**
  - Sticky header: title, total count badge (`342 منتج`), `إضافة منتج` primary button.
  - Search bar (`ابحث بالاسم أو الباركود أو الصورة...`) with barcode scan icon button (`qr_code_scanner`).
  - Horizontal category filter chips (`الكل`, dynamic categories).
  - Filter & sort bar: stock status `<select>` (`كل الحالات`, `متوفر`, `مخزون منخفض`, `نفد المخزون`), sort `<select>` (`الأكثر مبيعاً`, `السعر: الأعلى أولاً`, `المخزون: الأقل أولاً`).
  - Product cards: thumbnail, name, price (`د.م`), mono barcode (or `بدون باركود`), category, supplier name, stock qty, status pill (`متوفر` / `مخزون منخفض` / `نفد المخزون`).
  - Empty state card.
- **Interactive Elements:** `إضافة منتج`, search input, barcode scan button, category chips, status dropdown, sort dropdown, product cards (open details), 5 bottom nav tabs.
- **Prototype Gaps:** Placeholder mentions image search, but no image-search icon button exists in HTML. `#sort-select` has no JS handler. Keep existing multi-select delete & favorites access from `MainActivity`.

---

### S-03: `mystore_3` — Add / Edit Product (`إضافة / تعديل منتج`)
- **Purpose:** Create or edit a product with core fields, barcode, images, pricing/stock, supplier link, and collapsible extended specifications.
- **Type:** **Redesign & expansion of existing** `AddProductActivity`.
- **Bottom Nav:** No (contextual form).
- **UI Sections:**
  - Sticky header: back button, title, `نموذج سريع` badge.
  - Success & validation error banners.
  - Section 1 (`معلومات المنتج`): product name*, category*, multi-image gallery (existing thumbnails with remove `close` + dashed `إضافة صورة`), barcode input + `مسح` scan button.
  - Section 2 (`التسعير والمخزون`): live profit badge (`الربح: X د.م`), purchase price*, selling price*, initial quantity*, minimum stock alert, collapsible description `<textarea>`.
  - Section 3 (`المورد المرتبط بالمنتج`): `تغيير المورد` link, selected supplier card (name, city, phone, payment term pill).
  - Section 3.5 (`تفاصيل إضافية للمنتج` — 4 collapsible accordions):
    1. *Identification & Units*: SKU, brand, unit select, weight/volume.
    2. *Advanced Pricing & Tax*: wholesale price, min sell price, TVA % select, default discount %.
    3. *Storage, Expiry & Status*: shelf/location, expiry date, lot number, country of origin, 3 checkboxes (available in POS, returnable/exchangeable, 30-day expiry alert).
    4. *Size, Color, Dimensions*: size, color, length/width/height (cm), material, total weight (g).
  - Form footer: `حفظ المنتج` (primary) + `إلغاء`.
- **Interactive Elements:** Back, image delete/add (integrate existing camera/gallery + AI background removal!), barcode scan, change supplier, 5 expandable sections, 3 checkboxes, Save, Cancel.
- **Validation Note:** Prototype JS only checks non-empty product name; Android implementation must validate required fields (`name`, `category`, numeric `purchasePrice >= 0`, `sellingPrice > 0`, `stock >= 0`).

---

### S-04: `mystore_4` — Product Details (`تفاصيل المنتج`)
- **Purpose:** Inspect complete product info, live profit, quick stock adjustment, specs, linked supplier, and sales performance summary.
- **Type:** **Redesign & expansion of existing** `ProductDetailsActivity`.
- **Bottom Nav:** Yes (`المنتجات` active).
- **UI Sections:**
  - Sticky header: back button, title, `تعديل` button.
  - Hero image card with overlay status badge, category badge, name, barcode.
  - 3-col Pricing & Margin strip: Purchase Price, Selling Price, Unit Profit. (Must preserve existing purchase-price masking toggle!)
  - Stock & Threshold card with `تعديل المخزون` toggle revealing inline `- / qty / +` stepper.
  - Specifications card: quick 2×2 grid (SKU, brand, size, color) + 3 collapsible accordions (dimensions/material/weight/unit, wholesale/min price/TVA, storage/expiry/lot/origin/description).
  - Linked supplier card (avatar initial, name, city/phone, payment term badge).
  - Product sales summary card (units sold, total revenue, net profit).
- **Interactive Elements:** Back, Edit, Stock adjust toggle, `-`/`+` stepper (persist to DB + record stock movement), 3 accordions, 5 bottom nav tabs. (Preserve existing gallery zoom, add images, delete, and promotional poster share.)

---

### S-05: `mystore_5` — Suppliers List (`المورّدون`)
- **Purpose:** Manage supplier directory, view aggregate owed balances, search, filter by payment status, and access supplier details/call/edit.
- **Type:** **New screen / module**.
- **Bottom Nav:** Yes (`الموردون` active).
- **UI Sections:**
  - Sticky header: title, count pill (`14 مورّداً`), `إضافة مورّد` button.
  - Search bar (name, company, phone).
  - Filter chips: `الكل`, `عليهم مستحقات`, `مدفوع بالكامل`.
  - 3-col KPI strip: Total Suppliers (`primary`), Suppliers With Balance (`amber`), Total Amount Owed (`deep-navy`).
  - Supplier cards: initial avatar, name, company/city, payment status pill (`مدفوع جزئياً` / `غير مدفوع` / `مدفوع بالكامل`), phone, linked products count, amount owed, action row (`عرض التفاصيل`, `اتصال`, `تعديل`).
  - Empty state.
- **Interactive Elements:** `إضافة مورّد`, search, 3 filter chips, per-card `عرض التفاصيل` / `اتصال` (`tel:` intent) / `تعديل`, 5 bottom nav tabs.

---

### S-06: `mystore_6` — Add / Edit Supplier (`إضافة / تعديل مورّد`)
- **Purpose:** Create or update supplier contact details and supply/payment notes.
- **Type:** **New screen / module**.
- **Bottom Nav:** No (contextual form).
- **Form Fields:** Full name* (`text`), phone* (`tel`), company name (`text`, optional), address/city (`text`), extra contact (`text`, optional e.g. WhatsApp/email), notes (`textarea`).
- **Interactive Elements:** Back, Save (`حفظ المورّد`), Cancel (`إلغاء`).

---

### S-07: `mystore_7` — Supplier Details & Transaction History (`تفاصيل المورّد وسجل المعاملات`)
- **Purpose:** Supplier profile, balance summary, linked products performance, and full financial transaction ledger.
- **Type:** **New screen / module**.
- **Bottom Nav:** Yes (`الموردون` active).
- **UI Sections:**
  - Sticky header: back button, title, `تسديد دفعة` primary button.
  - Deep-navy hero card: avatar initial, name, company/city, mono phone pill, circular Call button.
  - 2×2 KPI strip: Total Goods Received (`primary`), Total Paid (`secondary`), Remaining Balance (`amber`), Linked Products Count (`white`).
  - Linked products card: thumbnail, name, purchase price, barcode, 3-col stats (`المخزون`, `المباع`, `المتبقي`).
  - Financial transaction history card: running balance header, ledger rows for 3 event types: *Goods Received* (`+amount`), *Sales of Supplier-Linked Products* (`cost info`), *Payment Made* (`-amount`).
- **Interactive Elements:** Back, `تسديد دفعة` (opens S-08), Call button (`tel:`), 5 bottom nav tabs.

---

### S-08: `mystore_8` — Record Supplier Payment (`تسديد دفعة للمورّد`)
- **Purpose:** Record partial or full payment to a supplier with optional receipt photo attachment and view recent payments.
- **Type:** **New screen / module**.
- **Bottom Nav:** No (contextual flow).
- **UI Sections:**
  - Sticky header: back button, title, `دفع آجل` pill.
  - Supplier hero summary card.
  - 2-col live balance preview: Current Outstanding (`amber`) vs. Remaining After Payment (`secondary`, updates live).
  - Form card:
    - Amount input* (`number`, min 0, max outstanding) + quick chips (`ربع`, `نصف المبلغ`, `تسديد الكل`).
    - 3-way payment method selector (`نقداً`, `تحويل بنكي`, `شيك`).
    - Date picker (`date`).
    - Optional note (`text`).
    - Optional receipt image upload/picker with preview & remove button.
    - Confirm button (`تأكيد وتسجيل الدفعة`).
  - Recent payments history card (method, date, amount, receipt indicator).
- **Interactive Elements:** Back, quick amount chips, payment method buttons, receipt picker/remove, confirm payment, (optional: tap receipt badge to zoom).

---

### S-09: `mystore_9` — Sales Invoices List (`فواتير البيع`)
- **Purpose:** Browse, search, and filter line-item **sales invoices**, view sales KPIs, print or view individual invoices, or create a new sale.
- **Type:** **New screen / module** (distinct from existing photo-based purchase receipts in `invoices` table!).
- **Bottom Nav:** Yes (`المبيعات` active).
- **UI Sections:**
  - Sticky header: title, count pill, `فاتورة جديدة` primary button.
  - Search bar (invoice number or customer name).
  - Filter row: 4 status chips (`الكل`, `مدفوعة`, `جزئية`, `غير مدفوعة`) + date range dropdown (`اليوم`, `هذا الأسبوع`, `هذا الشهر`, `الكل`).
  - 2×2 KPI strip: Total Sales (`primary`), Paid Invoices Total (`secondary`), Pending Collection (`amber`), Total Invoice Count + today delta (`deep-navy`).
  - Invoice cards: invoice ID, customer name, status pill, total amount (`د.م`), date/time, product count, payment method or remaining balance, action buttons (`طباعة الفاتورة`, `عرض الفاتورة`).
  - Empty state.
- **Interactive Elements:** `فاتورة جديدة` (→ S-10), search, 4 status chips, date filter dropdown (wire in Android!), print button, view button (→ S-12), 5 bottom nav tabs.

---

### S-10: `mystore_10` — Create Sales Invoice (`إنشاء فاتورة بيع`)
- **Purpose:** Create a new sales invoice/POS order with optional client details, product search/barcode scan, editable line items, pricing mode & discount rules, live Bon de Commande preview, and sticky total footer.
- **Type:** **New screen / module**.
- **Bottom Nav:** No (contextual creation flow with sticky action footer).
- **UI Sections:**
  - Sticky header: back button, title, layout settings button (`tune` → Invoice Designer S-13).
  - Deep-navy invoice/client card: auto-generated `#INV-XXXX`, date, inline client name & phone inputs.
  - Quick product add card: search input + barcode scan button + suggestions dropdown + inline add row (name, qty, unit price, `إضافة`).
  - Editable line-item table: columns (Product, Qty, Unit Price, Total, Actions: edit/confirm toggle & remove).
  - Collapsible `خيارات التسعير والخصم`:
    - 3-way pricing mode: Standard / Retail (`-5%` example) / Wholesale (`-15%` example).
    - Discount input + toggle (`fixed` `د.م` / `percent` `%`).
    - Discount scope: All products vs. Selected products (checkbox list).
  - Live **Bon de Commande** preview card reflecting store header, client info, ruled line-item table, and net total.
  - Fixed sticky footer: unit count, original subtotal, net total, `حفظ الفاتورة`, `معاينة`, `إلغاء`.
- **Interactive Elements:** Back, `tune` settings, client inputs, product search & suggestions, barcode scan, inline add, per-row edit/save/delete, pricing mode buttons, discount input/type/scope, Save, Preview, Cancel.
- **Prototype Notes:** Empty KPI strip container comment on line 180; `#calc-tax-rate` referenced in JS but absent in DOM. Implement clean tax toggle/rate support only if enabled by store settings.

---

### S-11: `mystore_11` — Invoices Navigation Drawer (`قائمة الفواتير والتنقل`)
- **Purpose:** Slide-out RTL navigation drawer providing store identity, primary navigation, and expandable Invoices submenu.
- **Type:** **Redesign of existing** `NavigationView` drawer (`nav_drawer_menu.xml`).
- **UI Sections:**
  - Store header: logo, store name, ICE tax ID, VAT registration badge, close button.
  - Primary nav items: `لوحة التحكم`, `المنتجات`, `الموردون`.
  - Expandable `الفواتير` accordion:
    - `إنشاء فاتورة` (badge `جديد`) → S-10
    - `تصميم الفاتورة` (badge `مرئي`) → S-13
    - `سجل الفواتير` (count badge) → S-09
    - `القوالب المحفوظة` (count badge) → *(screen not in zip; see gaps)*
    - `إعدادات الفواتير` → *(screen not in zip; see gaps)*
  - Bottom card: Next invoice serial number (`FAC-2026-XXXXX`) + format/TVA pill (`A4 • 20% TVA`).
- **Important Preservation Note:** Also include access links for existing preserved modules: **Credit Ledger (`الكريدي`)**, **Purchase Receipts (`فواتير الشراء`)**, **Categories**, **Backup**, **Backup History**, and **Settings/Security**.

---

### S-12: `mystore_bon_de_livreson` — Invoice Detail / Bon de Commande (`تفاصيل الفاتورة`)
- **Purpose:** Read-only sales invoice detail view showing status hero, formatted Bon de Commande receipt card, discount breakdown, Share, and PDF Export.
- **Type:** **New screen / module**. *(Note: filename says `bon_de_livreson`, but all UI text is `تفاصيل الفاتورة` / `سند الطلب` — no driver/signature/delivery fields exist.)*
- **Bottom Nav:** Yes (`المبيعات` active).
- **UI Sections:**
  - Sticky header: back button, title, `مشاركة` button.
  - Deep-navy status hero: invoice ID, date/time, payment status badge, customer name, item/unit count.
  - Bon de Commande document card: store header/logo/address/phone, client info + payment method pill, ruled product table, original subtotal, applied discount pill + amount, deep-navy net total bar, footer note.
  - 2-col action buttons: `مشاركة الفاتورة` (primary) and `تصدير PDF` (outlined).
- **Interactive Elements:** Back, header Share, body Share, Export PDF, 5 bottom nav tabs.

---

### S-13: `mystore_factur` — Custom Invoice Template Designer (`مصمم القالب` / `FACTURE A4`)
- **Purpose:** Visual editor for a Moroccan French-language A4 legal invoice (`FACTURE`) with selectable canvas blocks, layout controls, and bottom tabbed property dock.
- **Type:** **New screen / module**.
- **Bottom Nav:** No (editor toolbar + bottom tool dock).
- **UI Sections:**
  - Top editor toolbar: back, title/subtitle (`فاتورة مغربية • A4`), Undo, Redo, Full Preview link (→ S-14), `حفظ كقالب` button.
  - Format status strip: `A4 (210×297 مم)`, smart align indicator, `1/1`.
  - Interactive LTR A4 canvas (`dir="ltr"`) with 6 selectable blocks: `header`, `client-info`, `table`, `stamp`, `summary`, `footer`.
  - Alignment / lock / reorder bar: selected block label + Lock, Align Right, Center, Align Left, Move Up, Move Down.
  - 4-tab bottom tool dock:
    1. *Element (`العنصر المحدد`)*: Business name input + 3 style presets (`كحلي رسمي`, `أزرق تجاري`, `تخصيص الحدود`).
    2. *Columns (`أعمدة الجدول`)*: Checkboxes for `TVA %`, `Réf`, `Remise`, `وصف المنتج`.
    3. *Logo & Stamp (`الشعار والختم`)*: Show logo/stamp checkboxes, upload stamp image button, rotate stamp button (`-3°`).
    4. *RIB & Bank (`RIB والبنك`)*: Show RIB checkbox, bank name input, 24-digit RIB input.
- **Prototype Bug:** `[data-block="rib"]` element is missing from the HTML canvas despite `#tog-rib` JS targeting it — must be included properly in Android implementation.

---

### S-14: `mystore_facture` — Full A4 Invoice Preview (`معاينة الفاتورة الكاملة`)
- **Purpose:** Clean read-only A4 Moroccan legal `FACTURE` preview ready for printing, PDF generation, or sharing.
- **Type:** **New screen / module**.
- **Bottom Nav:** Fixed 3-action bottom bar instead.
- **UI Sections:**
  - Sticky header: back (→ S-13), title/subtitle (`A4 عمودي • صفحة 1 من 1`), `تعديل القالب` (→ S-13).
  - Clean LTR A4 document (`dir="ltr"`): logo + `MAISON ATLAS`/store info + `FACTURE` number + ICE, 3-col client/date/payment box, products table (Désignation, Qté, Prix TTC, Total TTC), rotated stamp, financial summary (Total H.T., TVA 20%, Total T.T.C.), footer (page, address, RC/IF/TP/ICE/RIB/email/tel).
  - Bottom action bar: `طباعة` (Print), `PDF` (Export), `مشاركة` (Share).

---

## 4. Referenced Destinations NOT Present in the Stitch ZIP

These destinations are linked from nav bars, buttons, or drawer menus in the Stitch HTMLs, but have **no standalone HTML file** in `stitch_mystore.zip`:

| Missing Destination | Referenced From | Plan / Resolution |
|---|---|---|
| **More / Settings Hub** (`#more`) | Bottom nav on S-01, S-02, S-04, S-05, S-07, S-09, S-12 | Build as a styled hub screen linking to existing `SettingsActivity`, `BackupActivity`, `BackupHistoryActivity`, `CategoriesActivity`, Credit Ledger, Purchase Receipts, Invoice Templates/Settings, and Store Profile. |
| **Barcode Scanner** | S-02, S-03, S-10 (`qr_code_scanner`) | Implement using CameraX/ML Kit Barcode Scanning (or reuse existing camera flow with ML Kit barcode dependency) returning scanned code. |
| **Notifications Center** | S-01 bell icon (badge `5`) | Wire to unified alerts (low-stock/out-of-stock products + credit due-date reminders from existing `CreditReminderHelper`). |
| **Saved Invoice Templates** | S-11 drawer (`القوالب المحفوظة`) | Simple list screen backed by `invoice_templates` table (load/duplicate/delete/set default → opens S-13). |
| **Invoice & Store Legal Settings** | S-11 drawer (`إعدادات الفواتير`) | Form for store name, address, phone, email, ICE, RC, IF, TP, default TVA %, invoice serial prefix/next number, RIB, logo. |
| **Profile / Account Dialog** | S-01 avatar | Show signed-in Google account email (from `AppAuthManager`) + quick jump to Settings/Sign Out. |
| **Supplier Picker Modal** | S-03 (`تغيير المورد`) | Bottom sheet / dialog listing suppliers with search. |
| **Quick Reorder Flow** | S-01 (`إعادة طلب`) | Opens Add Stock / Supplier Detail or creates reorder record (minimal scope: jump to S-07/S-04 stock adjust). |
