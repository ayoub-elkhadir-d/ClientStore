package com.client.mystore.poster.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.client.mystore.BaseActivity;
import com.client.mystore.R;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.Product;
import com.client.mystore.poster.export.PosterExportEngine;
import com.client.mystore.poster.export.PosterMediaSaver;
import com.client.mystore.poster.export.PosterShareHelper;
import com.client.mystore.poster.model.PosterDocument;
import com.client.mystore.poster.model.SavedPosterDao;
import com.client.mystore.utils.StoreProfileManager;
import com.client.mystore.utils.concurrent.AppExecutors;
import com.google.android.material.chip.ChipGroup;

import java.io.File;

/**
 * Final Export & WhatsApp Sharing screen.
 * Renders the PosterDocument off the main thread at export resolution, previews it,
 * saves cleanly to MediaStore, and shares via WhatsApp or Android Sharesheet using FileProvider.
 */
public class PosterExportActivity extends BaseActivity {

    public static final String EXTRA_SAVED_POSTER_ID = "extra_saved_poster_id";
    public static final String EXTRA_PRODUCT_ID = "extra_product_id";

    private PosterDocument document;
    private PosterExportEngine.Format selectedFormat = PosterExportEngine.Format.PNG;
    private PosterExportEngine.SizePreset selectedPreset = PosterExportEngine.SizePreset.WHATSAPP;
    private File currentExportedFile;

    private ImageView ivPreview;
    private ProgressBar pbRendering;
    private TextView tvResolution;
    private TextView tvUpscaleWarn;
    private EditText etMessage;
    private boolean rendering = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_poster_export);

        long savedId = getIntent().getLongExtra(EXTRA_SAVED_POSTER_ID, -1L);
        long productId = getIntent().getLongExtra(EXTRA_PRODUCT_ID, -1L);

        if (savedId > 0) {
            document = new SavedPosterDao(this).getById(savedId);
            if (document != null && productId <= 0) {
                productId = document.productId;
            }
        }
        if (document == null) {
            Toast.makeText(this, R.string.poster_export_render_failed, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ivPreview = findViewById(R.id.iv_export_preview);
        pbRendering = findViewById(R.id.pb_export_rendering);
        tvResolution = findViewById(R.id.tv_export_resolution);
        tvUpscaleWarn = findViewById(R.id.tv_export_upscale_warn);
        etMessage = findViewById(R.id.et_export_message);

        Product product = productId > 0 ? DatabaseHelper.getInstance(this).getProductById(productId) : null;
        etMessage.setText(PosterShareHelper.buildDefaultMessage(product, StoreProfileManager.getInstance(this)));

        findViewById(R.id.btn_export_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_export_back_edit).setOnClickListener(v -> finish());

        ChipGroup cgFormat = findViewById(R.id.cg_export_format);
        cgFormat.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_fmt_jpeg) selectedFormat = PosterExportEngine.Format.JPEG;
            else if (id == R.id.chip_fmt_webp) selectedFormat = PosterExportEngine.Format.WEBP;
            else selectedFormat = PosterExportEngine.Format.PNG;
            renderExportPreviewAsync();
        });

        ChipGroup cgSize = findViewById(R.id.cg_export_size);
        cgSize.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chip_size_square) selectedPreset = PosterExportEngine.SizePreset.SQUARE_1_1;
            else if (id == R.id.chip_size_portrait) selectedPreset = PosterExportEngine.SizePreset.PORTRAIT_4_5;
            else if (id == R.id.chip_size_landscape) selectedPreset = PosterExportEngine.SizePreset.LANDSCAPE_16_9;
            else selectedPreset = PosterExportEngine.SizePreset.WHATSAPP;
            renderExportPreviewAsync();
        });

        findViewById(R.id.btn_export_save).setOnClickListener(v -> saveToGallery());
        findViewById(R.id.btn_export_share).setOnClickListener(v -> sharePoster(false));
        findViewById(R.id.btn_export_whatsapp).setOnClickListener(v -> sharePoster(true));

        renderExportPreviewAsync();
    }

    private void renderExportPreviewAsync() {
        rendering = true;
        pbRendering.setVisibility(View.VISIBLE);
        AppExecutors.getInstance().io().execute(() -> {
            PosterExportEngine.ExportResult res = PosterExportEngine.exportToShareCache(
                    this, document, selectedPreset, selectedFormat);
            Bitmap previewBmp = null;
            if (res.success && res.file != null) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 1;
                previewBmp = BitmapFactory.decodeFile(res.file.getAbsolutePath(), opts);
            }
            Bitmap finalBmp = previewBmp;
            runOnUiThread(() -> {
                rendering = false;
                pbRendering.setVisibility(View.GONE);
                if (res.success && finalBmp != null) {
                    currentExportedFile = res.file;
                    ivPreview.setImageBitmap(finalBmp);
                    tvResolution.setText(res.width + "×" + res.height);
                    tvUpscaleWarn.setVisibility(res.upscaleWarning ? View.VISIBLE : View.GONE);
                } else {
                    Toast.makeText(this, R.string.poster_export_render_failed, Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void saveToGallery() {
        if (rendering || currentExportedFile == null || !currentExportedFile.exists()) {
            Toast.makeText(this, R.string.poster_export_render_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        AppExecutors.getInstance().io().execute(() -> {
            PosterMediaSaver.SaveResult sr = PosterMediaSaver.saveToGallery(
                    this, currentExportedFile, selectedFormat);
            runOnUiThread(() -> {
                if (sr.success) {
                    Toast.makeText(this, getString(R.string.poster_export_saved_ok, sr.displayPath),
                            Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, R.string.poster_export_save_failed, Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void sharePoster(boolean preferWhatsApp) {
        if (rendering || currentExportedFile == null || !currentExportedFile.exists()) {
            Toast.makeText(this, R.string.poster_export_render_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        String msg = etMessage.getText() != null ? etMessage.getText().toString() : "";
        String waPkg = preferWhatsApp ? PosterShareHelper.findInstalledWhatsAppPackage(this) : null;

        if (preferWhatsApp && waPkg == null) {
            Toast.makeText(this, R.string.poster_export_whatsapp_missing, Toast.LENGTH_SHORT).show();
        }

        try {
            Intent sendIntent = PosterShareHelper.buildShareIntent(
                    this, currentExportedFile, selectedFormat.mimeType, msg, waPkg);
            if (waPkg != null) {
                startActivity(sendIntent);
            } else {
                startActivity(Intent.createChooser(sendIntent, getString(R.string.poster_export_share_generic)));
            }
        } catch (Exception e) {
            Toast.makeText(this, R.string.poster_export_share_failed, Toast.LENGTH_SHORT).show();
        }
    }
}
