package com.client.mystore.poster.model;

/**
 * Defines a distinct promotional poster design style with its own layout archetype,
 * typography, visual hierarchy, spacing, color palette, and overlap rules.
 */
public class PosterStyle {

    public enum LayoutArchetype {
        MINIMAL_SWISS,
        MODERN_BLUE_WAVE,
        LUXURY_FRAME,
        ELEGANT_ARCH,
        DARK_TECH_HUD,
        SOFT_EDITORIAL,
        BOTANICAL_SPLIT,
        MAGAZINE_COVER,
        BEAUTY_GLOW,
        FOOD_BANNER,
        ELECTRONICS_SPEC,
        SALE_BURST,
        STUDIO_SPOTLIGHT,
        GEOMETRIC_BLOCKS,
        SEASONAL_RIBBON
    }

    public enum PriceStyle {
        MINIMAL_TEXT,
        PILL,
        RIBBON,
        OUTLINE_BOX,
        CIRCLE_BURST,
        LUXURY_TAG,
        DARK_CAPSULE
    }

    public final String id;
    public final String displayNameEn;
    public final String displayNameFr;
    public final String displayNameAr;
    public final String suitableCategories;
    public final String defaultAspectRatio;
    public final boolean darkCharacter;
    public final LayoutArchetype archetype;
    public final PriceStyle priceStyle;
    public final String fontFamily;
    public final boolean uppercaseTitle;
    public final boolean allowIntentionalBadgeOverlap;
    public final int bgTopColor;
    public final int bgBottomColor;
    public final int accentColor;
    public final int secondaryColor;
    public final int textColor;
    public final int mutedTextColor;
    public final int surfaceColor;

    public PosterStyle(
            String id,
            String displayNameEn,
            String displayNameFr,
            String displayNameAr,
            String suitableCategories,
            String defaultAspectRatio,
            boolean darkCharacter,
            LayoutArchetype archetype,
            PriceStyle priceStyle,
            String fontFamily,
            boolean uppercaseTitle,
            boolean allowIntentionalBadgeOverlap,
            int bgTopColor,
            int bgBottomColor,
            int accentColor,
            int secondaryColor,
            int textColor,
            int mutedTextColor,
            int surfaceColor) {
        this.id = id;
        this.displayNameEn = displayNameEn;
        this.displayNameFr = displayNameFr;
        this.displayNameAr = displayNameAr;
        this.suitableCategories = suitableCategories;
        this.defaultAspectRatio = defaultAspectRatio;
        this.darkCharacter = darkCharacter;
        this.archetype = archetype;
        this.priceStyle = priceStyle;
        this.fontFamily = fontFamily;
        this.uppercaseTitle = uppercaseTitle;
        this.allowIntentionalBadgeOverlap = allowIntentionalBadgeOverlap;
        this.bgTopColor = bgTopColor;
        this.bgBottomColor = bgBottomColor;
        this.accentColor = accentColor;
        this.secondaryColor = secondaryColor;
        this.textColor = textColor;
        this.mutedTextColor = mutedTextColor;
        this.surfaceColor = surfaceColor;
    }

    public String getLocalizedName(String langCode) {
        if ("ar".equalsIgnoreCase(langCode)) return displayNameAr;
        if ("fr".equalsIgnoreCase(langCode)) return displayNameFr;
        return displayNameEn;
    }
}
