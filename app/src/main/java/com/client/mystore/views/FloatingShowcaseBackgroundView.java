package com.client.mystore.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Clean, uncluttered pale-blue background for the product image showcase area.
 * Contains no podium, shelf, or decorative shapes that compete with the product image.
 */
public class FloatingShowcaseBackgroundView extends View {

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int lastW = -1;
    private int lastH = -1;

    public FloatingShowcaseBackgroundView(Context context) {
        super(context);
        init();
    }

    public FloatingShowcaseBackgroundView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public FloatingShowcaseBackgroundView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        bgPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildShader(w, h);
    }

    private void rebuildShader(int w, int h) {
        if (w <= 0 || h <= 0) return;
        lastW = w;
        lastH = h;
        bgPaint.setShader(new LinearGradient(
                0f, 0f, 0f, h,
                new int[]{0xFFF5F9FF, 0xFFEFF5FF, 0xFFE8F1FF},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (w != lastW || h != lastH) {
            rebuildShader(w, h);
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint);
    }
}
