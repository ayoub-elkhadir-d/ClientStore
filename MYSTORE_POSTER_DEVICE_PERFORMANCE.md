# MyStore Promotional Poster Device & Performance Report (Phase 7)

## Test Device
- **Model**: Samsung Galaxy A05 (`SM-A055F`)
- **Serial**: `R92WC0ZV05Z`
- **Android Version**: Android 14 (API 34)
- **Screen**: `720×1600`

## Measured Memory & Runtime Observations (`dumpsys meminfo com.client.mystore`)
- **Native Heap**: `47,580 KB` (~46.5 MB)
- **Dalvik Heap**: `11,196 KB` (~10.9 MB)
- **TOTAL RSS**: `224,992 KB` (~219.7 MB)
- **Crash / Fatal Exceptions in Logcat (`AndroidRuntime:E`)**: **0** across all Phase 4–7 poster flows.
- **Rendering & Export**: Full-resolution rendering (`1080×1350`, `1080×1080`, `1280×720`) executes off the main thread via `AppExecutors.getInstance().io()` with progress indicator (`pb_export_rendering`) and immediate bitmap recycling in `PosterExportEngine` and `PosterDocumentRenderer`.
- **Offline Resilience**: All 100 studio backgrounds are generated/cached locally via `StudioBackgroundRenderer` + SQLite (`poster_backgrounds`), requiring zero network access.
