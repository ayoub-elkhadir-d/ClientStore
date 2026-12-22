package com.client.mystore.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.client.mystore.models.ChartSettingsConfig;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Interactive multi-type statistics chart supporting 6 chart styles (Line, Smooth Line, Area,
 * Bar, Grouped Bar, Stacked Bar), up to 5 toggleable metrics, dynamic currency formatting,
 * non-overlapping axes, and tap-to-inspect tooltips.
 */
public class SalesProfitSplineChartView extends View {

    public static class ChartPoint {
        public final String label;
        public final double revenue;
        public final double profit;
        public final int invoiceCount;
        public final double collected;
        public final double outstanding;

        public ChartPoint(String label, double revenue, double profit) {
            this(label, revenue, profit, 0, revenue, 0.0);
        }

        public ChartPoint(String label, double revenue, double profit,
                          int invoiceCount, double collected, double outstanding) {
            this.label = label != null ? label : "";
            this.revenue = Double.isFinite(revenue) ? revenue : 0.0;
            this.profit = Double.isFinite(profit) ? profit : 0.0;
            this.invoiceCount = Math.max(0, invoiceCount);
            this.collected = Double.isFinite(collected) ? collected : 0.0;
            this.outstanding = Double.isFinite(outstanding) ? outstanding : 0.0;
        }
    }

    public static int getSalesColor(Context context) {
        return com.client.mystore.utils.ThemeManager.primary(context);
    }

    public static final int COLOR_PROFIT = 0xFF0D9488;
    public static final int COLOR_INVOICES = 0xFF7C3AED;
    public static final int COLOR_COLLECTED = 0xFF16A34A;
    public static final int COLOR_OUTSTANDING = 0xFFD97706;

    private static final int COLOR_GRID = 0xFFE2E8F0;
    private static final int COLOR_LABEL = 0xFF64748B;
    private static final int COLOR_GUIDE = 0xFF94A3B8;

    private final List<ChartPoint> points = new ArrayList<>();
    private ChartSettingsConfig config = new ChartSettingsConfig();
    private String currencySuffix = "DH";
    private int selectedIndex = -1;

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path areaPath = new Path();

    private float lastChartLeft, lastChartRight;

    public SalesProfitSplineChartView(Context context) {
        super(context);
        init();
    }

    public SalesProfitSplineChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SalesProfitSplineChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;

        gridPaint.setColor(COLOR_GRID);
        gridPaint.setStrokeWidth(1f * d);
        gridPaint.setStyle(Paint.Style.STROKE);

        labelPaint.setColor(COLOR_LABEL);
        labelPaint.setTextSize(10f * d);

        linePaint.setStrokeWidth(2.3f * d);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);
        barPaint.setStyle(Paint.Style.FILL);

        guidePaint.setColor(COLOR_GUIDE);
        guidePaint.setStrokeWidth(1.1f * d);
        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setPathEffect(new DashPathEffect(new float[]{4f * d, 4f * d}, 0));

        dotPaint.setStyle(Paint.Style.FILL);
        ringPaint.setColor(Color.WHITE);
        ringPaint.setStyle(Paint.Style.FILL);

        tooltipBgPaint.setColor(0xFF0F172A);
        tooltipBgPaint.setStyle(Paint.Style.FILL);

        tooltipBorderPaint.setColor(0xFF334155);
        tooltipBorderPaint.setStyle(Paint.Style.STROKE);
        tooltipBorderPaint.setStrokeWidth(1f * d);

        tooltipTextPaint.setColor(Color.WHITE);
        tooltipTextPaint.setTextSize(10.5f * d);
    }

    public void setData(@Nullable List<ChartPoint> newPoints) {
        points.clear();
        if (newPoints != null) {
            for (ChartPoint p : newPoints) {
                if (p != null) points.add(p);
            }
        }
        selectedIndex = -1;
        invalidate();
    }

    public void setConfig(@Nullable ChartSettingsConfig cfg, @Nullable String currency) {
        if (cfg != null) this.config = cfg;
        this.currencySuffix = (currency == null || currency.trim().isEmpty() || "درهم".equals(currency.trim()))
                ? "DH" : currency.trim();
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (points.isEmpty() || lastChartRight <= lastChartLeft) return super.onTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            float x = Math.max(lastChartLeft, Math.min(lastChartRight, event.getX()));
            int n = points.size();
            int idx;
            if (n == 1) {
                idx = 0;
            } else {
                float ratio = (x - lastChartLeft) / (lastChartRight - lastChartLeft);
                idx = Math.round(ratio * (n - 1));
                idx = Math.max(0, Math.min(n - 1, idx));
            }
            if (selectedIndex != idx) {
                selectedIndex = idx;
                invalidate();
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    private static class SeriesDef {
        final String name;
        final int color;
        final boolean isMonetary;
        final double[] values;

        SeriesDef(String name, int color, boolean isMonetary, double[] values) {
            this.name = name;
            this.color = color;
            this.isMonetary = isMonetary;
            this.values = values;
        }
    }

    private List<SeriesDef> buildActiveSeries() {
        List<SeriesDef> list = new ArrayList<>();
        int n = points.size();
        boolean fr = "fr".equalsIgnoreCase(getResources().getConfiguration().getLocales().get(0).getLanguage());

        if (config.showSales) {
            double[] v = new double[n];
            for (int i = 0; i < n; i++) v[i] = points.get(i).revenue;
            list.add(new SeriesDef(fr ? "Ventes" : "المبيعات", getSalesColor(getContext()), true, v));
        }
        if (config.showProfit) {
            double[] v = new double[n];
            for (int i = 0; i < n; i++) v[i] = points.get(i).profit;
            list.add(new SeriesDef(fr ? "Bénéfice" : "الربح الصافي", COLOR_PROFIT, true, v));
        }
        if (config.showCollected) {
            double[] v = new double[n];
            for (int i = 0; i < n; i++) v[i] = points.get(i).collected;
            list.add(new SeriesDef(fr ? "Encaissé" : "المحصل", COLOR_COLLECTED, true, v));
        }
        if (config.showOutstanding) {
            double[] v = new double[n];
            for (int i = 0; i < n; i++) v[i] = points.get(i).outstanding;
            list.add(new SeriesDef(fr ? "Reste" : "المتبقي", COLOR_OUTSTANDING, true, v));
        }
        if (config.showInvoices) {
            double[] v = new double[n];
            for (int i = 0; i < n; i++) v[i] = points.get(i).invoiceCount;
            list.add(new SeriesDef(fr ? "Factures" : "الفواتير", COLOR_INVOICES, false, v));
        }
        return list;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float padLeft = 54f * d;
        float padRight = 14f * d;
        float padTop = 14f * d;
        float padBottom = 26f * d;

        float chartLeft = padLeft;
        float chartRight = Math.max(chartLeft + 1f, w - padRight);
        float chartTop = padTop;
        float chartBottom = Math.max(chartTop + 1f, h - padBottom);
        float chartH = chartBottom - chartTop;
        float chartW = chartRight - chartLeft;
        lastChartLeft = chartLeft;
        lastChartRight = chartRight;

        if (points.isEmpty()) {
            drawEmptyMessage(canvas, w, h);
            return;
        }

        List<SeriesDef> seriesList = buildActiveSeries();
        if (seriesList.isEmpty()) {
            drawEmptyMessage(canvas, w, h);
            return;
        }

        boolean isStacked = config.chartType == ChartSettingsConfig.CHART_STACKED_BAR;
        double minVal = 0.0;
        double maxVal = 1.0;
        boolean hasNonZero = false;

        if (isStacked) {
            for (int i = 0; i < points.size(); i++) {
                double sum = 0;
                for (SeriesDef s : seriesList) {
                    if (s.values[i] != 0) hasNonZero = true;
                    sum += Math.max(0, s.values[i]);
                }
                maxVal = Math.max(maxVal, sum);
            }
        } else {
            for (SeriesDef s : seriesList) {
                for (double v : s.values) {
                    if (v != 0) hasNonZero = true;
                    maxVal = Math.max(maxVal, v);
                    minVal = Math.min(minVal, v);
                }
            }
        }

        double range = Math.max(1.0, maxVal - minVal) * 1.15;
        maxVal = minVal + range;

        boolean monetaryAxis = config.hasAnyMonetaryMetricEnabled();
        // Horizontal grid & Y labels
        labelPaint.setTextAlign(Paint.Align.RIGHT);
        for (int g = 0; g <= 3; g++) {
            float ratio = g / 3f;
            float y = chartBottom - ratio * chartH;
            canvas.drawLine(chartLeft, y, chartRight, y, gridPaint);
            double tick = minVal + ratio * (maxVal - minVal);
            String txt = monetaryAxis ? formatAxisMoney(tick) : String.valueOf(Math.round(tick));
            canvas.drawText(txt, chartLeft - 6f * d, y + 3.5f * d, labelPaint);
        }

        // X-axis labels (non-overlapping)
        int n = points.size();
        int step = Math.max(1, (int) Math.ceil(n / 6.0));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            if (i % step != 0 && i != n - 1) continue;
            float x = xForIndex(i, n, chartLeft, chartW);
            canvas.drawText(points.get(i).label, x, h - 6f * d, labelPaint);
        }

        if (!hasNonZero) {
            drawEmptyMessage(canvas, w, h);
        }

        int type = config.chartType;
        if (type == ChartSettingsConfig.CHART_BAR || type == ChartSettingsConfig.CHART_GROUPED_BAR) {
            drawBars(canvas, seriesList, n, chartLeft, chartW, chartTop, chartBottom, chartH, minVal, maxVal,
                    type == ChartSettingsConfig.CHART_GROUPED_BAR, d);
        } else if (type == ChartSettingsConfig.CHART_STACKED_BAR) {
            drawStackedBars(canvas, seriesList, n, chartLeft, chartW, chartTop, chartBottom, chartH, minVal, maxVal, d);
        } else {
            boolean smooth = (type == ChartSettingsConfig.CHART_SMOOTH_LINE || type == ChartSettingsConfig.CHART_AREA);
            boolean fill = (type == ChartSettingsConfig.CHART_AREA);
            drawLines(canvas, seriesList, n, chartLeft, chartW, chartTop, chartBottom, chartH, minVal, maxVal, smooth, fill, d);
        }

        // Interactive Tooltip
        if (selectedIndex >= 0 && selectedIndex < n) {
            float sx = xForIndex(selectedIndex, n, chartLeft, chartW);
            canvas.drawLine(sx, chartTop, sx, chartBottom, guidePaint);
            drawTooltip(canvas, seriesList, selectedIndex, sx, chartTop, chartLeft, chartRight, d);
        }
    }

    private void drawLines(Canvas canvas, List<SeriesDef> seriesList, int n,
                           float chartLeft, float chartW, float chartTop, float chartBottom, float chartH,
                           double minVal, double maxVal, boolean smooth, boolean fill, float d) {
        for (SeriesDef s : seriesList) {
            Path path = linePath;
            Path area = areaPath;
            path.reset();
            area.reset();
            float[] xs = new float[n];
            float[] ys = new float[n];
            for (int i = 0; i < n; i++) {
                xs[i] = xForIndex(i, n, chartLeft, chartW);
                ys[i] = yForValue(s.values[i], minVal, maxVal, chartBottom, chartH);
            }
            path.moveTo(xs[0], ys[0]);
            area.moveTo(xs[0], chartBottom);
            area.lineTo(xs[0], ys[0]);

            for (int i = 1; i < n; i++) {
                if (smooth) {
                    float cx = (xs[i - 1] + xs[i]) / 2f;
                    path.cubicTo(cx, ys[i - 1], cx, ys[i], xs[i], ys[i]);
                    area.cubicTo(cx, ys[i - 1], cx, ys[i], xs[i], ys[i]);
                } else {
                    path.lineTo(xs[i], ys[i]);
                    area.lineTo(xs[i], ys[i]);
                }
            }
            area.lineTo(xs[n - 1], chartBottom);
            area.close();

            if (fill) {
                int topCol = (s.color & 0x00FFFFFF) | 0x40000000;
                int botCol = (s.color & 0x00FFFFFF) | 0x05000000;
                fillPaint.setShader(new LinearGradient(0, chartTop, 0, chartBottom, topCol, botCol, Shader.TileMode.CLAMP));
                canvas.drawPath(area, fillPaint);
            }
            linePaint.setColor(s.color);
            canvas.drawPath(path, linePaint);

            if (n <= 16 || selectedIndex >= 0) {
                for (int i = 0; i < n; i++) {
                    if (n > 16 && i != selectedIndex) continue;
                    float r = (i == selectedIndex) ? 4.5f * d : 3f * d;
                    canvas.drawCircle(xs[i], ys[i], r + 1.5f * d, ringPaint);
                    dotPaint.setColor(s.color);
                    canvas.drawCircle(xs[i], ys[i], r, dotPaint);
                }
            }
        }
    }

    private void drawBars(Canvas canvas, List<SeriesDef> seriesList, int n,
                          float chartLeft, float chartW, float chartTop, float chartBottom, float chartH,
                          double minVal, double maxVal, boolean grouped, float d) {
        int sCount = grouped ? seriesList.size() : 1;
        float slotW = chartW / Math.max(1, n);
        float groupW = slotW * 0.72f;
        float barW = Math.max(3f * d, groupW / Math.max(1, sCount) - 2f * d);

        for (int i = 0; i < n; i++) {
            float centerX = xForIndex(i, n, chartLeft, chartW);
            float startX = centerX - (sCount * barW + (sCount - 1) * 2f * d) / 2f;
            for (int si = 0; si < sCount; si++) {
                SeriesDef s = seriesList.get(si);
                float bx = startX + si * (barW + 2f * d);
                float topY = yForValue(Math.max(0, s.values[i]), minVal, maxVal, chartBottom, chartH);
                barPaint.setColor(s.color);
                canvas.drawRoundRect(new RectF(bx, topY, bx + barW, chartBottom), 3f * d, 3f * d, barPaint);
            }
        }
    }

    private void drawStackedBars(Canvas canvas, List<SeriesDef> seriesList, int n,
                                 float chartLeft, float chartW, float chartTop, float chartBottom, float chartH,
                                 double minVal, double maxVal, float d) {
        float slotW = chartW / Math.max(1, n);
        float barW = Math.max(5f * d, slotW * 0.55f);

        for (int i = 0; i < n; i++) {
            float centerX = xForIndex(i, n, chartLeft, chartW);
            float bx = centerX - barW / 2f;
            double running = 0;
            for (SeriesDef s : seriesList) {
                double val = Math.max(0, s.values[i]);
                if (val <= 0) continue;
                float yBot = yForValue(running, minVal, maxVal, chartBottom, chartH);
                running += val;
                float yTop = yForValue(running, minVal, maxVal, chartBottom, chartH);
                barPaint.setColor(s.color);
                canvas.drawRect(bx, yTop, bx + barW, yBot, barPaint);
            }
        }
    }

    private void drawTooltip(Canvas canvas, List<SeriesDef> seriesList, int idx,
                             float sx, float chartTop, float chartLeft, float chartRight, float d) {
        List<String> lines = new ArrayList<>();
        lines.add(points.get(idx).label);
        for (SeriesDef s : seriesList) {
            String valStr = s.isMonetary
                    ? formatMoney(s.values[idx])
                    : String.valueOf(Math.round(s.values[idx]));
            lines.add(s.name + ": " + valStr);
        }

        float maxW = 0;
        for (String l : lines) {
            maxW = Math.max(maxW, tooltipTextPaint.measureText(l));
        }
        float pad = 8f * d;
        float lineH = 14f * d;
        float boxW = maxW + pad * 2f;
        float boxH = lines.size() * lineH + pad * 1.4f;

        float bx = sx - boxW / 2f;
        if (bx < chartLeft) bx = chartLeft;
        if (bx + boxW > chartRight) bx = chartRight - boxW;
        float by = chartTop + 2f * d;

        RectF rect = new RectF(bx, by, bx + boxW, by + boxH);
        canvas.drawRoundRect(rect, 8f * d, 8f * d, tooltipBgPaint);
        canvas.drawRoundRect(rect, 8f * d, 8f * d, tooltipBorderPaint);

        tooltipTextPaint.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < lines.size(); i++) {
            float ty = by + pad + (i + 0.7f) * lineH;
            canvas.drawText(lines.get(i), bx + pad, ty, tooltipTextPaint);
        }
    }

    private void drawEmptyMessage(Canvas canvas, int w, int h) {
        boolean fr = "fr".equalsIgnoreCase(getResources().getConfiguration().getLocales().get(0).getLanguage());
        String msg = fr ? "Aucune transaction sur cette période" : "لا توجد معاملات في هذه الفترة";
        labelPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(msg, w / 2f, h / 2f, labelPaint);
    }

    private static float xForIndex(int i, int n, float chartLeft, float chartW) {
        if (n <= 1) return chartLeft + chartW / 2f;
        return chartLeft + (i / (float) (n - 1)) * chartW;
    }

    private static float yForValue(double v, double minVal, double maxVal, float chartBottom, float chartH) {
        float ratio = (float) ((v - minVal) / Math.max(1e-6, maxVal - minVal));
        ratio = Math.max(0f, Math.min(1f, ratio));
        return chartBottom - ratio * chartH;
    }

    private String formatAxisMoney(double val) {
        if (Math.abs(val) >= 1_000_000) {
            return String.format(Locale.US, "%.1fM %s", val / 1_000_000.0, currencySuffix);
        } else if (Math.abs(val) >= 1_000) {
            return String.format(Locale.US, "%.0fk %s", val / 1_000.0, currencySuffix);
        }
        return String.format(Locale.US, "%.0f %s", val, currencySuffix);
    }

    public String formatMoney(double val) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.US);
        sym.setGroupingSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0.##", sym);
        return df.format(val) + " " + currencySuffix;
    }

    public static double computeSafeMaxValue(@Nullable List<ChartPoint> pts) {
        if (pts == null || pts.isEmpty()) return 100.0;
        double max = 0.0;
        for (ChartPoint p : pts) {
            if (p == null) continue;
            if (Double.isFinite(p.revenue)) max = Math.max(max, p.revenue);
            if (Double.isFinite(p.profit)) max = Math.max(max, p.profit);
        }
        return max <= 0.0 ? 100.0 : max * 1.15;
    }

    public static String formatAxisValue(double val) {
        if (!Double.isFinite(val) || val == 0.0) return "0";
        double abs = Math.abs(val);
        if (abs >= 1_000_000.0) {
            double m = val / 1_000_000.0;
            return (m == Math.rint(m))
                    ? String.format(Locale.US, "%.0fM", m)
                    : String.format(Locale.US, "%.1fM", m);
        } else if (abs >= 1_000.0) {
            double k = val / 1_000.0;
            return (k == Math.rint(k))
                    ? String.format(Locale.US, "%.0fK", k)
                    : String.format(Locale.US, "%.1fK", k);
        }
        return String.format(Locale.US, "%.0f", val);
    }
}
