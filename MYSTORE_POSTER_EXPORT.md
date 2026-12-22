# MyStore Promotional Poster Export (Phase 6)

## Architecture (`PosterExportEngine` & `PosterMediaSaver`)
- Renders directly from `PosterDocument` off the main thread (`AppExecutors.getInstance().io()`) using `PosterDocumentRenderer.render(..., fullMaxPx, null, false)` — never a screen screenshot.
- Recycles temporary bitmaps in `finally` blocks and guards against `OutOfMemoryError` and invalid dimensions (`< 480px`).

## Supported Formats & Resolutions
- **Formats**: `PNG` (lossless, `100`), `JPEG` (`95`), `WebP` (`92`, `WEBP_LOSSY` on API 30+).
- **Presets**:
  - `WHATSAPP` (preserves current aspect ratio at high resolution, e.g. `1080×1350`)
  - `SQUARE_1_1` (`1080×1080`)
  - `PORTRAIT_4_5` (`1080×1350`)
  - `LANDSCAPE_16_9` (`1280×720`)
- **Upscale Guard**: `PosterExportEngine.isTinySourceUpscale(...)` warns via `tv_export_upscale_warn` when a product image `< 300px` is upscaled `> 2.5x`.

## Storage Behavior
- Saves to `Pictures/MyStore Posters` via `MediaStore.Images.Media` (`IS_PENDING`, scoped storage on Android 10+ with no extra storage permission) or `Environment.getExternalStoragePublicDirectory(DIRECTORY_PICTURES)/MyStore Posters` with unique filename collision handling on older versions.
- Uses `MyStore_Poster_<sanitizedTitle>_<timestamp>.<ext>` to avoid overwriting unrelated images.
