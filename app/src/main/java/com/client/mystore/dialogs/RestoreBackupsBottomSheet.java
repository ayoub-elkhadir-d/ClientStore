package com.client.mystore.dialogs;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.BackupRecord;
import com.client.mystore.utils.GoogleDriveManager;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.Executors;

/**
 * Clean, single-step BottomSheet displaying backups from the official MyStore_Backups folder.
 * Distinguishes complete, incomplete, unsupported, and read-only legacy backups.
 */
public class RestoreBackupsBottomSheet {

    public interface OnBackupSelectedListener {
        void onBackupSelected(BackupRecord record);
    }

    public static void show(Context context, OnBackupSelectedListener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * context.getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText(R.string.restore_backup_action);
        title.setTextSize(18f);
        title.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText(R.string.restore_official_folder_subtitle);
        subtitle.setTextSize(13f);
        subtitle.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        subtitle.setPadding(0, Math.round(4 * context.getResources().getDisplayMetrics().density), 0,
                Math.round(14 * context.getResources().getDisplayMetrics().density));
        root.addView(subtitle);

        ProgressBar progress = new ProgressBar(context);
        root.addView(progress);

        TextView empty = new TextView(context);
        empty.setText(R.string.restore_no_official_backups);
        empty.setTextSize(14f);
        empty.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        empty.setVisibility(View.GONE);
        empty.setPadding(0, pad / 2, 0, pad / 2);
        root.addView(empty);

        RecyclerView rv = new RecyclerView(context);
        rv.setLayoutManager(new LinearLayoutManager(context));
        rv.setVisibility(View.GONE);
        List<BackupRecord> items = new ArrayList<>();
        DriveBackupCardAdapter adapter = new DriveBackupCardAdapter(context, items, record -> {
            if ("INCOMPLETE".equalsIgnoreCase(record.getStatus())) {
                Toast.makeText(context, "لا يمكن استعادة هذه النسخة لأنها غير مكتملة", Toast.LENGTH_LONG).show();
                return;
            }
            if ("UNSUPPORTED".equalsIgnoreCase(record.getStatus())) {
                Toast.makeText(context, "إصدار هذه النسخة غير مدعوم في هذا الإصدار من التطبيق", Toast.LENGTH_LONG).show();
                return;
            }
            dialog.dismiss();
            if (listener != null) listener.onBackupSelected(record);
        });
        rv.setAdapter(adapter);
        root.addView(rv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.round(320 * context.getResources().getDisplayMetrics().density)));

        MaterialButton btnLegacy = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btnLegacy.setText(R.string.restore_show_legacy_backups);
        btnLegacy.setVisibility(View.VISIBLE);
        root.addView(btnLegacy);

        dialog.setContentView(root);
        dialog.show();

        android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        com.client.mystore.utils.concurrent.AppExecutors.getInstance().io().execute(() -> {
            List<BackupRecord> official = GoogleDriveManager.listDriveBackups(context);
            mainHandler.post(() -> {
                progress.setVisibility(View.GONE);
                items.clear();
                items.addAll(official);
                adapter.notifyDataSetChanged();
                if (official.isEmpty()) {
                    empty.setVisibility(View.VISIBLE);
                    rv.setVisibility(View.GONE);
                } else {
                    empty.setVisibility(View.GONE);
                    rv.setVisibility(View.VISIBLE);
                }
            });
        });

        btnLegacy.setOnClickListener(v -> {
            btnLegacy.setEnabled(false);
            progress.setVisibility(View.VISIBLE);
            com.client.mystore.utils.concurrent.AppExecutors.getInstance().io().execute(() -> {
                List<BackupRecord> legacy = GoogleDriveManager.listLegacyDriveBackups(context);
                mainHandler.post(() -> {
                    progress.setVisibility(View.GONE);
                    if (legacy.isEmpty()) {
                        Toast.makeText(context, R.string.restore_no_legacy_backups, Toast.LENGTH_SHORT).show();
                    } else {
                        subtitle.setText(R.string.restore_legacy_folder_subtitle);
                        items.clear();
                        items.addAll(legacy);
                        adapter.notifyDataSetChanged();
                        empty.setVisibility(View.GONE);
                        rv.setVisibility(View.VISIBLE);
                        btnLegacy.setVisibility(View.GONE);
                    }
                });
            });
        });
    }

    public static String formatIsoDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "—";
        try {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            String clean = raw.length() >= 19 ? raw.substring(0, 19) : raw;
            Date d = iso.parse(clean);
            if (d != null) {
                return new SimpleDateFormat("yyyy-MM-dd • HH:mm", Locale.US).format(d);
            }
        } catch (Exception ignored) {
        }
        return raw;
    }

    private static class DriveBackupCardAdapter extends RecyclerView.Adapter<DriveBackupCardAdapter.VH> {
        private final Context context;
        private final List<BackupRecord> list;
        private final OnBackupSelectedListener listener;

        DriveBackupCardAdapter(Context context, List<BackupRecord> list, OnBackupSelectedListener listener) {
            this.context = context;
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(context).inflate(R.layout.item_drive_backup_card, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            BackupRecord r = list.get(position);
            h.tvDate.setText(formatIsoDate(r.getCreatedAt()));

            String meta = r.getFormattedSize();
            if (r.getAppVersion() != null && !r.getAppVersion().isEmpty()) {
                meta += " • الإصدار " + r.getAppVersion();
            }
            h.tvMeta.setText(meta);

            if (r.isLegacy()) {
                h.tvStatus.setText("نسخة قديمة");
                h.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            } else if ("INCOMPLETE".equalsIgnoreCase(r.getStatus())) {
                h.tvStatus.setText("غير مكتملة");
                h.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.danger));
            } else if ("UNSUPPORTED".equalsIgnoreCase(r.getStatus())) {
                h.tvStatus.setText("غير مدعومة");
                h.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.danger));
            } else {
                h.tvStatus.setText("مكتملة ✓");
                h.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.accent_green));
            }

            h.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onBackupSelected(r);
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvDate, tvMeta, tvStatus;

            VH(@NonNull View itemView) {
                super(itemView);
                tvDate = itemView.findViewById(R.id.tv_backup_date);
                tvMeta = itemView.findViewById(R.id.tv_backup_meta);
                tvStatus = itemView.findViewById(R.id.tv_backup_status_pill);
            }
        }
    }
}
