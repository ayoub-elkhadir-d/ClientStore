package com.client.mystore.utils.backup;

import android.app.Activity;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.client.mystore.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.lang.ref.WeakReference;
import java.util.Locale;

/**
 * Centralized, non-overlapping UI feedback helper for all Backup, Restore, and Sync states.
 * Supports Arabic (RTL) and French (LTR) and prevents raw technical exceptions from reaching the user.
 */
public final class BackupFeedbackHelper {

    private static WeakReference<AlertDialog> activeDialogRef = new WeakReference<>(null);

    private BackupFeedbackHelper() {
    }

    public static boolean isFrench(Context context) {
        String lang = context.getResources().getConfiguration().getLocales().get(0).getLanguage();
        return "fr".equalsIgnoreCase(lang) || "fr".equalsIgnoreCase(Locale.getDefault().getLanguage());
    }

    public static String t(Context ctx, String ar, String fr) {
        return isFrench(ctx) ? fr : ar;
    }

    public static void showSnackbar(View anchor, String message, boolean isError) {
        if (anchor == null || message == null) return;
        Snackbar sb = Snackbar.make(anchor, message, isError ? Snackbar.LENGTH_LONG : Snackbar.LENGTH_SHORT);
        if (isError) {
            sb.setBackgroundTint(ContextCompat.getColor(anchor.getContext(), R.color.danger));
            sb.setTextColor(ContextCompat.getColor(anchor.getContext(), R.color.white));
        }
        sb.show();
    }

    public static void showSingleDialog(
            Context context,
            int iconRes,
            int tintColorRes,
            String title,
            String message,
            String positiveText,
            Runnable onPositive,
            String negativeText) {

        if (context instanceof Activity && (((Activity) context).isFinishing() || ((Activity) context).isDestroyed())) {
            return;
        }

        AlertDialog existing = activeDialogRef.get();
        if (existing != null && existing.isShowing()) {
            existing.dismiss();
        }

        float dp = context.getResources().getDisplayMetrics().density;
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Math.round(22 * dp), Math.round(18 * dp), Math.round(22 * dp), Math.round(6 * dp));

        ImageView icon = new ImageView(context);
        int size = Math.round(28 * dp);
        icon.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        icon.setImageResource(iconRes);
        icon.setColorFilter(ContextCompat.getColor(context, tintColorRes));
        header.addView(icon);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(17f);
        tvTitle.setTypeface(tvTitle.getTypeface(), android.graphics.Typeface.BOLD);
        tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
        tvTitle.setPadding(Math.round(10 * dp), 0, Math.round(10 * dp), 0);
        header.addView(tvTitle);

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setCustomTitle(header)
                .setMessage(sanitizeMessage(context, message))
                .setPositiveButton(positiveText != null ? positiveText : t(context, "حسناً", "OK"),
                        (d, w) -> {
                            if (onPositive != null) onPositive.run();
                        });

        if (negativeText != null) {
            builder.setNegativeButton(negativeText, null);
        }

        AlertDialog dialog = builder.create();
        activeDialogRef = new WeakReference<>(dialog);
        dialog.show();
    }

    public static void showBackupFailed(Context ctx, String detail) {
        showSingleDialog(ctx, R.drawable.ic_warning, R.color.danger,
                t(ctx, "تعذر إكمال النسخ الاحتياطي", "Échec de la sauvegarde"),
                t(ctx, "تم حفظ النسخة محلياً، لكن تعذر الرفع إلى Google Drive.\nتحقق من اتصال الإنترنت ثم أعد المحاولة.\n\n" + sanitizeMessage(ctx, detail),
                        "La sauvegarde locale a été créée, mais l'envoi vers Google Drive a échoué.\nVérifiez votre connexion Internet et réessayez.\n\n" + sanitizeMessage(ctx, detail)),
                t(ctx, "حسناً", "OK"), null, null);
    }

    public static void showDriveDisconnected(Context ctx) {
        showSingleDialog(ctx, R.drawable.ic_backup, R.color.stitch_primary,
                t(ctx, "حساب Google Drive غير متصل", "Google Drive déconnecté"),
                t(ctx, "يرجى ربط حساب Google الخاص بك أولاً للوصول إلى النسخ السحابية.",
                        "Veuillez connecter votre compte Google pour accéder aux sauvegardes cloud."),
                t(ctx, "حسناً", "OK"), null, null);
    }

    public static void showNoBackupAvailable(Context ctx) {
        showSingleDialog(ctx, R.drawable.ic_inventory_empty, R.color.text_secondary,
                t(ctx, "لا توجد نسخ احتياطية", "Aucune sauvegarde disponible"),
                t(ctx, "لم يتم العثور على أي نسخة احتياطية متاحة للاستعادة حالياً. يمكنك إنشاء نسخة جديدة الآن.",
                        "Aucune sauvegarde n'a été trouvée pour le moment. Vous pouvez en créer une nouvelle."),
                t(ctx, "حسناً", "OK"), null, null);
    }

    public static void showRestoreFailed(Context ctx) {
        showSingleDialog(ctx, R.drawable.ic_warning, R.color.danger,
                t(ctx, "تعذرت استعادة البيانات", "Échec de la restauration"),
                t(ctx, "لم تكتمل الاستعادة وتم الحفاظ على بياناتك المحلية الحالية بأمان دون تغيير. تأكد من سلامة الملف أو اختر نسخة أخرى.",
                        "La restauration n'a pas pu aboutir. Vos données locales actuelles ont été préservées intactes."),
                t(ctx, "حسناً", "OK"), null, null);
    }

    private static String sanitizeMessage(Context ctx, String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        if (raw.contains("Exception") || raw.contains("java.lang.") || raw.contains("at com.")) {
            return t(ctx, "حدث خطأ غير متوقع أثناء العملية. يرجى المحاولة لاحقاً.",
                    "Une erreur inattendue s'est produite. Veuillez réessayer.");
        }
        return raw;
    }
}
