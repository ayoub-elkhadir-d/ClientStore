package com.client.mystore.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;

import com.client.mystore.utils.ThemeManager;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Custom FrameLayout rendering a serrated/scalloped paper ticket or official document card
 * with subtle drop shadow, crisp blue-tinted border, and soft layered blue wave accents.
 */
public class SerratedDocumentCardView extends FrameLayout {

    public static final int STYLE_BON = 0;
    public static final int STYLE_FACTURE = 1;

    private int documentStyle = STYLE_BON;

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wavePaint1 = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wavePaint2 = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path ticketPath = new Path();
    private final Path waveTopPath = new Path();
    private final Path waveBottomPath = new Path();

    private int lastW = -1;
    private int lastH = -1;

    public SerratedDocumentCardView(@NonNull Context context) {
        super(context);
        init();
    }

    public SerratedDocumentCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SerratedDocumentCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setWillNotDraw(false);
        setClipToPadding(false);

        ThemeManager.ThemePalette pal = ThemeManager.getPalette(getContext());
        float d = getResources().getDisplayMetrics().density;
        shadowPaint.setColor(ThemeManager.withAlpha(pal.primaryDeep, 0x18));
        shadowPaint.setStyle(Paint.Style.FILL);

        fillPaint.setColor(pal.cardBackground);
        fillPaint.setStyle(Paint.Style.FILL);

        borderPaint.setColor(ThemeManager.isDarkModeActive(getContext()) ? pal.border : pal.primaryLight);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.1f * d);

        wavePaint1.setColor(ThemeManager.withAlpha(pal.primary, 0x14));
        wavePaint1.setStyle(Paint.Style.FILL);

        wavePaint2.setColor(ThemeManager.withAlpha(pal.secondaryAccent, 0x0D));
        wavePaint2.setStyle(Paint.Style.FILL);
    }

    public void setDocumentStyle(int style) {
        if (this.documentStyle != style) {
            this.documentStyle = style;
            lastW = -1;
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildPaths(w, h);
    }

    private void rebuildPaths(int w, int h) {
        if (w <= 0 || h <= 0) return;
        lastW = w;
        lastH = h;

        float d = getResources().getDisplayMetrics().density;
        float pad = 2f * d;
        float left = pad;
        float right = w - pad;
        float top = pad;
        float bottom = h - 3f * d;
        float toothR = 4.2f * d;
        float toothW = toothR * 2.2f;

        ticketPath.reset();
        ticketPath.moveTo(left, top + toothR);

        // Top serrated/scalloped edge
        int count = Math.max(4, (int) ((right - left) / toothW));
        float step = (right - left) / count;
        float r = step * 0.36f;
        for (int i = 0; i < count; i++) {
            float sx = left + i * step;
            float mx = sx + step * 0.5f;
            float ex = sx + step;
            ticketPath.quadTo(mx, top + r * 1.4f, ex, top);
        }

        // Right edge
        ticketPath.lineTo(right, bottom - toothR);

        // Bottom serrated/scalloped edge (right to left)
        for (int i = count - 1; i >= 0; i--) {
            float ex = left + i * step;
            float sx = ex + step;
            float mx = ex + step * 0.5f;
            ticketPath.quadTo(mx, bottom - r * 1.4f, ex, bottom);
        }
        ticketPath.close();

        // Decorative pale-blue waves clipped inside ticketPath
        waveTopPath.reset();
        if (documentStyle == STYLE_BON) {
            waveTopPath.moveTo(left, top);
            waveTopPath.lineTo(left + (right - left) * 0.65f, top);
            waveTopPath.cubicTo(
                    left + (right - left) * 0.45f, top + 24f * d,
                    left + (right - left) * 0.18f, top + 18f * d,
                    left, top + 34f * d);
            waveTopPath.close();
        }

        waveBottomPath.reset();
        waveBottomPath.moveTo(left, bottom);
        waveBottomPath.lineTo(right, bottom);
        waveBottomPath.lineTo(right, bottom - 26f * d);
        waveBottomPath.cubicTo(
                left + (right - left) * 0.72f, bottom - 34f * d,
                left + (right - left) * 0.35f, bottom - 6f * d,
                left, bottom - 18f * d);
        waveBottomPath.close();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (getWidth() != lastW || getHeight() != lastH) {
            rebuildPaths(getWidth(), getHeight());
        }
        float d = getResources().getDisplayMetrics().density;

        // Subtle drop shadow
        canvas.save();
        canvas.translate(0f, 2f * d);
        canvas.drawPath(ticketPath, shadowPaint);
        canvas.restore();

        // White ticket surface
        canvas.drawPath(ticketPath, fillPaint);

        // Clipped pale-blue wave accents
        canvas.save();
        canvas.clipPath(ticketPath);
        if (!waveTopPath.isEmpty()) {
            canvas.drawPath(waveTopPath, wavePaint1);
        }
        canvas.drawPath(waveBottomPath, documentStyle == STYLE_BON ? wavePaint1 : wavePaint2);
        canvas.restore();

        // Crisp blue-tinted border
        canvas.drawPath(ticketPath, borderPaint);

        super.onDraw(canvas);
    }
}
