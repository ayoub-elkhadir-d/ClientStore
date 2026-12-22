# MyStore Promotional Poster Layout & Overlap Validation (Phase 5)

## `PosterLayoutValidator`
Validates every visible `PosterElement` in a `PosterDocument`:
1. **Safe-Area Margins**: Enforces `SAFE_MARGIN_RATIO = 0.04f` on all four sides; flags `CANVAS_OVERFLOW_SAFE_MARGIN` if violated.
2. **Minimum Readable Font Size**: Enforces `MIN_READABLE_SP = 11f` (or `element.minFontSizeSp` if higher) on all non-image elements; flags `FONT_BELOW_MINIMUM`.
3. **Pairwise Collision Detection**: Checks bounding-box intersection (`rectsOverlap`) across all visible elements, flagging `COLLISION_<TYPE>_<TYPE>`.
4. **Intentional Overlap Policy**: `BADGE` + `IMAGE` overlap is permitted **only** when `style.allowIntentionalBadgeOverlap == true` (e.g., `Fashion Editorial`, `Food Promotion`, `Colorful Sale`, `Seasonal Promotion`).

## Adaptive Composition (`PosterTemplateFactory`)
- Adapts image box proportions automatically for wide (`ratio > 1.35`), tall (`ratio < 0.75`), and square product images.
- `PosterStyleCatalog.suggestForDensity(...)` suggests a higher-capacity template (`modern_blue` / `product_studio`) directly from the editor's validation warning banner.
