package com.client.mystore.poster.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Catalog of 15 distinct, professionally composed promotional poster styles.
 */
public final class PosterStyleCatalog {

    private static final List<PosterStyle> STYLES = new ArrayList<>();

    static {
        STYLES.add(new PosterStyle(
                "minimal_clean", "Minimal Clean", "Minimaliste Épuré", "بسيط وأنيق",
                "General, Fashion, Home", PosterConfig.RATIO_PORTRAIT, false,
                PosterStyle.LayoutArchetype.MINIMAL_SWISS, PosterStyle.PriceStyle.MINIMAL_TEXT,
                "sans-serif-light", false, false,
                0xFFFAFAFA, 0xFFF1F5F9, 0xFF0F172A, 0xFF64748B, 0xFF0F172A, 0xFF64748B, 0xFFFFFFFF));

        STYLES.add(new PosterStyle(
                "modern_blue", "Modern Blue", "Bleu Moderne", "أزرق عصري",
                "All Products, Retail", PosterConfig.RATIO_PORTRAIT, false,
                PosterStyle.LayoutArchetype.MODERN_BLUE_WAVE, PosterStyle.PriceStyle.PILL,
                "sans-serif", false, false,
                0xFFEFF6FF, 0xFFDBEAFE, 0xFF2563EB, 0xFF1D4ED8, 0xFF0F172A, 0xFF475569, 0xFFFFFFFF));

        STYLES.add(new PosterStyle(
                "luxury_black_gold", "Luxury Black & Gold", "Luxe Noir & Or", "فاخر أسود وذهبي",
                "Jewelry, Watches, Perfume", PosterConfig.RATIO_PORTRAIT, true,
                PosterStyle.LayoutArchetype.LUXURY_FRAME, PosterStyle.PriceStyle.LUXURY_TAG,
                "serif", true, false,
                0xFF0B0B0F, 0xFF1A1814, 0xFFD4AF37, 0xFFF5D77F, 0xFFF8FAFC, 0xFFD6C79C, 0xFF18181B));

        STYLES.add(new PosterStyle(
                "elegant_white", "Elegant White", "Blanc Élégant", "أبيض راقٍ",
                "Beauty, Bridal, Decor", PosterConfig.RATIO_PORTRAIT, false,
                PosterStyle.LayoutArchetype.ELEGANT_ARCH, PosterStyle.PriceStyle.OUTLINE_BOX,
                "serif", false, false,
                0xFFFFFFFF, 0xFFF8FAFC, 0xFF334155, 0xFF94A3B8, 0xFF1E293B, 0xFF64748B, 0xFFF8FAFC));

        STYLES.add(new PosterStyle(
                "dark_technology", "Dark Technology", "Technologie Sombre", "تقنية داكنة",
                "Electronics, Gadgets, Gaming", PosterConfig.RATIO_SQUARE, true,
                PosterStyle.LayoutArchetype.DARK_TECH_HUD, PosterStyle.PriceStyle.DARK_CAPSULE,
                "monospace", true, false,
                0xFF060B19, 0xFF0F172A, 0xFF38BDF8, 0xFF818CF8, 0xFFF8FAFC, 0xFF94A3B8, 0xFF1E293B));

        STYLES.add(new PosterStyle(
                "soft_beige", "Soft Beige", "Beige Doux", "بيج ناعم",
                "Home, Ceramics, Apparel", PosterConfig.RATIO_PORTRAIT, false,
                PosterStyle.LayoutArchetype.SOFT_EDITORIAL, PosterStyle.PriceStyle.OUTLINE_BOX,
                "serif", false, false,
                0xFFFAF6F0, 0xFFEFE6D8, 0xFF8B5E34, 0xFFC29B70, 0xFF3E2723, 0xFF795548, 0xFFFFFBF5));

        STYLES.add(new PosterStyle(
                "natural_green", "Natural Green", "Vert Naturel", "أخضر طبيعي",
                "Organic, Skincare, Food", PosterConfig.RATIO_PORTRAIT, false,
                PosterStyle.LayoutArchetype.BOTANICAL_SPLIT, PosterStyle.PriceStyle.PILL,
                "sans-serif", false, false,
                0xFFECFDF5, 0xFFD1FAE5, 0xFF059669, 0xFF047857, 0xFF064E3B, 0xFF047857, 0xFFFFFFFF));

        STYLES.add(new PosterStyle(
                "fashion_editorial", "Fashion Editorial", "Éditorial Mode", "مجلة أزياء",
                "Clothing, Shoes, Accessories", PosterConfig.RATIO_PORTRAIT, false,
                PosterStyle.LayoutArchetype.MAGAZINE_COVER, PosterStyle.PriceStyle.MINIMAL_TEXT,
                "serif", true, true,
                0xFFF5F5F4, 0xFFE7E5E4, 0xFF1C1917, 0xFFDC2626, 0xFF1C1917, 0xFF57534E, 0xFFFFFFFF));

        STYLES.add(new PosterStyle(
                "beauty_premium", "Beauty Premium", "Beauté Premium", "تجميل فاخر",
                "Cosmetics, Skincare, Perfume", PosterConfig.RATIO_PORTRAIT, false,
                PosterStyle.LayoutArchetype.BEAUTY_GLOW, PosterStyle.PriceStyle.PILL,
                "sans-serif-light", false, false,
                0xFFFFF1F2, 0xFFFCE7F3, 0xFFBE185D, 0xFFF472B6, 0xFF4C0519, 0xFF9D174D, 0xFFFFFFFF));

        STYLES.add(new PosterStyle(
                "food_promotion", "Food Promotion", "Promo Alimentation", "عروض الطعام",
                "Food, Drinks, Bakery", PosterConfig.RATIO_SQUARE, false,
                PosterStyle.LayoutArchetype.FOOD_BANNER, PosterStyle.PriceStyle.CIRCLE_BURST,
                "sans-serif-condensed", true, true,
                0xFFFFF7ED, 0xFFFFEDD5, 0xFFEA580C, 0xFFDC2626, 0xFF431407, 0xFF9A3412, 0xFFFFFFFF));

        STYLES.add(new PosterStyle(
                "electronics_showcase", "Electronics Showcase", "Vitrine Électronique", "عرض الإلكترونيات",
                "Phones, Laptops, Audio", PosterConfig.RATIO_LANDSCAPE, true,
                PosterStyle.LayoutArchetype.ELECTRONICS_SPEC, PosterStyle.PriceStyle.DARK_CAPSULE,
                "sans-serif", true, false,
                0xFF0F172A, 0xFF1E293B, 0xFF22D3EE, 0xFF3B82F6, 0xFFF8FAFC, 0xFFCBD5E1, 0xFF1E293B));

        STYLES.add(new PosterStyle(
                "colorful_sale", "Colorful Sale", "Soldes Colorés", "تخفيضات ملونة",
                "Flash Sales, Discounts", PosterConfig.RATIO_SQUARE, false,
                PosterStyle.LayoutArchetype.SALE_BURST, PosterStyle.PriceStyle.CIRCLE_BURST,
                "sans-serif-condensed", true, true,
                0xFFFEF08A, 0xFFFDBA74, 0xFFDC2626, 0xFF7C3AED, 0xFF1E1B4B, 0xFF4338CA, 0xFFFFFFFF));

        STYLES.add(new PosterStyle(
                "product_studio", "Product Studio", "Studio Produit", "استوديو المنتج",
                "All Categories", PosterConfig.RATIO_PORTRAIT, false,
                PosterStyle.LayoutArchetype.STUDIO_SPOTLIGHT, PosterStyle.PriceStyle.PILL,
                "sans-serif", false, false,
                0xFFE2E8F0, 0xFFF8FAFC, 0xFF1E40AF, 0xFF60A5FA, 0xFF0F172A, 0xFF475569, 0xFFFFFFFF));

        STYLES.add(new PosterStyle(
                "geometric_modern", "Geometric Modern", "Géométrique Moderne", "هندسي عصري",
                "Sports, Accessories, Tech", PosterConfig.RATIO_SQUARE, false,
                PosterStyle.LayoutArchetype.GEOMETRIC_BLOCKS, PosterStyle.PriceStyle.RIBBON,
                "sans-serif", true, false,
                0xFFEEF2FF, 0xFFE0E7FF, 0xFF4F46E5, 0xFF06B6D4, 0xFF1E1B4B, 0xFF4338CA, 0xFFFFFFFF));

        STYLES.add(new PosterStyle(
                "seasonal_promotion", "Seasonal Promotion", "Offre Saisonnière", "عروض موسمية",
                "Seasonal, Gifts, Events", PosterConfig.RATIO_PORTRAIT, true,
                PosterStyle.LayoutArchetype.SEASONAL_RIBBON, PosterStyle.PriceStyle.RIBBON,
                "serif", false, true,
                0xFF1E1B4B, 0xFF312E81, 0xFFF59E0B, 0xFFEC4899, 0xFFF8FAFC, 0xFFE0E7FF, 0xFF312E81));
    }

    private PosterStyleCatalog() {
    }

    public static List<PosterStyle> getAll() {
        return Collections.unmodifiableList(STYLES);
    }

    public static PosterStyle getById(String id) {
        if (id != null) {
            for (PosterStyle style : STYLES) {
                if (style.id.equals(id)) {
                    return style;
                }
            }
        }
        return STYLES.get(0);
    }

    /**
     * Suggests a more suitable style when the current style's aspect ratio or layout
     * cannot comfortably fit dense content.
     */
    public static PosterStyle suggestForDensity(PosterStyle current, int densityScore) {
        if (current != null && PosterConfig.RATIO_LANDSCAPE.equals(current.defaultAspectRatio) && densityScore >= 8) {
            return getById("modern_blue");
        }
        if (densityScore >= 9) {
            return getById("product_studio");
        }
        return current != null ? current : STYLES.get(0);
    }
}
