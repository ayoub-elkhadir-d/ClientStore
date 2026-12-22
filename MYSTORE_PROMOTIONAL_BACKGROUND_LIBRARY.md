# MyStore – Promotional Background Library

## Actual Usable Backgrounds
- **Total Verified Usable Backgrounds:** **100** (5 per category across 20 categories).
- **Resolution & Format:** `1080×1350` (`4:5` portrait) WebP full-resolution images + `270×338` WebP thumbnails stored in `filesDir/poster_backgrounds/` (never as SQLite BLOBs).
- **Categories (5 each = 100):**
  1. Minimal White (`5`)
  2. Minimal Dark (`5`)
  3. Luxury Black and Gold (`5`)
  4. Blue Modern (`5`)
  5. Green Natural (`5`)
  6. Warm Beige (`5`)
  7. Technology (`5`)
  8. Electronics (`5`)
  9. Fashion (`5`)
  10. Beauty and Cosmetics (`5`)
  11. Food and Drinks (`5`)
  12. Home and Furniture (`5`)
  13. Jewelry and Accessories (`5`)
  14. Sports (`5`)
  15. Seasonal Promotions (`5`)
  16. Discount and Special Offers (`5`)
  17. Studio Product Display (`5`)
  18. Abstract Geometric (`5`)
  19. Soft Gradients (`5`)
  20. Neutral Textures (`5`)

## Offline Behavior & Browser UI
- Starter pack of **20 backgrounds** (1 per category) is materialized on first launch; **"Download All"** generates/verifies all **100** assets with live progress bar and offline availability (`متاحة دون إنترنت`).
- [BackgroundBrowserActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/poster/ui/BackgroundBrowserActivity.java) provides search, `All / Downloaded / Favorites / Recent` filters, 20 category chips, Glide thumbnail caching, and safe deletion (blocked if `is_used_in_poster == 1`).
- Screenshots captured on `R92WC0ZV05Z`: `39_bg_browser_initial.png` (`20 / 100`), `40_bg_browser_100_downloaded.png` (batch progress `23 / 100`), `41_bg_browser_100_complete.png` (`100 / 100`), `42_bg_browser_scrolled.png`.
