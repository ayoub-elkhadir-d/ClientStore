# MyStore – Background Removal Tests

## Automated Unit Tests
- `:app:testDebugUnitTest --tests com.client.mystore.poster.CutoutRefinementHelperTest`: **2 passed, 0 skipped, 0 failed**.
  - Verified tight subject bounding-box calculation ignoring transparent margins/noise (`alpha <= 14`) and `null` return for fully transparent images.

## On-Device ADB Verification (`R92WC0ZV05Z`, `SM_A055F`)
- `:app:assembleDebug`: **PASSED**.
- Tested `ProductCutoutActivity` on real busy-background product image (`prod_4677ea78-4a30-4e5a-8235-8bf06cee9513_orig.webp`, reflective teapot on desk with laptop & cables):
  - **Processing Time:** `3258 ms` off main thread (`1200px` sampled `ARGB_8888`).
  - **Output:** `950×1055` transparent PNG (`43_cutout_after_transparent.png`), cleanly preserving hollow handle & curved spout on checkerboard preview.
  - **Before/After Toggle:** Verified switching back to original photo (`44_cutout_before_original.png`) without modifying the original product file.
