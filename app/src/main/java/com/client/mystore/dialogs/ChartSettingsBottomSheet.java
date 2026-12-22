package com.client.mystore.dialogs;

import android.app.DatePickerDialog;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.client.mystore.R;
import com.client.mystore.models.ChartSettingsConfig;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Interactive BottomSheet for customizing the Home Dashboard chart:
 * 10 date ranges (including custom start/end), 6 chart types, and 5 toggleable metrics.
 */
public class ChartSettingsBottomSheet {

    public interface OnChartSettingsAppliedListener {
        void onApplied(ChartSettingsConfig updated);
    }

    public static void show(Context context, ChartSettingsConfig current, OnChartSettingsAppliedListener listener) {
        boolean fr = "fr".equalsIgnoreCase(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
        ChartSettingsConfig working = new ChartSettingsConfig();
        working.dateRange = current.dateRange;
        working.chartType = current.chartType;
        working.customStartMillis = current.customStartMillis > 0 ? current.customStartMillis : System.currentTimeMillis() - 6 * 86_400_000L;
        working.customEndMillis = current.customEndMillis > 0 ? current.customEndMillis : System.currentTimeMillis();
        working.showSales = current.showSales;
        working.showProfit = current.showProfit;
        working.showInvoices = current.showInvoices;
        working.showCollected = current.showCollected;
        working.showOutstanding = current.showOutstanding;

        BottomSheetDialog dialog = new BottomSheetDialog(context);
        ScrollView scroll = new ScrollView(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * context.getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        TextView title = new TextView(context);
        title.setText(fr ? "Paramètres du graphique" : "إعدادات الرسم البياني");
        title.setTextSize(18f);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setTextColor(ContextCompat.getColor(context, R.color.stitch_on_surface));
        root.addView(title);

        // 1. Date Range Section
        root.addView(sectionLabel(context, fr ? "Période" : "الفترة الزمنية"));
        ChipGroup cgRange = new ChipGroup(context);
        cgRange.setSingleSelection(true);
        cgRange.setSelectionRequired(true);

        String[] rangeLabels = fr
                ? new String[]{"Aujourd'hui", "7 derniers jours", "Ce mois", "Mois dernier", "30 jours", "3 mois", "6 mois", "Cette année", "Année dernière", "Personnalisée"}
                : new String[]{"اليوم", "آخر 7 أيام", "هذا الشهر", "الشهر الماضي", "آخر 30 يوماً", "آخر 3 أشهر", "آخر 6 أشهر", "هذه السنة", "السنة الماضية", "فترة مخصصة"};

        for (int i = 0; i < rangeLabels.length; i++) {
            Chip chip = new Chip(context);
            chip.setId(1000 + i);
            chip.setText(rangeLabels[i]);
            chip.setCheckable(true);
            chip.setChecked(working.dateRange == i);
            cgRange.addView(chip);
        }
        root.addView(cgRange);

        // Custom date row
        LinearLayout customRow = new LinearLayout(context);
        customRow.setOrientation(LinearLayout.HORIZONTAL);
        customRow.setVisibility(working.dateRange == ChartSettingsConfig.RANGE_CUSTOM ? View.VISIBLE : View.GONE);
        SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy", Locale.US);

        MaterialButton btnStart = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btnStart.setText((fr ? "Du: " : "من: ") + df.format(new Date(working.customStartMillis)));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMarginEnd(pad / 3);
        customRow.addView(btnStart, lp1);

        MaterialButton btnEnd = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btnEnd.setText((fr ? "Au: " : "إلى: ") + df.format(new Date(working.customEndMillis)));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        customRow.addView(btnEnd, lp2);
        root.addView(customRow);

        cgRange.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                working.dateRange = checkedIds.get(0) - 1000;
                customRow.setVisibility(working.dateRange == ChartSettingsConfig.RANGE_CUSTOM ? View.VISIBLE : View.GONE);
            }
        });

        btnStart.setOnClickListener(v -> pickDate(context, working.customStartMillis, ms -> {
            working.customStartMillis = ms;
            btnStart.setText((fr ? "Du: " : "من: ") + df.format(new Date(ms)));
        }));
        btnEnd.setOnClickListener(v -> pickDate(context, working.customEndMillis, ms -> {
            working.customEndMillis = ms;
            btnEnd.setText((fr ? "Au: " : "إلى: ") + df.format(new Date(ms)));
        }));

        // 2. Chart Type Section
        root.addView(sectionLabel(context, fr ? "Type de graphique" : "نوع الرسم البياني"));
        ChipGroup cgType = new ChipGroup(context);
        cgType.setSingleSelection(true);
        cgType.setSelectionRequired(true);

        String[] typeLabels = fr
                ? new String[]{"Ligne", "Ligne lissée", "Aire", "Barres", "Barres groupées", "Barres empilées"}
                : new String[]{"خطي", "منحنى ناعم", "مساحة", "أعمدة", "أعمدة مجمعة", "أعمدة مكدسة"};

        for (int i = 0; i < typeLabels.length; i++) {
            Chip chip = new Chip(context);
            chip.setId(2000 + i);
            chip.setText(typeLabels[i]);
            chip.setCheckable(true);
            chip.setChecked(working.chartType == i);
            cgType.addView(chip);
        }
        root.addView(cgType);
        cgType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                working.chartType = checkedIds.get(0) - 2000;
            }
        });

        // 3. Metrics Section
        root.addView(sectionLabel(context, fr ? "Données affichées" : "المؤشرات المعروضة"));
        ChipGroup cgMetrics = new ChipGroup(context);
        cgMetrics.setSingleSelection(false);

        Chip cSales = makeMetricChip(context, fr ? "Total Ventes" : "إجمالي المبيعات", working.showSales);
        Chip cProfit = makeMetricChip(context, fr ? "Bénéfice Net" : "صافي الربح", working.showProfit);
        Chip cCollected = makeMetricChip(context, fr ? "Montant Encaissé" : "المبالغ المحصلة", working.showCollected);
        Chip cOutstanding = makeMetricChip(context, fr ? "Reste à Payer" : "المبالغ المتبقية", working.showOutstanding);
        Chip cInvoices = makeMetricChip(context, fr ? "Nombre de Factures" : "عدد الفواتير", working.showInvoices);

        cgMetrics.addView(cSales);
        cgMetrics.addView(cProfit);
        cgMetrics.addView(cCollected);
        cgMetrics.addView(cOutstanding);
        cgMetrics.addView(cInvoices);
        root.addView(cgMetrics);

        // Apply Button
        MaterialButton btnApply = new MaterialButton(context);
        btnApply.setText(fr ? "Appliquer" : "تطبيق الإعدادات");
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        applyLp.topMargin = pad;
        root.addView(btnApply, applyLp);

        btnApply.setOnClickListener(v -> {
            working.showSales = cSales.isChecked();
            working.showProfit = cProfit.isChecked();
            working.showCollected = cCollected.isChecked();
            working.showOutstanding = cOutstanding.isChecked();
            working.showInvoices = cInvoices.isChecked();
            if (!working.hasAnyMetricEnabled()) {
                Toast.makeText(context, fr ? "Sélectionnez au moins une statistique" : "يرجى اختيار مؤشر واحد على الأقل", Toast.LENGTH_SHORT).show();
                return;
            }
            working.save(context);
            dialog.dismiss();
            if (listener != null) listener.onApplied(working);
        });

        dialog.setContentView(scroll);
        dialog.show();
    }

    private static TextView sectionLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(13.5f);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setTextColor(ContextCompat.getColor(ctx, R.color.stitch_primary));
        int top = Math.round(14 * ctx.getResources().getDisplayMetrics().density);
        int bot = Math.round(6 * ctx.getResources().getDisplayMetrics().density);
        tv.setPadding(0, top, 0, bot);
        return tv;
    }

    private static Chip makeMetricChip(Context ctx, String label, boolean checked) {
        Chip c = new Chip(ctx);
        c.setText(label);
        c.setCheckable(true);
        c.setChecked(checked);
        return c;
    }

    private interface DatePickCallback {
        void onPicked(long millis);
    }

    private static void pickDate(Context ctx, long initialMillis, DatePickCallback cb) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(initialMillis);
        new DatePickerDialog(ctx, (view, y, m, d) -> {
            Calendar picked = Calendar.getInstance();
            picked.set(y, m, d, 0, 0, 0);
            picked.set(Calendar.MILLISECOND, 0);
            cb.onPicked(picked.getTimeInMillis());
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }
}
