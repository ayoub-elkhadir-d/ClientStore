# MyStore Visual QA Screen Coverage

**Device:** Physical Android Phone `R92WC0ZV05Z` (`SM_A055F`, 720×1600, French LTR)  
**Build:** `:app:assembleDebug` (`app/build/outputs/apk/debug/app-debug.apk`)

| Screen / Component | Dark Mode (Monochrome) Before | Dark Mode (Monochrome) After | Light Mode Regression | Multi-Theme Regression (Ocean Blue / Emerald Green) |
|---|---|---|---|---|
| **MainActivity — Products** | `visual_qa/before/phone_products.png` | `visual_qa/after/phone_products.png` | `visual_qa/light/monochrome/phone_products.png`, `visual_qa/light/ocean_blue/phone_products.png` | `visual_qa/dark/ocean_blue/phone_products.png` |
| **MainActivity — Dashboard** | `visual_qa/before/phone_dashboard.png` | Verified via shared header & floating bottom nav | Verified | Verified |
| **MainActivity — Bon / Facture Hub & Cards** | `visual_qa/before/phone_bon.png` | `visual_qa/after/phone_bon.png` | Verified | `visual_qa/dark/ocean_blue/phone_bon.png`, `visual_qa/dark/emerald_green/phone_products.png` |
| **MainActivity — Suppliers** | `visual_qa/before/phone_suppliers.png` | `visual_qa/after/phone_suppliers.png` | Verified | Verified |
| **Navigation Drawer** | `visual_qa/before/phone_drawer.png` | `visual_qa/after/phone_drawer.png` | Verified | Verified |
| **Product Details** | `visual_qa/before/phone_product_details.png` | `visual_qa/after/phone_product_details.png` | Verified | Verified |
| **Add / Edit Product** | `visual_qa/before/phone_add_edit_product.png` | `visual_qa/after/phone_add_edit_product.png` | Verified | Verified |
| **Categories** | `visual_qa/before/phone_categories.png` | `visual_qa/after/phone_categories.png` | Verified | Verified |
| **Backup Dashboard** | `visual_qa/before/phone_backup.png` | `visual_qa/after/phone_backup.png` | Verified | Verified |
| **Settings (Account, Language, Theme, Appearance)** | `visual_qa/before/phone_settings.png`, `visual_qa/before/phone_settings_bottom.png` | Verified clean in Dark Mode | Verified | Verified |
