package com.client.mystore.poster.bg;

import com.client.mystore.poster.model.PosterBackground;

import java.util.ArrayList;
import java.util.List;

/**
 * Curated catalog of 100 original, commercial-safe promotional studio backgrounds
 * (5 distinct designs across each of the 20 categories).
 */
public final class PosterBackgroundCatalog {

    public static final String SOURCE_STUDIO = "MyStore Studio Original";
    public static final String AUTHOR_STUDIO = "MyStore Design System";
    public static final String LICENSE_ORIGINAL = "Original App Asset — Commercial & Offline Use Permitted";

    private PosterBackgroundCatalog() {
    }

    public static List<PosterBackground> buildInitialCatalog() {
        List<PosterBackground> list = new ArrayList<>(100);

        // 1. Minimal White (5)
        add(list, "mw_01", "Pure Porcelain", "Porcelaine Pure", "أبيض نقي", PosterBackground.CAT_MINIMAL_WHITE, "#FFFFFF,#F8FAFC,#E2E8F0", "#FFFFFF|#F8FAFC|#EEF2F6|#CBD5E1|STUDIO_SPOT");
        add(list, "mw_02", "Soft Gallery Arch", "Arche Galerie", "قوس المعرض", PosterBackground.CAT_MINIMAL_WHITE, "#FAFAFA,#F1F5F9,#E2E8F0", "#FFFFFF|#F1F5F9|#E2E8F0|#94A3B8|ARCH_PODIUM");
        add(list, "mw_03", "Daylight Halo", "Halo Lumière", "هالة النهار", PosterBackground.CAT_MINIMAL_WHITE, "#FFFFFF,#F3F4F6,#E5E7EB", "#FFFFFF|#F9FAFB|#F3F4F6|#D1D5DB|RADIAL_LUX");
        add(list, "mw_04", "Clean Frame White", "Cadre Épuré", "إطار أبيض هادئ", PosterBackground.CAT_MINIMAL_WHITE, "#FCFCFD,#F1F5F9,#CBD5E1", "#FFFFFF|#F8FAFC|#F1F5F9|#94A3B8|MINIMAL_FRAME");
        add(list, "mw_05", "Silk Mist Wave", "Brume de Soie", "موجة حريرية", PosterBackground.CAT_MINIMAL_WHITE, "#FFFFFF,#F0F4F8,#E2E8F0", "#FFFFFF|#F8FAFC|#EDF2F7|#CBD5E1|SOFT_WAVE");

        // 2. Minimal Dark (5)
        add(list, "md_01", "Obsidian Spotlight", "Projecteur Obsidienne", "إضاءة داكنة", PosterBackground.CAT_MINIMAL_DARK, "#0F172A,#1E293B,#334155", "#0B1120|#111827|#1E293B|#475569|STUDIO_SPOT");
        add(list, "md_02", "Carbon Stage", "Scène Carbone", "منصة كربون", PosterBackground.CAT_MINIMAL_DARK, "#111827,#1F2937,#374151", "#090D16|#111827|#1F2937|#6B7280|ARCH_PODIUM");
        add(list, "md_03", "Midnight Slate", "Ardoise Minuit", "رمادي ليلي", PosterBackground.CAT_MINIMAL_DARK, "#0F172A,#1E293B,#020617", "#020617|#0F172A|#1E293B|#38BDF8|DIAGONAL_GLOW");
        add(list, "md_04", "Graphite Frame", "Cadre Graphite", "إطار غرافيت", PosterBackground.CAT_MINIMAL_DARK, "#18181B,#27272A,#3F3F46", "#18181B|#27272A|#18181B|#52525B|MINIMAL_FRAME");
        add(list, "md_05", "Charcoal Mist", "Brume Charbon", "ضباب فحمي", PosterBackground.CAT_MINIMAL_DARK, "#121212,#1E1E1E,#2C2C2C", "#121212|#1E1E1E|#2A2A2A|#525252|SOFT_WAVE");

        // 3. Luxury Black and Gold (5)
        add(list, "lg_01", "Royal Gold Halo", "Halo Or Royal", "هالة ذهبية فاخرة", PosterBackground.CAT_LUXURY_BLACK_GOLD, "#09090B,#D4AF37,#FDE68A", "#09090B|#18181B|#09090B|#D4AF37|RADIAL_LUX");
        add(list, "lg_02", "Gilded Arch", "Arche Dorée", "قوس ملكي ذهبي", PosterBackground.CAT_LUXURY_BLACK_GOLD, "#0B0B0F,#C59B27,#FEF08A", "#0B0B0F|#17171D|#09090B|#EAB308|ARCH_PODIUM");
        add(list, "lg_03", "Imperial Frame", "Cadre Impérial", "إطار أسود وذهبي", PosterBackground.CAT_LUXURY_BLACK_GOLD, "#111115,#CA8A04,#FACC15", "#0A0A0D|#18181F|#0A0A0D|#D4AF37|MINIMAL_FRAME");
        add(list, "lg_04", "Champagne Noir", "Champagne Noir", "توهج ذهبي داكن", PosterBackground.CAT_LUXURY_BLACK_GOLD, "#0F0F12,#B45309,#FDE047", "#09090B|#1C1917|#0C0A09|#F59E0B|DIAGONAL_GLOW");
        add(list, "lg_05", "Velvet Gold Bokeh", "Velours Doré", "بوكيه ذهبي فاخر", PosterBackground.CAT_LUXURY_BLACK_GOLD, "#09090B,#D97706,#FEF3C7", "#09090B|#18181B|#111113|#FBBF24|BOKEH_SOFT");

        // 4. Blue Modern (5)
        add(list, "bm_01", "Ocean Studio", "Studio Océan", "أزرق عصري", PosterBackground.CAT_BLUE_MODERN, "#1E3A8A,#2563EB,#DBEAFE", "#172554|#1D4ED8|#2563EB|#60A5FA|STUDIO_SPOT");
        add(list, "bm_02", "Azure Wave", "Vague Azur", "موجة زرقاء", PosterBackground.CAT_BLUE_MODERN, "#EFF6FF,#3B82F6,#1E40AF", "#EFF6FF|#DBEAFE|#BFDBFE|#2563EB|SOFT_WAVE");
        add(list, "bm_03", "Cobalt Arch", "Arche Cobalt", "قوس كوبالت", PosterBackground.CAT_BLUE_MODERN, "#0F172A,#2563EB,#93C5FD", "#0F172A|#1E3A8A|#1D4ED8|#60A5FA|ARCH_PODIUM");
        add(list, "bm_04", "Skyline Clean", "Horizon Bleu", "أفق أزرق ناعم", PosterBackground.CAT_BLUE_MODERN, "#F0F9FF,#0284C7,#BAE6FD", "#F0F9FF|#E0F2FE|#BAE6FD|#0284C7|DIAGONAL_GLOW");
        add(list, "bm_05", "Sapphire Bokeh", "Bokeh Saphir", "بوكيه ياقوتي أزرق", PosterBackground.CAT_BLUE_MODERN, "#1E3A8A,#3B82F6,#93C5FD", "#172554|#1E40AF|#1E3A8A|#38BDF8|BOKEH_SOFT");

        // 5. Green Natural (5)
        add(list, "gn_01", "Botanical Mist", "Brume Botanique", "أخضر طبيعي", PosterBackground.CAT_GREEN_NATURAL, "#ECFDF5,#059669,#A7F3D0", "#ECFDF5|#D1FAE5|#A7F3D0|#059669|SOFT_WAVE");
        add(list, "gn_02", "Forest Studio", "Studio Forêt", "غابة زمردية", PosterBackground.CAT_GREEN_NATURAL, "#064E3B,#10B981,#6EE7B7", "#022C22|#064E3B|#065F46|#34D399|STUDIO_SPOT");
        add(list, "gn_03", "Sage Podium", "Podium Sauge", "منصة المريمية", PosterBackground.CAT_GREEN_NATURAL, "#F0FDF4,#16A34A,#BBF7D0", "#F7FEE7|#ECFDF5|#DCFCE7|#22C55E|ARCH_PODIUM");
        add(list, "gn_04", "Olive Organic", "Olive Organique", "زيتوني عضوي", PosterBackground.CAT_GREEN_NATURAL, "#F7FEE7,#65A30D,#D9F99D", "#F7FEE7|#ECFCCB|#D9F99D|#65A30D|PAPER_GRAIN");
        add(list, "gn_05", "Emerald Glow", "Éclat Émeraude", "توهج زمردي", PosterBackground.CAT_GREEN_NATURAL, "#064E3B,#047857,#34D399", "#042F2E|#064E3B|#065F46|#10B981|RADIAL_LUX");

        // 6. Warm Beige (5)
        add(list, "wb_01", "Sandstone Arch", "Arche Grès", "بيج رملي دافئ", PosterBackground.CAT_WARM_BEIGE, "#FAF7F2,#E7DEC8,#C4A484", "#FDFBF7|#F5EFE6|#EDE3D2|#C2A382|ARCH_PODIUM");
        add(list, "wb_02", "Linen Studio", "Studio Lin", "كتان ناعم", PosterBackground.CAT_WARM_BEIGE, "#FAF5EE,#EADBC8,#DAC0A3", "#FAF8F5|#F3ECE1|#E8DCCB|#B08968|PAPER_GRAIN");
        add(list, "wb_03", "Cream Spotlight", "Lumière Crème", "إضاءة كريمية", PosterBackground.CAT_WARM_BEIGE, "#FFFDF9,#F5EBD6,#DFC9A6", "#FFFDF9|#FAF3E6|#F2E6D0|#D4A373|STUDIO_SPOT");
        add(list, "wb_04", "Terracotta Mist", "Brume Terracotta", "طيني دافئ ناعم", PosterBackground.CAT_WARM_BEIGE, "#FDF8F4,#F2DFCE,#D9A679", "#FDF8F4|#F7EAE0|#EED6C4|#C97B4B|SOFT_WAVE");
        add(list, "wb_05", "Cashmere Frame", "Cadre Cachemire", "إطار كشمير", PosterBackground.CAT_WARM_BEIGE, "#F9F6F0,#E6D7C3,#B08D57", "#FAF7F2|#F2EBE0|#EAE0D0|#B08D57|MINIMAL_FRAME");

        // 7. Technology (5)
        add(list, "tc_01", "Cyber Grid Dark", "Grille Cyber", "شبكة تقنية", PosterBackground.CAT_TECHNOLOGY, "#020617,#0EA5E9,#38BDF8", "#020617|#0F172A|#0B1120|#0EA5E9|GRID_TECH");
        add(list, "tc_02", "Neon Horizon", "Horizon Néon", "أفق رقمي", PosterBackground.CAT_TECHNOLOGY, "#090D16,#6366F1,#22D3EE", "#090D16|#111827|#0F172A|#22D3EE|DIAGONAL_GLOW");
        add(list, "tc_03", "Quantum Matrix", "Matrice Quantique", "مصفوفة حديثة", PosterBackground.CAT_TECHNOLOGY, "#0B1120,#3B82F6,#818CF8", "#0B1120|#172554|#0F172A|#60A5FA|GRID_TECH");
        add(list, "tc_04", "Silicon Light", "Silicium Clair", "تقنية فاتحة", PosterBackground.CAT_TECHNOLOGY, "#F8FAFC,#0EA5E9,#BAE6FD", "#F8FAFC|#EFF6FF|#E0F2FE|#0284C7|GRID_TECH");
        add(list, "tc_05", "Future Halo", "Halo Futur", "هالة المستقبل", PosterBackground.CAT_TECHNOLOGY, "#0F172A,#8B5CF6,#06B6D4", "#090D16|#1E1B4B|#0F172A|#06B6D4|RADIAL_LUX");

        // 8. Electronics (5)
        add(list, "el_01", "Precision Silver", "Argent Précision", "فضي إلكتروني", PosterBackground.CAT_ELECTRONICS, "#F1F5F9,#94A3B8,#475569", "#F8FAFC|#E2E8F0|#CBD5E1|#334155|STUDIO_SPOT");
        add(list, "el_02", "Circuit Slate", "Circuit Ardoise", "رمادي تقني", PosterBackground.CAT_ELECTRONICS, "#1E293B,#38BDF8,#0F172A", "#0F172A|#1E293B|#334155|#38BDF8|GRID_TECH");
        add(list, "el_03", "Titanium Stage", "Scène Titane", "منصة تيتانيوم", PosterBackground.CAT_ELECTRONICS, "#18181B,#52525B,#A1A1AA", "#09090B|#18181B|#27272A|#E4E4E7|ARCH_PODIUM");
        add(list, "el_04", "Electric Pulse", "Impulsion Électrique", "نبض أزرق", PosterBackground.CAT_ELECTRONICS, "#020617,#2563EB,#38BDF8", "#020617|#0F172A|#172554|#3B82F6|DIAGONAL_GLOW");
        add(list, "el_05", "Clean Gadget Pod", "Socle Gadget", "عرض أجهزة نقي", PosterBackground.CAT_ELECTRONICS, "#FFFFFF,#E2E8F0,#0284C7", "#FFFFFF|#F8FAFC|#F1F5F9|#0EA5E9|MINIMAL_FRAME");

        // 9. Fashion (5)
        add(list, "fa_01", "Runway Ivory", "Ivoire Défilé", "أزياء عاجي", PosterBackground.CAT_FASHION, "#FAF7F5,#E5D5CE,#9F7A6E", "#FCF9F7|#F5ECE8|#EADCD5|#8D6E63|ARCH_PODIUM");
        add(list, "fa_02", "Editorial Noir", "Éditorial Noir", "أزياء أسود أنيق", PosterBackground.CAT_FASHION, "#141414,#2E2E2E,#D4AF37", "#0E0E0E|#1A1A1A|#262626|#E5E5E5|MINIMAL_FRAME");
        add(list, "fa_03", "Blush Couture", "Rose Couture", "وردي عصري", PosterBackground.CAT_FASHION, "#FFF1F2,#FECDD3,#FB7185", "#FFF5F6|#FFE4E6|#FECDD3|#E11D48|SOFT_WAVE");
        add(list, "fa_04", "Parisian Taupe", "Taupe Parisien", "رمادي دافئ للأزياء", PosterBackground.CAT_FASHION, "#F5F5F4,#D6D3D1,#78716C", "#FAFAF9|#F5F5F4|#E7E5E4|#78716C|STUDIO_SPOT");
        add(list, "fa_05", "Velvet Plum", "Prune Velours", "أرجواني مخملي", PosterBackground.CAT_FASHION, "#2E1065,#7E22CE,#E9D5FF", "#1E0944|#3B0764|#581C87|#C084FC|RADIAL_LUX");

        // 10. Beauty and Cosmetics (5)
        add(list, "bc_01", "Rose Quartz Silk", "Quartz Rose", "وردي تجميلي ناعم", PosterBackground.CAT_BEAUTY_COSMETICS, "#FFF0F5,#FBCFE8,#EC4899", "#FFF5F8|#FCE7F3|#FBCFE8|#DB2777|RADIAL_LUX");
        add(list, "bc_02", "Pearl Glow", "Éclat Perle", "لؤلؤي نقي", PosterBackground.CAT_BEAUTY_COSMETICS, "#FFFDFB,#FDE8E8,#F9A8D4", "#FFFFFF|#FFF5F7|#FDE8EF|#F472B6|BOKEH_SOFT");
        add(list, "bc_03", "Lavender Spa", "Lavande Spa", "لافندر هادئ", PosterBackground.CAT_BEAUTY_COSMETICS, "#FAF5FF,#E9D5FF,#A855F7", "#FAF5FF|#F3E8FF|#E9D5FF|#9333EA|SOFT_WAVE");
        add(list, "bc_04", "Nude Serum Arch", "Arche Sérum", "بيج مستحضرات", PosterBackground.CAT_BEAUTY_COSMETICS, "#FDF8F6,#F2E8E5,#D2BAB0", "#FDF8F6|#F7EFEA|#EADCD5|#C09A8B|ARCH_PODIUM");
        add(list, "bc_05", "Golden Glow Mist", "Brume Dorée", "توهج ذهبي تجميلي", PosterBackground.CAT_BEAUTY_COSMETICS, "#FFFBEB,#FEF3C7,#F59E0B", "#FFFDF7|#FEF3C7|#FDE68A|#D97706|STUDIO_SPOT");

        // 11. Food and Drinks (5)
        add(list, "fd_01", "Citrus Fresh", "Agrumes Frais", "انتعاش حمضي", PosterBackground.CAT_FOOD_DRINKS, "#FFFBEB,#FDE68A,#F59E0B", "#FFFDF5|#FEF3C7|#FDE68A|#EA580C|RADIAL_LUX");
        add(list, "fd_02", "Espresso Roast", "Café Torréfié", "قهوة محمصة", PosterBackground.CAT_FOOD_DRINKS, "#291D18,#5C3D2E,#D4A373", "#1F1612|#33241D|#4A3228|#D4A373|STUDIO_SPOT");
        add(list, "fd_03", "Mint Refresh", "Menthe Fraîche", "نعناع منعش", PosterBackground.CAT_FOOD_DRINKS, "#ECFDF5,#A7F3D0,#10B981", "#F0FDF9|#CCFBF1|#99F6E4|#0D9488|SOFT_WAVE");
        add(list, "fd_04", "Artisan Kraft", "Kraft Artisanal", "ورق كرافت طبيعي", PosterBackground.CAT_FOOD_DRINKS, "#F5EBE0,#E3D5CA,#B08968", "#F5EBE0|#EDEDE9|#E3D5CA|#9C6644|PAPER_GRAIN");
        add(list, "fd_05", "Berry Splash", "Éclat Baies", "توت طازج", PosterBackground.CAT_FOOD_DRINKS, "#FFF1F2,#FECDD3,#BE123C", "#FFF1F2|#FFE4E6|#FECDD3|#E11D48|BOKEH_SOFT");

        // 12. Home and Furniture (5)
        add(list, "hf_01", "Nordic Oak", "Chêne Nordique", "خشب شمالي هادئ", PosterBackground.CAT_HOME_FURNITURE, "#F8F6F2,#E5DFD5,#A89F91", "#FAF9F6|#F0ECE4|#E4DDD1|#8C7E6A|ARCH_PODIUM");
        add(list, "hf_02", "Warm Plaster", "Enduit Chaleureux", "جدار دافئ", PosterBackground.CAT_HOME_FURNITURE, "#FAF6F0,#E8DFD3,#C7B8A1", "#FAF6F0|#F0E8DC|#E5D9C8|#A69276|PAPER_GRAIN");
        add(list, "hf_03", "Sage Living", "Salon Sauge", "أثاث أخضر هادئ", PosterBackground.CAT_HOME_FURNITURE, "#F3F6F4,#DCE5DF,#6B8F71", "#F6F9F7|#E7EFE9|#D5E2D9|#4A6B50|MINIMAL_FRAME");
        add(list, "hf_04", "Slate Interior", "Intérieur Ardoise", "ديكور رمادي", PosterBackground.CAT_HOME_FURNITURE, "#F1F5F9,#CBD5E1,#475569", "#F8FAFC|#E2E8F0|#CBD5E1|#475569|STUDIO_SPOT");
        add(list, "hf_05", "Terracotta Loft", "Loft Terracotta", "منزل طيني دافئ", PosterBackground.CAT_HOME_FURNITURE, "#FDF6F0,#F4DFD0,#C86D51", "#FDF6F0|#F7E8DC|#EED5C3|#B85D43|SOFT_WAVE");

        // 13. Jewelry and Accessories (5)
        add(list, "ja_01", "Diamond Velvet", "Velours Diamant", "مخمل ماسي", PosterBackground.CAT_JEWELRY_ACCESSORIES, "#0F172A,#1E293B,#E2E8F0", "#090D16|#0F172A|#1E293B|#CBD5E1|RADIAL_LUX");
        add(list, "ja_02", "Champagne Silk", "Soie Champagne", "حرير شامبانيا", PosterBackground.CAT_JEWELRY_ACCESSORIES, "#FCF9F2,#EFE5CE,#C5A059", "#FDFBF7|#F6EFE0|#ECE0C6|#B89146|STUDIO_SPOT");
        add(list, "ja_03", "Midnight Sapphire", "Saphir Minuit", "ياقوت ليلي", PosterBackground.CAT_JEWELRY_ACCESSORIES, "#090E23,#1E3A8A,#93C5FD", "#050816|#0F172A|#1E3A8A|#60A5FA|BOKEH_SOFT");
        add(list, "ja_04", "Rose Gold Satin", "Satin Or Rose", "ساتان ذهبي وردي", PosterBackground.CAT_JEWELRY_ACCESSORIES, "#FDF2F4,#F5D0D6,#B76E79", "#FEF6F8|#FAE3E7|#F3CCD3|#B76E79|ARCH_PODIUM");
        add(list, "ja_05", "Onyx Frame", "Cadre Onyx", "إطار أونيكس فاخر", PosterBackground.CAT_JEWELRY_ACCESSORIES, "#09090B,#27272A,#EAB308", "#09090B|#18181B|#09090B|#CA8A04|MINIMAL_FRAME");

        // 14. Sports (5)
        add(list, "sp_01", "Dynamic Crimson", "Rouge Dynamique", "طاقة رياضية حمراء", PosterBackground.CAT_SPORTS, "#18181B,#DC2626,#FCA5A5", "#09090B|#18181B|#27272A|#EF4444|DIAGONAL_GLOW");
        add(list, "sp_02", "Volt Energy", "Énergie Volt", "طاقة ليمونية", PosterBackground.CAT_SPORTS, "#0F172A,#84CC16,#BEF264", "#090D16|#0F172A|#1E293B|#84CC16|DIAGONAL_GLOW");
        add(list, "sp_03", "Track Cobalt", "Piste Cobalt", "مضمار أزرق", PosterBackground.CAT_SPORTS, "#0C4A6E,#0284C7,#7DD3FC", "#082F49|#0C4A6E|#075985|#38BDF8|GRID_TECH");
        add(list, "sp_04", "Gym Slate", "Salle Ardoise", "صالة رياضية", PosterBackground.CAT_SPORTS, "#111827,#374151,#F97316", "#090D16|#111827|#1F2937|#F97316|STUDIO_SPOT");
        add(list, "sp_05", "Clean Athletic", "Athlétique Pur", "رياضي أبيض نقي", PosterBackground.CAT_SPORTS, "#F8FAFC,#E2E8F0,#2563EB", "#FFFFFF|#F1F5F9|#E2E8F0|#2563EB|RIBBON_OFFER");

        // 15. Seasonal Promotions (5)
        add(list, "se_01", "Ramadan Lantern Glow", "Lueur Saisonnière", "توهج موسمي دافئ", PosterBackground.CAT_SEASONAL_PROMO, "#1E1B4B,#4338CA,#FCD34D", "#131036|#1E1B4B|#312E81|#FBBF24|BOKEH_SOFT");
        add(list, "se_02", "Summer Sunburst", "Éclat d'Été", "إشراقة الصيف", PosterBackground.CAT_SEASONAL_PROMO, "#FFF7ED,#FED7AA,#F97316", "#FFFBEB|#FFEDD5|#FED7AA|#EA580C|RADIAL_LUX");
        add(list, "se_03", "Winter Frost", "Givre d'Hiver", "نسيم الشتاء", PosterBackground.CAT_SEASONAL_PROMO, "#F0F9FF,#BAE6FD,#0284C7", "#F8FAFC|#E0F2FE|#BAE6FD|#0369A1|SOFT_WAVE");
        add(list, "se_04", "Spring Blossom", "Printemps Doux", "ربيع ناعم", PosterBackground.CAT_SEASONAL_PROMO, "#FDF2F8,#FBCFE8,#34D399", "#FFF5F8|#FCE7F3|#ECFDF5|#EC4899|BOKEH_SOFT");
        add(list, "se_05", "Autumn Harvest", "Automne Doré", "خريف دافئ", PosterBackground.CAT_SEASONAL_PROMO, "#FEF3C7,#FDE68A,#B45309", "#FFFBEB|#FEF3C7|#FDE68A|#B45309|ARCH_PODIUM");

        // 16. Discount and Special Offers (5)
        add(list, "do_01", "Flash Red Burst", "Offre Éclair Rouge", "عرض خاص أحمر", PosterBackground.CAT_DISCOUNT_OFFERS, "#7F1D1D,#DC2626,#FCA5A5", "#450A0A|#991B1B|#DC2626|#F87171|RADIAL_LUX");
        add(list, "do_02", "Promo Amber Ribbon", "Ruban Promo Ambre", "تخفيضات ذهبية", PosterBackground.CAT_DISCOUNT_OFFERS, "#FFFBEB,#F59E0B,#B45309", "#FFFBEB|#FEF3C7|#FDE68A|#D97706|RIBBON_OFFER");
        add(list, "do_03", "Black Friday Neon", "Promo Vendredi Noir", "عروض كبرى داكنة", PosterBackground.CAT_DISCOUNT_OFFERS, "#09090B,#EF4444,#FACC15", "#09090B|#18181B|#09090B|#EF4444|DIAGONAL_GLOW");
        add(list, "do_04", "Deal Royal Blue", "Offre Bleu Royal", "صفقة زرقاء", PosterBackground.CAT_DISCOUNT_OFFERS, "#1E3A8A,#2563EB,#FACC15", "#172554|#1E3A8A|#1D4ED8|#FACC15|RIBBON_OFFER");
        add(list, "do_05", "Sale Mint Clean", "Solde Menthe", "تخفيض منعش", PosterBackground.CAT_DISCOUNT_OFFERS, "#ECFDF5,#10B981,#047857", "#ECFDF5|#D1FAE5|#A7F3D0|#059669|RIBBON_OFFER");

        // 17. Studio Product Display (5)
        add(list, "st_01", "Center Stage White", "Scène Studio Blanche", "استوديو أبيض", PosterBackground.CAT_STUDIO_DISPLAY, "#FFFFFF,#F1F5F9,#CBD5E1", "#FFFFFF|#F8FAFC|#E2E8F0|#94A3B8|STUDIO_SPOT");
        add(list, "st_02", "Soft Dome Studio", "Dôme Doux", "قبة استوديو", PosterBackground.CAT_STUDIO_DISPLAY, "#F8FAFC,#E2E8F0,#94A3B8", "#F8FAFC|#F1F5F9|#E2E8F0|#64748B|ARCH_PODIUM");
        add(list, "st_03", "Dark Cyclorama", "Cyclorama Sombre", "استوديو داكن", PosterBackground.CAT_STUDIO_DISPLAY, "#0F172A,#1E293B,#475569", "#090D16|#0F172A|#1E293B|#64748B|STUDIO_SPOT");
        add(list, "st_04", "Warm Studio Light", "Lumière Chaude", "إضاءة استوديو دافئة", PosterBackground.CAT_STUDIO_DISPLAY, "#FAF8F5,#EDE7DD,#C9B99F", "#FCFBF9|#F5F0E8|#EAE0D0|#B5A184|STUDIO_SPOT");
        add(list, "st_05", "Cool Cyan Cyclo", "Studio Cyan Frais", "استوديو سماوي", PosterBackground.CAT_STUDIO_DISPLAY, "#F0FDFA,#CCFBF1,#5EEAD4", "#F0FDFA|#CCFBF1|#99F6E4|#0D9488|STUDIO_SPOT");

        // 18. Abstract Geometric (5)
        add(list, "ag_01", "Nordic Curves", "Courbes Nordiques", "منحنيات هندسية", PosterBackground.CAT_ABSTRACT_GEOMETRIC, "#F8FAFC,#DBEAFE,#3B82F6", "#F8FAFC|#EFF6FF|#DBEAFE|#2563EB|SOFT_WAVE");
        add(list, "ag_02", "Bauhaus Cream", "Bauhaus Crème", "هندسي كريمي", PosterBackground.CAT_ABSTRACT_GEOMETRIC, "#FAF7F2,#E7D8C9,#D97706", "#FAF7F2|#F3ECE2|#E7D8C9|#D97706|ARCH_PODIUM");
        add(list, "ag_03", "Prism Indigo", "Prisme Indigo", "منشور نيلي", PosterBackground.CAT_ABSTRACT_GEOMETRIC, "#1E1B4B,#4F46E5,#A5B4FC", "#0F0D2E|#1E1B4B|#312E81|#6366F1|DIAGONAL_GLOW");
        add(list, "ag_04", "Coral Geometry", "Géométrie Corail", "هندسي مرجاني", PosterBackground.CAT_ABSTRACT_GEOMETRIC, "#FFF5F5,#FED7D7,#F56565", "#FFF5F5|#FED7D7|#FEB2B2|#E53E3E|MINIMAL_FRAME");
        add(list, "ag_05", "Teal Layers", "Couches Sarcelle", "طبقات فيروزية", PosterBackground.CAT_ABSTRACT_GEOMETRIC, "#F0FDFA,#99F6E4,#0F766E", "#F0FDFA|#CCFBF1|#99F6E4|#0F766E|SOFT_WAVE");

        // 19. Soft Gradients (5)
        add(list, "sg_01", "Aurora Pastel", "Aurore Pastel", "تدرج باستيل", PosterBackground.CAT_SOFT_GRADIENTS, "#EFF6FF,#F5F3FF,#FCE7F3", "#EFF6FF|#F3E8FF|#FCE7F3|#818CF8|RADIAL_LUX");
        add(list, "sg_02", "Peach Sunrise", "Aube Pêche", "شروق خوخي", PosterBackground.CAT_SOFT_GRADIENTS, "#FFF7ED,#FFEDD5,#FECACA", "#FFF7ED|#FFEDD5|#FECDD3|#FB923C|SOFT_WAVE");
        add(list, "sg_03", "Oceanic Calm", "Calme Océanique", "تدرج بحري هادئ", PosterBackground.CAT_SOFT_GRADIENTS, "#ECFEFF,#CFFAFE,#A5F3FC", "#ECFEFF|#CFFAFE|#BAE6FD|#06B6D4|RADIAL_LUX");
        add(list, "sg_04", "Twilight Velvet", "Crépuscule Velours", "تدرج غسق", PosterBackground.CAT_SOFT_GRADIENTS, "#1E1B4B,#312E81,#4C1D95", "#0F172A|#1E1B4B|#4C1D95|#8B5CF6|DIAGONAL_GLOW");
        add(list, "sg_05", "Misty Meadow", "Prairie Brumeuse", "تدرج أخضر ناعم", PosterBackground.CAT_SOFT_GRADIENTS, "#F0FDF4,#DCFCE7,#E0F2FE", "#F0FDF4|#DCFCE7|#E0F2FE|#34D399|SOFT_WAVE");

        // 20. Neutral Textures (5)
        add(list, "nt_01", "Fine Matte Paper", "Papier Mat Fin", "ورق مطفي ناعم", PosterBackground.CAT_NEUTRAL_TEXTURES, "#F8FAFC,#E2E8F0,#CBD5E1", "#F8FAFC|#F1F5F9|#E2E8F0|#94A3B8|PAPER_GRAIN");
        add(list, "nt_02", "Stone Plaster", "Pierre Douce", "ملمس حجري", PosterBackground.CAT_NEUTRAL_TEXTURES, "#F5F5F4,#E7E5E4,#D6D3D1", "#FAFAF9|#F5F5F4|#E7E5E4|#A8A29E|PAPER_GRAIN");
        add(list, "nt_03", "Warm Travertine", "Travertin Chaud", "رخام ترافرتين", PosterBackground.CAT_NEUTRAL_TEXTURES, "#FAF6F0,#EBE3D5,#D5C7B2", "#FAF6F0|#F2ECE1|#E5DAC9|#B8A58D|PAPER_GRAIN");
        add(list, "nt_04", "Dark Slate Grain", "Grain Ardoise", "ملمس رمادي داكن", PosterBackground.CAT_NEUTRAL_TEXTURES, "#1E293B,#334155,#0F172A", "#0F172A|#1E293B|#334155|#64748B|PAPER_GRAIN");
        add(list, "nt_05", "Soft Canvas", "Toile Douce", "قماش ناعم محايد", PosterBackground.CAT_NEUTRAL_TEXTURES, "#F9FAFB,#F3F4F6,#E5E7EB", "#FFFFFF|#F9FAFB|#F3F4F6|#D1D5DB|PAPER_GRAIN");

        return list;
    }

    private static void add(List<PosterBackground> list, String id, String en, String fr, String ar,
                            String category, String paletteHex, String styleSpec) {
        PosterBackground bg = new PosterBackground(
                id, en, fr, ar, category, paletteHex, styleSpec,
                SOURCE_STUDIO, AUTHOR_STUDIO, LICENSE_ORIGINAL,
                "asset://mystore/studio/" + id
        );
        bg.setWidth(1080);
        bg.setHeight(1350);
        bg.setAspectRatio("4:5");
        list.add(bg);
    }
}
