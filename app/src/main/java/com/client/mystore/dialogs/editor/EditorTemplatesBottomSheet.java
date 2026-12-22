package com.client.mystore.dialogs.editor;

import android.content.Context;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.client.mystore.database.TemplateDao;
import com.client.mystore.models.InvoiceTemplate;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Template management sheet for selecting, renaming, duplicating, deleting,
 * or restoring the default approved FACTURE template.
 */
public final class EditorTemplatesBottomSheet {

    public interface Callback {
        void onTemplateSelected(InvoiceTemplate template);
        void onRestoreDefault();
    }

    private EditorTemplatesBottomSheet() {
    }

    public static void show(Context context, Callback callback) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        TemplateDao dao = new TemplateDao(context);
        float dp = context.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * dp);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText("القوالب المحفوظة");
        title.setTextSize(16.5f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        MaterialButton btnRestore = new MaterialButton(context);
        btnRestore.setText("استعادة قالب FACTURE الافتراضي");
        btnRestore.setOnClickListener(v -> {
            dialog.dismiss();
            if (callback != null) callback.onRestoreDefault();
        });
        root.addView(btnRestore);

        List<InvoiceTemplate> all = dao.getAllTemplates();
        List<InvoiceTemplate> editorTemplates = new ArrayList<>();
        for (InvoiceTemplate t : all) {
            if (t.getEditorVersion() >= 1 && t.getBlocksJson() != null && !t.getBlocksJson().trim().isEmpty()) {
                editorTemplates.add(t);
            }
        }

        if (editorTemplates.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText("لا توجد قوالب محرر محفوظة بعد. استخدم \"حفظ باسم\" لحفظ تصميمك.");
            empty.setPadding(0, pad, 0, pad);
            root.addView(empty);
        } else {
            for (InvoiceTemplate tpl : editorTemplates) {
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, 8, 0, 8);

                TextView tvName = new TextView(context);
                tvName.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                tvName.setText(tpl.getName() + " (" + tpl.getPaperSize() + ")");
                tvName.setTextSize(14f);
                tvName.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (callback != null) callback.onTemplateSelected(tpl);
                });

                MaterialButton btnMore = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                btnMore.setText("خيارات");
                btnMore.setOnClickListener(v -> {
                    String[] actions = {"تطبيق القالب", "إعادة التسمية", "تكرار", "حذف"};
                    new MaterialAlertDialogBuilder(context)
                            .setTitle(tpl.getName())
                            .setItems(actions, (d, which) -> {
                                if (which == 0) {
                                    dialog.dismiss();
                                    if (callback != null) callback.onTemplateSelected(tpl);
                                } else if (which == 1) {
                                    EditText et = new EditText(context);
                                    et.setText(tpl.getName());
                                    new MaterialAlertDialogBuilder(context)
                                            .setTitle("إعادة تسمية القالب")
                                            .setView(et)
                                            .setPositiveButton("حفظ", (d2, w2) -> {
                                                String n = et.getText().toString().trim();
                                                if (!n.isEmpty()) {
                                                    tpl.setName(n);
                                                    dao.saveTemplate(tpl);
                                                    dialog.dismiss();
                                                    show(context, callback);
                                                }
                                            })
                                            .setNegativeButton("إلغاء", null)
                                            .show();
                                } else if (which == 2) {
                                    dao.duplicateTemplate(tpl.getId(), tpl.getName() + " (نسخة)");
                                    dialog.dismiss();
                                    show(context, callback);
                                } else if (which == 3) {
                                    if (dao.deleteTemplate(tpl.getId())) {
                                        Toast.makeText(context, "تم حذف القالب", Toast.LENGTH_SHORT).show();
                                        dialog.dismiss();
                                        show(context, callback);
                                    } else {
                                        Toast.makeText(context, "لا يمكن حذف القالب الوحيد", Toast.LENGTH_SHORT).show();
                                    }
                                }
                            })
                            .show();
                });

                row.addView(tvName);
                row.addView(btnMore);
                root.addView(row);
            }
        }

        dialog.setContentView(root);
        dialog.show();
    }
}
