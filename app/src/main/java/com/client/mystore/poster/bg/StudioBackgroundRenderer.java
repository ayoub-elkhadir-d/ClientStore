package com.client.mystore.poster.bg;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import com.client.mystore.poster.model.PosterBackground;

/**
 * Renders original, clean, low-noise studio backgrounds for product posters
 * at both thumbnail (270x338) and high-resolution (1080x1350) sizes.
 */
public final class StudioBackgroundRenderer {

    private StudioBackgroundRenderer() {
    }

    public static Bitmap render(PosterBackground bg, int width, int height) {
        int safeW = Math.max(64, width);
        int safeH = Math.max(64, height);
        Bitmap bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        String spec = bg != null && bg.getStyleSpec() != null ? bg.getStyleSpec() : "";
        String[] parts = spec.split("\\|");
        int topColor = parseColor(parts.length > 0 ? parts[0] : "#F8FAFC", 0xFFF8FAFC);
        int midColor = parseColor(parts.length > 1 ? parts[1] : "#F1F5F9", 0xFFF1F5F9);
        int botColor = parseColor(parts.length > 2 ? parts[2] : "#E2E8F0", 0xFFE2E8F0);
        int accentColor = parseColor(parts.length > 3 ? parts[3] : "#2563EB", 0xFF2563EB);
        String pattern = parts.length > 4 ? parts[4] : "STUDIO_SPOT";

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(
                0f, 0f, safeW * 0.25f, safeH,
                new int[]{topColor, midColor, botColor},
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, safeW, safeH, paint);
        paint.setShader(null);

        switch (pattern) {
            case "STUDIO_SPOT":
                drawStudioSpot(c, safeW, safeH, accentColor, paint);
                break;
            case "ARCH_PODIUM":
                drawArchPodium(c, safeW, safeH, accentColor, paint);
                break;
            case "RADIAL_LUX":
                drawRadialLux(c, safeW, safeH, accentColor, paint);
                break;
            case "MINIMAL_FRAME":
                drawMinimalFrame(c, safeW, safeH, accentColor, paint);
                break;
            case "SOFT_WAVE":
                drawSoftWave(c, safeW, safeH, accentColor, paint);
                break;
            case "DIAGONAL_GLOW":
                drawDiagonalGlow(c, safeW, safeH, accentColor, paint);
                break;
            case "BOKEH_SOFT":
                drawBokehSoft(c, safeW, safeH, accentColor, paint);
                break;
            case "GRID_TECH":
                drawGridTech(c, safeW, safeH, accentColor, paint);
                break;
            case "RIBBON_OFFER":
                drawRibbonOffer(c, safeW, safeH, accentColor, paint);
                break;
            case "PAPER_GRAIN":
                drawPaperGrain(c, safeW, safeH, accentColor, paint);
                break;
            default:
                drawStudioSpot(c, safeW, safeH, accentColor, paint);
                break;
        }
        return bmp;
    }

    private static void drawStudioSpot(Canvas c, int w, int h, int accent, Paint p) {
        p.setShader(new RadialGradient(w * 0.5f, h * 0.36f, w * 0.65f,
                withAlpha(Color.WHITE, 46), withAlpha(Color.WHITE, 0), Shader.TileMode.CLAMP));
        c.drawCircle(w * 0.5f, h * 0.36f, w * 0.65f, p);
        p.setShader(null);

        // Subtle studio floor horizon & soft shadow ellipse leaving center open for product
        p.setColor(withAlpha(accent, 22));
        c.drawRect(0f, h * 0.72f, w, h, p);
        p.setColor(withAlpha(Color.BLACK, 18));
        c.drawOval(new RectF(w * 0.20f, h * 0.70f, w * 0.80f, h * 0.76f), p);
    }

    private static void drawArchPodium(Canvas c, int w, int h, int accent, Paint p) {
        p.setColor(withAlpha(accent, 26));
        RectF arch = new RectF(w * 0.14f, h * 0.12f, w * 0.86f, h * 0.90f);
        c.drawRoundRect(arch, w * 0.36f, w * 0.36f, p);

        p.setColor(withAlpha(accent, 42));
        c.drawRoundRect(new RectF(w * 0.16f, h * 0.72f, w * 0.84f, h * 0.82f), w * 0.04f, w * 0.04f, p);
    }

    private static void drawRadialLux(Canvas c, int w, int h, int accent, Paint p) {
        p.setShader(new RadialGradient(w * 0.5f, h * 0.42f, w * 0.72f,
                withAlpha(accent, 58), withAlpha(accent, 0), Shader.TileMode.CLAMP));
        c.drawCircle(w * 0.5f, h * 0.42f, w * 0.72f, p);
        p.setShader(null);
    }

    private static void drawMinimalFrame(Canvas c, int w, int h, int accent, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, w * 0.005f));
        p.setColor(withAlpha(accent, 78));
        float pad = w * 0.06f;
        c.drawRoundRect(new RectF(pad, pad, w - pad, h - pad), w * 0.03f, w * 0.03f, p);
        p.setStyle(Paint.Style.FILL);
    }

    private static void drawSoftWave(Canvas c, int w, int h, int accent, Paint p) {
        Path path = new Path();
        path.moveTo(0f, h * 0.70f);
        path.cubicTo(w * 0.35f, h * 0.62f, w * 0.65f, h * 0.78f, w, h * 0.68f);
        path.lineTo(w, h);
        path.lineTo(0f, h);
        path.close();
        p.setColor(withAlpha(accent, 34));
        c.drawPath(path, p);

        Path topWave = new Path();
        topWave.moveTo(0f, 0f);
        topWave.lineTo(w, 0f);
        topWave.lineTo(w, h * 0.14f);
        topWave.cubicTo(w * 0.65f, h * 0.22f, w * 0.30f, h * 0.08f, 0f, h * 0.18f);
        topWave.close();
        p.setColor(withAlpha(accent, 22));
        c.drawPath(topWave, p);
    }

    private static void drawDiagonalGlow(Canvas c, int w, int h, int accent, Paint p) {
        p.setShader(new LinearGradient(0f, 0f, w, h,
                new int[]{withAlpha(accent, 55), withAlpha(accent, 0), withAlpha(accent, 40)},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, w, h, p);
        p.setShader(null);
    }

    private static void drawBokehSoft(Canvas c, int w, int h, int accent, Paint p) {
        p.setColor(withAlpha(accent, 28));
        c.drawCircle(w * 0.18f, h * 0.20f, w * 0.18f, p);
        c.drawCircle(w * 0.84f, h * 0.28f, w * 0.14f, p);
        c.drawCircle(w * 0.15f, h * 0.78f, w * 0.16f, p);
        c.drawCircle(w * 0.86f, h * 0.82f, w * 0.20f, p);
        p.setColor(withAlpha(Color.WHITE, 20));
        c.drawCircle(w * 0.50f, h * 0.42f, w * 0.30f, p);
    }

    private static void drawGridTech(Canvas c, int w, int h, int accent, Paint p) {
        p.setColor(withAlpha(accent, 26));
        p.setStrokeWidth(Math.max(1f, w * 0.002f));
        float step = w / 10f;
        for (float x = step; x < w; x += step) {
            c.drawLine(x, 0f, x, h, p);
        }
        for (float y = step; y < h; y += step) {
            c.drawLine(0f, y, w, y, p);
        }
        drawRadialLux(c, w, h, accent, p);
    }

    private static void drawRibbonOffer(Canvas c, int w, int h, int accent, Paint p) {
        p.setColor(withAlpha(accent, 38));
        Path corner = new Path();
        corner.moveTo(0f, 0f);
        corner.lineTo(w * 0.48f, 0f);
        corner.lineTo(0f, h * 0.22f);
        corner.close();
        c.drawPath(corner, p);

        p.setColor(withAlpha(accent, 24));
        c.drawRect(0f, h * 0.76f, w, h, p);
    }

    private static void drawPaperGrain(Canvas c, int w, int h, int accent, Paint p) {
        p.setColor(withAlpha(accent, 14));
        float step = Math.max(12f, w / 28f);
        float r = Math.max(1f, w * 0.0018f);
        for (float y = step * 0.5f; y < h; y += step) {
            for (float x = step * 0.5f; x < w; x += step) {
                if (((int) (x + y)) % 3 == 0) {
                    c.drawCircle(x, y, r, p);
                }
            }
        }
        drawStudioSpot(c, w, h, accent, p);
    }

    private static int parseColor(String hex, int fallback) {
        try {
            return Color.parseColor(hex.trim());
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
