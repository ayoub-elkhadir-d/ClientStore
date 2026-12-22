package com.client.mystore.poster.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.client.mystore.BaseActivity;
import com.client.mystore.R;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.Product;
import com.client.mystore.poster.bg.BackgroundLibraryManager;
import com.client.mystore.poster.engine.PosterDocumentRenderer;
import com.client.mystore.poster.engine.PosterLayoutValidator;
import com.client.mystore.poster.engine.PosterTemplateFactory;
import com.client.mystore.poster.model.PosterBackground;
import com.client.mystore.poster.model.PosterConfig;
import com.client.mystore.poster.model.PosterDocument;
import com.client.mystore.poster.model.PosterElement;
import com.client.mystore.poster.model.PosterStyle;
import com.client.mystore.poster.model.PosterStyleCatalog;
import com.client.mystore.poster.model.SavedPosterDao;
import com.client.mystore.utils.LocaleManager;
import com.client.mystore.utils.StoreProfileManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.slider.Slider;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Interactive Poster Editor supporting template switching, background replacement,
 * element selection & dragging with center guides, scaling, rotation, image effects,
 * text editing, Undo/Redo, Reset to template, collision validation, and SQLite saving.
 */
public class PosterEditorActivity extends BaseActivity {

    public static final String EXTRA_PRODUCT_ID = "extra_product_id";
    public static final String EXTRA_STYLE_ID = "extra_style_id";
    public static final String EXTRA_SAVED_POSTER_ID = "extra_saved_poster_id";

    private static final int[] TEXT_COLOR_PALETTE = {
            0, Color.WHITE, 0xFF0F172A, 0xFF2563EB, 0xFFDC2626, 0xFFD4AF37, 0xFF059669
    };

    private Product product;
    private PosterDocument document;
    private PosterDocument templateBaseline;
    private String selectedElementId = "image";
    private int colorIndex = 0;

    private final Deque<PosterDocument> undoStack = new ArrayDeque<>();
    private final Deque<PosterDocument> redoStack = new ArrayDeque<>();

    private ImageView ivCanvas;
    private LinearLayout layersContainer;
    private LinearLayout validationBanner;
    private TextView tvValidationMsg;
    private TextView tvSelected;
    private Slider sliderScale;
    private View rowImageFx;
    private View rowTextEdit;
    private EditText etText;
    private MaterialButton btnRatio;
    private boolean updatingInspector = false;

    private float lastTouchX;
    private float lastTouchY;
    private boolean draggingElement = false;
    private String pendingSourceBgPath = null;

    private final ActivityResultLauncher<Intent> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), res -> {
                if (res.getResultCode() == RESULT_OK && res.getData() != null) {
                    String styleId = res.getData().getStringExtra(PosterTemplateGalleryActivity.EXTRA_SELECTED_STYLE_ID);
                    if (styleId != null) {
                        pushUndo();
                        applyStyleTemplate(styleId);
                    }
                }
            });

    private final ActivityResultLauncher<Intent> bgLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), res -> {
                if (res.getResultCode() == RESULT_OK && res.getData() != null) {
                    String assetId = res.getData().getStringExtra(BackgroundBrowserActivity.EXTRA_SELECTED_ASSET_ID);
                    if (assetId != null) {
                        BackgroundLibraryManager mgr = new BackgroundLibraryManager(this);
                        com.client.mystore.utils.concurrent.AppExecutors.getInstance().io().execute(() -> {
                            List<PosterBackground> list = mgr.getDao().query("ALL", null, false, false, false);
                            PosterBackground match = null;
                            for (PosterBackground bg : list) {
                                if (assetId.equals(bg.getAssetId())) {
                                    match = bg;
                                    break;
                                }
                            }
                            PosterBackground finalMatch = match;
                            if (finalMatch != null && finalMatch.getImagePath() != null) {
                                runOnUiThread(() -> {
                                    pushUndo();
                                    document.backgroundAssetId = finalMatch.getAssetId();
                                    document.preservedBackgroundPath = finalMatch.getImagePath();
                                    pendingSourceBgPath = finalMatch.getImagePath();
                                    renderCanvas();
                                });
                            }
                        });
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_poster_editor);

        long savedId = getIntent().getLongExtra(EXTRA_SAVED_POSTER_ID, -1L);
        long productId = getIntent().getLongExtra(EXTRA_PRODUCT_ID, -1L);
        String styleId = getIntent().getStringExtra(EXTRA_STYLE_ID);

        SavedPosterDao dao = new SavedPosterDao(this);
        if (savedId > 0) {
            document = dao.getById(savedId);
            if (document != null) productId = document.productId;
        }
        if (productId > 0) {
            product = DatabaseHelper.getInstance(this).getProductById(productId);
        }
        if (document == null) {
            PosterStyle s = PosterStyleCatalog.getById(styleId);
            PosterConfig cfg = new PosterConfig();
            document = PosterTemplateFactory.createFromStyle(s, product, cfg,
                    StoreProfileManager.getInstance(this), computeProductRatio(), LocaleManager.isRtl(this));
        }
        templateBaseline = document.copy();

        bindViews();
        rebuildLayerChips();
        syncInspector();
        renderCanvas();
    }

    private float computeProductRatio() {
        if (product == null || product.getPrimaryImagePath() == null) return 1.0f;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(product.getPrimaryImagePath(), opts);
        if (opts.outWidth > 0 && opts.outHeight > 0) {
            return (float) opts.outWidth / opts.outHeight;
        }
        return 1.0f;
    }

    private void bindViews() {
        ivCanvas = findViewById(R.id.iv_editor_canvas);
        layersContainer = findViewById(R.id.container_editor_layers);
        validationBanner = findViewById(R.id.layout_editor_validation_banner);
        tvValidationMsg = findViewById(R.id.tv_editor_validation_msg);
        tvSelected = findViewById(R.id.tv_inspector_selected);
        sliderScale = findViewById(R.id.slider_inspector_scale);
        rowImageFx = findViewById(R.id.row_inspector_image_fx);
        rowTextEdit = findViewById(R.id.row_inspector_text);
        etText = findViewById(R.id.et_inspector_text);
        btnRatio = findViewById(R.id.btn_editor_ratio);
        btnRatio.setText(document.aspectRatio);

        findViewById(R.id.btn_editor_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_editor_undo).setOnClickListener(v -> undo());
        findViewById(R.id.btn_editor_redo).setOnClickListener(v -> redo());
        findViewById(R.id.btn_editor_reset).setOnClickListener(v -> {
            pushUndo();
            document = templateBaseline.copy();
            rebuildLayerChips();
            syncInspector();
            renderCanvas();
        });

        findViewById(R.id.btn_editor_templates).setOnClickListener(v -> {
            Intent i = new Intent(this, PosterTemplateGalleryActivity.class);
            if (product != null) i.putExtra(PosterTemplateGalleryActivity.EXTRA_PRODUCT_ID, product.getId());
            galleryLauncher.launch(i);
        });

        findViewById(R.id.btn_editor_backgrounds).setOnClickListener(v -> {
            Intent i = new Intent(this, BackgroundBrowserActivity.class);
            if (document.backgroundAssetId != null) {
                i.putExtra(BackgroundBrowserActivity.EXTRA_SELECTED_ASSET_ID, document.backgroundAssetId);
            }
            bgLauncher.launch(i);
        });

        btnRatio.setOnClickListener(v -> cycleAspectRatio());
        findViewById(R.id.btn_editor_suggest_style).setOnClickListener(v -> {
            pushUndo();
            PosterStyle cur = PosterStyleCatalog.getById(document.styleId);
            PosterStyle better = PosterStyleCatalog.suggestForDensity(cur, 9);
            applyStyleTemplate(better.id);
        });

        findViewById(R.id.btn_editor_save).setOnClickListener(v -> {
            new SavedPosterDao(this).save(document, pendingSourceBgPath);
            Toast.makeText(this, R.string.poster_editor_saved, Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btn_editor_export).setOnClickListener(v -> {
            long savedId = new SavedPosterDao(this).save(document, pendingSourceBgPath);
            Intent exportIntent = new Intent(this, PosterExportActivity.class);
            exportIntent.putExtra(PosterExportActivity.EXTRA_SAVED_POSTER_ID, savedId);
            if (product != null) exportIntent.putExtra(PosterExportActivity.EXTRA_PRODUCT_ID, product.getId());
            startActivity(exportIntent);
        });

        findViewById(R.id.btn_inspector_visibility).setOnClickListener(v -> {
            PosterElement el = document.findById(selectedElementId);
            if (el != null) {
                pushUndo();
                el.visible = !el.visible;
                renderCanvas();
            }
        });

        findViewById(R.id.btn_inspector_center_h).setOnClickListener(v -> {
            PosterElement el = document.findById(selectedElementId);
            if (el != null) {
                pushUndo();
                el.x = 0.50f;
                renderCanvas();
            }
        });

        sliderScale.addOnChangeListener((s, val, fromUser) -> {
            if (!fromUser || updatingInspector) return;
            PosterElement el = document.findById(selectedElementId);
            if (el != null) {
                el.scale = val;
                renderCanvas();
            }
        });

        findViewById(R.id.btn_fx_shadow).setOnClickListener(v -> toggleImageFx(0));
        findViewById(R.id.btn_fx_outline).setOnClickListener(v -> toggleImageFx(1));
        findViewById(R.id.btn_fx_glow).setOnClickListener(v -> toggleImageFx(2));
        findViewById(R.id.btn_fx_rotate).setOnClickListener(v -> {
            PosterElement el = document.findById(selectedElementId);
            if (el != null) {
                pushUndo();
                el.rotationDeg = (el.rotationDeg + 15f) % 360f;
                renderCanvas();
            }
        });

        etText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (updatingInspector) return;
                PosterElement el = document.findById(selectedElementId);
                if (el != null && el.type != PosterElement.Type.IMAGE) {
                    el.text = s.toString();
                    renderCanvas();
                }
            }
        });

        findViewById(R.id.btn_inspector_color).setOnClickListener(v -> {
            PosterElement el = document.findById(selectedElementId);
            if (el != null && el.type != PosterElement.Type.IMAGE) {
                pushUndo();
                colorIndex = (colorIndex + 1) % TEXT_COLOR_PALETTE.length;
                el.colorOverride = TEXT_COLOR_PALETTE[colorIndex];
                renderCanvas();
            }
        });

        setupCanvasTouch();
    }

    private void setupCanvasTouch() {
        ivCanvas.setOnTouchListener((v, ev) -> {
            if (ivCanvas.getWidth() == 0 || ivCanvas.getHeight() == 0) return false;
            float nx = ev.getX() / ivCanvas.getWidth();
            float ny = ev.getY() / ivCanvas.getHeight();
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    PosterElement hit = hitTest(nx, ny);
                    if (hit != null) {
                        selectedElementId = hit.id;
                        pushUndo();
                        lastTouchX = nx;
                        lastTouchY = ny;
                        draggingElement = true;
                        syncInspector();
                        renderCanvas();
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (draggingElement) {
                        PosterElement el = document.findById(selectedElementId);
                        if (el != null) {
                            el.x = clamp01(el.x + (nx - lastTouchX));
                            el.y = clamp01(el.y + (ny - lastTouchY));
                            if (Math.abs(el.x - 0.50f) < 0.015f) el.x = 0.50f;
                            lastTouchX = nx;
                            lastTouchY = ny;
                            renderCanvas();
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    draggingElement = false;
                    return true;
            }
            return false;
        });
    }

    private PosterElement hitTest(float nx, float ny) {
        List<PosterElement> sorted = document.getElementsSortedByZ();
        for (int i = sorted.size() - 1; i >= 0; i--) {
            PosterElement e = sorted.get(i);
            if (!e.visible) continue;
            float halfW = (e.widthRatio * e.scale) / 2f;
            float halfH = (e.heightRatio * e.scale) / 2f;
            if (nx >= e.x - halfW && nx <= e.x + halfW && ny >= e.y - halfH && ny <= e.y + halfH) {
                return e;
            }
        }
        return null;
    }

    private void toggleImageFx(int fx) {
        PosterElement el = document.findById(selectedElementId);
        if (el == null || el.type != PosterElement.Type.IMAGE) return;
        pushUndo();
        if (fx == 0) el.shadowEnabled = !el.shadowEnabled;
        else if (fx == 1) el.outlineEnabled = !el.outlineEnabled;
        else el.glowEnabled = !el.glowEnabled;
        renderCanvas();
    }

    private void cycleAspectRatio() {
        pushUndo();
        String next;
        if (PosterConfig.RATIO_PORTRAIT.equals(document.aspectRatio)) next = PosterConfig.RATIO_SQUARE;
        else if (PosterConfig.RATIO_SQUARE.equals(document.aspectRatio)) next = PosterConfig.RATIO_LANDSCAPE;
        else if (PosterConfig.RATIO_LANDSCAPE.equals(document.aspectRatio)) next = PosterDocument.RATIO_WHATSAPP_STORY;
        else next = PosterConfig.RATIO_PORTRAIT;

        document.setCanvasForRatio(next, 0, 0);
        btnRatio.setText(next);
        renderCanvas();
    }

    private void applyStyleTemplate(String styleId) {
        PosterStyle s = PosterStyleCatalog.getById(styleId);
        PosterConfig cfg = new PosterConfig();
        cfg.aspectRatio = document.aspectRatio;
        cfg.backgroundAssetId = document.backgroundAssetId;
        PosterDocument next = PosterTemplateFactory.createFromStyle(s, product, cfg,
                StoreProfileManager.getInstance(this), computeProductRatio(), LocaleManager.isRtl(this));
        next.id = document.id;
        next.preservedBackgroundPath = document.preservedBackgroundPath;
        document = next;
        templateBaseline = document.copy();
        btnRatio.setText(document.aspectRatio);
        rebuildLayerChips();
        syncInspector();
        renderCanvas();
    }

    private void rebuildLayerChips() {
        layersContainer.removeAllViews();
        for (PosterElement e : document.elements) {
            Chip chip = new Chip(this);
            chip.setText(e.type.name());
            chip.setCheckable(true);
            chip.setChecked(e.id.equals(selectedElementId));
            chip.setOnClickListener(v -> {
                selectedElementId = e.id;
                rebuildLayerChips();
                syncInspector();
                renderCanvas();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(8);
            layersContainer.addView(chip, lp);
        }
    }

    private void syncInspector() {
        updatingInspector = true;
        PosterElement el = document.findById(selectedElementId);
        if (el == null && !document.elements.isEmpty()) {
            el = document.elements.get(0);
            selectedElementId = el.id;
        }
        if (el != null) {
            tvSelected.setText(el.type.name());
            sliderScale.setValue(Math.max(0.5f, Math.min(1.6f, el.scale)));
            boolean isImg = el.type == PosterElement.Type.IMAGE;
            rowImageFx.setVisibility(isImg ? View.VISIBLE : View.GONE);
            rowTextEdit.setVisibility(isImg ? View.GONE : View.VISIBLE);
            if (!isImg) {
                etText.setText(el.text != null ? el.text : "");
            }
        }
        updatingInspector = false;
    }

    private void renderCanvas() {
        Bitmap bmp = PosterDocumentRenderer.render(this, document, 900, selectedElementId, true);
        if (bmp != null) {
            ivCanvas.setImageBitmap(bmp);
        }
        List<PosterLayoutValidator.ValidationIssue> issues = PosterLayoutValidator.validate(document);
        if (issues.isEmpty()) {
            validationBanner.setVisibility(View.GONE);
        } else {
            validationBanner.setVisibility(View.VISIBLE);
            tvValidationMsg.setText(getString(R.string.poster_editor_collision_warn, issues.size()));
        }
    }

    private void pushUndo() {
        undoStack.push(document.copy());
        if (undoStack.size() > 20) undoStack.removeLast();
        redoStack.clear();
    }

    private void undo() {
        if (undoStack.isEmpty()) return;
        redoStack.push(document.copy());
        document = undoStack.pop();
        rebuildLayerChips();
        syncInspector();
        renderCanvas();
    }

    private void redo() {
        if (redoStack.isEmpty()) return;
        undoStack.push(document.copy());
        document = redoStack.pop();
        rebuildLayerChips();
        syncInspector();
        renderCanvas();
    }

    private static float clamp01(float v) {
        return Math.max(0.06f, Math.min(0.94f, v));
    }
}
