package com.client.mystore;

import android.app.DatePickerDialog;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.Invoice;
import com.client.mystore.utils.ImageUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Dedicated Activity for adding and editing shop purchase receipts / invoices.
 * Completely independent of Credit / Debt records.
 */
public class AddInvoiceActivity extends BaseActivity {

    public static final String EXTRA_INVOICE_ID = "extra_invoice_id";

    private DatabaseHelper databaseHelper;
    private long editInvoiceId = -1;
    private Invoice existingInvoice = null;

    private String attachedImagePath = null;
    private long selectedDateMillis = System.currentTimeMillis();
    private String selectedDateFormatted = "";
    private boolean isSaving = false;

    // Views
    private TextView tvScreenTitle;
    private LinearLayout layoutPickButtons;
    private MaterialCardView cardPreview;
    private ImageView ivAttachedPreview;
    private TextInputEditText etSupplier;
    private TextInputEditText etDate;
    private AutoCompleteTextView actvCategory;
    private MaterialButton btnAddCategory;
    private TextInputEditText etAmount;
    private AutoCompleteTextView actvCurrency;
    private TextInputEditText etTitle;
    private TextInputEditText etNotes;
    private MaterialButton btnSave;

    private final List<String> availableCategories = new ArrayList<>();
    private ArrayAdapter<String> categoryAdapter;

    // Camera Capture
    private Uri cameraTempUri;
    private File cameraTempFile;

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && cameraTempFile != null && cameraTempFile.exists()) {
                    String permanentPath = saveFileToInternalInvoices(cameraTempFile);
                    if (permanentPath != null) {
                        setAttachedImage(permanentPath);
                    }
                }
            });

    private final ActivityResultLauncher<String> pickGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    String permanentPath = saveUriToInternalInvoices(uri);
                    if (permanentPath != null) {
                        setAttachedImage(permanentPath);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_invoice);

        databaseHelper = DatabaseHelper.getInstance(this);

        editInvoiceId = getIntent().getLongExtra(EXTRA_INVOICE_ID, -1);
        if (editInvoiceId != -1) {
            existingInvoice = databaseHelper.getInvoiceById(editInvoiceId);
        }

        initViews();
        setupCurrencyDropdown();
        setupCategorySelector();
        setupDatePicker();

        if (existingInvoice != null) {
            populateExistingData();
        } else {
            // Default date to today's date
            setDefaultDateToToday();
        }
    }

    private void initViews() {
        ImageButton btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());

        tvScreenTitle = findViewById(R.id.tv_invoice_screen_title);
        layoutPickButtons = findViewById(R.id.layout_invoice_pick_buttons);
        cardPreview = findViewById(R.id.card_invoice_preview);
        ivAttachedPreview = findViewById(R.id.iv_invoice_attached_preview);

        etSupplier = findViewById(R.id.et_invoice_supplier);
        etDate = findViewById(R.id.et_invoice_date);
        actvCategory = findViewById(R.id.actv_invoice_category);
        btnAddCategory = findViewById(R.id.btn_add_invoice_category);
        etAmount = findViewById(R.id.et_invoice_amount);
        actvCurrency = findViewById(R.id.actv_invoice_currency);
        etTitle = findViewById(R.id.et_invoice_title);
        etNotes = findViewById(R.id.et_invoice_notes);
        btnSave = findViewById(R.id.btn_save_invoice);

        findViewById(R.id.card_invoice_camera).setOnClickListener(v -> launchCamera());
        findViewById(R.id.card_invoice_gallery).setOnClickListener(v -> pickGalleryLauncher.launch("image/*"));
        findViewById(R.id.btn_replace_invoice_image).setOnClickListener(v -> pickGalleryLauncher.launch("image/*"));
        findViewById(R.id.btn_remove_invoice_image).setOnClickListener(v -> removeAttachedImage());

        btnSave.setOnClickListener(v -> saveInvoice());
    }

    private void setupCategorySelector() {
        refreshCategoryList();
        actvCategory.setOnItemClickListener((parent, view, position, id) -> {
            String selected = (String) parent.getItemAtPosition(position);
            if ("+ إضافة قسم جديد".equals(selected)) {
                actvCategory.setText("", false);
                showCreateInvoiceCategoryDialog();
            }
        });
        btnAddCategory.setOnClickListener(v -> showCreateInvoiceCategoryDialog());
    }

    private void refreshCategoryList() {
        availableCategories.clear();
        availableCategories.addAll(databaseHelper.getAllCategoriesForInvoices());
        availableCategories.add("+ إضافة قسم جديد");
        categoryAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, availableCategories);
        actvCategory.setAdapter(categoryAdapter);
    }

    private void showCreateInvoiceCategoryDialog() {
        final EditText input = new EditText(this);
        input.setHint("اسم القسم الجديد (خاص بالفواتير)");
        input.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        input.setSingleLine(true);
        FrameLayout container = new FrameLayout(this);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int margin = (int) (20 * getResources().getDisplayMetrics().density);
        params.leftMargin = margin;
        params.rightMargin = margin;
        input.setLayoutParams(params);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("إضافة قسم فواتير جديد")
                .setMessage("سيتم حفظ هذا القسم لاستخدامه في الفواتير")
                .setView(container)
                .setPositiveButton("إضافة وحفظ", (dialog, which) -> {
                    String catName = input.getText().toString().trim();
                    if (!catName.isEmpty()) {
                        databaseHelper.insertInvoiceCategory(catName);
                        refreshCategoryList();
                        actvCategory.setText(catName, false);
                        Toast.makeText(this, "تمت إضافة قسم: " + catName, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void setupCurrencyDropdown() {
        String[] currencies = new String[]{"درهم", "ريال"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, currencies);
        actvCurrency.setAdapter(adapter);
    }

    private void setDefaultDateToToday() {
        Calendar cal = Calendar.getInstance();
        selectedDateMillis = cal.getTimeInMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        selectedDateFormatted = sdf.format(new Date(selectedDateMillis));
        etDate.setText(selectedDateFormatted);
    }

    private void setupDatePicker() {
        etDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            if (selectedDateMillis > 0) {
                cal.setTimeInMillis(selectedDateMillis);
            }
            DatePickerDialog dialog = new DatePickerDialog(
                    this,
                    (view, year, month, dayOfMonth) -> {
                        Calendar chosen = Calendar.getInstance();
                        chosen.set(year, month, dayOfMonth, 12, 0, 0);
                        selectedDateMillis = chosen.getTimeInMillis();
                        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                        selectedDateFormatted = sdf.format(chosen.getTime());
                        etDate.setText(selectedDateFormatted);
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
            );
            dialog.show();
        });
    }

    private void populateExistingData() {
        tvScreenTitle.setText(R.string.edit_invoice_title);
        etSupplier.setText(existingInvoice.getSupplierName());
        etTitle.setText(existingInvoice.getTitle());
        if (existingInvoice.hasAmount()) {
            etAmount.setText(String.format(Locale.US, "%.2f", existingInvoice.getAmount()));
        }
        actvCurrency.setText(existingInvoice.getCurrency(), false);
        if (existingInvoice.hasCategory()) {
            actvCategory.setText(existingInvoice.getCategoryName(), false);
        }
        etNotes.setText(existingInvoice.getNotes());

        if (existingInvoice.getInvoiceDateMillis() > 0) {
            selectedDateMillis = existingInvoice.getInvoiceDateMillis();
        }
        selectedDateFormatted = existingInvoice.getInvoiceDate();
        etDate.setText(selectedDateFormatted);

        if (existingInvoice.hasImage()) {
            setAttachedImage(existingInvoice.getImagePath());
        }
    }

    private void launchCamera() {
        try {
            File invoicesDir = new File(getFilesDir(), "invoices");
            if (!invoicesDir.exists()) {
                invoicesDir.mkdirs();
            }
            cameraTempFile = new File(invoicesDir, "CAM_INV_" + System.currentTimeMillis() + ".jpg");
            cameraTempUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", cameraTempFile);
            takePictureLauncher.launch(cameraTempUri);
        } catch (Exception e) {
            Toast.makeText(this, "فشل تشغيل الكاميرا: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private String saveFileToInternalInvoices(File sourceFile) {
        return sourceFile.getAbsolutePath();
    }

    private String saveUriToInternalInvoices(Uri uri) {
        try {
            File invoicesDir = new File(getFilesDir(), "invoices");
            if (!invoicesDir.exists()) {
                invoicesDir.mkdirs();
            }
            File dest = new File(invoicesDir, "INV_" + System.currentTimeMillis() + ".jpg");
            try (InputStream is = getContentResolver().openInputStream(uri);
                 OutputStream os = new FileOutputStream(dest)) {
                if (is == null) return null;
                byte[] buffer = new byte[8192];
                int len;
                while ((len = is.read(buffer)) > 0) {
                    os.write(buffer, 0, len);
                }
            }
            return dest.getAbsolutePath();
        } catch (Exception e) {
            Toast.makeText(this, "فشل حفظ صورة الفاتورة: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            return null;
        }
    }

    private void setAttachedImage(String path) {
        attachedImagePath = path;
        Bitmap bmp = ImageUtils.loadThumbnail(path, 600, 450);
        if (bmp != null) {
            ivAttachedPreview.setImageBitmap(bmp);
        } else {
            ivAttachedPreview.setImageResource(R.drawable.ic_receipt);
        }
        cardPreview.setVisibility(View.VISIBLE);
        layoutPickButtons.setVisibility(View.GONE);
    }

    private void removeAttachedImage() {
        attachedImagePath = null;
        cardPreview.setVisibility(View.GONE);
        layoutPickButtons.setVisibility(View.VISIBLE);
    }

    private void saveInvoice() {
        if (isSaving) {
            return;
        }

        String supplier = etSupplier.getText() != null ? etSupplier.getText().toString().trim() : "";
        if (supplier.isEmpty()) {
            etSupplier.setError(getString(R.string.invoice_supplier_required));
            etSupplier.requestFocus();
            return;
        }

        if (attachedImagePath == null || attachedImagePath.trim().isEmpty()) {
            Toast.makeText(this, R.string.invoice_photo_required, Toast.LENGTH_SHORT).show();
            return;
        }

        isSaving = true;
        if (btnSave != null) {
            btnSave.setEnabled(false);
        }

        double amount = 0;
        String amountStr = etAmount.getText() != null ? etAmount.getText().toString().trim() : "";
        if (!amountStr.isEmpty()) {
            try {
                amount = Double.parseDouble(amountStr);
            } catch (NumberFormatException ignored) {
            }
        }

        String currency = actvCurrency.getText() != null ? actvCurrency.getText().toString().trim() : "درهم";
        String title = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
        String notes = etNotes.getText() != null ? etNotes.getText().toString().trim() : "";
        String category = actvCategory.getText() != null ? actvCategory.getText().toString().trim() : "";
        if ("+ إضافة قسم جديد".equals(category)) {
            category = "";
        }

        Invoice invoice = existingInvoice != null ? existingInvoice : new Invoice();
        invoice.setSupplierName(supplier);
        invoice.setTitle(title);
        invoice.setAmount(amount);
        invoice.setCurrency(currency);
        invoice.setInvoiceDate(selectedDateFormatted);
        invoice.setInvoiceDateMillis(selectedDateMillis);
        invoice.setImagePath(attachedImagePath);
        invoice.setNotes(notes);
        invoice.setCategoryName(category);

        if (existingInvoice != null) {
            boolean success = databaseHelper.updateInvoice(invoice);
            if (success) {
                Toast.makeText(this, "تم تعديل الفاتورة بنجاح", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            } else {
                isSaving = false;
                if (btnSave != null) {
                    btnSave.setEnabled(true);
                }
                Toast.makeText(this, "فشل حفظ التعديلات", Toast.LENGTH_SHORT).show();
            }
        } else {
            long newId = databaseHelper.insertInvoice(invoice);
            if (newId != -1) {
                Toast.makeText(this, "تمت إضافة الفاتورة بنجاح", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            } else {
                isSaving = false;
                if (btnSave != null) {
                    btnSave.setEnabled(true);
                }
                Toast.makeText(this, "فشل إضافة الفاتورة", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
