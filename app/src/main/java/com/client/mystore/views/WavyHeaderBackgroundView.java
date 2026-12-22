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
 * Custom Canvas view rendering a rich royal-blue to deep-navy gradient header
 * with an organic curved bottom silhouette and internal layered blue shapes.
 */
public class WavyHeaderBackgroundView extends View {

    private final Paint mainGradientPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerBrightWavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path mainWavePath = new Path();
    private final Path innerBrightWavePath = new Path();
    private final Path highlightPath = new Path();
    private final Path shadowArcPath = new Path();

    private int lastW = -1;
    private int lastH = -1;

    public WavyHeaderBackgroundView(Context context) {
        super(context);
        init();
    }

    public WavyHeaderBackgroundView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public WavyHeaderBackgroundView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        ThemeManager.ThemePalette pal = ThemeManager.getPalette(getContext());
        mainGradientPaint.setStyle(Paint.Style.FILL);
        innerBrightWavePaint.setStyle(Paint.Style.FILL);
        highlightPaint.setStyle(Paint.Style.FILL);
        highlightPaint.setColor(ThemeManager.withAlpha(pal.secondaryAccent, 0x2E));
        shadowArcPaint.setStyle(Paint.Style.FILL);
        shadowArcPaint.setColor(ThemeManager.withAlpha(pal.primaryDeep, 0x33));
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

        float wf = w;
        float hf = h;

        ThemeManager.ThemePalette pal = ThemeManager.getPalette(getContext());
        mainGradientPaint.setShader(new LinearGradient(
                wf * 0.85f, 0f, wf * 0.15f, hf,
                new int[]{pal.primaryDeep, pal.primaryDark, pal.primary},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP
        ));

        innerBrightWavePaint.setShader(new LinearGradient(
                0f, hf * 0.35f, wf, hf,
                ThemeManager.withAlpha(pal.secondaryAccent, 0x38),
                ThemeManager.withAlpha(pal.primary, 0x1A),
                Shader.TileMode.CLAMP
        ));

        // Main outer silhouette: solid blue with a smooth, organic curved bottom edge
        // (No pale/white/grey strips extending outside this boundary)
        mainWavePath.reset();
        mainWavePath.moveTo(0f, 0f);
        mainWavePath.lineTo(wf, 0f);
        mainWavePath.lineTo(wf, hf * 0.92f);
        mainWavePath.cubicTo(
                wf * 0.80f, hf * 0.99f,
                wf * 0.60f, hf * 0.90f,
                wf * 0.42f, hf * 0.94f
        );
        mainWavePath.cubicTo(
                wf * 0.24f, hf * 0.98f,
                wf * 0.10f, hf,
                0f, hf * 0.95f
        );
        mainWavePath.close();

        // Internal bright royal-blue curved shape (clipped inside mainWavePath)
        innerBrightWavePath.reset();
        innerBrightWavePath.moveTo(0f, hf * 0.35f);
        innerBrightWavePath.cubicTo(
                wf * 0.28f, hf * 0.58f,
                wf * 0.56f, hf * 0.44f,
                wf, hf * 0.72f
        );
        innerBrightWavePath.lineTo(wf, hf);
        innerBrightWavePath.lineTo(0f, hf);
        innerBrightWavePath.close();

        // Upper-left bright blue highlight arc
        highlightPath.reset();
        highlightPath.moveTo(0f, 0f);
        highlightPath.lineTo(wf * 0.48f, 0f);
        highlightPath.cubicTo(
                wf * 0.38f, hf * 0.36f,
                wf * 0.20f, hf * 0.54f,
                0f, hf * 0.60f
        );
        highlightPath.close();

        // Upper-right deep navy depth arc
        shadowArcPath.reset();
        shadowArcPath.moveTo(wf * 0.58f, 0f);
        shadowArcPath.lineTo(wf, 0f);
        shadowArcPath.lineTo(wf, hf * 0.70f);
        shadowArcPath.cubicTo(
                wf * 0.82f, hf * 0.62f,
                wf * 0.68f, hf * 0.38f,
                wf * 0.58f, 0f
        );
        shadowArcPath.close();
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

        canvas.drawPath(mainWavePath, mainGradientPaint);

        canvas.save();
        canvas.clipPath(mainWavePath);
        canvas.drawPath(innerBrightWavePath, innerBrightWavePaint);
        canvas.drawPath(highlightPath, highlightPaint);
        canvas.drawPath(shadowArcPath, shadowArcPaint);
        canvas.restore();
    }
}
