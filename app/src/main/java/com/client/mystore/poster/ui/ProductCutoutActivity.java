package com.client.mystore.poster.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.client.mystore.BaseActivity;
import com.client.mystore.R;
import com.client.mystore.poster.cutout.BackgroundRemovalService;
import com.client.mystore.poster.cutout.MlKitBackgroundRemovalService;
import com.client.mystore.utils.ImageUtils;
import com.client.mystore.utils.concurrent.AppExecutors;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Phase 3 Product Background Removal workflow:
 * - Source selection (existing product image or Android image picker)
 * - Off-main-thread ML Kit Subject Segmentation with edge refinement
 * - Transparent PNG output cached separately from original product records
 * - Before/After comparison, Retry, Use Original fallback, and Accept Result
 */
public class ProductCutoutActivity extends BaseActivity {

    public static final String EXTRA_EXISTING_IMAGE_PATH = "extra_existing_image_path";
    public static final String EXTRA_RESULT_PATH = "extra_result_path";
    public static final String EXTRA_BG_REMOVED = "extra_bg_removed";

    private static final int MAX_DIM = 1200;

    private final BackgroundRemovalService removalService = new MlKitBackgroundRemovalService();
    private final AtomicInteger activeJobToken = new AtomicInteger(0);

    private ImageView ivPreview;
    private View layoutLoading;
    private TextView tvStatus;
    private MaterialButton btnAccept;
    private MaterialButtonToggleGroup toggleCompare;

    private String existingImagePath;
    private Bitmap originalBitmap;
    private Bitmap cutoutBitmap;
    private File savedCutoutFile;
    private File savedOriginalCopyFile;
    private boolean showAfter = true;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    loadFromUriAndProcess(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_cutout);

        existingImagePath = getIntent().getStringExtra(EXTRA_EXISTING_IMAGE_PATH);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        ivPreview = findViewById(R.id.iv_cutout_preview);
        layoutLoading = findViewById(R.id.layout_cutout_loading);
        tvStatus = findViewById(R.id.tv_cutout_status);
        btnAccept = findViewById(R.id.btn_cutout_accept);
        toggleCompare = findViewById(R.id.toggle_cutout_compare);

        applyCheckerboardBackground();

        View btnUseExisting = findViewById(R.id.btn_cutout_use_existing);
        btnUseExisting.setEnabled(existingImagePath != null && !existingImagePath.trim().isEmpty());
        btnUseExisting.setOnClickListener(v -> {
            if (existingImagePath != null && !existingImagePath.trim().isEmpty()) {
                loadFromFileAndProcess(existingImagePath);
            }
        });

        findViewById(R.id.btn_cutout_choose_other).setOnClickListener(v ->
                pickImageLauncher.launch("image/*"));

        toggleCompare.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            showAfter = checkedId == R.id.btn_compare_after;
            renderCurrentPreview();
        });

        findViewById(R.id.btn_cutout_retry).setOnClickListener(v -> {
            if (originalBitmap != null && !originalBitmap.isRecycled()) {
                runCutout(originalBitmap);
            }
        });

        findViewById(R.id.btn_cutout_use_original).setOnClickListener(v -> returnOriginalResult());
        btnAccept.setOnClickListener(v -> returnCutoutOrOriginal());

        if (existingImagePath != null && !existingImagePath.trim().isEmpty()) {
            loadFromFileAndProcess(existingImagePath);
        }
    }

    @Override
    protected void onDestroy() {
        activeJobToken.incrementAndGet();
        super.onDestroy();
    }

    private void loadFromFileAndProcess(String path) {
        final int token = activeJobToken.incrementAndGet();
        layoutLoading.setVisibility(View.VISIBLE);
        AppExecutors.getInstance().io().execute(() -> {
            Bitmap loaded = ImageUtils.loadBitmap(path);
            if (token != activeJobToken.get()) return;
            runOnUiThread(() -> {
                if (loaded == null) {
                    layoutLoading.setVisibility(View.GONE);
                    Toast.makeText(this, R.string.poster_cutout_failed_fallback, Toast.LENGTH_SHORT).show();
                    return;
                }
                originalBitmap = loaded;
                cutoutBitmap = null;
                savedCutoutFile = null;
                runCutout(loaded);
            });
        });
    }

    private void loadFromUriAndProcess(Uri uri) {
        final int token = activeJobToken.incrementAndGet();
        layoutLoading.setVisibility(View.VISIBLE);
        AppExecutors.getInstance().io().execute(() -> {
            Bitmap loaded = decodeSampledAndOriented(uri);
            if (token != activeJobToken.get()) return;
            runOnUiThread(() -> {
                if (loaded == null) {
                    layoutLoading.setVisibility(View.GONE);
                    Toast.makeText(this, R.string.poster_cutout_failed_fallback, Toast.LENGTH_SHORT).show();
                    return;
                }
                originalBitmap = loaded;
                cutoutBitmap = null;
                savedCutoutFile = null;
                runCutout(loaded);
            });
        });
    }

    private void runCutout(Bitmap source) {
        final int token = activeJobToken.incrementAndGet();
        layoutLoading.setVisibility(View.VISIBLE);
        btnAccept.setEnabled(false);

        AppExecutors.getInstance().io().execute(() -> {
            BackgroundRemovalService.CutoutResult res =
                    removalService.removeBackground(this, source, true);
            if (token != activeJobToken.get()) return;

            File outFile = null;
            if (res.success && res.cutoutBitmap != null) {
                outFile = savePngToPosterCache(res.cutoutBitmap, "cutout_");
            }
            File origCopy = savePngToPosterCache(source, "orig_");

            final File finalOut = outFile;
            final File finalOrig = origCopy;
            runOnUiThread(() -> {
                layoutLoading.setVisibility(View.GONE);
                btnAccept.setEnabled(true);
                savedOriginalCopyFile = finalOrig;
                if (res.success && res.cutoutBitmap != null && finalOut != null) {
                    cutoutBitmap = res.cutoutBitmap;
                    savedCutoutFile = finalOut;
                    showAfter = true;
                    toggleCompare.check(R.id.btn_compare_after);
                    tvStatus.setText(String.format(Locale.US, "%d×%d PNG • %d ms",
                            cutoutBitmap.getWidth(), cutoutBitmap.getHeight(), res.processingTimeMs));
                } else {
                    cutoutBitmap = null;
                    savedCutoutFile = null;
                    showAfter = false;
                    toggleCompare.check(R.id.btn_compare_before);
                    tvStatus.setText(getString(R.string.poster_cutout_failed_fallback));
                }
                renderCurrentPreview();
            });
        });
    }

    private void renderCurrentPreview() {
        if (showAfter && cutoutBitmap != null && !cutoutBitmap.isRecycled()) {
            ivPreview.setImageBitmap(cutoutBitmap);
        } else if (originalBitmap != null && !originalBitmap.isRecycled()) {
            ivPreview.setImageBitmap(originalBitmap);
        } else {
            ivPreview.setImageDrawable(null);
        }
    }

    private void returnCutoutOrOriginal() {
        if (savedCutoutFile != null && savedCutoutFile.exists()) {
            Intent data = new Intent();
            data.putExtra(EXTRA_RESULT_PATH, savedCutoutFile.getAbsolutePath());
            data.putExtra(EXTRA_BG_REMOVED, true);
            setResult(RESULT_OK, data);
            finish();
        } else {
            returnOriginalResult();
        }
    }

    private void returnOriginalResult() {
        String path = (savedOriginalCopyFile != null && savedOriginalCopyFile.exists())
                ? savedOriginalCopyFile.getAbsolutePath()
                : existingImagePath;
        if (path == null) {
            setResult(RESULT_CANCELED);
            finish();
            return;
        }
        Intent data = new Intent();
        data.putExtra(EXTRA_RESULT_PATH, path);
        data.putExtra(EXTRA_BG_REMOVED, false);
        setResult(RESULT_OK, data);
        finish();
    }

    private File savePngToPosterCache(Bitmap bmp, String prefix) {
        if (bmp == null || bmp.isRecycled()) return null;
        try {
            File dir = new File(getFilesDir(), "poster_cutouts");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, prefix + System.currentTimeMillis() + ".png");
            try (FileOutputStream fos = new FileOutputStream(f)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }
            return f;
        } catch (Exception ignored) {
            return null;
        }
    }

    private Bitmap decodeSampledAndOriented(Uri uri) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) return null;
                BitmapFactory.decodeStream(is, null, opts);
            }
            int sample = 1;
            while (opts.outWidth / sample > MAX_DIM || opts.outHeight / sample > MAX_DIM) {
                sample *= 2;
            }
            BitmapFactory.Options decOpts = new BitmapFactory.Options();
            decOpts.inSampleSize = sample;
            decOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap decoded;
            try (InputStream is2 = getContentResolver().openInputStream(uri)) {
                if (is2 == null) return null;
                decoded = BitmapFactory.decodeStream(is2, null, decOpts);
            }
            if (decoded == null) return null;

            int rotation = 0;
            try (InputStream isExif = getContentResolver().openInputStream(uri)) {
                if (isExif != null) {
                    ExifInterface exif = new ExifInterface(isExif);
                    int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                    if (ori == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
                }
            } catch (Exception ignored) {}

            if (rotation != 0) {
                Matrix m = new Matrix();
                m.postRotate(rotation);
                Bitmap rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), m, true);
                if (rotated != decoded) decoded.recycle();
                decoded = rotated;
            }
            return decoded;
        } catch (Exception e) {
            return null;
        }
    }

    private void applyCheckerboardBackground() {
        int tile = 24;
        Bitmap tileBmp = Bitmap.createBitmap(tile * 2, tile * 2, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(tileBmp);
        Paint p = new Paint();
        p.setColor(0xFFE5E7EB);
        c.drawRect(0, 0, tile * 2, tile * 2, p);
        p.setColor(0xFFFFFFFF);
        c.drawRect(0, 0, tile, tile, p);
        c.drawRect(tile, tile, tile * 2, tile * 2, p);
        BitmapDrawable drawable = new BitmapDrawable(getResources(), tileBmp);
        drawable.setTileModeXY(android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
        ivPreview.setBackground(drawable);
    }
}
