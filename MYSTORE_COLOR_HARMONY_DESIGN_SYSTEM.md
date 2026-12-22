# MyStore Unified Color Harmony & Design System

## 1. Surface Hierarchy (Independent Light & Dark Palettes)

| Role | Light Mode Token | Light Hex | Dark Mode Token | Dark Hex |
|---|---|---|---|---|
| **Main Page Background** | `@color/background` / `@color/stitch_surface` | `#F8FAFC` | `@color/background` / `@color/stitch_surface` | `#111315` (Neutral Charcoal, no blue cast) |
| **Secondary / Input Surface** | `@color/surface_variant` / `@color/stitch_surface_container_low` | `#F1F5F9` | `@color/surface_variant` / `@color/stitch_surface_container_low` | `#16181C` |
| **Primary Card / Navigation Surface** | `@color/surface` / `@color/stitch_surface_container` | `#FFFFFF` | `@color/surface` / `@color/stitch_surface_container` | `#1B1E23` |
| **Elevated Card / Control Surface** | `@color/surface_elevated` / `@color/stitch_surface_container_high` | `#FFFFFF` | `@color/surface_elevated` / `@color/stitch_surface_container_high` | `#24282F` |
| **Borders & Dividers** | `@color/card_stroke` / `@color/stitch_outline_variant` | `#E2E8F0` | `@color/card_stroke` / `@color/stitch_outline_variant` | `#2E333B` |

## 2. Typography & Theme Accent Roles
- **Primary Text:** `@color/text_primary` (`#0F172A` Light / `#FFFFFF` Dark)
- **Secondary Text:** `@color/text_secondary` (`#64748B` Light / `#BDBDBD` Dark)
- **Theme Accent Text:** `?attr/themePrimaryText` (adapts per theme and Light/Dark mode so labels on cards/buttons always meet contrast requirements)
- **Header Subtitle:** `#CCFFFFFF` (80% white on all theme gradient headers, preventing dark-on-dark subtitle loss in Monochrome Dark)
- **Active Theme Identity:** `?attr/themePrimary`, `?attr/themePrimaryDark`, `?attr/themeIconAccent`, `?attr/themeButtonSecondaryBackground`, `?attr/themeTabActiveBackground`

## 3. Why Neutral Charcoal (`#111315`) Replaced Navy (`#0F172A`)
Previously, `stitch_surface` in `values-night/colors.xml` was `#0F172A` (dark navy blue) while `background` was `#121212`. Screens using `stitch_surface` displayed a noticeable dark blue canvas that clashed with **Emerald Green**, **Royal Violet**, **Terracotta**, **Ruby**, and **Monochrome** headers. Unifying all Dark Mode background tokens to neutral charcoal (`#111315` / `#16181C` / `#1B1E23` / `#24282F`) ensures every one of the 8 theme presets harmonizes cleanly.
