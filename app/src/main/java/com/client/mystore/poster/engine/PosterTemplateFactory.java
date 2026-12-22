package com.client.mystore.poster.engine;

import com.client.mystore.models.Product;
import com.client.mystore.poster.model.PosterConfig;
import com.client.mystore.poster.model.PosterDocument;
import com.client.mystore.poster.model.PosterElement;
import com.client.mystore.poster.model.PosterStyle;
import com.client.mystore.poster.model.PosterStyleCatalog;
import com.client.mystore.utils.StoreProfileManager;

import java.util.Locale;

/**
 * Generates an adaptive, non-overlapping PosterDocument for any PosterStyle archetype,
 * adapting image proportions (tall, wide, square) and content density.
 */
public final class PosterTemplateFactory {

    private PosterTemplateFactory() {
    }

    public static PosterDocument createFromStyle(
            PosterStyle style,
            Product product,
            PosterConfig cfg,
            StoreProfileManager store,
            float productImageAspectRatio,
            boolean rtl) {

        PosterStyle s = style != null ? style : PosterStyleCatalog.getAll().get(0);
        PosterDocument doc = new PosterDocument();
        doc.styleId = s.id;
        doc.rtl = rtl;
        if (product != null) {
            doc.productId = product.getId();
            doc.title = product.getName() != null ? product.getName() : "";
            doc.productImagePath = (cfg != null && cfg.imagePath != null && !cfg.imagePath.isEmpty())
                    ? cfg.imagePath : product.getPrimaryImagePath();
        }
        String ratio = (cfg != null && cfg.aspectRatio != null && !cfg.aspectRatio.isEmpty())
                ? cfg.aspectRatio : s.defaultAspectRatio;
        doc.setCanvasForRatio(ratio, 0, 0);
        if (cfg != null) {
            doc.backgroundAssetId = cfg.backgroundAssetId != null ? cfg.backgroundAssetId : "";
        }

        // Adapt image box proportions for tall vs wide vs square product photos
        float imgW = 0.72f;
        float imgH = 0.42f;
        if (productImageAspectRatio > 1.35f) {
            imgW = 0.80f;
            imgH = 0.34f;
        } else if (productImageAspectRatio > 0f && productImageAspectRatio < 0.75f) {
            imgW = 0.56f;
            imgH = 0.48f;
        }

        boolean isLandscape = PosterConfig.RATIO_LANDSCAPE.equals(doc.aspectRatio)
                || s.archetype == PosterStyle.LayoutArchetype.ELECTRONICS_SPEC;

        // Build composition per archetype
        if (isLandscape) {
            buildLandscapeComposition(doc, s, product, cfg, store, imgW, imgH);
        } else if (s.archetype == PosterStyle.LayoutArchetype.BOTANICAL_SPLIT
                || s.archetype == PosterStyle.LayoutArchetype.SOFT_EDITORIAL) {
            buildSplitSideComposition(doc, s, product, cfg, store);
        } else if (s.archetype == PosterStyle.LayoutArchetype.MAGAZINE_COVER
                || s.archetype == PosterStyle.LayoutArchetype.MINIMAL_SWISS) {
            buildEditorialTopTitleComposition(doc, s, product, cfg, store, imgW, imgH);
        } else {
            buildCenteredHeroComposition(doc, s, product, cfg, store, imgW, imgH);
        }

        return doc;
    }

    private static void buildCenteredHeroComposition(
            PosterDocument doc, PosterStyle s, Product product, PosterConfig cfg,
            StoreProfileManager store, float imgW, float imgH) {

        String badgeText = buildBadgeText(product, cfg);
        if (!badgeText.isEmpty()) {
            PosterElement badge = new PosterElement("badge", PosterElement.Type.BADGE,
                    s.allowIntentionalBadgeOverlap ? 0.78f : 0.50f,
                    s.allowIntentionalBadgeOverlap ? 0.24f : 0.11f,
                    0.34f, 0.065f, 3);
            badge.text = badgeText;
            badge.fontSizeSp = 14f;
            doc.elements.add(badge);
        }

        float imgY = badgeText.isEmpty() || s.allowIntentionalBadgeOverlap ? 0.34f : 0.38f;
        PosterElement image = new PosterElement("image", PosterElement.Type.IMAGE, 0.50f, imgY, imgW, imgH, 1);
        image.scale = cfg != null ? cfg.imageScale : 1.0f;
        image.glowEnabled = s.archetype == PosterStyle.LayoutArchetype.BEAUTY_GLOW
                || s.archetype == PosterStyle.LayoutArchetype.DARK_TECH_HUD;
        image.outlineEnabled = s.archetype == PosterStyle.LayoutArchetype.LUXURY_FRAME;
        doc.elements.add(image);

        PosterElement title = new PosterElement("title", PosterElement.Type.TITLE, 0.50f, 0.63f, 0.84f, 0.09f, 2);
        title.text = formatTitle(s, product, cfg);
        title.fontSizeSp = 24f;
        doc.elements.add(title);

        String sub = buildSubtitleText(product, cfg);
        if (!sub.isEmpty()) {
            PosterElement subtitle = new PosterElement("subtitle", PosterElement.Type.SUBTITLE, 0.50f, 0.71f, 0.82f, 0.06f, 2);
            subtitle.text = sub;
            subtitle.fontSizeSp = 14f;
            doc.elements.add(subtitle);
        }

        PosterElement price = new PosterElement("price", PosterElement.Type.PRICE, 0.50f, 0.80f, 0.52f, 0.085f, 2);
        price.text = formatPrice(product, cfg);
        price.fontSizeSp = 22f;
        doc.elements.add(price);

        String footerText = buildFooterText(cfg, store);
        if (!footerText.isEmpty()) {
            PosterElement footer = new PosterElement("footer", PosterElement.Type.FOOTER, 0.50f, 0.91f, 0.86f, 0.07f, 2);
            footer.text = footerText;
            footer.fontSizeSp = 13f;
            doc.elements.add(footer);
        }
    }

    private static void buildEditorialTopTitleComposition(
            PosterDocument doc, PosterStyle s, Product product, PosterConfig cfg,
            StoreProfileManager store, float imgW, float imgH) {

        PosterElement title = new PosterElement("title", PosterElement.Type.TITLE, 0.50f, 0.13f, 0.84f, 0.10f, 2);
        title.text = formatTitle(s, product, cfg);
        title.fontSizeSp = 26f;
        doc.elements.add(title);

        String sub = buildSubtitleText(product, cfg);
        if (!sub.isEmpty()) {
            PosterElement subtitle = new PosterElement("subtitle", PosterElement.Type.SUBTITLE, 0.50f, 0.21f, 0.82f, 0.06f, 2);
            subtitle.text = sub;
            subtitle.fontSizeSp = 14f;
            doc.elements.add(subtitle);
        }

        PosterElement image = new PosterElement("image", PosterElement.Type.IMAGE, 0.50f, 0.49f, imgW, imgH, 1);
        image.scale = cfg != null ? cfg.imageScale : 1.0f;
        doc.elements.add(image);

        String badgeText = buildBadgeText(product, cfg);
        if (!badgeText.isEmpty()) {
            PosterElement badge = new PosterElement("badge", PosterElement.Type.BADGE,
                    s.allowIntentionalBadgeOverlap ? 0.24f : 0.24f,
                    s.allowIntentionalBadgeOverlap ? 0.64f : 0.76f,
                    0.32f, 0.06f, 3);
            badge.text = badgeText;
            badge.fontSizeSp = 13f;
            doc.elements.add(badge);
        }

        PosterElement price = new PosterElement("price", PosterElement.Type.PRICE, 0.64f, 0.78f, 0.46f, 0.08f, 2);
        price.text = formatPrice(product, cfg);
        price.fontSizeSp = 22f;
        doc.elements.add(price);

        String footerText = buildFooterText(cfg, store);
        if (!footerText.isEmpty()) {
            PosterElement footer = new PosterElement("footer", PosterElement.Type.FOOTER, 0.50f, 0.90f, 0.86f, 0.07f, 2);
            footer.text = footerText;
            footer.fontSizeSp = 13f;
            doc.elements.add(footer);
        }
    }

    private static void buildSplitSideComposition(
            PosterDocument doc, PosterStyle s, Product product, PosterConfig cfg, StoreProfileManager store) {

        boolean imgLeft = !doc.rtl;
        float imgX = imgLeft ? 0.29f : 0.71f;
        float infoX = imgLeft ? 0.72f : 0.28f;

        PosterElement image = new PosterElement("image", PosterElement.Type.IMAGE, imgX, 0.46f, 0.42f, 0.56f, 1);
        image.scale = cfg != null ? cfg.imageScale : 1.0f;
        doc.elements.add(image);

        PosterElement title = new PosterElement("title", PosterElement.Type.TITLE, infoX, 0.28f, 0.40f, 0.14f, 2);
        title.text = formatTitle(s, product, cfg);
        title.fontSizeSp = 21f;
        doc.elements.add(title);

        String sub = buildSubtitleText(product, cfg);
        if (!sub.isEmpty()) {
            PosterElement subtitle = new PosterElement("subtitle", PosterElement.Type.SUBTITLE, infoX, 0.43f, 0.40f, 0.10f, 2);
            subtitle.text = sub;
            subtitle.fontSizeSp = 13f;
            doc.elements.add(subtitle);
        }

        String badgeText = buildBadgeText(product, cfg);
        if (!badgeText.isEmpty()) {
            PosterElement badge = new PosterElement("badge", PosterElement.Type.BADGE, infoX, 0.56f, 0.36f, 0.06f, 3);
            badge.text = badgeText;
            badge.fontSizeSp = 12f;
            doc.elements.add(badge);
        }

        PosterElement price = new PosterElement("price", PosterElement.Type.PRICE, infoX, 0.70f, 0.38f, 0.09f, 2);
        price.text = formatPrice(product, cfg);
        price.fontSizeSp = 20f;
        doc.elements.add(price);

        String footerText = buildFooterText(cfg, store);
        if (!footerText.isEmpty()) {
            PosterElement footer = new PosterElement("footer", PosterElement.Type.FOOTER, 0.50f, 0.90f, 0.86f, 0.07f, 2);
            footer.text = footerText;
            footer.fontSizeSp = 13f;
            doc.elements.add(footer);
        }
    }

    private static void buildLandscapeComposition(
            PosterDocument doc, PosterStyle s, Product product, PosterConfig cfg,
            StoreProfileManager store, float imgW, float imgH) {

        boolean imgLeft = !doc.rtl;
        float imgX = imgLeft ? 0.27f : 0.73f;
        float infoX = imgLeft ? 0.71f : 0.29f;

        PosterElement image = new PosterElement("image", PosterElement.Type.IMAGE, imgX, 0.48f, Math.min(0.40f, imgW * 0.6f), Math.min(0.68f, imgH * 1.4f), 1);
        image.scale = cfg != null ? cfg.imageScale : 1.0f;
        doc.elements.add(image);

        PosterElement title = new PosterElement("title", PosterElement.Type.TITLE, infoX, 0.24f, 0.44f, 0.14f, 2);
        title.text = formatTitle(s, product, cfg);
        title.fontSizeSp = 21f;
        doc.elements.add(title);

        String sub = buildSubtitleText(product, cfg);
        if (!sub.isEmpty()) {
            PosterElement subtitle = new PosterElement("subtitle", PosterElement.Type.SUBTITLE, infoX, 0.42f, 0.44f, 0.12f, 2);
            subtitle.text = sub;
            subtitle.fontSizeSp = 13f;
            doc.elements.add(subtitle);
        }

        PosterElement price = new PosterElement("price", PosterElement.Type.PRICE, infoX, 0.63f, 0.40f, 0.12f, 2);
        price.text = formatPrice(product, cfg);
        price.fontSizeSp = 20f;
        doc.elements.add(price);

        String footerText = buildFooterText(cfg, store);
        if (!footerText.isEmpty()) {
            PosterElement footer = new PosterElement("footer", PosterElement.Type.FOOTER, infoX, 0.84f, 0.44f, 0.10f, 2);
            footer.text = footerText;
            footer.fontSizeSp = 12f;
            doc.elements.add(footer);
        }
    }

    private static String formatTitle(PosterStyle s, Product p, PosterConfig cfg) {
        String name = (cfg != null && cfg.customHeadline != null && !cfg.customHeadline.trim().isEmpty())
                ? cfg.customHeadline.trim()
                : (p != null && p.getName() != null ? p.getName().trim() : "Product");
        return s.uppercaseTitle ? name.toUpperCase(Locale.ROOT) : name;
    }

    private static String buildSubtitleText(Product p, PosterConfig cfg) {
        StringBuilder sb = new StringBuilder();
        if (cfg != null && cfg.customSubtitle != null && !cfg.customSubtitle.trim().isEmpty()) {
            sb.append(cfg.customSubtitle.trim());
        } else if (p != null) {
            if (cfg != null && cfg.showCategory && p.getCategoryName() != null && !p.getCategoryName().trim().isEmpty()) {
                sb.append(p.getCategoryName().trim());
            }
            if (cfg != null && cfg.showColor && p.getColor() != null && !p.getColor().trim().isEmpty()) {
                if (sb.length() > 0) sb.append(" • ");
                sb.append(p.getColor().trim());
            }
            if (cfg != null && cfg.showSize && p.getSize() != null && !p.getSize().trim().isEmpty()) {
                if (sb.length() > 0) sb.append(" • ");
                sb.append(p.getSize().trim());
            }
        }
        return sb.toString();
    }

    private static String buildBadgeText(Product p, PosterConfig cfg) {
        if (cfg == null) return "";
        if (cfg.showDiscountPercent && p != null && cfg.previousPrice > p.getSellingPrice()) {
            double pct = PosterLayoutEngine.computeDiscountPercent(p.getSellingPrice(), cfg.previousPrice);
            if (pct > 0) return "-" + (int) pct + "%";
        }
        if (cfg.promoSpecialOffer) return "OFFRE";
        if (cfg.promoBestSeller) return "TOP";
        if (cfg.promoNewProduct) return "NEW";
        return "";
    }

    private static String formatPrice(Product p, PosterConfig cfg) {
        double sp = p != null ? p.getSellingPrice() : 0.0;
        String base = String.format(Locale.US, "%.2f DH", sp);
        if (cfg != null && cfg.showPreviousPrice && cfg.previousPrice > sp) {
            return base + "  (" + String.format(Locale.US, "%.2f DH", cfg.previousPrice) + ")";
        }
        return base;
    }

    private static String buildFooterText(PosterConfig cfg, StoreProfileManager store) {
        StringBuilder sb = new StringBuilder();
        if (cfg != null && cfg.customCta != null && !cfg.customCta.trim().isEmpty()) {
            sb.append(cfg.customCta.trim());
        }
        if (store != null) {
            if ((cfg == null || cfg.showStoreName) && !store.getStoreName().trim().isEmpty()) {
                if (sb.length() > 0) sb.append(" • ");
                sb.append(store.getStoreName().trim());
            }
            if ((cfg == null || cfg.showStorePhone) && !store.getPhone().trim().isEmpty()) {
                if (sb.length() > 0) sb.append(" • ");
                sb.append(store.getPhone().trim());
            }
        }
        return sb.toString();
    }
}
