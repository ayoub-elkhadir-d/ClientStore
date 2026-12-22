package com.client.mystore;

import android.app.DatePickerDialog;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.adapters.SupplierTransactionAdapter;
import com.client.mystore.database.SupplierDao;
import com.client.mystore.models.Supplier;
import com.client.mystore.models.SupplierTransaction;
import com.client.mystore.utils.ImageUtils;
import com.client.mystore.utils.LocalBackupManager;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Record Partial/Full Supplier Payment with optional receipt photo (Stitch S-08).
 */
public class RecordSupplierPaymentActivity extends BaseActivity {

    public static final String EXTRA_SUPPLIER_ID = "extra_supplier_id";

    private SupplierDao supplierDao;
    private long supplierId = -1;
    private Supplier supplier;

    private TextInputLayout tilAmount;
    private EditText etAmount, etNote;
    private TextView tvCurrentBalance, tvRemainingBalance, tvDateValue;
    private ChipGroup cgMethod;
    private View flReceiptPreview;
    private ImageView ivReceiptPreview;

    private final Calendar selectedCal = Calendar.getInstance();
    private String selectedDateStr;
    private String savedReceiptPath = "";
    private File tempCameraFile;
    private Uri tempCameraUri;

    private final ActivityResultLauncher<String> pickGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    saveReceiptFromUri(uri);
                }
            });

    private final ActivityResultLauncher<Uri> takePhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && tempCameraFile != null && tempCameraFile.exists()) {
                    deleteSavedReceiptIfUnused();
                    savedReceiptPath = tempCameraFile.getAbsolutePath();
                    showReceiptPreview(savedReceiptPath);
                } else if (tempCameraFile != null && tempCameraFile.exists()) {
                    tempCameraFile.delete();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_record_supplier_payment);
        supplierDao = new SupplierDao(this);

        if (getIntent() != null) {
            supplierId = getIntent().getLongExtra(EXTRA_SUPPLIER_ID, -1);
        }
        supplier = supplierId > 0 ? supplierDao.getSupplierById(supplierId) : null;
        if (supplier == null) {
            finish();
            return;
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        ((TextView) findViewById(R.id.tv_pay_sup_avatar)).setText(supplier.getAvatarInitial());
        ((TextView) findViewById(R.id.tv_pay_sup_name)).setText(supplier.getFullName());
        ((TextView) findViewById(R.id.tv_pay_sup_phone)).setText(supplier.getPhone());

        tvCurrentBalance = findViewById(R.id.tv_pay_current_balance);
        tvRemainingBalance = findViewById(R.id.tv_pay_remaining_balance);
        tilAmount = findViewById(R.id.til_pay_amount);
        etAmount = findViewById(R.id.et_pay_amount);
        etNote = findViewById(R.id.et_pay_note);
        cgMethod = findViewById(R.id.cg_pay_method);
        tvDateValue = findViewById(R.id.tv_pay_date_value);
        flReceiptPreview = findViewById(R.id.fl_pay_receipt_preview);
        ivReceiptPreview = findViewById(R.id.iv_pay_receipt_preview);

        selectedDateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(selectedCal.getTime());
        tvDateValue.setText(selectedDateStr);
        findViewById(R.id.row_pay_date).setOnClickListener(v -> showDatePicker());

        etAmount.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { updateBalancePreview(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.chip_pay_quarter).setOnClickListener(v -> setQuickFraction(0.25));
        findViewById(R.id.chip_pay_half).setOnClickListener(v -> setQuickFraction(0.50));
        findViewById(R.id.chip_pay_full).setOnClickListener(v -> setQuickFraction(1.00));

        findViewById(R.id.btn_pay_receipt_gallery).setOnClickListener(v -> pickGalleryLauncher.launch("image/*"));
        findViewById(R.id.btn_pay_receipt_camera).setOnClickListener(v -> launchCameraCapture());
        findViewById(R.id.btn_pay_remove_receipt).setOnClickListener(v -> {
            deleteSavedReceiptIfUnused();
            savedReceiptPath = "";
            flReceiptPreview.setVisibility(View.GONE);
        });

        findViewById(R.id.btn_confirm_payment).setOnClickListener(v -> confirmPayment());

        RecyclerView rvRecent = findViewById(R.id.rv_pay_recent_history);
        rvRecent.setLayoutManager(new LinearLayoutManager(this));
        SupplierTransactionAdapter recentAdapter = new SupplierTransactionAdapter(this, null);
        List<SupplierTransaction> recent = supplierDao.getSupplierTransactions(supplierId, SupplierTransaction.TYPE_PAYMENT);
        recentAdapter.setTransactions(recent.size() > 5 ? recent.subList(0, 5) : recent);
        rvRecent.setAdapter(recentAdapter);

        updateBalancePreview();
    }

    private void setQuickFraction(double fraction) {
        double val = supplier.getOutstandingBalance() * fraction;
        etAmount.setText(String.format(Locale.US, "%.2f", val));
    }

    private void updateBalancePreview() {
        double current = supplier.getOutstandingBalance();
        double pay = 0.0;
        try {
            String raw = etAmount.getText().toString().trim();
            if (!raw.isEmpty()) pay = Math.max(0.0, Double.parseDouble(raw));
        } catch (NumberFormatException ignored) {}
        double remaining = Math.max(0.0, current - pay);
        tvCurrentBalance.setText(String.format(Locale.US, "%,.2f د.م", current));
        tvRemainingBalance.setText(String.format(Locale.US, "%,.2f د.م", remaining));
    }

    private void showDatePicker() {
        new DatePickerDialog(this, (view, y, m, d) -> {
            selectedCal.set(y, m, d);
            selectedDateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(selectedCal.getTime());
            tvDateValue.setText(selectedDateStr);
        }, selectedCal.get(Calendar.YEAR), selectedCal.get(Calendar.MONTH), selectedCal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void launchCameraCapture() {
        try {
            File dir = LocalBackupManager.getSupplierReceiptsDirectory(this);
            tempCameraFile = new File(dir, "sup_rcpt_" + System.currentTimeMillis() + ".jpg");
            tempCameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", tempCameraFile);
            takePhotoLauncher.launch(tempCameraUri);
        } catch (Exception e) {
            Toast.makeText(this, "تعذر فتح الكاميرا", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveReceiptFromUri(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return;
            File dir = LocalBackupManager.getSupplierReceiptsDirectory(this);
            File dest = new File(dir, "sup_rcpt_" + System.currentTimeMillis() + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) > 0) {
                    fos.write(buf, 0, len);
                }
            }
            deleteSavedReceiptIfUnused();
            savedReceiptPath = dest.getAbsolutePath();
            showReceiptPreview(savedReceiptPath);
        } catch (Exception e) {
            Toast.makeText(this, "تعذر حفظ صورة الإيصال", Toast.LENGTH_SHORT).show();
        }
    }

    private void showReceiptPreview(String path) {
        Bitmap bmp = ImageUtils.loadThumbnail(path, 600, 400);
        if (bmp != null) {
            ivReceiptPreview.setImageBitmap(bmp);
            flReceiptPreview.setVisibility(View.VISIBLE);
        }
    }

    private void deleteSavedReceiptIfUnused() {
        if (!savedReceiptPath.isEmpty()) {
            File f = new File(savedReceiptPath);
            if (f.exists()) f.delete();
        }
    }

    private void confirmPayment() {
        double amount = 0.0;
        try {
            String raw = etAmount.getText().toString().trim();
            if (!raw.isEmpty()) amount = Double.parseDouble(raw);
        } catch (NumberFormatException ignored) {}

        if (amount <= 0.0) {
            tilAmount.setError(getString(R.string.error_invalid_payment_amount));
            return;
        }
        double maxPayable = supplier.getOutstandingBalance();
        if (maxPayable <= 0.004) {
            tilAmount.setError(getString(R.string.supplier_no_payable_balance));
            return;
        }
        if (amount > maxPayable + 0.01) {
            tilAmount.setError(getString(R.string.supplier_payment_exceeds_payable));
            return;
        }
        tilAmount.setError(null);

        String method = SupplierTransaction.METHOD_CASH;
        int checkedId = cgMethod.getCheckedChipId();
        if (checkedId == R.id.chip_method_bank) {
            method = SupplierTransaction.METHOD_BANK_TRANSFER;
        } else if (checkedId == R.id.chip_method_check) {
            method = SupplierTransaction.METHOD_CHECK;
        }

        com.client.mystore.database.SupplierPurchaseDao purchaseDao =
                new com.client.mystore.database.SupplierPurchaseDao(this);
        long id = purchaseDao.recordSupplierPayment(
                supplierId,
                amount,
                method,
                selectedDateStr,
                selectedCal.getTimeInMillis(),
                etNote.getText().toString().trim(),
                savedReceiptPath);
        if (id > 0) {
            savedReceiptPath = ""; // prevent cleanup in onDestroy
            Toast.makeText(this, R.string.payment_recorded_success, Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        } else {
            Toast.makeText(this, "تعذر تسجيل الدفعة", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (!isFinishing()) return;
        deleteSavedReceiptIfUnused();
    }
}
