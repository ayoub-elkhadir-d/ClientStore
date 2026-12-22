package com.client.mystore.poster.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import com.client.mystore.poster.model.PosterDocument;
import com.client.mystore.poster.model.PosterElement;
import com.client.mystore.poster.model.PosterStyle;
import com.client.mystore.poster.model.PosterStyleCatalog;

import java.io.File;

/**
 * Renders a PosterDocument onto a Bitmap with style-specific backgrounds,
 * decorative archetypes, typography, image composition effects, and optional editor guides.
 */
public final class PosterDocumentRenderer {

    private PosterDocumentRenderer() {
    }

    public static Bitmap render(Context context, PosterDocument doc, int targetMaxPx,
                                String selectedElementId, boolean showGuides) {
        if (doc == null) return null;
        PosterStyle style = PosterStyleCatalog.getById(doc.styleId);

        float scale = Math.min(1f, (float) targetMaxPx / Math.max(doc.canvasWidth, doc.canvasHeight));
        int w = Math.max(240, Math.round(doc.canvasWidth * scale));
        int h = Math.max(240, Math.round(doc.canvasHeight * scale));

        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);

        drawBackground(c, w, h, doc, style);
        drawArchetypeDecor(c, w, h, style);

        Bitmap productBmp = loadBitmap(doc.productImagePath);

        for (PosterElement e : doc.getElementsSortedByZ()) {
            if (!e.visible) continue;
            RectF box = elementRect(e, w, h);
            if (e.type == PosterElement.Type.IMAGE) {
                drawProductElement(c, box, e, productBmp, style);
            } else if (e.type == PosterElement.Type.BADGE) {
                drawBadgeElement(c, box, e, style, scale);
            } else if (e.type == PosterElement.Type.PRICE) {
                drawPriceElement(c, out, box, e, style, scale);
            } else if (e.type == PosterElement.Type.FOOTER) {
                drawFooterElement(c, box, e, style, scale);
            } else {
                drawTextElement(c, out, box, e, style, scale, doc.rtl);
            }

            if (selectedElementId != null && selectedElementId.equals(e.id)) {
                Paint sel = new Paint(Paint.ANTI_ALIAS_FLAG);
                sel.setStyle(Paint.Style.STROKE);
                sel.setStrokeWidth(Math.max(2f, 3f * scale));
                sel.setColor(0xFF2563EB);
                sel.setPathEffect(new DashPathEffect(new float[]{12f, 8f}, 0));
                c.drawRect(box, sel);
            }
        }

        if (showGuides) {
            Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
            g.setColor(0x442563EB);
            g.setStrokeWidth(1.5f);
            c.drawLine(w / 2f, 0, w / 2f, h, g);
            c.drawLine(0, h / 2f, w, h / 2f, g);
        }

        if (productBmp != null && !productBmp.isRecycled()) {
            productBmp.recycle();
        }
        return out;
    }

    public static RectF elementRect(PosterElement e, int w, int h) {
        float bw = w * e.widthRatio * e.scale;
        float bh = h * e.heightRatio * e.scale;
        float cx = w * e.x;
        float cy = h * e.y;
        return new RectF(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f);
    }

    private static void drawBackground(Canvas c, int w, int h, PosterDocument doc, PosterStyle s) {
        Bitmap bg = loadBitmap(doc.preservedBackgroundPath);
        if (bg != null) {
            RectF dst = new RectF(0, 0, w, h);
            c.drawBitmap(bg, null, dst, new Paint(Paint.FILTER_BITMAP_FLAG));
            bg.recycle();
            return;
        }
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, w * 0.4f, h, s.bgTopColor, s.bgBottomColor, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
    }

    private static void drawArchetypeDecor(Canvas c, int w, int h, PosterStyle s) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        switch (s.archetype) {
            case LUXURY_FRAME:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(w * 0.008f);
                p.setColor(s.accentColor);
                float m = w * 0.045f;
                c.drawRect(m, m, w - m, h - m, p);
                break;
            case MODERN_BLUE_WAVE:
                p.setColor(s.accentColor);
                p.setAlpha(28);
                Path wave = new Path();
                wave.moveTo(0, h * 0.72f);
                wave.quadTo(w * 0.5f, h * 0.62f, w, h * 0.76f);
                wave.lineTo(w, h);
                wave.lineTo(0, h);
                wave.close();
                c.drawPath(wave, p);
                break;
            case ELEGANT_ARCH:
                p.setColor(s.surfaceColor);
                c.drawRoundRect(new RectF(w * 0.14f, h * 0.12f, w * 0.86f, h * 0.68f), w * 0.36f, w * 0.36f, p);
                break;
            case DARK_TECH_HUD:
            case ELECTRONICS_SPEC:
                p.setStyle(Paint.Style.STROKE);
                p.setColor(s.accentColor);
                p.setAlpha(55);
                p.setStrokeWidth(2f);
                c.drawLine(w * 0.06f, h * 0.06f, w * 0.24f, h * 0.06f, p);
                c.drawLine(w * 0.76f, h * 0.94f, w * 0.94f, h * 0.94f, p);
                break;
            case GEOMETRIC_BLOCKS:
                p.setColor(s.secondaryColor);
                p.setAlpha(45);
                c.drawRect(0, 0, w * 0.38f, h * 0.34f, p);
                p.setColor(s.accentColor);
                p.setAlpha(35);
                c.drawCircle(w * 0.85f, h * 0.22f, w * 0.16f, p);
                break;
            case BEAUTY_GLOW:
            case STUDIO_SPOTLIGHT:
                p.setColor(Color.WHITE);
                p.setAlpha(s.darkCharacter ? 36 : 140);
                c.drawCircle(w * 0.5f, h * 0.36f, w * 0.32f, p);
                break;
            default:
                break;
        }
    }

    private static void drawProductElement(Canvas c, RectF box, PosterElement e, Bitmap bmp, PosterStyle s) {
        c.save();
        if (e.rotationDeg != 0f) {
            c.rotate(e.rotationDeg, box.centerX(), box.centerY());
        }
        if (e.glowEnabled) {
            Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow.setColor(s.accentColor);
            glow.setAlpha(45);
            c.drawCircle(box.centerX(), box.centerY(), Math.min(box.width(), box.height()) * 0.48f, glow);
        }
        if (e.shadowEnabled) {
            Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
            sh.setColor(0x24000000);
            c.drawOval(new RectF(box.left + box.width() * 0.15f, box.bottom - box.height() * 0.08f,
                    box.right - box.width() * 0.15f, box.bottom + box.height() * 0.03f), sh);
        }
        if (bmp != null) {
            float ratio = Math.min(box.width() / bmp.getWidth(), box.height() / bmp.getHeight());
            float dw = bmp.getWidth() * ratio;
            float dh = bmp.getHeight() * ratio;
            RectF dst = new RectF(box.centerX() - dw / 2f, box.centerY() - dh / 2f,
                    box.centerX() + dw / 2f, box.centerY() + dh / 2f);
            if (e.outlineEnabled) {
                Paint outP = new Paint(Paint.ANTI_ALIAS_FLAG);
                outP.setStyle(Paint.Style.STROKE);
                outP.setStrokeWidth(4f);
                outP.setColor(s.accentColor);
                c.drawRoundRect(dst, 16f, 16f, outP);
            }
            c.drawBitmap(bmp, null, dst, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        } else {
            Paint ph = new Paint(Paint.ANTI_ALIAS_FLAG);
            ph.setColor(s.surfaceColor);
            c.drawRoundRect(box, 24f, 24f, ph);
        }
        c.restore();
    }

    private static void drawTextElement(Canvas c, Bitmap canvasBmp, RectF box, PosterElement e,
                                        PosterStyle s, float scale, boolean rtl) {
        if (e.text == null || e.text.trim().isEmpty()) return;
        int sampledBg = sampleRegionAverageColor(canvasBmp, box);
        int desired = e.colorOverride != 0 ? e.colorOverride
                : (e.type == PosterElement.Type.TITLE ? s.textColor : s.mutedTextColor);

        int resolvedColor = resolveReadableTextColor(desired, sampledBg, e.colorOverride != 0);
        if (contrastRatio(resolvedColor, sampledBg) < 4.5) {
            Paint scrim = new Paint(Paint.ANTI_ALIAS_FLAG);
            scrim.setColor(relativeLuminance(resolvedColor) > 0.45 ? 0xD90F172A : 0xE6FFFFFF);
            c.drawRoundRect(box, 14f * scale, 14f * scale, scrim);
        }

        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(resolvedColor);
        tp.setTextSize(Math.max(11f, e.fontSizeSp * 2.2f * scale));
        tp.setTypeface(Typeface.create(s.fontFamily,
                e.type == PosterElement.Type.TITLE ? Typeface.BOLD : Typeface.NORMAL));

        Layout.Alignment align = Layout.Alignment.ALIGN_CENTER;
        if (e.alignment < 0) align = rtl ? Layout.Alignment.ALIGN_OPPOSITE : Layout.Alignment.ALIGN_NORMAL;
        else if (e.alignment > 0) align = rtl ? Layout.Alignment.ALIGN_NORMAL : Layout.Alignment.ALIGN_OPPOSITE;

        int maxW = Math.max(40, (int) box.width());
        StaticLayout sl = StaticLayout.Builder.obtain(e.text, 0, e.text.length(), tp, maxW)
                .setAlignment(align)
                .setTextDirection(rtl ? android.text.TextDirectionHeuristics.RTL : android.text.TextDirectionHeuristics.LTR)
                .setMaxLines(3)
                .build();
        c.save();
        c.translate(box.left, box.centerY() - sl.getHeight() / 2f);
        sl.draw(c);
        c.restore();
    }

    private static void drawPriceElement(Canvas c, Bitmap canvasBmp, RectF box, PosterElement e,
                                         PosterStyle s, float scale) {
        if (e.text == null || e.text.trim().isEmpty()) return;
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        int txtColor;
        if (s.priceStyle == PosterStyle.PriceStyle.MINIMAL_TEXT) {
            int sampledBg = sampleRegionAverageColor(canvasBmp, box);
            txtColor = resolveReadableTextColor(s.accentColor, sampledBg, false);
            if (contrastRatio(txtColor, sampledBg) < 4.5) {
                Paint scrim = new Paint(Paint.ANTI_ALIAS_FLAG);
                scrim.setColor(relativeLuminance(txtColor) > 0.45 ? 0xD90F172A : 0xE6FFFFFF);
                c.drawRoundRect(box, 14f * scale, 14f * scale, scrim);
            }
        } else if (s.priceStyle == PosterStyle.PriceStyle.OUTLINE_BOX) {
            int sampledBg = sampleRegionAverageColor(canvasBmp, box);
            txtColor = resolveReadableTextColor(s.textColor, sampledBg, false);
            if (contrastRatio(txtColor, sampledBg) < 4.5) {
                Paint scrim = new Paint(Paint.ANTI_ALIAS_FLAG);
                scrim.setColor(relativeLuminance(txtColor) > 0.45 ? 0xD90F172A : 0xE6FFFFFF);
                c.drawRoundRect(box, 14f * scale, 14f * scale, scrim);
            }
            bg.setStyle(Paint.Style.STROKE);
            bg.setStrokeWidth(3f * scale);
            bg.setColor(s.accentColor);
            c.drawRoundRect(box, 14f * scale, 14f * scale, bg);
        } else {
            bg.setColor(s.accentColor);
            float radius = s.priceStyle == PosterStyle.PriceStyle.RIBBON ? 8f * scale : box.height() / 2f;
            c.drawRoundRect(box, radius, radius, bg);
            txtColor = pickInkOnSolid(s.accentColor);
        }

        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(e.colorOverride != 0 ? e.colorOverride : txtColor);
        tp.setTextSize(Math.max(12f, e.fontSizeSp * 2.1f * scale));
        tp.setTypeface(Typeface.create(s.fontFamily, Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = tp.getFontMetrics();
        float baseline = box.centerY() - (fm.ascent + fm.descent) / 2f;
        c.drawText(e.text, box.centerX(), baseline, tp);
    }

    private static void drawBadgeElement(Canvas c, RectF box, PosterElement e, PosterStyle s, float scale) {
        if (e.text == null || e.text.trim().isEmpty()) return;
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(s.secondaryColor);
        if (s.priceStyle == PosterStyle.PriceStyle.CIRCLE_BURST) {
            c.drawCircle(box.centerX(), box.centerY(), Math.min(box.width(), box.height()) * 0.65f, bg);
        } else {
            c.drawRoundRect(box, box.height() / 2f, box.height() / 2f, bg);
        }
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(pickInkOnSolid(s.secondaryColor));
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        tp.setTextSize(Math.max(10f, e.fontSizeSp * 1.9f * scale));
        tp.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = tp.getFontMetrics();
        c.drawText(e.text, box.centerX(), box.centerY() - (fm.ascent + fm.descent) / 2f, tp);
    }

    private static void drawFooterElement(Canvas c, RectF box, PosterElement e, PosterStyle s, float scale) {
        if (e.text == null || e.text.trim().isEmpty()) return;
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(s.surfaceColor);
        bg.setAlpha(235);
        c.drawRoundRect(box, 16f * scale, 16f * scale, bg);
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        int txtColor = e.colorOverride != 0 ? e.colorOverride : pickInkOnSolid(s.surfaceColor);
        tp.setColor(txtColor);
        tp.setTextSize(Math.max(10f, e.fontSizeSp * 1.9f * scale));
        tp.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = tp.getFontMetrics();
        c.drawText(e.text, box.centerX(), box.centerY() - (fm.ascent + fm.descent) / 2f, tp);
    }

    public static int pickInkOnSolid(int bgColor) {
        return relativeLuminance(bgColor) > 0.45 ? 0xFF0F172A : Color.WHITE;
    }

    public static int resolveReadableTextColor(int desiredColor, int bgColor, boolean hasExplicitOverride) {
        if (contrastRatio(desiredColor, bgColor) >= 4.5) {
            return desiredColor;
        }
        if (hasExplicitOverride) {
            return desiredColor;
        }
        int dark = 0xFF0F172A;
        int light = Color.WHITE;
        return contrastRatio(dark, bgColor) >= contrastRatio(light, bgColor) ? dark : light;
    }

    public static double relativeLuminance(int color) {
        double r = ((color >> 16) & 0xFF) / 255.0;
        double g = ((color >> 8) & 0xFF) / 255.0;
        double b = (color & 0xFF) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    public static double contrastRatio(int c1, int c2) {
        double l1 = relativeLuminance(c1);
        double l2 = relativeLuminance(c2);
        double hi = Math.max(l1, l2);
        double lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }

    private static int sampleRegionAverageColor(Bitmap bmp, RectF box) {
        if (bmp == null || bmp.isRecycled()) return Color.WHITE;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int x0 = Math.max(0, Math.min(w - 1, Math.round(box.left)));
        int x1 = Math.max(x0, Math.min(w - 1, Math.round(box.right)));
        int y0 = Math.max(0, Math.min(h - 1, Math.round(box.top)));
        int y1 = Math.max(y0, Math.min(h - 1, Math.round(box.bottom)));

        long sr = 0, sg = 0, sb = 0;
        int samples = 0;
        for (int iy = 0; iy < 5; iy++) {
            int y = y0 + ((y1 - y0) * iy) / 4;
            for (int ix = 0; ix < 5; ix++) {
                int x = x0 + ((x1 - x0) * ix) / 4;
                int px = bmp.getPixel(x, y);
                sr += (px >> 16) & 0xFF;
                sg += (px >> 8) & 0xFF;
                sb += px & 0xFF;
                samples++;
            }
        }
        return Color.rgb((int) (sr / samples), (int) (sg / samples), (int) (sb / samples));
    }

    private static Bitmap loadBitmap(String path) {
        if (path == null || path.trim().isEmpty()) return null;
        File f = new File(path);
        if (!f.exists() || !f.isFile()) return null;
        return BitmapFactory.decodeFile(path);
    }
}
