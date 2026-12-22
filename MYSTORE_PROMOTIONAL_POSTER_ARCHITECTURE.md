# MyStore – Promotional Product Poster System: Phase 1 Architecture & Audit

## 1. Existing Project Components Inspected
- **Product Model & Schema:**
  - [Product.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/models/Product.java) & [ProductImage.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/models/ProductImage.java): Holds `id`, `name`, `purchasePrice`, `sellingPrice`, `currency` (`"د.م"`), `color`, `size`, `imagePath`, `images` (multi-image gallery), `categoryId`, `categoryName`, `description`, `stockQuantity`, `minStockAlert`, `wholesalePrice`, `brand`, `unit`, `isFavorite`.
  - [DatabaseHelper.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/database/DatabaseHelper.java): `products` and `product_images` tables in SQLite.
- **Image Storage, Processing & Sharing:**
  - [ImageUtils.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/utils/ImageUtils.java): Loads/scales bitmaps (`MAX_DIMENSION = 1200`), preserves recoverable originals, compresses to WebP/AVIF, and already integrates `com.google.mlkit.vision.segmentation.subject.SubjectSegmentation` (`16.0.0-beta1`).
  - [app/build.gradle.kts](file:///C:/Users/safiy/Client/app/build.gradle.kts): `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`, Java 11, Glide `4.16.0`, `play-services-mlkit-subject-segmentation:16.0.0-beta1`, `androidx.work:work-runtime:2.10.0`.
  - `FileProvider` (`${applicationId}.fileprovider`) + `getCacheDir()/shared_images/` already configured and used for `Intent.ACTION_SEND` sharing.
- **Product UI & Entry Points:**
  - [ProductDetailsActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/ProductDetailsActivity.java): Already exposes `btn_share_product` (`showPromotionalCustomizationDialog()`), `ImageUtils.loadBitmap` / `loadThumbnail`, and `ProductGalleryAdapter`.
  - [ProductAdapter.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/adapters/ProductAdapter.java) & [ProductsFragment.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/fragments/ProductsFragment.java): Multi-selection via `selectedProductIds` (`getSelectedProductIds()`, `getSelectedCount()`) with `onSelectionModeStarted` / `onSelectionCountChanged` / `onSelectionModeEnded`.
  - [MainActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/MainActivity.java) & [activity_main.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/activity_main.xml): Pinned `layout_selection_toolbar` with `btn_close_selection`, `tv_selection_count`, `btn_select_all`, `btn_delete_selected`.
- **Theme & Localization:**
  - [BaseActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/BaseActivity.java), [ThemeManager.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/utils/ThemeManager.java), [LocaleManager.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/utils/LocaleManager.java): Supports 8 themes, Light/Dark modes, and `ar` (RTL), `fr` (LTR), `en` (LTR).

---

## 2. Safest Integration Points
1. **Entry Point A – Product Details (`ProductDetailsActivity`):**
   - Replace/upgrade `btn_share_product` (or add dedicated **"Create Promotional Poster"** action button: `إنشاء ملصق ترويجي` / `Créer une affiche promotionnelle` / `Create Promotional Poster`) to launch `PromotionalPosterEntryController.openForProduct(this, product.getId())`.
2. **Entry Point B – Product Long-Press Selection (`MainActivity` + `ProductsFragment`):**
   - Add `btn_create_poster_selected` to `layout_selection_toolbar` in `activity_main.xml` and `layout-w600dp/activity_main.xml`.
   - In `MainActivity.onSelectionCountChanged(count, totalCount)`:
     - Enabled (`alpha = 1.0f`) when `count == 1`.
     - Disabled (`alpha = 0.45f`) or shows a clear localized Toast/tooltip (*"Select exactly one product to create a poster"*) if tapped when `count != 1`.
     - When `count == 1`, resolves the single selected `productId` from `ProductsFragment` and calls `PromotionalPosterEntryController.openForProduct(this, productId)`.
3. **Zero Impact on Existing Workflows:**
   - No changes to `DatabaseHelper` product/inventory/supplier/invoice tables or stock deduction rules.
   - `purchasePrice` is never exposed on promotional posters.

---

## 3. Proposed Java Module Architecture (`com.client.mystore.poster.*`)
To avoid a monolithic Activity, responsibilities are split into focused Java classes:

1. `PromotionalPosterEntryController`: Validates single-product selection, builds `PosterLaunchRequest`, and starts `PosterWizardActivity` (extending `BaseActivity`).
2. `PosterWizardActivity`: Lightweight host Activity managing the step flow (Image & Cutout -> Background -> Template & Content -> Preview/Edit/Export) and `OnBackPressedCallback` unsaved confirmation.
3. `ProductImageSelector`: Lists primary + gallery `ProductImage` paths and supports picking/capturing an alternate photo via existing `ActivityResultContracts` without mutating inventory product records unless requested.
4. `BackgroundRemovalService` (interface) + `MlKitBackgroundRemovalService` (default on-device implementation) + `CloudBackgroundRemovalService` (optional opt-in stub): Produces transparent `ARGB_8888` PNG cutouts cached in `filesDir/poster_cutouts/`.
5. `BackgroundLibraryManager` + `BackgroundAsset` + `BackgroundCatalogDao`: Manages 100+ categorized backgrounds, offline local storage (`filesDir/poster_backgrounds/`), Glide thumbnail previews, attribution/license metadata, and safe deletion/updates.
6. `PosterTemplate` + `PosterTemplateLibrary`: Defines structured templates (Minimalist, Sale/Promo, Luxury Dark, Tech Spec, Fresh/Natural, Boutique) and aspect ratios (Portrait `4:5` / `9:16`, Square `1:1`, Landscape `16:9`).
7. `PosterLayoutEngine`: Dynamically measures product cutout bounds, title length, description length, price/old-price/badge count, and aspect ratio to compute non-overlapping `RectF` placements on a virtual canvas.
8. `PosterEditorView` / `PosterEditorController`: Interactive canvas supporting drag/scale/reposition of product cutout & text blocks, color/font/badge toggles, and undo/reset.
9. `PosterPreviewRenderer`: Renders high-resolution off-screen `Bitmap` (`1080×1350`, `1080×1080`, `1920×1080`, etc.) independently of app Dark Mode so poster aesthetics follow the chosen template/background.
10. `PosterExportService`: Saves high-res PNG/JPEG to `cacheDir/shared_images/` (and optionally `MediaStore` Pictures/MyStore Posters) on `AppExecutors.io()`.
11. `WhatsAppShareHelper`: Shares exported poster via `FileProvider` (`Intent.ACTION_SEND`, targeting `com.whatsapp` / `com.whatsapp.w4b` if installed, with standard chooser fallback) plus optional pre-filled localized caption (name, price, store name).

---

## 4. Database & Local Storage Requirements
- **SQLite (`poster_backgrounds` & `poster_drafts` tables, or JSON catalog + SQLite metadata):**
  - `poster_backgrounds`: `id`, `asset_id`, `category`, `title`, `local_path`, `thumb_path`, `source_url`, `author_name`, `license_type`, `width`, `height`, `is_downloaded`, `downloaded_at`.
  - No modifications to existing `products`, `sales_invoices`, `tax_invoices`, or `suppliers` tables.
- **File Storage:**
  - `getFilesDir()/poster_backgrounds/{category}/{asset_id}.webp` (offline persistent assets).
  - `getFilesDir()/poster_cutouts/cutout_{productId}_{hash}.png` (transparent `ARGB_8888` PNG cache).
  - `getCacheDir()/shared_images/poster_{timestamp}.png` (transient export files via `FileProvider`).

---

## 5. Background Removal Investigation & Recommendation
- **Evaluated Options:**
  1. **Google ML Kit Subject Segmentation (`play-services-mlkit-subject-segmentation:16.0.0-beta1` — ALREADY in `app/build.gradle.kts`):**
     - *On-device & Offline:* Yes (model downloaded once via Google Play Services / dynamically bundled, ~4–8 MB).
     - *Java Compatibility:* 100% Java-compatible (`SubjectSegmentation.getClient(...)`, `Tasks.await(...)` on `AppExecutors.io()`).
     - *Transparent PNG Output:* Yes — `enableForegroundBitmap()` / `getForegroundConfidenceMask()` produces an `ARGB_8888` cutout with smooth alpha feathering and automatic transparent-margin cropping.
     - *Speed & Memory:* ~300–900ms on mid-range devices (`minSdk 24+`) when input is sampled to `<= 1200px` before segmentation; low OOM risk with `inSampleSize` + bitmap recycling.
     - *Licensing:* Free for commercial Android apps under Google APIs Terms of Service.
  2. **Cloud APIs (remove.bg / Photoroom / Clipdrop):**
     - Requires internet, paid per-image API keys, and explicit user consent before uploading product photos.
- **Recommendation:**
  - Use **`MlKitBackgroundRemovalService`** (already available in the project) as the primary offline, zero-cost, Java-native engine, enhanced to output **transparent PNGs** with alpha-edge smoothing and bounding-box trimming.
  - Abstract it behind `BackgroundRemovalService` interface so an optional, consent-gated cloud provider can be plugged in later without API keys hardcoded in source.

---

## 6. Background Asset Strategy (100+ Backgrounds)
- **Categories (13):** Minimal, Luxury, Technology, Fashion, Beauty, Food, Electronics, Home & Furniture, Natural, Colorful, Seasonal, Special Offers, Neutral Studio.
- **Acquisition & Licensing:**
  - Use official, explicitly licensed commercial-free APIs/sources (e.g., Unsplash API / Pexels API / Pixabay API or pre-vetted CC0/MIT-compatible generated/curated pack manifest) with each asset storing `asset_id`, `source_url`, `author_name`, `license_type`. Never scrape arbitrary websites.
- **Download, Caching & Management:**
  - Catalog manifest (`poster_backgrounds_manifest.json` or remote index) with category filtering, search, and batch/on-demand background download via `WorkManager` / `AppExecutors.io()`.
  - Thumbnails cached via Glide; full-res backgrounds stored locally in `filesDir/poster_backgrounds/` for 100% offline use once downloaded, with safe delete/re-download support.

---

## 7. Performance, Theme, & Localization Considerations
- **Memory:** Decode bitmaps with `inJustDecodeBounds` + `inSampleSize` (`<= 1200px` for editing preview, up to `1080–1920px` for final export) and recycle intermediate cutouts.
- **Threading:** All segmentation, network downloads, layout export, and PNG encoding run on `AppExecutors.getInstance().io()`; UI updates post to main thread.
- **Theme & Locale:** Wizard UI uses `BaseActivity`, `?attr/themePrimary`, `@color/surface`, `@color/text_primary` (Light/Dark + all 8 themes, AR RTL / FR LTR / EN LTR). The rendered poster canvas uses its own selected template/background palette and Western Arabic digits (`0123456789`).

---

## 8. Risks & Dependencies
- **ML Kit Model Availability:** First-time Subject Segmentation on devices without Play Services cache requires Play Services model download; fallback must gracefully allow using the original image or manual crop/white-background removal without crashing.
- **API Key / Asset Attribution:** Official stock APIs (Unsplash/Pexels) require keeping API keys out of VCS (e.g. `local.properties` / user-supplied or curated static manifest of direct CC0/Pexels-licensed assets).
- **Low-RAM Devices:** High-res `ARGB_8888` export (`1080×1920` ≈ 8 MB per bitmap) requires keeping at most 2–3 bitmaps in memory simultaneously.

---

## 9. Implementation Order (Phases 2–7)
- **Phase 2:** Background Library (`BackgroundAsset`, `BackgroundLibraryManager`, 100+ categorized backgrounds, offline storage, browser UI).
- **Phase 3:** Transparent PNG Background Removal (`BackgroundRemovalService`, `MlKitBackgroundRemovalService` alpha cutout + cache + fallback).
- **Phase 4:** Poster Templates & Dynamic `PosterLayoutEngine` (Portrait, Square, Landscape, non-overlapping bounds).
- **Phase 5:** Poster Wizard & Interactive `PosterEditorView` (text/price/badge toggles, drag/scale, theme/RTL/LTR support).
- **Phase 6:** High-Resolution `PosterExportService` & `WhatsAppShareHelper`.
- **Phase 7:** Entry-Point Wiring (`ProductDetailsActivity` + `MainActivity` single-selection toolbar), Unit Tests, and Device QA.
