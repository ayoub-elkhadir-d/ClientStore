# MyStore Promotional Poster Creation Wizard (Phase 4)

## Overview
Implemented the 4-step Promotional Poster Creation Wizard (`PosterWizardActivity`) with a persistent live preview canvas (`iv_wizard_live_preview`) and two entry points:
1. **Product Details (`ProductDetailsActivity`)**: Tapping `btn_share_product` calls `PromotionalPosterEntryController.openForProduct(this, product.getId())`.
2. **Products Long-Press Selection (`MainActivity` + `ProductsFragment`)**: Added `btn_create_poster_selected` to `layout_selection_toolbar` (`activity_main.xml`, `layout-w600dp/activity_main.xml`). Enabled (`alpha = 1.0f`) only when `count == 1`; tapping with `!= 1` selected displays a localized Toast (`poster_select_single_product_msg`) without mutating product records.

## Wizard Steps
- **Step 1 — Product Image**: Launches `ProductCutoutActivity` (existing image, picker, transparent PNG cutout) and provides `slider_wizard_img_scale` (`0.7f`–`1.4f`).
- **Step 2 — Poster Information**: Checkboxes for core info, existing non-empty product attributes, optional promo & delivery/service claims, custom headline/subtitle/CTA inputs, and toggleable Store Profile info (`StoreProfileManager`).
- **Step 3 — Background & Style**: Opens `BackgroundBrowserActivity` (100+ studio backgrounds), aspect ratio selector (`4:5`, `1:1`, `16:9`), and style mode selector (`LIGHT_STUDIO`, `DARK_LUXURY`, `BRAND_ACCENT`).
- **Step 4 — Preview & Share**: Final preview and `Share Poster` action via `FileProvider` (`com.client.mystore.fileprovider`).
