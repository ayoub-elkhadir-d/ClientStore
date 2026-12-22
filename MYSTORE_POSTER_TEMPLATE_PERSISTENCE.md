# MyStore Promotional Poster Template Persistence (Phase 5)

## SQLite Schema (`DatabaseHelper` v21)
Added `TABLE_SAVED_POSTERS = "saved_posters"` storing:
- `id`, `product_id`, `title`, `style_id`, `background_asset_id`, `preserved_bg_path`, `product_image_path`
- `aspect_ratio`, `canvas_width`, `canvas_height`, `rtl`
- `elements_json` (JSON-serialized `PosterElement` list), `updated_at`

No full-resolution bitmaps are stored in SQLite.

## Background Asset Preservation (`SavedPosterDao`)
When saving a poster with a background image, `SavedPosterDao.preserveBackgroundAsset(...)` copies the referenced background into `filesDir/poster_saved_assets/<assetId>.png` and records `preserved_bg_path`, ensuring saved posters continue rendering even if the background is later removed from the library.
