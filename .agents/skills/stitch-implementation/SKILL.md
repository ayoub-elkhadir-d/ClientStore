---
name: stitch-implementation
description: >-
  Implement Stitch designs as native Android Java/XML screens while preserving
  existing functionality. Use when building or updating screens from
  STITCH_SCREEN_INVENTORY.md.
---

# Stitch Screen Implementation

## Workflow
1. Read only the target screen entry (`S-01`–`S-14`) in `STITCH_SCREEN_INVENTORY.md` instead of re-scanning HTML files.
2. Map Stitch design elements to existing project resources:
   - Colors: `stitch_*` tokens in `res/values/colors.xml` and `res/values-night/colors.xml`.
   - Typography & Components: `res/values/styles_stitch.xml`.
   - Reusable Blocks: `view_kpi_card.xml`, `view_empty_state.xml`, `bg_kpi_*.xml`, `bg_status_pill_*.xml`.
3. Implement XML layout and Java controller (`BaseActivity` or `Fragment` + `RecyclerView.Adapter`).
4. Preserve all existing features, listeners, validation, and data flows.

## Locale & Formatting
- App UI uses Arabic RTL (`ar`) and `د.م`.
- Isolate `dir="ltr"` and `DH` strictly to the Moroccan A4 `FACTURE` canvas/PDF renderer.

## Verification
- Run `:app:assembleDebug` (and layout/unit tests if applicable) to confirm zero missing resources or regressions.
