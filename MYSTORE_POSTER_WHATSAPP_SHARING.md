# MyStore Promotional Poster WhatsApp Sharing (Phase 6)

## Secure Sharing (`PosterShareHelper` & `PosterExportActivity`)
- Uses `FileProvider` (`com.client.mystore.fileprovider`) over `cache/shared_images/` to generate a `content://` URI with `Intent.FLAG_GRANT_READ_URI_PERMISSION` (never `file://` URIs).
- `AndroidManifest.xml` declares `<queries>` for `com.whatsapp` and `com.whatsapp.w4b` (WhatsApp Business) for Android 11+ package visibility.

## User Flow (No Automatic Sending)
1. User previews the rendered poster in `PosterExportActivity` and optionally edits the pre-filled message (`Product Name`, `Price`, `Description`, `Store Name & Phone`).
2. Tapping **WhatsApp** targets `com.whatsapp` / `com.whatsapp.w4b` if installed, opening WhatsApp's recipient/group picker so the user reviews and confirms before sending.
3. If WhatsApp is not installed, displays `poster_export_whatsapp_missing` and falls back to the Android Sharesheet (`Intent.createChooser`).
4. Tapping **Share** opens the Android Sharesheet directly.
5. Tapping **Back to Edit** returns to `PosterEditorActivity` without losing any edits.
