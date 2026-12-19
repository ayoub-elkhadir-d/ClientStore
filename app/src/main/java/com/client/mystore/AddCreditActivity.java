package com.client.mystore;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.CreditRecord;
import com.client.mystore.utils.CreditReminderHelper;
import com.client.mystore.utils.ImageUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Activity for adding or editing a Credit / Debt record with optional invoice attachment,
 * currency selector, and due date reminder scheduling.
 */
public class AddCreditActivity extends BaseActivity {

    public static final String EXTRA_CREDIT_ID = "extra_credit_id";
    public static final String EXTRA_DEFAULT_TYPE = "extra_default_type";
    public static final String EXTRA_OPEN_ATTACH_DIRECTLY = "extra_open_attach_directly";

    private DatabaseHelper databaseHelper;
    private long editCreditId = -1;
    private CreditRecord existingCredit = null;

    private String selectedType = CreditRecord.TYPE_LENT;
    private long selectedDueDateMillis = 0;
    private String attachedImagePath = null;
    private boolean isSaving = false;
    private MaterialButton btnSaveCredit;

    // Views
    private TextView tvScreenTitle;
    private MaterialCardView cardTypeLent;
    private MaterialCardView cardTypeBorrowed;
    private ImageView ivLentIcon;
    private ImageView ivBorrowedIcon;
    private TextView tvLentLabel;
    private TextView tvBorrowedLabel;

    private EditText etPersonName;
    private EditText etAmount;
    private AutoCompleteTextView actvCurrency;
    private EditText etTitle;
    private EditText etCreditDate;
    private EditText etDueDate;
    private TextView btnClearDueDate;

    private LinearLayout layoutInvoiceButtons;
    private FrameLayout layoutInvoicePreview;
    private ImageView ivAttachmentPreview;

    private Uri cameraTempUri;
    private File cameraTempFile;

    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy/MM/dd", Locale.US);

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    processPickedUri(uri);
                }
            });

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && cameraTempFile != null && cameraTempFile.exists()) {
                    attachedImagePath = cameraTempFile.getAbsolutePath();
                    showAttachmentPreview(attachedImagePath);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_credit);

        databaseHelper = DatabaseHelper.getInstance(this);

        initViews();
        setupCurrencyDropdown();
        setupDatePickers();

        editCreditId = getIntent().getLongExtra(EXTRA_CREDIT_ID, -1);
        String defaultType = getIntent().getStringExtra(EXTRA_DEFAULT_TYPE);
        if (defaultType != null) {
            selectedType = defaultType;
        }

        if (editCreditId != -1) {
            existingCredit = databaseHelper.getCreditById(editCreditId);
            if (existingCredit != null) {
                populateExistingData(existingCredit);
            }
        } else {
            // Default credit date to today
            etCreditDate.setText(dateFormat.format(Calendar.getInstance().getTime()));
            updateTypeSelectionUI();
        }
    }

    private void initViews() {
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        tvScreenTitle = findViewById(R.id.tv_screen_title);

        cardTypeLent = findViewById(R.id.card_type_lent);
        cardTypeBorrowed = findViewById(R.id.card_type_borrowed);
        ivLentIcon = findViewById(R.id.iv_lent_icon);
        ivBorrowedIcon = findViewById(R.id.iv_borrowed_icon);
        tvLentLabel = findViewById(R.id.tv_lent_label);
        tvBorrowedLabel = findViewById(R.id.tv_borrowed_label);

        cardTypeLent.setOnClickListener(v -> {
            selectedType = CreditRecord.TYPE_LENT;
            updateTypeSelectionUI();
        });

        cardTypeBorrowed.setOnClickListener(v -> {
            selectedType = CreditRecord.TYPE_BORROWED;
            updateTypeSelectionUI();
        });

        etPersonName = findViewById(R.id.et_credit_person_name);
        etAmount = findViewById(R.id.et_credit_amount);
        actvCurrency = findViewById(R.id.actv_credit_currency);
        etTitle = findViewById(R.id.et_credit_title);
        etCreditDate = findViewById(R.id.et_credit_date);
        etDueDate = findViewById(R.id.et_credit_due_date);
        btnClearDueDate = findViewById(R.id.btn_clear_due_date);

        btnClearDueDate.setOnClickListener(v -> {
            etDueDate.setText("");
            selectedDueDateMillis = 0;
            btnClearDueDate.setVisibility(View.GONE);
        });

        layoutInvoiceButtons = findViewById(R.id.layout_invoice_buttons);
        layoutInvoicePreview = findViewById(R.id.layout_invoice_preview);
        ivAttachmentPreview = findViewById(R.id.iv_attachment_preview);

        findViewById(R.id.btn_attach_gallery).setOnClickListener(v -> galleryLauncher.launch("image/*"));
        findViewById(R.id.btn_attach_camera).setOnClickListener(v -> launchCameraCapture());

        findViewById(R.id.btn_remove_attachment).setOnClickListener(v -> {
            attachedImagePath = null;
            layoutInvoicePreview.setVisibility(View.GONE);
            layoutInvoiceButtons.setVisibility(View.VISIBLE);
        });

        findViewById(R.id.btn_replace_attachment).setOnClickListener(v -> {
            galleryLauncher.launch("image/*");
        });

        btnSaveCredit = findViewById(R.id.btn_save_credit);
        if (btnSaveCredit != null) {
            btnSaveCredit.setOnClickListener(v -> handleSaveCredit());
        }
    }

    private void updateTypeSelectionUI() {
        if (CreditRecord.TYPE_LENT.equals(selectedType)) {
            cardTypeLent.setStrokeColor(ContextCompat.getColor(this, R.color.primary));
            cardTypeLent.setStrokeWidth(dpToPx(2));
            ivLentIcon.setColorFilter(ContextCompat.getColor(this, R.color.primary));
            tvLentLabel.setTextColor(ContextCompat.getColor(this, R.color.primary));

            cardTypeBorrowed.setStrokeColor(ContextCompat.getColor(this, R.color.card_stroke));
            cardTypeBorrowed.setStrokeWidth(dpToPx(1));
            ivBorrowedIcon.setColorFilter(ContextCompat.getColor(this, R.color.text_tertiary));
            tvBorrowedLabel.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        } else {
            cardTypeBorrowed.setStrokeColor(Color.parseColor("#F59E0B"));
            cardTypeBorrowed.setStrokeWidth(dpToPx(2));
            ivBorrowedIcon.setColorFilter(Color.parseColor("#F59E0B"));
            tvBorrowedLabel.setTextColor(Color.parseColor("#D97706"));

            cardTypeLent.setStrokeColor(ContextCompat.getColor(this, R.color.card_stroke));
            cardTypeLent.setStrokeWidth(dpToPx(1));
            ivLentIcon.setColorFilter(ContextCompat.getColor(this, R.color.text_tertiary));
            tvLentLabel.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private void setupCurrencyDropdown() {
        String[] currencies = {"درهم", "ريال"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, currencies);
        actvCurrency.setAdapter(adapter);
    }

    private void setupDatePickers() {
        etCreditDate.setOnClickListener(v -> {
            Calendar calendar = Calendar.getInstance();
            DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                Calendar selected = Calendar.getInstance();
                selected.set(year, month, dayOfMonth);
                etCreditDate.setText(dateFormat.format(selected.getTime()));
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
            dialog.show();
        });

        etDueDate.setOnClickListener(v -> {
            Calendar calendar = Calendar.getInstance();
            if (selectedDueDateMillis > 0) {
                calendar.setTimeInMillis(selectedDueDateMillis);
            } else {
                calendar.add(Calendar.DAY_OF_YEAR, 7); // Default suggestion: 1 week ahead
            }

            DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                Calendar selected = Calendar.getInstance();
                selected.set(year, month, dayOfMonth, 9, 0, 0);
                selectedDueDateMillis = selected.getTimeInMillis();
                etDueDate.setText(dateFormat.format(selected.getTime()));
                btnClearDueDate.setVisibility(View.VISIBLE);
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
            dialog.show();
        });
    }

    private void populateExistingData(CreditRecord credit) {
        tvScreenTitle.setText(R.string.edit_credit);
        selectedType = credit.getType();
        updateTypeSelectionUI();

        if (credit.getPersonName() != null) {
            etPersonName.setText(credit.getPersonName());
        }
        if (credit.getAmount() > 0) {
            etAmount.setText(String.format(Locale.US, "%.2f", credit.getAmount()));
        }
        if (credit.getCurrency() != null) {
            actvCurrency.setText(credit.getCurrency(), false);
        }
        if (credit.getTitle() != null) {
            etTitle.setText(credit.getTitle());
        }
        if (credit.getCreditDate() != null) {
            etCreditDate.setText(credit.getCreditDate());
        }
        if (credit.getDueDate() != null && !credit.getDueDate().isEmpty()) {
            etDueDate.setText(credit.getDueDate());
            selectedDueDateMillis = credit.getDueDateMillis();
            btnClearDueDate.setVisibility(View.VISIBLE);
        }
        if (credit.hasInvoiceImage()) {
            attachedImagePath = credit.getInvoiceImagePath();
            showAttachmentPreview(attachedImagePath);
        }
    }

    private void launchCameraCapture() {
        try {
            File invoicesDir = new File(getFilesDir(), "invoices");
            if (!invoicesDir.exists()) {
                invoicesDir.mkdirs();
            }
            cameraTempFile = new File(invoicesDir, "inv_cam_" + System.currentTimeMillis() + ".jpg");
            cameraTempUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    cameraTempFile
            );
            cameraLauncher.launch(cameraTempUri);
        } catch (Exception e) {
            Toast.makeText(this, "تعذر تشغيل الكاميرا: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void processPickedUri(Uri uri) {
        try {
            File invoicesDir = new File(getFilesDir(), "invoices");
            if (!invoicesDir.exists()) {
                invoicesDir.mkdirs();
            }
            File dest = new File(invoicesDir, "inv_" + System.currentTimeMillis() + ".jpg");
            try (InputStream is = getContentResolver().openInputStream(uri);
                 FileOutputStream fos = new FileOutputStream(dest)) {
                if (is != null) {
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = is.read(buffer)) > 0) {
                        fos.write(buffer, 0, len);
                    }
                }
            }
            attachedImagePath = dest.getAbsolutePath();
            showAttachmentPreview(attachedImagePath);
        } catch (Exception e) {
            Toast.makeText(this, "فشل حفظ صورة الفاتورة: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showAttachmentPreview(String path) {
        if (path == null) return;
        Bitmap bmp = ImageUtils.loadThumbnail(path, 600, 400);
        if (bmp != null) {
            ivAttachmentPreview.setImageBitmap(bmp);
            layoutInvoicePreview.setVisibility(View.VISIBLE);
            layoutInvoiceButtons.setVisibility(View.GONE);
        }
    }

    private void handleSaveCredit() {
        if (isSaving) {
            return;
        }

        String personName = etPersonName.getText().toString().trim();
        String amountStr = etAmount.getText().toString().trim();
        String currency = actvCurrency.getText().toString().trim();
        if (currency.isEmpty()) currency = "درهم";
        String title = etTitle.getText().toString().trim();
        String creditDate = etCreditDate.getText().toString().trim();
        String dueDate = etDueDate.getText().toString().trim();

        double amount = 0;
        if (!amountStr.isEmpty()) {
            try {
                amount = Double.parseDouble(amountStr);
            } catch (NumberFormatException ignored) {
            }
        }

        // Validate that at least one identifying piece of info exists
        if (personName.isEmpty() && title.isEmpty() && amount <= 0 && attachedImagePath == null) {
            Toast.makeText(this, "يرجى إدخال اسم الشخص، أو المبلغ، أو عنوان، أو إرفاق فاتورة", Toast.LENGTH_LONG).show();
            return;
        }

        isSaving = true;
        if (btnSaveCredit != null) {
            btnSaveCredit.setEnabled(false);
        }

        CreditRecord record = existingCredit != null ? existingCredit : new CreditRecord();
        record.setType(selectedType);
        record.setPersonName(personName);
        record.setAmount(amount);
        record.setCurrency(currency);
        record.setTitle(title);
        record.setCreditDate(creditDate);
        record.setDueDate(dueDate);
        record.setDueDateMillis(selectedDueDateMillis);
        record.setInvoiceImagePath(attachedImagePath);

        boolean success;
        if (existingCredit != null) {
            success = databaseHelper.updateCredit(record);
        } else {
            long newId = databaseHelper.insertCredit(record);
            success = newId != -1;
            record.setId(newId);
        }

        if (success) {
            // Update or cancel reminder
            if (record.hasDueDate() && !record.isPaid()) {
                CreditReminderHelper.scheduleReminder(this, record);
            } else {
                CreditReminderHelper.cancelReminder(this, record.getId());
            }

            Toast.makeText(this, "تم حفظ سجل الكريدي بنجاح", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        } else {
            isSaving = false;
            if (btnSaveCredit != null) {
                btnSaveCredit.setEnabled(true);
            }
            Toast.makeText(this, "فشل حفظ السجل", Toast.LENGTH_SHORT).show();
        }
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}
