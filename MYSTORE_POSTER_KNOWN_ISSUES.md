# MyStore Promotional Poster System — Known Issues & Notes (Phase 7)

1. **Pre-existing Unrelated Unit Test Failure**:
   - `ProductModelTest.testThemeManager10ThemesDefinition` fails (`expected:<10> but was:<8>`) in `:app:testDebugUnitTest`. This is unrelated to the Promotional Poster System (`com.client.mystore.poster.*`: **16/16 passing**).
2. **`org.json` in Local JVM Unit Tests**:
   - `PosterElement.toJson()` / `PosterDocument.toElementsJson()` rely on `org.json.JSONObject` / `JSONArray`, which are stubbed in local JVM unit tests and verified via on-device `SavedPosterDao` persistence instead.
3. **Tiny Source Product Images**:
   - Low-resolution product photos (`< 300px`) are never blocked from export, but display `poster_export_upscale_warn` in `PosterExportActivity` when exported at `1080px+`.
4. **WhatsApp Direct Intent Availability**:
   - When neither `com.whatsapp` nor `com.whatsapp.w4b` is installed on a device, tapping WhatsApp displays `poster_export_whatsapp_missing` and falls back to the Android Sharesheet.
