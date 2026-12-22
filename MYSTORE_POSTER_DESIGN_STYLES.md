# MyStore Promotional Poster Design Styles (Phase 5)

## 15 Distinct Styles (`PosterStyleCatalog`)
Each style defines a distinct layout archetype, typography family, price badge style, color palette, aspect ratio, and overlap policy:

1. **Minimal Clean (`minimal_clean`)** — `MINIMAL_SWISS`, `sans-serif-light`, `MINIMAL_TEXT`, Light (`4:5`)
2. **Modern Blue (`modern_blue`)** — `MODERN_BLUE_WAVE`, `sans-serif`, `PILL`, Light (`4:5`)
3. **Luxury Black & Gold (`luxury_black_gold`)** — `LUXURY_FRAME`, `serif` uppercase, `LUXURY_TAG`, Dark (`4:5`)
4. **Elegant White (`elegant_white`)** — `ELEGANT_ARCH`, `serif`, `OUTLINE_BOX`, Light (`4:5`)
5. **Dark Technology (`dark_technology`)** — `DARK_TECH_HUD`, `monospace` uppercase, `DARK_CAPSULE`, Dark (`1:1`)
6. **Soft Beige (`soft_beige`)** — `SOFT_EDITORIAL` split-side, `serif`, `OUTLINE_BOX`, Light (`4:5`)
7. **Natural Green (`natural_green`)** — `BOTANICAL_SPLIT` split-side, `sans-serif`, `PILL`, Light (`4:5`)
8. **Fashion Editorial (`fashion_editorial`)** — `MAGAZINE_COVER`, `serif` uppercase, `MINIMAL_TEXT`, Light (`4:5`)
9. **Beauty Premium (`beauty_premium`)** — `BEAUTY_GLOW`, `sans-serif-light`, `PILL`, Light (`4:5`)
10. **Food Promotion (`food_promotion`)** — `FOOD_BANNER`, `sans-serif-condensed` uppercase, `CIRCLE_BURST`, Light (`1:1`)
11. **Electronics Showcase (`electronics_showcase`)** — `ELECTRONICS_SPEC` landscape, `sans-serif` uppercase, `DARK_CAPSULE`, Dark (`16:9`)
12. **Colorful Sale (`colorful_sale`)** — `SALE_BURST`, `sans-serif-condensed` uppercase, `CIRCLE_BURST`, Light (`1:1`)
13. **Product Studio (`product_studio`)** — `STUDIO_SPOTLIGHT`, `sans-serif`, `PILL`, Light (`4:5`)
14. **Geometric Modern (`geometric_modern`)** — `GEOMETRIC_BLOCKS`, `sans-serif` uppercase, `RIBBON`, Light (`1:1`)
15. **Seasonal Promotion (`seasonal_promotion`)** — `SEASONAL_RIBBON`, `serif`, `RIBBON`, Dark (`4:5`)

## Visual Gallery (`PosterTemplateGalleryActivity`)
Displays all 15 styles in a 2-column grid (`PosterTemplateAdapter`) with live-rendered previews, localized style names (EN/FR/AR), suitable categories, aspect ratios, and Light/Dark character badges.

## Captured Screenshots (`test-artifacts/screenshots/`)
- `49_poster_editor.png` — Interactive Poster Editor
- `50_style_gallery_1.png`, `51_style_gallery_2.png` — Visual Style Gallery showing distinct templates
- `52_style_applied_1.png`, `53_style_applied_2.png` — Applied styles in Editor
