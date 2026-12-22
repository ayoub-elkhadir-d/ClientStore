package com.client.mystore;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.database.TemplateDao;
import com.client.mystore.models.InvoiceTemplate;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.utils.editor.DynamicFieldResolver;
import com.client.mystore.utils.editor.FactureDefaultTemplateFactory;
import com.client.mystore.utils.editor.InvoiceCanvasRenderer;
import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Template Management Screen ("قوالب وتصاميم الفواتير"):
 * Displays visual thumbnail cards with Select, Edit, Duplicate, Rename, Delete,
 * Create New, and Restore Default actions.
 */
public class SavedTemplatesActivity extends BaseActivity {

    private TemplateDao templateDao;
    private RecyclerView rvTemplates;
    private TextView tvEmpty;
    private TemplateAdapter adapter;
    private final List<InvoiceTemplate> templates = new ArrayList<>();
    private final LruCache<Long, Bitmap> thumbCache = new LruCache<>(16);
    private InvoiceCanvasRenderer thumbRenderer;
    private TaxInvoiceStoreProfile storeProfile;
    private TaxInvoice sampleInvoice;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_saved_templates);

        templateDao = new TemplateDao(this);
        thumbRenderer = new InvoiceCanvasRenderer();
        storeProfile = TaxInvoiceStoreProfile.fromStoreProfile(StoreProfileManager.getInstance(this), true);
        sampleInvoice = DynamicFieldResolver.createSampleInvoice(storeProfile);

        View btnBack = findViewById(R.id.btn_back);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        rvTemplates = findViewById(R.id.rv_templates);
        tvEmpty = findViewById(R.id.tv_empty_templates);
        rvTemplates.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TemplateAdapter();
        rvTemplates.setAdapter(adapter);

        View fab = findViewById(R.id.fab_new_template);
        if (fab != null) fab.setOnClickListener(v -> createNewDesign());

        View btnRestore = findViewById(R.id.btn_restore_default_template);
        if (btnRestore != null) btnRestore.setOnClickListener(v -> confirmRestoreOriginal());

        loadTemplates();
    }

    @Override
    protected void onResume() {
        super.onResume();
        thumbCache.evictAll();
        loadTemplates();
    }

    private void loadTemplates() {
        templates.clear();
        for (InvoiceTemplate t : templateDao.getAllTemplates()) {
            if (t.getName() == null || t.getName().trim().isEmpty()) {
                t.setName("تصميم #" + t.getId());
                templateDao.saveTemplate(t);
            }
            templates.add(t);
        }
        ensureOneDefault();
        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(templates.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmRestoreOriginal() {
        new AlertDialog.Builder(this)
                .setTitle("استعادة التصميم الأصلي")
                .setMessage("هل تريد استعادة تصميم الفاتورة الأصلي وتعيينه كقالب افتراضي؟")
                .setPositiveButton("استعادة", (d, w) -> {
                    InvoiceDocument doc = FactureDefaultTemplateFactory.createApprovedFacture(
                            PaperConfig.forPreset(PaperConfig.PRESET_A4));
                    InvoiceTemplate tpl = templateDao.getTemplateById(1L);
                    if (tpl == null) {
                        tpl = new InvoiceTemplate();
                    }
                    tpl.setName("Facture Officielle (TVA)");
                    tpl.setPaperSize(PaperConfig.PRESET_A4);
                    tpl.setEditorVersion(1);
                    tpl.setBlocksJson(doc.toJsonString());
                    tpl.setDefault(true);
                    templateDao.saveTemplate(tpl);
                    thumbCache.evictAll();
                    Toast.makeText(this, "تمت استعادة التصميم الأصلي", Toast.LENGTH_SHORT).show();
                    loadTemplates();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void ensureOneDefault() {
        if (templates.isEmpty()) return;
        for (InvoiceTemplate t : templates) {
            if (t.isDefault()) return;
        }
        InvoiceTemplate first = templates.get(0);
        if (templateDao.setDefaultTemplate(first.getId())) {
            first.setDefault(true);
        }
    }

    private void createNewDesign() {
        Intent intent = new Intent(this, InvoiceDesignEditorActivity.class);
        intent.putExtra(InvoiceDesignEditorActivity.EXTRA_CREATE_NEW, true);
        startActivity(intent);
    }

    private void setDefault(InvoiceTemplate tpl) {
        if (templateDao.setDefaultTemplate(tpl.getId())) {
            Toast.makeText(this, R.string.template_default_updated_toast, Toast.LENGTH_SHORT).show();
            loadTemplates();
        }
    }

    private void renameTemplate(InvoiceTemplate tpl) {
        com.client.mystore.utils.FormInputDecorator.LabeledInput field =
                com.client.mystore.utils.FormInputDecorator.createLabeledInput(
                        this,
                        R.drawable.ic_edit,
                        getString(R.string.template_name_hint),
                        getString(R.string.template_name_hint),
                        android.text.InputType.TYPE_CLASS_TEXT);
        field.editText.setText(tpl.getName());
        field.editText.selectAll();

        new AlertDialog.Builder(this)
                .setTitle("إعادة تسمية التصميم")
                .setView(field.container)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = field.editText.getText().toString().trim();
                    if (!name.isEmpty()) {
                        tpl.setName(name);
                        templateDao.saveTemplate(tpl);
                        loadTemplates();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void duplicateTemplate(InvoiceTemplate tpl) {
        long id = templateDao.duplicateTemplate(tpl.getId(), null);
        if (id > 0) {
            Toast.makeText(this, R.string.template_duplicated_toast, Toast.LENGTH_SHORT).show();
            loadTemplates();
        }
    }

    private void confirmDelete(InvoiceTemplate tpl) {
        if (tpl.isDefault() || tpl.getId() == 1L || templates.size() <= 1) {
            Toast.makeText(this, "لا يمكن حذف القالب الافتراضي أو قالب النظام الأصلي", Toast.LENGTH_SHORT).show();
            return;
        }
        com.client.mystore.utils.ConfirmationDialogHelper.showDestructive(
                this,
                getString(R.string.confirm_delete_template_title),
                getString(R.string.confirm_delete_template_msg),
                tpl.getName(),
                getString(R.string.delete),
                () -> {
                    if (templateDao.deleteTemplate(tpl.getId())) {
                        Toast.makeText(this, R.string.template_deleted_toast, Toast.LENGTH_SHORT).show();
                        loadTemplates();
                    } else {
                        Toast.makeText(this, R.string.template_cannot_delete_default, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void openInDesigner(InvoiceTemplate tpl) {
        if (tpl.getEditorVersion() >= 1 && tpl.getBlocksJson() != null && !tpl.getBlocksJson().trim().isEmpty()) {
            Intent intent = new Intent(this, InvoiceDesignEditorActivity.class);
            intent.putExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_ID, tpl.getId());
            intent.putExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_NAME, tpl.getName());
            intent.putExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_JSON, tpl.getBlocksJson());
            startActivity(intent);
        } else {
            Intent intent = new Intent(this, InvoiceDesignerActivity.class);
            intent.putExtra(InvoiceDesignerActivity.EXTRA_TEMPLATE_ID, tpl.getId());
            startActivity(intent);
        }
    }

    private Bitmap getThumbnail(InvoiceTemplate t) {
        Bitmap cached = thumbCache.get(t.getId());
        if (cached != null && !cached.isRecycled()) return cached;

        InvoiceDocument doc = (t.getEditorVersion() >= 1 && t.getBlocksJson() != null && !t.getBlocksJson().trim().isEmpty())
                ? InvoiceDocument.fromJsonString(t.getBlocksJson())
                : FactureDefaultTemplateFactory.createApprovedFacture(PaperConfig.forPreset(t.getPaperSize()));

        float scale = 0.24f;
        int w = Math.max(80, Math.round(doc.getPageWidthPt() * scale));
        int h = Math.max(110, Math.round(doc.getPageHeightPt() * scale));
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);
        c.scale(scale, scale);
        thumbRenderer.drawPage(c, doc, doc.getPage(0), sampleInvoice, storeProfile, false);
        thumbCache.put(t.getId(), bmp);
        return bmp;
    }

    private String formatMeta(InvoiceTemplate t) {
        String type = t.getEditorVersion() >= 1 ? "محرر مرئي" : "قالب كلاسيكي";
        String date = t.getUpdatedAt() > 0
                ? " • " + new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(t.getUpdatedAt()))
                : "";
        return t.getPaperSize() + " • " + type + date;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (thumbRenderer != null) thumbRenderer.clearCache();
    }

    private class TemplateAdapter extends RecyclerView.Adapter<TemplateAdapter.ViewHolder> {

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_invoice_template, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder h, int position) {
            InvoiceTemplate t = templates.get(position);
            h.tvName.setText(t.getName());
            h.tvMeta.setText(formatMeta(t));
            h.tvDefaultBadge.setVisibility(t.isDefault() ? View.VISIBLE : View.GONE);
            h.btnSetDefault.setVisibility(t.isDefault() ? View.GONE : View.VISIBLE);
            h.ivThumb.setImageBitmap(getThumbnail(t));

            boolean canDelete = !t.isDefault() && t.getId() != 1L && templates.size() > 1;
            h.btnDelete.setAlpha(canDelete ? 1.0f : 0.4f);

            h.itemView.setOnClickListener(v -> openInDesigner(t));
            h.btnEdit.setOnClickListener(v -> openInDesigner(t));
            h.btnSetDefault.setOnClickListener(v -> setDefault(t));
            h.btnRename.setOnClickListener(v -> renameTemplate(t));
            h.btnDuplicate.setOnClickListener(v -> duplicateTemplate(t));
            h.btnDelete.setOnClickListener(v -> confirmDelete(t));
        }

        @Override
        public int getItemCount() {
            return templates.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            final ImageView ivThumb;
            final TextView tvName;
            final TextView tvMeta;
            final TextView tvDefaultBadge;
            final MaterialButton btnEdit;
            final MaterialButton btnSetDefault;
            final MaterialButton btnRename;
            final MaterialButton btnDuplicate;
            final MaterialButton btnDelete;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                ivThumb = itemView.findViewById(R.id.iv_template_thumb);
                tvName = itemView.findViewById(R.id.tv_template_name);
                tvMeta = itemView.findViewById(R.id.tv_template_meta);
                tvDefaultBadge = itemView.findViewById(R.id.tv_default_badge);
                btnEdit = itemView.findViewById(R.id.btn_edit_template);
                btnSetDefault = itemView.findViewById(R.id.btn_set_default);
                btnRename = itemView.findViewById(R.id.btn_rename_template);
                btnDuplicate = itemView.findViewById(R.id.btn_duplicate_template);
                btnDelete = itemView.findViewById(R.id.btn_delete_template);
            }
        }
    }
}
