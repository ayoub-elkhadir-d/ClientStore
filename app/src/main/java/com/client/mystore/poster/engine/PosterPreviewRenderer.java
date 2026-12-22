package com.client.mystore.poster.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import com.client.mystore.R;
import com.client.mystore.models.Product;
import com.client.mystore.poster.bg.StudioBackgroundRenderer;
import com.client.mystore.poster.model.PosterBackground;
import com.client.mystore.poster.model.PosterConfig;
import com.client.mystore.utils.ImageUtils;
import com.client.mystore.utils.LocaleManager;
import com.client.mystore.utils.StoreProfileManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Renders promotional posters at preview or export resolution using PosterLayoutEngine
 * without inheriting the app's Dark Mode screen background.
 */
public final class PosterPreviewRenderer {

    private PosterPreviewRenderer() {
    }

    public static PosterLayoutEngine.LayoutPlan renderPoster(
            Context context, Canvas canvas, Product product, PosterConfig cfg,
            PosterBackground bgAsset, Bitmap productBmp, StoreProfileManager store) {

        List<String> promoBadges = collectPromoBadges(context, cfg);
        List<String> featureChips = collectFeatureChips(context, product, cfg);
        List<String> serviceChips = collectServiceChips(context, cfg);

        String titleText = (cfg.customHeadline != null && !cfg.customHeadline.trim().isEmpty())
                ? cfg.customHeadline.trim()
                : (cfg.showName && product != null ? product.getName() : "");
        String descText = (cfg.customSubtitle != null && !cfg.customSubtitle.trim().isEmpty())
                ? cfg.customSubtitle.trim()
                : (cfg.showDescription && product != null ? product.getDescription() : "");

        PosterLayoutEngine.LayoutPlan plan = PosterLayoutEngine.compute(
                cfg, featureChips.size(), serviceChips.size(), promoBadges.size(),
                titleText.length(), descText.length());

        if (canvas == null) return plan;

        int w = plan.canvasW;
        int h = plan.canvasH;
        boolean rtl = LocaleManager.isRtl(context);
        boolean isDarkStyle = PosterConfig.STYLE_DARK_LUXURY.equals(cfg.styleMode);

        // 1. Background (downloaded file or studio asset or clean light/dark style)
        Bitmap bgBmp = null;
        if (cfg.backgroundPath != null && !cfg.backgroundPath.isEmpty()) {
            bgBmp = ImageUtils.loadBitmap(cfg.backgroundPath);
        }
        if (bgBmp == null && bgAsset != null) {
            bgBmp = StudioBackgroundRenderer.render(bgAsset, w, h);
        }
        if (bgBmp != null) {
            canvas.drawBitmap(bgBmp, null, new RectF(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
        } else {
            canvas.drawColor(isDarkStyle ? 0xFF0F172A : 0xFFF8FAFC);
        }

        int primaryText = isDarkStyle ? Color.WHITE : 0xFF0F172A;
        int secondaryText = isDarkStyle ? 0xFFCBD5E1 : 0xFF475569;
        int accent = PosterConfig.STYLE_DARK_LUXURY.equals(cfg.styleMode) ? 0xFFD4AF37 : 0xFF2563EB;
        int cardBg = isDarkStyle ? 0xCC1E293B : 0xE6FFFFFF;

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        // 2. Header: Store Name + Promo Badges
        drawHeader(canvas, plan.headerRect, store, cfg, promoBadges, accent, primaryText, cardBg, rtl);

        // 3. Product Image inside imageRect (preserving aspect ratio, no overlap)
        if (productBmp != null && !productBmp.isRecycled()) {
            float scale = Math.max(0.6f, Math.min(1.4f, cfg.imageScale));
            float bw = productBmp.getWidth();
            float bh = productBmp.getHeight();
            float fit = Math.min(plan.imageRect.width() / bw, plan.imageRect.height() / bh) * scale;
            float dw = bw * fit;
            float dh = bh * fit;
            float left = plan.imageRect.centerX() - dw / 2f;
            float top = plan.imageRect.centerY() - dh / 2f;
            canvas.save();
            canvas.clipRect(plan.imageRect);
            canvas.drawBitmap(productBmp, null, new RectF(left, top, left + dw, top + dh),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            canvas.restore();
        }

        // 4. Info Card + Title + Description + Feature Chips
        fill.setColor(cardBg);
        RectF infoZone = new RectF(plan.textRect.left, plan.textRect.top, plan.textRect.right, plan.priceRect.bottom);
        canvas.drawRoundRect(infoZone, 24f, 24f, fill);

        float curY = plan.textRect.top + 18f;
        float textPad = 24f;
        float availTextW = plan.textRect.width() - textPad * 2f;

        if (!titleText.isEmpty()) {
            TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(primaryText);
            tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            tp.setTextSize(Math.max(26f, w * 0.044f * plan.titleScale));
            StaticLayout sl = buildLayout(titleText, tp, Math.round(availTextW),
                    Layout.Alignment.ALIGN_CENTER, rtl);
            canvas.save();
            canvas.translate(plan.textRect.left + textPad, curY);
            sl.draw(canvas);
            canvas.restore();
            curY += sl.getHeight() + 8f;
        }

        if (!descText.isEmpty() && curY + 18f < plan.textRect.bottom) {
            TextPaint dp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            dp.setColor(secondaryText);
            dp.setTextSize(Math.max(16f, w * 0.024f * plan.bodyScale));
            StaticLayout sl = buildLayout(descText, dp, Math.round(availTextW),
                    Layout.Alignment.ALIGN_CENTER, rtl);
            if (curY + sl.getHeight() > plan.textRect.bottom) {
                dp.setTextSize(Math.max(14f, w * 0.019f));
                sl = StaticLayout.Builder.obtain(descText, 0, descText.length(), dp, Math.max(10, Math.round(availTextW)))
                        .setAlignment(Layout.Alignment.ALIGN_CENTER)
                        .setTextDirection(rtl ? android.text.TextDirectionHeuristics.RTL : android.text.TextDirectionHeuristics.LTR)
                        .setMaxLines(2)
                        .setEllipsize(android.text.TextUtils.TruncateAt.END)
                        .build();
            }
            if (curY + sl.getHeight() <= plan.textRect.bottom + 8f) {
                canvas.save();
                canvas.translate(plan.textRect.left + textPad, curY);
                sl.draw(canvas);
                canvas.restore();
                curY += sl.getHeight() + 8f;
            }
        }

        // Feature + Service chips in remaining textRect
        List<String> allChips = new ArrayList<>(featureChips);
        allChips.addAll(serviceChips);
        if (!allChips.isEmpty() && curY + 34f <= plan.textRect.bottom) {
            drawChipsRow(canvas, allChips, plan.textRect.left + textPad, curY,
                    availTextW, plan.textRect.bottom - curY, accent, primaryText, plan.bodyScale);
        }

        // 5. Price & Discount Block (always readable, never fabricated)
        drawPriceBlock(context, canvas, plan.priceRect, product, cfg, accent, primaryText, secondaryText, w);

        // 6. Footer (CTA + Store Contact)
        drawFooter(canvas, plan.footerRect, store, cfg, accent, primaryText, secondaryText, cardBg);

        return plan;
    }

    private static void drawHeader(Canvas c, RectF r, StoreProfileManager store, PosterConfig cfg,
                                   List<String> badges, int accent, int primaryText, int cardBg, boolean rtl) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (cfg.showStoreName && store != null && !store.getStoreName().trim().isEmpty()) {
            p.setColor(cardBg);
            TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(primaryText);
            tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            tp.setTextSize(Math.max(22f, r.height() * 0.30f));
            String name = store.getStoreName().trim();
            float tw = tp.measureText(name);
            float pillW = Math.min(r.width() * 0.55f, tw + 40f);
            float pillLeft = rtl ? (r.right - pillW) : r.left;
            c.drawRoundRect(new RectF(pillLeft, r.top + 8f, pillLeft + pillW, r.bottom - 8f), 20f, 20f, p);
            tp.setTextAlign(Paint.Align.CENTER);
            c.drawText(name, pillLeft + pillW / 2f, r.centerY() + tp.getTextSize() * 0.35f, tp);
        }
        if (!badges.isEmpty()) {
            String badge = badges.get(0);
            TextPaint bp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            bp.setColor(Color.WHITE);
            bp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            bp.setTextSize(Math.max(18f, r.height() * 0.25f));
            float bw = Math.min(r.width() * 0.40f, bp.measureText(badge) + 36f);
            float bLeft = rtl ? r.left : (r.right - bw);
            p.setColor(accent);
            c.drawRoundRect(new RectF(bLeft, r.top + 10f, bLeft + bw, r.bottom - 10f), 20f, 20f, p);
            bp.setTextAlign(Paint.Align.CENTER);
            c.drawText(badge, bLeft + bw / 2f, r.centerY() + bp.getTextSize() * 0.35f, bp);
        }
    }

    private static void drawPriceBlock(Context context, Canvas c, RectF r, Product product,
                                       PosterConfig cfg, int accent, int primaryText, int mutedText, int w) {
        if (product == null || !cfg.showSellingPrice) return;
        String currency = product.getCurrency() != null && !product.getCurrency().isEmpty()
                ? product.getCurrency() : context.getString(R.string.bon_doc_currency_short);
        String priceStr = String.format(Locale.US, "%,.2f %s", product.getSellingPrice(), currency);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(accent);
        float pillW = Math.min(r.width() * 0.62f, w * 0.50f);
        RectF pricePill = new RectF(r.centerX() - pillW / 2f, r.top + 8f, r.centerX() + pillW / 2f, r.bottom - 8f);
        c.drawRoundRect(pricePill, 26f, 26f, p);

        TextPaint pp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        pp.setColor(PosterDocumentRenderer.pickInkOnSolid(accent));
        pp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        pp.setTextSize(Math.max(30f, w * 0.045f));
        pp.setTextAlign(Paint.Align.CENTER);
        c.drawText(priceStr, pricePill.centerX(), pricePill.centerY() + pp.getTextSize() * 0.35f, pp);

        double prev = cfg.previousPrice;
        if (cfg.showPreviousPrice && prev > product.getSellingPrice()) {
            String prevStr = String.format(Locale.US, "%,.2f %s", prev, currency);
            TextPaint strike = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            strike.setColor(mutedText);
            strike.setStrikeThruText(true);
            strike.setTextSize(Math.max(18f, w * 0.025f));
            strike.setTextAlign(Paint.Align.RIGHT);
            c.drawText(prevStr, pricePill.left - 16f, pricePill.centerY() + 8f, strike);
        }
        if (cfg.showDiscountPercent && prev > product.getSellingPrice()) {
            double pct = PosterLayoutEngine.computeDiscountPercent(product.getSellingPrice(), prev);
            if (pct > 0) {
                String pctStr = String.format(Locale.US, "-%.0f%%", pct);
                TextPaint dp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
                dp.setColor(primaryText);
                dp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                dp.setTextSize(Math.max(20f, w * 0.028f));
                dp.setTextAlign(Paint.Align.LEFT);
                c.drawText(pctStr, pricePill.right + 16f, pricePill.centerY() + 8f, dp);
            }
        }
    }

    private static void drawFooter(Canvas c, RectF r, StoreProfileManager store, PosterConfig cfg,
                                   int accent, int primaryText, int mutedText, int cardBg) {
        StringBuilder sb = new StringBuilder();
        if (cfg.customCta != null && !cfg.customCta.trim().isEmpty()) {
            sb.append(cfg.customCta.trim());
        }
        if (cfg.showStorePhone && store != null && !store.getPhone().trim().isEmpty()) {
            if (sb.length() > 0) sb.append("  •  ");
            sb.append(store.getPhone().trim());
        }
        if (cfg.showStoreAddress && store != null && !store.getAddress().trim().isEmpty()) {
            if (sb.length() > 0) sb.append("  •  ");
            sb.append(store.getAddress().trim());
        }
        if (sb.length() == 0) return;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(cardBg);
        c.drawRoundRect(r, 18f, 18f, p);

        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(primaryText);
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        tp.setTextSize(Math.max(18f, r.height() * 0.30f));
        tp.setTextAlign(Paint.Align.CENTER);
        c.drawText(sb.toString(), r.centerX(), r.centerY() + tp.getTextSize() * 0.35f, tp);
    }

    private static void drawChipsRow(Canvas c, List<String> chips, float left, float top,
                                     float maxW, float maxH, int accent, int primaryText, float scale) {
        TextPaint cp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        cp.setColor(primaryText);
        cp.setTextSize(Math.max(16f, 22f * scale));
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(Color.argb(36, Color.red(accent), Color.green(accent), Color.blue(accent)));

        float x = left;
        float y = top;
        float chipH = cp.getTextSize() + 18f;
        for (String text : chips) {
            float cw = Math.min(maxW, cp.measureText(text) + 28f);
            if (x + cw > left + maxW) {
                x = left;
                y += chipH + 8f;
            }
            if (y + chipH > top + maxH) break;
            c.drawRoundRect(new RectF(x, y, x + cw, y + chipH), 14f, 14f, bg);
            c.drawText(text, x + 14f, y + cp.getTextSize() + 5f, cp);
            x += cw + 10f;
        }
    }

    private static List<String> collectPromoBadges(Context ctx, PosterConfig cfg) {
        List<String> list = new ArrayList<>();
        if (cfg.promoSpecialOffer) list.add(ctx.getString(R.string.poster_promo_special_offer));
        if (cfg.promoLimitedTime) list.add(ctx.getString(R.string.poster_promo_limited_time));
        if (cfg.promoBestSeller) list.add(ctx.getString(R.string.poster_promo_best_seller));
        if (cfg.promoNewProduct) list.add(ctx.getString(R.string.poster_promo_new));
        if (cfg.promoFreeGift) list.add(ctx.getString(R.string.poster_promo_free_gift));
        if (cfg.promoLimitedStock) list.add(ctx.getString(R.string.poster_promo_limited_stock));
        return list;
    }

    private static List<String> collectFeatureChips(Context ctx, Product p, PosterConfig cfg) {
        List<String> list = new ArrayList<>();
        if (p == null) return list;
        if (cfg.showCategory && p.getCategoryName() != null && !p.getCategoryName().trim().isEmpty()) {
            list.add(p.getCategoryName().trim());
        }
        if (cfg.showColor && p.getColor() != null && !p.getColor().trim().isEmpty()) {
            list.add(p.getColor().trim());
        }
        if (cfg.showSize && p.getSize() != null && !p.getSize().trim().isEmpty()) {
            list.add(p.getSize().trim());
        }
        if (cfg.showMaterial && p.getMaterial() != null && !p.getMaterial().trim().isEmpty()) {
            list.add(p.getMaterial().trim());
        }
        if (cfg.showBrand && p.getBrand() != null && !p.getBrand().trim().isEmpty()) {
            list.add(p.getBrand().trim());
        }
        return list;
    }

    private static List<String> collectServiceChips(Context ctx, PosterConfig cfg) {
        List<String> list = new ArrayList<>();
        if (cfg.serviceFreeDelivery) list.add(ctx.getString(R.string.poster_service_free_delivery));
        if (cfg.serviceFastDelivery) list.add(ctx.getString(R.string.poster_service_fast_delivery));
        if (cfg.serviceEasyReturns) list.add(ctx.getString(R.string.poster_service_easy_returns));
        if (cfg.serviceWarranty) list.add(ctx.getString(R.string.poster_service_warranty));
        if (cfg.serviceCod) list.add(ctx.getString(R.string.poster_service_cod));
        if (cfg.serviceWhatsapp) list.add(ctx.getString(R.string.poster_service_whatsapp));
        return list;
    }

    private static StaticLayout buildLayout(String text, TextPaint paint, int width,
                                            Layout.Alignment align, boolean rtl) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, Math.max(10, width))
                .setAlignment(align)
                .setTextDirection(rtl ? android.text.TextDirectionHeuristics.RTL : android.text.TextDirectionHeuristics.LTR)
                .build();
    }
}
