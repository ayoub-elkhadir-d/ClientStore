# MyStore – Product Background Removal

## Architecture & Processing Engine
- **Engine:** On-device **Google ML Kit Subject Segmentation** (`com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1`) wrapped behind the replaceable Java interface [BackgroundRemovalService.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/poster/cutout/BackgroundRemovalService.java) and implemented in [MlKitBackgroundRemovalService.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/poster/cutout/MlKitBackgroundRemovalService.java).
- **Model Requirements:** On-device via Google Play Services (no cloud upload, no API keys, works offline once model is cached).
- **Workflow ([ProductCutoutActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/poster/ui/ProductCutoutActivity.java)):**
  - Supports **Existing Product Image** or **Choose Another Image** (`ActivityResultContracts.GetContent("image/*")`).
  - Decodes with `inSampleSize` (`MAX_DIM = 1200`) and corrects EXIF orientation (`ExifInterface`) off the main thread.
  - Saves transparent `ARGB_8888` PNGs to `filesDir/poster_cutouts/` without modifying or overwriting the original product image.
  - Provides **Before/After comparison** on a checkerboard canvas, **Retry**, **Use Original**, and **Accept Result**.
