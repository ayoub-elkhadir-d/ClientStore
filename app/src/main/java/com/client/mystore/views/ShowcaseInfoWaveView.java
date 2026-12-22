package com.client.mystore.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

import com.client.mystore.utils.ThemeManager;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Lower white information panel background with a smooth curved top edge
 * and layered light/medium-blue decorative waves exclusively near the bottom.
 */
public class ShowcaseInfoWaveView extends View {

    private final Paint whitePanelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topDividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint waveBackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint waveMidPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint waveFrontPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path panelPath = new Path();
    private final Path topCurvePath = new Path();
    private final Path waveBackPath = new Path();
    private final Path waveMidPath = new Path();
    private final Path waveFrontPath = new Path();

    private int lastW = -1;
    private int lastH = -1;

    public ShowcaseInfoWaveView(Context context) {
        super(context);
        init();
    }

    public ShowcaseInfoWaveView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ShowcaseInfoWaveView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        whitePanelPaint.setColor(0xFFFFFFFF);
        whitePanelPaint.setStyle(Paint.Style.FILL);

        topDividerPaint.setColor(0xFFE2E8F0);
        topDividerPaint.setStyle(Paint.Style.STROKE);
        topDividerPaint.setStrokeWidth(getResources().getDisplayMetrics().density * 0.9f);

        waveBackPaint.setStyle(Paint.Style.FILL);
        waveMidPaint.setStyle(Paint.Style.FILL);
        waveFrontPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildGeometry(w, h);
    }

    private void rebuildGeometry(int w, int h) {
        if (w <= 0 || h <= 0) return;
        lastW = w;
        lastH = h;
        float d = getResources().getDisplayMetrics().density;
        float waveAmp = Math.min(8f * d, h * 0.08f);

        // Smooth curved top transition of the white info panel
        panelPath.reset();
        panelPath.moveTo(0f, waveAmp);
        panelPath.cubicTo(w * 0.28f, 0f, w * 0.68f, waveAmp * 1.45f, w, waveAmp * 0.45f);
        panelPath.lineTo(w, h);
        panelPath.lineTo(0f, h);
        panelPath.close();

        topCurvePath.reset();
        topCurvePath.moveTo(0f, waveAmp);
        topCurvePath.cubicTo(w * 0.28f, 0f, w * 0.68f, waveAmp * 1.45f, w, waveAmp * 0.45f);

        ThemeManager.ThemePalette pal = ThemeManager.getPalette(getContext());
        waveBackPaint.setShader(new LinearGradient(
                0f, h * 0.50f, w, h,
                ThemeManager.withAlpha(pal.primaryLight, 0x33),
                ThemeManager.withAlpha(pal.secondaryAccent, 0x29), Shader.TileMode.CLAMP));

        waveMidPaint.setShader(new LinearGradient(
                0f, h * 0.60f, w, h,
                ThemeManager.withAlpha(pal.secondaryAccent, 0x30),
                ThemeManager.withAlpha(pal.primary, 0x3D), Shader.TileMode.CLAMP));

        waveFrontPaint.setShader(new LinearGradient(
                w, h * 0.68f, 0f, h,
                ThemeManager.withAlpha(pal.primary, 0x33),
                ThemeManager.withAlpha(pal.primaryLight, 0x24), Shader.TileMode.CLAMP));

        waveBackPath.reset();
        waveBackPath.moveTo(0f, h * 0.68f);
        waveBackPath.cubicTo(w * 0.30f, h * 0.52f, w * 0.66f, h * 0.88f, w, h * 0.60f);
        waveBackPath.lineTo(w, h);
        waveBackPath.lineTo(0f, h);
        waveBackPath.close();

        waveMidPath.reset();
        waveMidPath.moveTo(0f, h * 0.76f);
        waveMidPath.cubicTo(w * 0.26f, h * 0.64f, w * 0.56f, h * 0.94f, w, h * 0.72f);
        waveMidPath.lineTo(w, h);
        waveMidPath.lineTo(0f, h);
        waveMidPath.close();

        waveFrontPath.reset();
        waveFrontPath.moveTo(0f, h * 0.88f);
        waveFrontPath.cubicTo(w * 0.38f, h * 0.98f, w * 0.72f, h * 0.68f, w, h * 0.82f);
        waveFrontPath.lineTo(w, h);
        waveFrontPath.lineTo(0f, h);
        waveFrontPath.close();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (w != lastW || h != lastH) {
            rebuildGeometry(w, h);
        }

        int save = canvas.save();
        canvas.clipPath(panelPath);
        canvas.drawRect(0f, 0f, w, h, whitePanelPaint);
        canvas.drawPath(waveBackPath, waveBackPaint);
        canvas.drawPath(waveMidPath, waveMidPaint);
        canvas.drawPath(waveFrontPath, waveFrontPaint);
        canvas.restoreToCount(save);

        canvas.drawPath(topCurvePath, topDividerPaint);
    }
}
