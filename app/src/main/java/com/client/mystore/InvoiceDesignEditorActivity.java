package com.client.mystore;

import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

import com.client.mystore.controllers.editor.EditorSelectionController;
import com.client.mystore.dialogs.PaperConfigBottomSheet;
import com.client.mystore.dialogs.editor.EditorColorPickerDialog;
import com.client.mystore.dialogs.editor.EditorImagePropertiesSheet;
import com.client.mystore.dialogs.editor.EditorShapePropertiesSheet;
import com.client.mystore.dialogs.editor.EditorTextEditDialog;
import com.client.mystore.dialogs.editor.EditorTextPropertiesSheet;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.TaxInvoice;
import com.client.mystore.models.TaxInvoiceStoreProfile;
import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.client.mystore.models.editor.ImageElement;
import com.client.mystore.models.editor.InvoiceDocument;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.models.editor.LineElement;
import com.client.mystore.models.editor.ShapeElement;
import com.client.mystore.models.editor.TextElement;
import com.client.mystore.utils.LocalBackupManager;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.utils.editor.DynamicFieldResolver;
import com.client.mystore.utils.editor.FactureDefaultTemplateFactory;
import com.client.mystore.views.editor.InvoiceEditorCanvasView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

/**
 * CapCut-inspired Visual Invoice Design Editor Activity.
 * Supports contextual bottom toolbars for Text, Images, Shapes, Lines, and Page Settings.
 */
public class InvoiceDesignEditorActivity extends BaseActivity {

    public static final String EXTRA_TEMPLATE_ID = "extra_template_id";
    public static final String EXTRA_TEMPLATE_JSON = "extra_template_json";
    public static final String EXTRA_TEMPLATE_NAME = "extra_template_name";
    public static final String EXTRA_CREATE_NEW = "extra_create_new";
    public static final String EXTRA_TAX_INVOICE_ID = "extra_tax_invoice_id";

    private InvoiceEditorCanvasView canvasView;
    private TextView tvZoom, tvPageIndicator, tvDocName;
    private MaterialButton btnPreview;
    private View btnUndo, btnRedo;
    private View dpadCard;
    private EditText etDpadStep;
    private LinearLayout bottomToolsContainer;
    private int movementStepPx = 15;

    private InvoiceDocument document;
    private PaperConfig paperConfig;
    private TaxInvoiceStoreProfile storeProfile;
    private TaxInvoice sampleInvoice;
    private ImageElement pendingReplaceImage;
    private com.client.mystore.controllers.editor.EditorUndoRedoManager undoRedoManager;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    handlePickedImage(uri);
                } else {
                    pendingReplaceImage = null;
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_invoice_design_editor);

        paperConfig = PaperConfig.load(this);
        StoreProfileManager mgr = StoreProfileManager.getInstance(this);
        long invoiceId = getIntent().getLongExtra(EXTRA_TAX_INVOICE_ID, -1L);
        if (invoiceId > 0) {
            TaxInvoice real = new com.client.mystore.database.TaxInvoiceDao(this).getTaxInvoiceById(invoiceId);
            if (real != null) {
                sampleInvoice = real;
                storeProfile = TaxInvoiceStoreProfile.fromJson(
                        real.getStoreSnapshotJson(), real.getStoreVisibilityJson());
            }
        }
        if (sampleInvoice == null) {
            storeProfile = TaxInvoiceStoreProfile.fromStoreProfile(mgr, true);
            sampleInvoice = DynamicFieldResolver.createSampleInvoice(storeProfile);
        }

        boolean createNew = getIntent().getBooleanExtra(EXTRA_CREATE_NEW, false);
        long tplId = getIntent().getLongExtra(EXTRA_TEMPLATE_ID, -1L);
        String tplJson = getIntent().getStringExtra(EXTRA_TEMPLATE_JSON);
        if (!createNew && (tplJson == null || tplJson.trim().isEmpty()) && tplId > 0) {
            com.client.mystore.models.InvoiceTemplate tpl =
                    new com.client.mystore.database.TemplateDao(this).getTemplateById(tplId);
            if (tpl != null && tpl.getEditorVersion() >= 1 && tpl.getBlocksJson() != null) {
                tplJson = tpl.getBlocksJson();
            }
        }
        if (!createNew && tplJson != null && !tplJson.trim().isEmpty()) {
            document = InvoiceDocument.fromJsonString(tplJson);
            if (tplId > 0) document.setTemplateId(tplId);
        } else {
            document = FactureDefaultTemplateFactory.createApprovedFacture(paperConfig);
            document.setTemplateId(0L);
        }
        String customName = getIntent().getStringExtra(EXTRA_TEMPLATE_NAME);
        if (customName != null && !customName.trim().isEmpty()) {
            document.setName(customName.trim());
        }

        initViews();
        bindDocument();
    }

    private void initViews() {
        canvasView = findViewById(R.id.canvas_invoice_editor);
        tvZoom = findViewById(R.id.tv_editor_zoom);
        tvPageIndicator = findViewById(R.id.tv_page_indicator);
        tvDocName = findViewById(R.id.tv_editor_doc_name);
        btnPreview = findViewById(R.id.btn_editor_preview);
        btnUndo = findViewById(R.id.btn_editor_undo);
        btnRedo = findViewById(R.id.btn_editor_redo);
        dpadCard = findViewById(R.id.card_editor_dpad);
        etDpadStep = findViewById(R.id.et_dpad_step);
        bottomToolsContainer = findViewById(R.id.layout_editor_bottom_tools);

        initDirectionalPad();

        undoRedoManager = new com.client.mystore.controllers.editor.EditorUndoRedoManager(document.toJsonString());
        undoRedoManager.setOnHistoryChangedListener((canUndo, canRedo) -> {
            btnUndo.setEnabled(canUndo);
            btnUndo.setAlpha(canUndo ? 1.0f : 0.35f);
            btnRedo.setEnabled(canRedo);
            btnRedo.setAlpha(canRedo ? 1.0f : 0.35f);
        });

        findViewById(R.id.btn_editor_back).setOnClickListener(v -> finish());
        btnUndo.setOnClickListener(v -> onUndoRequested());
        btnRedo.setOnClickListener(v -> onRedoRequested());
        tvZoom.setOnClickListener(v -> canvasView.resetZoom());
        btnPreview.setOnClickListener(v -> togglePreviewMode());
        findViewById(R.id.btn_editor_save).setOnClickListener(v -> onSaveDesignRequested());
        findViewById(R.id.btn_editor_more).setOnClickListener(this::showMoreMenu);

        canvasView.setOnZoomChangedListener(pct ->
                tvZoom.setText(String.format(Locale.US, "%d%%", pct)));

        canvasView.getSelectionController().setOnSelectionChangedListener(this::rebuildBottomToolbar);

        canvasView.setOnElementActionListener(new InvoiceEditorCanvasView.OnElementActionListener() {
            @Override
            public void onElementDoubleTapped(InvoiceElement element) {
                if (element instanceof TextElement && !(element instanceof DynamicInvoiceElement)) {
                    EditorTextEditDialog.show(InvoiceDesignEditorActivity.this, (TextElement) element, txt -> {
                        TextElement te = (TextElement) element;
                        te.setText(txt);
                        com.client.mystore.utils.editor.TextElementBoundsHelper.recalculateBounds(
                                te, document, sampleInvoice, storeProfile);
                        commitMutation();
                    });
                }
            }

            @Override
            public void onElementLongPressed(InvoiceElement element, float screenX, float screenY) {
                showElementContextMenu(element);
            }

            @Override
            public void onElementMutated(InvoiceElement element) {
                commitMutation();
            }
        });

        findViewById(R.id.btn_page_prev).setOnClickListener(v -> switchPage(canvasView.getCurrentPageIndex() - 1));
        findViewById(R.id.btn_page_next).setOnClickListener(v -> switchPage(canvasView.getCurrentPageIndex() + 1));
        findViewById(R.id.btn_page_add).setOnClickListener(v -> {
            document.addPage();
            switchPage(document.getPages().size() - 1);
        });

        rebuildBottomToolbar(null);
    }

    private void rebuildBottomToolbar(InvoiceElement selected) {
        updateDirectionalPadVisibility(selected);
        if (bottomToolsContainer == null) return;
        bottomToolsContainer.removeAllViews();

        if (selected == null) {
            addToolButton("نص", R.drawable.ic_edit, false, this::addNewTextElement);
            addToolButton("حقل بيانات", R.drawable.ic_receipt, false, this::addNewDynamicField);
            addToolButton("صور", R.drawable.ic_image, false, this::showImageInsertChooser);
            addToolButton("أشكال", R.drawable.ic_category, false, this::showShapeInsertChooser);
            addToolButton("الطبقات", R.drawable.ic_dashboard, false, this::openLayersSheet);
            addToolButton("إعدادات الصفحة", R.drawable.ic_receipt, true, this::openPageSettings);
            return;
        }

        if (selected instanceof TextElement) {
            TextElement te = (TextElement) selected;
            if (!(selected instanceof DynamicInvoiceElement)) {
                addToolButton("تعديل النص", R.drawable.ic_edit, true, () ->
                        EditorTextEditDialog.show(this, te, txt -> {
                            te.setText(txt);
                            com.client.mystore.utils.editor.TextElementBoundsHelper.recalculateBounds(
                                    te, document, sampleInvoice, storeProfile);
                            commitMutation();
                        }));
            }
            addToolButton("الخط والتنسيق", R.drawable.ic_tune, false, () ->
                    EditorTextPropertiesSheet.show(
                            this, document, te, sampleInvoice, storeProfile,
                            () -> canvasView.invalidate(),
                            this::commitMutation));
            addToolButton("لون النص", R.drawable.ic_edit, false, () ->
                    EditorColorPickerDialog.show(this, "لون النص", te.getTextColor(), c -> {
                        te.setTextColor(c);
                        canvasView.invalidate();
                    }));
        } else if (selected instanceof ImageElement) {
            ImageElement ie = (ImageElement) selected;
            addToolButton("تغيير الصورة", R.drawable.ic_image, true, () -> {
                pendingReplaceImage = ie;
                pickImageLauncher.launch("image/*");
            });
            addToolButton("القص والشفافية", R.drawable.ic_tune, false, () ->
                    EditorImagePropertiesSheet.show(this, ie, () -> {
                        pendingReplaceImage = ie;
                        pickImageLauncher.launch("image/*");
                    }, () -> canvasView.invalidate()));
        } else if (selected instanceof ShapeElement || selected instanceof LineElement) {
            if (selected instanceof ShapeElement) {
                ShapeElement se = (ShapeElement) selected;
                addToolButton("لون التعبئة", R.drawable.ic_category, true, () ->
                        EditorColorPickerDialog.show(this, "لون التعبئة", se.getFillColor(), c -> {
                            se.setFillColor(c);
                            canvasView.invalidate();
                        }));
            } else {
                LineElement le = (LineElement) selected;
                addToolButton("لون الخط", R.drawable.ic_category, true, () ->
                        EditorColorPickerDialog.show(this, "لون الخط", le.getStrokeColor(), c -> {
                            le.setStrokeColor(c);
                            canvasView.invalidate();
                        }));
            }
            addToolButton("الحدود والزوايا", R.drawable.ic_tune, false, () ->
                    EditorShapePropertiesSheet.show(this, selected, () -> canvasView.invalidate()));
        } else if (selected instanceof com.client.mystore.models.editor.TableElement) {
            com.client.mystore.models.editor.TableElement te =
                    (com.client.mystore.models.editor.TableElement) selected;
            addToolButton("أعمدة ومظهر الجدول", R.drawable.ic_tune, true, () ->
                    com.client.mystore.dialogs.editor.EditorTablePropertiesSheet.show(
                            this, te, this::commitMutation));
        }

        addToolButton("الأبعاد والمحاذاة", R.drawable.ic_tune, false, () ->
                com.client.mystore.dialogs.editor.EditorElementPropertiesSheet.show(
                        this, document, selected, this::commitMutation));
        addToolButton("الطبقات", R.drawable.ic_dashboard, false, this::openLayersSheet);
        addToolButton("تكرار", R.drawable.ic_add, false, () -> {
            InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
            canvasView.getSelectionController().duplicateElement(page, selected);
            commitMutation();
        });
        addToolButton("حذف", R.drawable.ic_delete, false, () -> confirmDelete(selected));
    }

    private void addToolButton(String label, int iconRes, boolean accent, Runnable action) {
        MaterialButton btn = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btn.setStrokeWidth(0);
        btn.setBackgroundColor(Color.TRANSPARENT);
        btn.setText(label);
        btn.setTextSize(12f);
        int color = ContextCompat.getColor(this, accent ? R.color.stitch_primary : R.color.stitch_on_surface);
        btn.setTextColor(color);
        btn.setIconResource(iconRes);
        btn.setIconSize(Math.round(18 * getResources().getDisplayMetrics().density));
        btn.setIconTint(android.content.res.ColorStateList.valueOf(color));
        btn.setOnClickListener(v -> action.run());
        bottomToolsContainer.addView(btn);
    }

    private void addNewDynamicField() {
        com.client.mystore.dialogs.editor.EditorDynamicFieldPickerSheet.show(this, el -> {
            InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
            el.setAutoWidth(true);
            com.client.mystore.utils.editor.TextElementBoundsHelper.recalculateBounds(
                    el, document, sampleInvoice, storeProfile);
            el.setX((document.getPageWidthPt() - el.getWidth()) / 2f);
            el.setY((document.getPageHeightPt() - el.getHeight()) / 2f);
            page.addElement(el);
            canvasView.getSelectionController().select(page, el);
            commitMutation();
        });
    }

    private void addNewTextElement() {
        InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
        TextElement te = new TextElement();
        te.setLabel("نص جديد");
        te.setText("نص جديد");
        te.setFontSizePt(12f);
        te.setAutoWidth(true);
        com.client.mystore.utils.editor.TextElementBoundsHelper.recalculateBounds(
                te, document, sampleInvoice, storeProfile);
        te.setX((document.getPageWidthPt() - te.getWidth()) / 2f);
        te.setY((document.getPageHeightPt() - te.getHeight()) / 2f);
        page.addElement(te);
        canvasView.getSelectionController().select(page, te);
        canvasView.invalidate();
        EditorTextEditDialog.show(this, te, txt -> {
            te.setText(txt);
            com.client.mystore.utils.editor.TextElementBoundsHelper.recalculateBounds(
                    te, document, sampleInvoice, storeProfile);
            commitMutation();
        });
    }

    private void showImageInsertChooser() {
        String[] opts = {"اختيار صورة من المعرض", "إضافة شعار المتجر"};
        new MaterialAlertDialogBuilder(this)
                .setTitle("إضافة صورة")
                .setItems(opts, (d, which) -> {
                    if (which == 0) {
                        pendingReplaceImage = null;
                        pickImageLauncher.launch("image/*");
                    } else {
                        InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
                        ImageElement logo = new ImageElement();
                        logo.setLabel("شعار المتجر");
                        logo.setImageSource(ImageElement.SOURCE_STORE_LOGO);
                        logo.setWidth(72f);
                        logo.setHeight(72f);
                        logo.setX((document.getPageWidthPt() - 72f) / 2f);
                        logo.setY(document.getMarginPt());
                        page.addElement(logo);
                        canvasView.getSelectionController().select(page, logo);
                        canvasView.invalidate();
                    }
                })
                .show();
    }

    private void handlePickedImage(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return;
            File dir = LocalBackupManager.getStoreAssetsDirectory(this);
            File dest = new File(dir, "editor_img_" + System.currentTimeMillis() + ".png");
            try (FileOutputStream fos = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) > 0) {
                    fos.write(buf, 0, len);
                }
            }
            String path = dest.getAbsolutePath();
            if (pendingReplaceImage != null) {
                pendingReplaceImage.setImageSource(ImageElement.SOURCE_LOCAL_FILE);
                pendingReplaceImage.setImagePath(path);
                pendingReplaceImage = null;
                canvasView.invalidate();
                return;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            float w = 110f;
            float h = 110f;
            if (opts.outWidth > 0 && opts.outHeight > 0) {
                h = Math.max(30f, Math.min(240f, w * ((float) opts.outHeight / opts.outWidth)));
            }
            InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
            ImageElement ie = new ImageElement();
            ie.setLabel("صورة مخصصة");
            ie.setImageSource(ImageElement.SOURCE_LOCAL_FILE);
            ie.setImagePath(path);
            ie.setWidth(w);
            ie.setHeight(h);
            ie.setX((document.getPageWidthPt() - w) / 2f);
            ie.setY((document.getPageHeightPt() - h) / 2f);
            page.addElement(ie);
            canvasView.getSelectionController().select(page, ie);
            canvasView.invalidate();
        } catch (Exception e) {
            Toast.makeText(this, "تعذر حفظ الصورة", Toast.LENGTH_SHORT).show();
        }
    }

    private void showShapeInsertChooser() {
        String[] opts = {"مستطيل", "مستطيل بزوايا دائرية", "دائرة", "خط أفقي", "خط عمودي"};
        new MaterialAlertDialogBuilder(this)
                .setTitle("إضافة شكل أو خط")
                .setItems(opts, (d, which) -> {
                    InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
                    InvoiceElement el;
                    if (which == 3) {
                        LineElement le = new LineElement();
                        le.setLabel("خط أفقي");
                        le.setOrientation(LineElement.ORIENT_HORIZONTAL);
                        le.setWidth(180f);
                        le.setHeight(6f);
                        le.setStrokeColor(0xFF1E3A8A);
                        le.setStrokeWidthPt(1.5f);
                        el = le;
                    } else if (which == 4) {
                        LineElement le = new LineElement();
                        le.setLabel("خط عمودي");
                        le.setOrientation(LineElement.ORIENT_VERTICAL);
                        le.setWidth(6f);
                        le.setHeight(120f);
                        le.setStrokeColor(0xFF1E3A8A);
                        le.setStrokeWidthPt(1.5f);
                        el = le;
                    } else {
                        ShapeElement se = new ShapeElement();
                        se.setShapeType(which == 2 ? ShapeElement.SHAPE_CIRCLE : ShapeElement.SHAPE_RECT);
                        se.setLabel(opts[which]);
                        se.setWidth(120f);
                        se.setHeight(which == 2 ? 120f : 70f);
                        se.setFillColor(0xFFEFF6FF);
                        se.setStrokeColor(0xFF2563EB);
                        se.setStrokeWidthPt(1.2f);
                        if (which == 1) se.setCornerRadiusPt(12f);
                        el = se;
                    }
                    el.setX((document.getPageWidthPt() - el.getWidth()) / 2f);
                    el.setY((document.getPageHeightPt() - el.getHeight()) / 2f);
                    page.addElement(el);
                    canvasView.getSelectionController().select(page, el);
                    canvasView.invalidate();
                })
                .show();
    }

    private void confirmDelete(InvoiceElement el) {
        if (com.client.mystore.dialogs.editor.EditorLayersBottomSheet.isCriticalFinancialElement(el)) {
            Toast.makeText(this, "لا يمكن حذف عنصر مالي أساسي من الفاتورة", Toast.LENGTH_SHORT).show();
            return;
        }
        InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
        new MaterialAlertDialogBuilder(this)
                .setTitle("تأكيد الحذف")
                .setMessage("هل تريد حذف \"" + el.getLabel() + "\"؟")
                .setPositiveButton("حذف", (d, w) -> {
                    canvasView.getSelectionController().deleteElement(page, el);
                    commitMutation();
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void bindDocument() {
        com.client.mystore.utils.editor.TextElementBoundsHelper.recalculateDocumentTextBounds(
                document, sampleInvoice, storeProfile);
        canvasView.setDocument(document, sampleInvoice, storeProfile);
        updatePageIndicator();
    }

    private void switchPage(int targetIndex) {
        if (document == null) return;
        int total = document.getPages().size();
        int clamped = Math.max(0, Math.min(targetIndex, total - 1));
        canvasView.setCurrentPageIndex(clamped);
        updatePageIndicator();
    }

    private void updatePageIndicator() {
        int cur = canvasView.getCurrentPageIndex() + 1;
        int total = document != null ? document.getPages().size() : 1;
        tvPageIndicator.setText(String.format(Locale.US, "صفحة %d / %d", cur, total));
        if (tvDocName != null && document != null) {
            tvDocName.setText(document.getName().isEmpty() ? "Facture Officielle" : document.getName());
        }
    }

    private void togglePreviewMode() {
        boolean next = !canvasView.isPreviewMode();
        canvasView.setPreviewMode(next);
        btnPreview.setText(next ? "تحرير" : "معاينة");
        updateDirectionalPadVisibility(getSelectedElementOnCurrentPage());
    }

    private void openPageSettings() {
        PaperConfigBottomSheet.newInstance(paperConfig, updated -> {
            paperConfig = updated;
            paperConfig.save(this);
            document.applyPaperConfig(paperConfig);
            canvasView.setDocument(document, sampleInvoice, storeProfile);
            updatePageIndicator();
        }).show(getSupportFragmentManager(), PaperConfigBottomSheet.TAG);
    }

    private void showMoreMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 10, 0, "القوالب المحفوظة");
        menu.getMenu().add(0, 11, 1, "حفظ باسم جديد...");
        menu.getMenu().add(0, 12, 2, "تصدير / مشاركة PDF");
        menu.getMenu().add(0, 13, 3, "تصدير / مشاركة صورة (PNG)");
        menu.getMenu().add(0, 14, 4, "تصدير / مشاركة صورة (JPEG)");
        menu.getMenu().add(0, 15, 5, "طباعة (PrintManager)");
        menu.getMenu().add(0, 1, 6, "تكرار الصفحة الحالية");
        menu.getMenu().add(0, 2, 7, "حذف الصفحة الحالية");
        menu.getMenu().add(0, 3, 8, "إعادة ضبط التكبير");
        menu.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 10) {
                com.client.mystore.dialogs.editor.EditorTemplatesBottomSheet.show(this,
                        new com.client.mystore.dialogs.editor.EditorTemplatesBottomSheet.Callback() {
                            @Override
                            public void onTemplateSelected(com.client.mystore.models.InvoiceTemplate tpl) {
                                document = InvoiceDocument.fromJsonString(tpl.getBlocksJson());
                                document.setTemplateId(tpl.getId());
                                document.setName(tpl.getName());
                                canvasView.setDocument(document, sampleInvoice, storeProfile);
                                updatePageIndicator();
                                commitMutation();
                            }

                            @Override
                            public void onRestoreDefault() {
                                document = FactureDefaultTemplateFactory.createApprovedFacture(paperConfig);
                                canvasView.setDocument(document, sampleInvoice, storeProfile);
                                updatePageIndicator();
                                commitMutation();
                            }
                        });
            } else if (id == 11) {
                promptSaveAsTemplate();
            } else if (id == 12) {
                com.client.mystore.utils.editor.InvoiceEditorExporter.sharePdf(
                        this, document, sampleInvoice, storeProfile, paperConfig);
            } else if (id == 13) {
                com.client.mystore.utils.editor.InvoiceEditorExporter.shareImages(
                        this, document, sampleInvoice, storeProfile, paperConfig, true);
            } else if (id == 14) {
                com.client.mystore.utils.editor.InvoiceEditorExporter.shareImages(
                        this, document, sampleInvoice, storeProfile, paperConfig, false);
            } else if (id == 15) {
                com.client.mystore.utils.editor.InvoiceEditorExporter.printDocument(
                        this, document, sampleInvoice, storeProfile, paperConfig);
            } else if (id == 1) {
                document.duplicatePage(canvasView.getCurrentPageIndex());
                switchPage(canvasView.getCurrentPageIndex() + 1);
                commitMutation();
            } else if (id == 2) {
                if (document.removePage(canvasView.getCurrentPageIndex())) {
                    switchPage(canvasView.getCurrentPageIndex());
                    commitMutation();
                } else {
                    Toast.makeText(this, "يجب أن يحتوي المستند على صفحة واحدة على الأقل", Toast.LENGTH_SHORT).show();
                }
            } else if (id == 3) {
                canvasView.resetZoom();
            }
            return true;
        });
        menu.show();
    }

    private void openLayersSheet() {
        InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
        com.client.mystore.dialogs.editor.EditorLayersBottomSheet.show(
                this, page, canvasView.getSelectionController(), this::commitMutation);
    }

    private void commitMutation() {
        canvasView.invalidate();
        if (undoRedoManager != null) {
            undoRedoManager.recordSnapshot(document.toJsonString());
        }
        updateDirectionalPadVisibility(getSelectedElementOnCurrentPage());
    }

    protected void onUndoRequested() {
        if (undoRedoManager == null || !undoRedoManager.canUndo()) return;
        String json = undoRedoManager.undo();
        if (json != null) {
            int curPage = canvasView.getCurrentPageIndex();
            document = InvoiceDocument.fromJsonString(json);
            canvasView.setDocument(document, sampleInvoice, storeProfile);
            switchPage(curPage);
        }
    }

    protected void onRedoRequested() {
        if (undoRedoManager == null || !undoRedoManager.canRedo()) return;
        String json = undoRedoManager.redo();
        if (json != null) {
            int curPage = canvasView.getCurrentPageIndex();
            document = InvoiceDocument.fromJsonString(json);
            canvasView.setDocument(document, sampleInvoice, storeProfile);
            switchPage(curPage);
        }
    }

    protected void onSaveDesignRequested() {
        if (document.getTemplateId() <= 0) {
            promptSaveAsTemplate();
            return;
        }
        saveDocumentToTemplate(document.getTemplateId(), document.getName());
    }

    private void promptSaveAsTemplate() {
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);

        android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("اسم التصميم...");
        et.setText(document.getName());
        et.selectAll();
        box.addView(et);

        android.widget.CheckBox cbDefault = new android.widget.CheckBox(this);
        cbDefault.setText("تعيين كقالب افتراضي للفواتير الجديدة");
        cbDefault.setChecked(false);
        box.addView(cbDefault);

        new MaterialAlertDialogBuilder(this)
                .setTitle("حفظ تصميم الفاتورة")
                .setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (name.isEmpty()) name = "تصميم مخصص";
                    saveDocumentToTemplate(0L, name, cbDefault.isChecked());
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void saveDocumentToTemplate(long existingId, String name) {
        saveDocumentToTemplate(existingId, name, false);
    }

    private void saveDocumentToTemplate(long existingId, String name, boolean setAsDefault) {
        com.client.mystore.database.TemplateDao dao = new com.client.mystore.database.TemplateDao(this);
        com.client.mystore.models.InvoiceTemplate tpl = existingId > 0 ? dao.getTemplateById(existingId) : null;
        if (tpl == null) {
            tpl = new com.client.mystore.models.InvoiceTemplate();
            tpl.setDefault(setAsDefault);
        } else if (setAsDefault) {
            tpl.setDefault(true);
        }
        document.setName(name);
        tpl.setName(name);
        tpl.setPaperSize(document.getPaperPreset());
        tpl.setEditorVersion(1);
        String json = document.toJsonString();
        tpl.setBlocksJson(json);
        long savedId = dao.saveTemplate(tpl);
        if (setAsDefault && savedId > 0) {
            dao.setDefaultTemplate(savedId);
        }
        document.setTemplateId(savedId);
        if (tvDocName != null) tvDocName.setText(name);

        android.content.Intent result = new android.content.Intent();
        result.putExtra(EXTRA_TEMPLATE_ID, savedId);
        result.putExtra(EXTRA_TEMPLATE_NAME, name);
        result.putExtra(EXTRA_TEMPLATE_JSON, json);
        setResult(RESULT_OK, result);

        Toast.makeText(this, "تم حفظ التصميم بنجاح", Toast.LENGTH_SHORT).show();
    }

    private void showElementContextMenu(InvoiceElement el) {
        InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
        EditorSelectionController sel = canvasView.getSelectionController();

        String lockLabel = el.isLocked() ? "إلغاء القفل" : "قفل العنصر";
        String[] options = {
                "تكرار", lockLabel, "إخفاء",
                "تقديم للأمام", "إرجاع للخلف",
                "إحضار للمقدمة", "إرسال للخلفية",
                "حذف"
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(el.getLabel())
                .setItems(options, (d, which) -> {
                    switch (which) {
                        case 0:
                            sel.duplicateElement(page, el);
                            canvasView.invalidate();
                            break;
                        case 1:
                            el.setLocked(!el.isLocked());
                            commitMutation();
                            break;
                        case 2:
                            el.setVisible(false);
                            sel.clearSelection();
                            canvasView.invalidate();
                            break;
                        case 3:
                            sel.bringForward(page, el);
                            canvasView.invalidate();
                            break;
                        case 4:
                            sel.sendBackward(page, el);
                            canvasView.invalidate();
                            break;
                        case 5:
                            sel.bringToFront(page, el);
                            canvasView.invalidate();
                            break;
                        case 6:
                            sel.sendToBack(page, el);
                            canvasView.invalidate();
                            break;
                        case 7:
                            confirmDelete(el);
                            break;
                    }
                })
                .show();
    }

    private void initDirectionalPad() {
        if (etDpadStep != null) {
            etDpadStep.setText(String.valueOf(movementStepPx));
            etDpadStep.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) { }

                @Override
                public void afterTextChanged(Editable s) {
                    int parsed = parsePositiveStep(s != null ? s.toString() : "");
                    if (parsed > 0) {
                        movementStepPx = parsed;
                    }
                }
            });
            etDpadStep.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus && parsePositiveStep(etDpadStep.getText().toString()) <= 0) {
                    etDpadStep.setText(String.valueOf(movementStepPx));
                }
            });
        }

        View btnUp = findViewById(R.id.btn_dpad_up);
        View btnDown = findViewById(R.id.btn_dpad_down);
        View btnLeft = findViewById(R.id.btn_dpad_left);
        View btnRight = findViewById(R.id.btn_dpad_right);

        if (btnUp != null) btnUp.setOnClickListener(v -> nudgeSelectedElement(0, -1));
        if (btnDown != null) btnDown.setOnClickListener(v -> nudgeSelectedElement(0, 1));
        if (btnLeft != null) btnLeft.setOnClickListener(v -> nudgeSelectedElement(-1, 0));
        if (btnRight != null) btnRight.setOnClickListener(v -> nudgeSelectedElement(1, 0));
    }

    private void nudgeSelectedElement(int dirX, int dirY) {
        if (document == null || canvasView == null || canvasView.isPreviewMode()) return;

        int step = parsePositiveStep(etDpadStep != null ? etDpadStep.getText().toString() : "");
        if (step <= 0) {
            if (etDpadStep != null) {
                etDpadStep.setText(String.valueOf(movementStepPx));
                etDpadStep.setSelection(etDpadStep.getText().length());
            }
            Toast.makeText(this, "أدخل خطوة تحريك موجبة (1 بكسل على الأقل)", Toast.LENGTH_SHORT).show();
            return;
        }
        movementStepPx = step;

        InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
        InvoiceElement selected = canvasView.getSelectionController().getSelectedElement(page);
        if (selected == null || selected.isLocked()) {
            updateDirectionalPadVisibility(selected);
            return;
        }

        boolean moved = canvasView.getSelectionController().moveElementBy(
                document, page, selected, dirX * (float) step, dirY * (float) step);
        if (moved) {
            commitMutation();
        }
    }

    private InvoiceElement getSelectedElementOnCurrentPage() {
        if (document == null || canvasView == null) return null;
        InvoicePage page = document.getPage(canvasView.getCurrentPageIndex());
        return canvasView.getSelectionController().getSelectedElement(page);
    }

    private void updateDirectionalPadVisibility(InvoiceElement selected) {
        if (dpadCard == null) return;
        boolean show = selected != null
                && !selected.isLocked()
                && selected.isVisible()
                && canvasView != null
                && !canvasView.isPreviewMode();
        dpadCard.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private static int parsePositiveStep(String raw) {
        if (raw == null) return -1;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return -1;
        try {
            int val = Integer.parseInt(trimmed);
            return val > 0 ? val : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void notifyFutureTool(String toolName) {
        Toast.makeText(this, toolName + " — سيفعل في المرحلة القادمة", Toast.LENGTH_SHORT).show();
    }
}
