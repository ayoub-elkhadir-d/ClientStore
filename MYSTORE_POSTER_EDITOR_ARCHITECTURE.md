# MyStore Promotional Poster Editor Architecture (Phase 5)

## Core Model (`PosterDocument` & `PosterElement`)
- `PosterDocument` stores `styleId`, `backgroundAssetId`, `preservedBackgroundPath`, `productImagePath`, `aspectRatio`, `canvasWidth`, `canvasHeight`, `rtl`, and ordered `PosterElement` items (`IMAGE`, `TITLE`, `SUBTITLE`, `PRICE`, `BADGE`, `FOOTER`).
- Each `PosterElement` stores normalized coordinates (`x`, `y`, `widthRatio`, `heightRatio` in `0..1`), `scale`, `rotationDeg`, `zOrder`, `visible`, `fontSizeSp`, `minFontSizeSp`, `colorOverride`, `alignment`, and image composition flags (`shadowEnabled`, `outlineEnabled`, `glowEnabled`).

## Interactive Editor (`PosterEditorActivity`)
- **Canvas Interaction**: Hit-testing by Z-order, touch drag repositioning with horizontal center-snap guide (`0.50f`), and dashed selection bounding box + center alignment guides rendered by `PosterDocumentRenderer`.
- **Toolbar & Controls**: Undo/Redo stacks (`ArrayDeque<PosterDocument>`), Reset to Template (`templateBaseline.copy()`), Style Gallery launcher, Background Browser launcher, Aspect Ratio cycler (`4:5`, `1:1`, `16:9`, `9:16`), Layer chips, Scale slider, Image FX (`Shadow`, `Outline`, `Glow`, `↻ 15°`), Text editor & color cycler, and SQLite Save.
