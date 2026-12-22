# MyStore – Image Cutout Quality

## Edge Refinement ([CutoutRefinementHelper.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/poster/cutout/CutoutRefinementHelper.java))
- **Confidence Mask Smoothstep Ramp (`[0.16 .. 0.80]`):** Preserves semi-transparent and fine details (e.g., thin handles, glass edges, accessories) while zeroing low-confidence background noise.
- **Boundary-Only 3×3 Alpha Smoothing:** Smooths alpha only on edge transition pixels (`8 < alpha < 248`) so interior product RGB sharpness is untouched.
- **Subject-Bounds Cropping:** `calculateSubjectBounds(...)` trims transparent margins and adds balanced 4% transparent padding while preserving aspect ratio.

## Supported Formats & Quality Limitations
- **Supported Formats:** JPEG, PNG, WebP, AVIF input; `ARGB_8888` transparent PNG output.
- **Known Limitations:** Extremely low-contrast white-on-white or dark-on-dark scenes, or devices without Play Services ML Kit model cache while offline, may not isolate cleanly — in those cases `ProductCutoutActivity` preserves the original image and lets the user **Retry**, **Choose Another Image**, or **Use Original**.
