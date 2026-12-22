package com.client.mystore;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.client.mystore.database.TemplateDao;
import com.client.mystore.models.InvoiceTemplate;
import com.client.mystore.utils.LocalBackupManager;
import com.client.mystore.utils.StoreProfileManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.tabs.TabLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Custom A4 Invoice Template Designer (Stitch S-13).
 * Provides an interactive LTR A4 canvas with selectable/reorderable blocks,
 * Undo/Redo stack, theme presets, column toggles, logo/stamp controls, and RIB/bank inputs.
 */
public class InvoiceDesignerActivity extends BaseActivity {

    public static final String EXTRA_TEMPLATE_ID = "extra_template_id";

    public static final String BLOCK_HEADER = "header";
    public static final String BLOCK_CLIENT = "client-info";
    public static final String BLOCK_TABLE = "table";
    public static final String BLOCK_SUMMARY = "summary";
    public static final String BLOCK_STAMP = "stamp";
    public static final String BLOCK_RIB = "rib";
    public static final String BLOCK_FOOTER = "footer";

    private TemplateDao templateDao;
    private StoreProfileManager storeProfile;
    private InvoiceTemplate currentTemplate;
    private List<BlockConfig> blocks = new ArrayList<>();
    private String selectedBlockId = BLOCK_HEADER;

    private final Deque<DesignerSnapshot> undoStack = new ArrayDeque<>();
    private final Deque<DesignerSnapshot> redoStack = new ArrayDeque<>();

    private LinearLayout llCanvas;
    private MaterialCardView cardPaper;
    private TextView tvTitle, tvSelectedBlock;
    private MaterialButton btnUndo, btnRedo, btnLock, btnMoveUp, btnMoveDown, btnAlign;
    private MaterialButton btnRotateStamp;
    private SwitchMaterial swRef, swDesc, swTva, swRemise, swLogo, swStamp, swRib;
    private EditText etBankName, etRibNumber;
    private View panelElement, panelColumns, panelLogoStamp, panelRib;
    private boolean suppressListeners = false;

    private final ActivityResultLauncher<String> pickStampLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) saveStampFromUri(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_invoice_designer);
        templateDao = new TemplateDao(this);
        storeProfile = StoreProfileManager.getInstance(this);

        long templateId = getIntent().getLongExtra(EXTRA_TEMPLATE_ID, -1);
        InvoiceTemplate loaded = templateId > 0
                ? templateDao.getTemplateById(templateId)
                : templateDao.getDefaultTemplate();
        currentTemplate = (loaded != null ? loaded : new InvoiceTemplate()).copy();
        if (currentTemplate.getBankName().isEmpty()) {
            currentTemplate.setBankName(storeProfile.getBankName());
        }
        if (currentTemplate.getRibNumber().isEmpty()) {
            currentTemplate.setRibNumber(storeProfile.getRibNumber());
        }
        blocks = parseBlocks(currentTemplate.getBlocksJson());

        bindViews();
        setupDockTabs();
        setupDockControls();
        syncControlsFromState();
        renderCanvas();
        updateUndoRedoButtons();
    }

    private void bindViews() {
        llCanvas = findViewById(R.id.ll_a4_canvas);
        cardPaper = findViewById(R.id.card_a4_paper);
        tvTitle = findViewById(R.id.tv_designer_title);
        tvSelectedBlock = findViewById(R.id.tv_selected_block_label);

        btnUndo = findViewById(R.id.btn_undo);
        btnRedo = findViewById(R.id.btn_redo);
        btnMoveUp = findViewById(R.id.btn_block_move_up);
        btnMoveDown = findViewById(R.id.btn_block_move_down);
        btnLock = findViewById(R.id.btn_block_lock);
        btnAlign = findViewById(R.id.btn_block_align);
        btnRotateStamp = findViewById(R.id.btn_rotate_stamp);

        swRef = findViewById(R.id.switch_col_ref);
        swDesc = findViewById(R.id.switch_col_desc);
        swTva = findViewById(R.id.switch_col_tva);
        swRemise = findViewById(R.id.switch_col_remise);
        swLogo = findViewById(R.id.switch_show_logo);
        swStamp = findViewById(R.id.switch_show_stamp);
        swRib = findViewById(R.id.switch_show_rib);

        etBankName = findViewById(R.id.et_designer_bank_name);
        etRibNumber = findViewById(R.id.et_designer_rib_number);

        panelElement = findViewById(R.id.panel_tab_element);
        panelColumns = findViewById(R.id.panel_tab_columns);
        panelLogoStamp = findViewById(R.id.panel_tab_logo_stamp);
        panelRib = findViewById(R.id.panel_tab_rib);

        tvTitle.setText(currentTemplate.getName().isEmpty()
                ? getString(R.string.designer_title)
                : currentTemplate.getName());

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_save_template).setOnClickListener(v -> saveTemplate());
        findViewById(R.id.btn_preview_full).setOnClickListener(v -> openFullPreview());

        btnUndo.setOnClickListener(v -> undo());
        btnRedo.setOnClickListener(v -> redo());
    }

    private void setupDockTabs() {
        TabLayout tabLayout = findViewById(R.id.tab_designer_dock);
        tabLayout.addTab(tabLayout.newTab().setText(R.string.designer_tab_element));
        tabLayout.addTab(tabLayout.newTab().setText(R.string.designer_tab_columns));
        tabLayout.addTab(tabLayout.newTab().setText(R.string.designer_tab_logo_stamp));
        tabLayout.addTab(tabLayout.newTab().setText(R.string.designer_tab_rib));

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int pos = tab.getPosition();
                panelElement.setVisibility(pos == 0 ? View.VISIBLE : View.GONE);
                panelColumns.setVisibility(pos == 1 ? View.VISIBLE : View.GONE);
                panelLogoStamp.setVisibility(pos == 2 ? View.VISIBLE : View.GONE);
                panelRib.setVisibility(pos == 3 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    private void setupDockControls() {
        btnMoveUp.setOnClickListener(v -> moveSelectedBlock(-1));
        btnMoveDown.setOnClickListener(v -> moveSelectedBlock(1));
        btnLock.setOnClickListener(v -> toggleLockSelectedBlock());
        btnAlign.setOnClickListener(v -> cycleAlignSelectedBlock());

        findViewById(R.id.btn_preset_navy).setOnClickListener(v -> applyPreset(InvoiceTemplate.PRESET_NAVY));
        findViewById(R.id.btn_preset_blue).setOnClickListener(v -> applyPreset(InvoiceTemplate.PRESET_BLUE));
        findViewById(R.id.btn_preset_bordered).setOnClickListener(v -> applyPreset(InvoiceTemplate.PRESET_BORDERED));

        swRef.setOnCheckedChangeListener((b, checked) -> mutateTemplate(() -> currentTemplate.setShowColRef(checked)));
        swDesc.setOnCheckedChangeListener((b, checked) -> mutateTemplate(() -> currentTemplate.setShowColDesc(checked)));
        swTva.setOnCheckedChangeListener((b, checked) -> mutateTemplate(() -> currentTemplate.setShowColTva(checked)));
        swRemise.setOnCheckedChangeListener((b, checked) -> mutateTemplate(() -> currentTemplate.setShowColRemise(checked)));

        swLogo.setOnCheckedChangeListener((b, checked) -> mutateTemplate(() -> currentTemplate.setShowLogo(checked)));
        swStamp.setOnCheckedChangeListener((b, checked) -> mutateTemplate(() -> currentTemplate.setShowStamp(checked)));
        findViewById(R.id.btn_pick_stamp).setOnClickListener(v -> pickStampLauncher.launch("image/*"));
        btnRotateStamp.setOnClickListener(v -> mutateTemplate(() -> {
            float next = currentTemplate.getStampRotation() + 5f;
            if (next > 15f) next = -15f;
            currentTemplate.setStampRotation(next);
        }));

        swRib.setOnCheckedChangeListener((b, checked) -> mutateTemplate(() -> currentTemplate.setShowRib(checked)));

        etBankName.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressListeners) return;
                currentTemplate.setBankName(s != null ? s.toString().trim() : "");
                renderCanvas();
            }
        });
        etRibNumber.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressListeners) return;
                currentTemplate.setRibNumber(s != null ? s.toString().trim() : "");
                renderCanvas();
            }
        });
    }

    private void mutateTemplate(Runnable mutation) {
        if (suppressListeners) return;
        pushUndoSnapshot();
        mutation.run();
        syncControlsFromState();
        renderCanvas();
    }

    private void applyPreset(String preset) {
        if (preset.equals(currentTemplate.getThemePreset())) return;
        mutateTemplate(() -> currentTemplate.setThemePreset(preset));
    }

    private void moveSelectedBlock(int delta) {
        int idx = findSelectedIndex();
        if (idx < 0) return;
        BlockConfig cfg = blocks.get(idx);
        if (cfg.locked) {
            Toast.makeText(this, R.string.designer_block_locked_toast, Toast.LENGTH_SHORT).show();
            return;
        }
        int target = idx + delta;
        if (target < 0 || target >= blocks.size()) return;
        pushUndoSnapshot();
        blocks.remove(idx);
        blocks.add(target, cfg);
        renderCanvas();
    }

    private void toggleLockSelectedBlock() {
        BlockConfig cfg = findSelectedBlock();
        if (cfg == null) return;
        pushUndoSnapshot();
        cfg.locked = !cfg.locked;
        syncControlsFromState();
        renderCanvas();
    }

    private void cycleAlignSelectedBlock() {
        BlockConfig cfg = findSelectedBlock();
        if (cfg == null) return;
        if (cfg.locked) {
            Toast.makeText(this, R.string.designer_block_locked_toast, Toast.LENGTH_SHORT).show();
            return;
        }
        pushUndoSnapshot();
        if ("START".equals(cfg.align)) {
            cfg.align = "CENTER";
        } else if ("CENTER".equals(cfg.align)) {
            cfg.align = "END";
        } else {
            cfg.align = "START";
        }
        renderCanvas();
    }

    private void pushUndoSnapshot() {
        undoStack.push(new DesignerSnapshot(currentTemplate.copy(), copyBlocks(blocks)));
        redoStack.clear();
        updateUndoRedoButtons();
    }

    private void undo() {
        if (undoStack.isEmpty()) return;
        redoStack.push(new DesignerSnapshot(currentTemplate.copy(), copyBlocks(blocks)));
        DesignerSnapshot prev = undoStack.pop();
        currentTemplate = prev.template;
        blocks = prev.blocks;
        syncControlsFromState();
        renderCanvas();
        updateUndoRedoButtons();
    }

    private void redo() {
        if (redoStack.isEmpty()) return;
        undoStack.push(new DesignerSnapshot(currentTemplate.copy(), copyBlocks(blocks)));
        DesignerSnapshot next = redoStack.pop();
        currentTemplate = next.template;
        blocks = next.blocks;
        syncControlsFromState();
        renderCanvas();
        updateUndoRedoButtons();
    }

    private void updateUndoRedoButtons() {
        btnUndo.setEnabled(!undoStack.isEmpty());
        btnUndo.setAlpha(undoStack.isEmpty() ? 0.4f : 1.0f);
        btnRedo.setEnabled(!redoStack.isEmpty());
        btnRedo.setAlpha(redoStack.isEmpty() ? 0.4f : 1.0f);
    }

    private void syncControlsFromState() {
        suppressListeners = true;
        swRef.setChecked(currentTemplate.isShowColRef());
        swDesc.setChecked(currentTemplate.isShowColDesc());
        swTva.setChecked(currentTemplate.isShowColTva());
        swRemise.setChecked(currentTemplate.isShowColRemise());
        swLogo.setChecked(currentTemplate.isShowLogo());
        swStamp.setChecked(currentTemplate.isShowStamp());
        swRib.setChecked(currentTemplate.isShowRib());
        etBankName.setText(currentTemplate.getBankName());
        etRibNumber.setText(currentTemplate.getRibNumber());
        btnRotateStamp.setText(getString(R.string.designer_rotate_stamp, Math.round(currentTemplate.getStampRotation())));

        BlockConfig sel = findSelectedBlock();
        String label = getBlockDisplayName(selectedBlockId);
        tvSelectedBlock.setText(getString(R.string.designer_selected_block, label));
        btnLock.setText(sel != null && sel.locked ? R.string.designer_unlock : R.string.designer_lock);
        suppressListeners = false;
    }

    private void renderCanvas() {
        llCanvas.removeAllViews();
        int accentColor = getPresetAccentColor();
        boolean isBordered = InvoiceTemplate.PRESET_BORDERED.equals(currentTemplate.getThemePreset());
        cardPaper.setStrokeColor(isBordered ? accentColor : Color.parseColor("#CBD5E1"));
        cardPaper.setStrokeWidth(isBordered ? dp(2) : dp(1));

        for (BlockConfig cfg : blocks) {
            View blockView = buildBlockView(cfg, accentColor);
            boolean selected = cfg.id.equals(selectedBlockId);

            LinearLayout wrapper = new LinearLayout(this);
            wrapper.setOrientation(LinearLayout.VERTICAL);
            wrapper.setPadding(dp(8), dp(8), dp(8), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            wrapper.setLayoutParams(lp);

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(4));
            bg.setColor(selected ? Color.parseColor("#F8FAFC") : Color.TRANSPARENT);
            if (selected) {
                bg.setStroke(dp(2), Color.parseColor("#2563EB"));
            } else {
                bg.setStroke(dp(1), Color.parseColor("#E2E8F0"));
            }
            wrapper.setBackground(bg);

            wrapper.addView(blockView);
            wrapper.setOnClickListener(v -> {
                selectedBlockId = cfg.id;
                syncControlsFromState();
                renderCanvas();
            });
            llCanvas.addView(wrapper);
        }
    }

    private View buildBlockView(BlockConfig cfg, int accentColor) {
        int gravity = "CENTER".equals(cfg.align) ? Gravity.CENTER_HORIZONTAL
                : ("END".equals(cfg.align) ? Gravity.END : Gravity.START);

        switch (cfg.id) {
            case BLOCK_HEADER: {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackgroundColor(accentColor);
                row.setPadding(dp(10), dp(10), dp(10), dp(10));

                if (currentTemplate.isShowLogo()) {
                    ImageView ivLogo = new ImageView(this);
                    LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(dp(38), dp(38));
                    imgLp.rightMargin = dp(10);
                    ivLogo.setLayoutParams(imgLp);
                    String logoPath = storeProfile.getLogoPath();
                    if (!logoPath.isEmpty() && new File(logoPath).exists()) {
                        Bitmap bmp = BitmapFactory.decodeFile(logoPath);
                        if (bmp != null) ivLogo.setImageBitmap(bmp);
                    } else {
                        ivLogo.setImageResource(R.mipmap.ic_launcher_round);
                    }
                    row.addView(ivLogo);
                }

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView tvStore = makeText(storeProfile.getStoreName().isEmpty() ? "MyStore" : storeProfile.getStoreName(), 14, Color.WHITE, true);
                TextView tvFacture = makeText("FACTURE N° " + storeProfile.getInvoicePrefix() + "-0001", 11, Color.parseColor("#E2E8F0"), false);
                info.addView(tvStore);
                info.addView(tvFacture);
                row.addView(info);
                return row;
            }
            case BLOCK_CLIENT: {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(gravity);
                col.addView(makeText("CLIENT: Société Atlas SARL • ICE: 001234567890012", 11, Color.parseColor("#0F172A"), true));
                col.addView(makeText("Date: 2026-12-19 • Casablanca", 10, Color.parseColor("#475569"), false));
                return col;
            }
            case BLOCK_TABLE: {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                StringBuilder cols = new StringBuilder();
                if (currentTemplate.isShowColRef()) cols.append("Réf | ");
                if (currentTemplate.isShowColDesc()) cols.append("Désignation | ");
                cols.append("Qté | P.U");
                if (currentTemplate.isShowColRemise()) cols.append(" | Remise");
                if (currentTemplate.isShowColTva()) cols.append(" | TVA");
                cols.append(" | Total HT");

                TextView header = makeText(cols.toString(), 10, accentColor, true);
                header.setBackgroundColor(Color.parseColor("#F1F5F9"));
                header.setPadding(dp(6), dp(5), dp(6), dp(5));
                col.addView(header);
                TextView sample = makeText(
                        (currentTemplate.isShowColRef() ? "PRD-01 | " : "")
                                + (currentTemplate.isShowColDesc() ? "Produit Exemple | " : "")
                                + "2 | 150.00"
                                + (currentTemplate.isShowColRemise() ? " | 0%" : "")
                                + (currentTemplate.isShowColTva() ? " | 20%" : "")
                                + " | 300.00 DH",
                        10, Color.parseColor("#334155"), false);
                sample.setPadding(dp(6), dp(5), dp(6), dp(5));
                col.addView(sample);
                return col;
            }
            case BLOCK_SUMMARY: {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.END);
                col.addView(makeText("Total HT: 300.00 DH", 10, Color.parseColor("#334155"), false));
                col.addView(makeText("TVA (20%): 60.00 DH", 10, Color.parseColor("#334155"), false));
                col.addView(makeText("Total TTC: 360.00 DH", 12, accentColor, true));
                return col;
            }
            case BLOCK_STAMP: {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(gravity);
                if (!currentTemplate.isShowStamp()) {
                    col.addView(makeText("[Cachet masqué]", 10, Color.parseColor("#94A3B8"), false));
                    return col;
                }
                String stampPath = currentTemplate.getStampImagePath();
                if (!stampPath.isEmpty() && new File(stampPath).exists()) {
                    ImageView ivStamp = new ImageView(this);
                    ivStamp.setLayoutParams(new LinearLayout.LayoutParams(dp(70), dp(48)));
                    Bitmap bmp = BitmapFactory.decodeFile(stampPath);
                    if (bmp != null) ivStamp.setImageBitmap(bmp);
                    ivStamp.setRotation(currentTemplate.getStampRotation());
                    col.addView(ivStamp);
                } else {
                    TextView stampBox = makeText("CACHET & SIGNATURE", 10, accentColor, true);
                    stampBox.setPadding(dp(10), dp(8), dp(10), dp(8));
                    stampBox.setRotation(currentTemplate.getStampRotation());
                    GradientDrawable d = new GradientDrawable();
                    d.setStroke(dp(1), accentColor);
                    d.setCornerRadius(dp(4));
                    stampBox.setBackground(d);
                    col.addView(stampBox);
                }
                return col;
            }
            case BLOCK_RIB: {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(gravity);
                if (!currentTemplate.isShowRib()) {
                    col.addView(makeText("[RIB masqué]", 10, Color.parseColor("#94A3B8"), false));
                } else {
                    String bank = currentTemplate.getBankName().isEmpty() ? "Banque Populaire" : currentTemplate.getBankName();
                    String rib = currentTemplate.getRibNumber().isEmpty() ? "000 000 0000000000000000 00" : currentTemplate.getRibNumber();
                    col.addView(makeText("Banque: " + bank, 10, Color.parseColor("#0F172A"), true));
                    col.addView(makeText("RIB: " + rib, 10, Color.parseColor("#475569"), false));
                }
                return col;
            }
            case BLOCK_FOOTER:
            default: {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                String legal = "ICE: " + orDash(storeProfile.getIce())
                        + " • RC: " + orDash(storeProfile.getRc())
                        + " • IF: " + orDash(storeProfile.getIfNumber())
                        + " • TP: " + orDash(storeProfile.getTpNumber());
                col.addView(makeText(legal, 9, Color.parseColor("#64748B"), false));
                return col;
            }
        }
    }

    private TextView makeText(String text, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    private int getPresetAccentColor() {
        String preset = currentTemplate.getThemePreset();
        if (InvoiceTemplate.PRESET_BLUE.equals(preset)) {
            return Color.parseColor("#1D4ED8");
        } else if (InvoiceTemplate.PRESET_BORDERED.equals(preset)) {
            return Color.parseColor("#0F172A");
        }
        return Color.parseColor("#1E3A8A");
    }

    private void saveTemplate() {
        currentTemplate.setBlocksJson(serializeBlocks(blocks));
        templateDao.saveTemplate(currentTemplate);
        Toast.makeText(this, R.string.designer_saved_toast, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
    }

    private void openFullPreview() {
        currentTemplate.setBlocksJson(serializeBlocks(blocks));
        long savedId = templateDao.saveTemplate(currentTemplate);
        android.content.Intent intent = new android.content.Intent(this, InvoiceFullPreviewActivity.class);
        intent.putExtra(InvoiceFullPreviewActivity.EXTRA_TEMPLATE_ID, savedId > 0 ? savedId : currentTemplate.getId());
        intent.putExtra(InvoiceFullPreviewActivity.EXTRA_FROM_DESIGNER, true);
        startActivity(intent);
    }

    private void saveStampFromUri(Uri uri) {
        try {
            File dir = LocalBackupManager.getStoreAssetsDirectory(this);
            File out = new File(dir, "template_stamp_" + System.currentTimeMillis() + ".png");
            try (InputStream is = getContentResolver().openInputStream(uri);
                 FileOutputStream fos = new FileOutputStream(out)) {
                if (is == null) return;
                Bitmap bmp = BitmapFactory.decodeStream(is);
                if (bmp == null) return;
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
            }
            runOnUiThread(() -> mutateTemplate(() -> {
                currentTemplate.setStampImagePath(out.getAbsolutePath());
                currentTemplate.setShowStamp(true);
            }));
        } catch (Exception ignored) {
        }
    }

    private String getBlockDisplayName(String id) {
        switch (id) {
            case BLOCK_HEADER: return getString(R.string.designer_block_header);
            case BLOCK_CLIENT: return getString(R.string.designer_block_client);
            case BLOCK_TABLE: return getString(R.string.designer_block_table);
            case BLOCK_SUMMARY: return getString(R.string.designer_block_summary);
            case BLOCK_STAMP: return getString(R.string.designer_block_stamp);
            case BLOCK_RIB: return getString(R.string.designer_block_rib);
            case BLOCK_FOOTER:
            default: return getString(R.string.designer_block_footer);
        }
    }

    private int findSelectedIndex() {
        for (int i = 0; i < blocks.size(); i++) {
            if (blocks.get(i).id.equals(selectedBlockId)) return i;
        }
        return -1;
    }

    private BlockConfig findSelectedBlock() {
        int idx = findSelectedIndex();
        return idx >= 0 ? blocks.get(idx) : null;
    }

    private static List<BlockConfig> parseBlocks(String json) {
        List<BlockConfig> list = new ArrayList<>();
        if (json != null && !json.trim().isEmpty()) {
            try {
                JSONArray arr = new JSONArray(json);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    list.add(new BlockConfig(
                            obj.optString("id", BLOCK_HEADER),
                            obj.optBoolean("locked", false),
                            obj.optString("align", "START")
                    ));
                }
            } catch (Exception ignored) {
            }
        }
        if (list.isEmpty()) {
            list.add(new BlockConfig(BLOCK_HEADER, false, "START"));
            list.add(new BlockConfig(BLOCK_CLIENT, false, "START"));
            list.add(new BlockConfig(BLOCK_TABLE, false, "START"));
            list.add(new BlockConfig(BLOCK_SUMMARY, false, "END"));
            list.add(new BlockConfig(BLOCK_STAMP, false, "END"));
            list.add(new BlockConfig(BLOCK_RIB, false, "START"));
            list.add(new BlockConfig(BLOCK_FOOTER, false, "CENTER"));
        }
        return list;
    }

    private static String serializeBlocks(List<BlockConfig> list) {
        JSONArray arr = new JSONArray();
        for (BlockConfig cfg : list) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("id", cfg.id);
                obj.put("locked", cfg.locked);
                obj.put("align", cfg.align);
                arr.put(obj);
            } catch (Exception ignored) {
            }
        }
        return arr.toString();
    }

    private static List<BlockConfig> copyBlocks(List<BlockConfig> src) {
        List<BlockConfig> out = new ArrayList<>(src.size());
        for (BlockConfig b : src) {
            out.add(new BlockConfig(b.id, b.locked, b.align));
        }
        return out;
    }

    private static String orDash(String s) {
        return s != null && !s.trim().isEmpty() ? s.trim() : "-";
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static class BlockConfig {
        final String id;
        boolean locked;
        String align;

        BlockConfig(String id, boolean locked, String align) {
            this.id = id;
            this.locked = locked;
            this.align = align;
        }
    }

    private static class DesignerSnapshot {
        final InvoiceTemplate template;
        final List<BlockConfig> blocks;

        DesignerSnapshot(InvoiceTemplate template, List<BlockConfig> blocks) {
            this.template = template;
            this.blocks = blocks;
        }
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }
    }
}
