package com.client.mystore;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.OptIn;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * On-device CameraX + ML Kit Barcode Scanner returning {@link #EXTRA_SCANNED_BARCODE}.
 */
public class BarcodeScannerActivity extends BaseActivity {

    public static final String EXTRA_SCANNED_BARCODE = "extra_scanned_barcode";

    private PreviewView previewView;
    private View layoutScanOverlay;
    private View layoutPermissionFallback;
    private EditText etManualBarcode;

    private ExecutorService cameraExecutor;
    private BarcodeScanner barcodeScanner;
    private final AtomicBoolean hasDeliveredResult = new AtomicBoolean(false);

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    showCameraMode();
                    startCamera();
                } else {
                    showPermissionFallback();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_barcode_scanner);

        previewView = findViewById(R.id.preview_view);
        layoutScanOverlay = findViewById(R.id.layout_scan_overlay);
        layoutPermissionFallback = findViewById(R.id.layout_permission_fallback);
        etManualBarcode = findViewById(R.id.et_manual_barcode);

        ImageButton btnBack = findViewById(R.id.btn_scanner_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        MaterialButton btnGrant = findViewById(R.id.btn_grant_camera);
        if (btnGrant != null) {
            btnGrant.setOnClickListener(v -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA));
        }

        MaterialButton btnManualConfirm = findViewById(R.id.btn_manual_confirm);
        if (btnManualConfirm != null) {
            btnManualConfirm.setOnClickListener(v -> submitManualBarcode());
        }

        cameraExecutor = Executors.newSingleThreadExecutor();
        BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                        Barcode.FORMAT_EAN_13,
                        Barcode.FORMAT_EAN_8,
                        Barcode.FORMAT_UPC_A,
                        Barcode.FORMAT_UPC_E,
                        Barcode.FORMAT_CODE_128,
                        Barcode.FORMAT_CODE_39,
                        Barcode.FORMAT_QR_CODE
                )
                .build();
        barcodeScanner = BarcodeScanning.getClient(options);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            showCameraMode();
            startCamera();
        } else {
            showPermissionFallback();
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void showCameraMode() {
        if (previewView != null) previewView.setVisibility(View.VISIBLE);
        if (layoutScanOverlay != null) layoutScanOverlay.setVisibility(View.VISIBLE);
        if (layoutPermissionFallback != null) layoutPermissionFallback.setVisibility(View.GONE);
    }

    private void showPermissionFallback() {
        if (previewView != null) previewView.setVisibility(View.GONE);
        if (layoutScanOverlay != null) layoutScanOverlay.setVisibility(View.GONE);
        if (layoutPermissionFallback != null) layoutPermissionFallback.setVisibility(View.VISIBLE);
    }

    private void submitManualBarcode() {
        if (etManualBarcode == null) return;
        String code = etManualBarcode.getText().toString().trim();
        if (code.isEmpty()) {
            etManualBarcode.setError(getString(R.string.barcode_manual_hint));
            return;
        }
        deliverBarcodeResult(code);
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                imageAnalysis.setAnalyzer(cameraExecutor, this::analyzeImage);

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageAnalysis);
            } catch (Exception e) {
                showPermissionFallback();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void analyzeImage(ImageProxy imageProxy) {
        if (hasDeliveredResult.get() || imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }
        InputImage image = InputImage.fromMediaImage(
                imageProxy.getImage(),
                imageProxy.getImageInfo().getRotationDegrees());

        barcodeScanner.process(image)
                .addOnSuccessListener(barcodes -> {
                    if (hasDeliveredResult.get()) return;
                    for (Barcode barcode : barcodes) {
                        String raw = barcode.getRawValue();
                        if (raw != null && !raw.trim().isEmpty()) {
                            deliverBarcodeResult(raw.trim());
                            break;
                        }
                    }
                })
                .addOnCompleteListener(task -> imageProxy.close());
    }

    private void deliverBarcodeResult(String barcode) {
        if (hasDeliveredResult.compareAndSet(false, true)) {
            runOnUiThread(() -> {
                Intent result = new Intent();
                result.putExtra(EXTRA_SCANNED_BARCODE, barcode);
                setResult(RESULT_OK, result);
                finish();
            });
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (barcodeScanner != null) {
            barcodeScanner.close();
        }
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
    }
}
