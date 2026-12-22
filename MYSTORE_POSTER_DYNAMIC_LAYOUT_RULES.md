# MyStore Promotional Poster Dynamic Layout Rules (Phase 4)

## Non-Overlapping Zone Architecture (`PosterLayoutEngine`)
`PosterLayoutEngine.compute(...)` divides the canvas into five non-overlapping `RectF` zones:
1. `headerRect` — Store name/logo & promotional badges.
2. `imageRect` — Product image (centered & scaled by `cfg.imageScale`).
3. `textRect` — Title, custom headline/subtitle, and selected attribute/service chips.
4. `priceRect` — Selling price, optional previous price strikethrough, and validated discount badge.
5. `footerRect` — Custom CTA, store phone, and store address.

## Aspect Ratios
- **4:5 Portrait (`1080 × 1350`)** & **1:1 Square (`1080 × 1080`)**: Vertical stacked zones (`imageRatio = 0.56f` normal, `0.48f` compact).
- **16:9 Landscape (`1280 × 720`)**: Side-by-side split (`splitX = 0.46 * w`) with `imageRect` on the left and `textRect`/`priceRect` stacked on the right.

## Density Adaptation & Overflow Warning
- `densityScore` sums active feature/service/promo counts plus title/description length bonuses.
- `compactMode` activates at `densityScore >= 6`, reducing `titleScale` (`0.86f`), `bodyScale` (`0.88f`), and `imageRatio`.
- `overflowWarning` triggers at `densityScore >= 11` (or `>= 8` in `16:9` landscape), surfacing `tv_wizard_overflow_warn` in `PosterWizardActivity`.
