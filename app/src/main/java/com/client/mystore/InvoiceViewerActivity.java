package com.client.mystore;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.Invoice;
import com.client.mystore.utils.ImageUtils;
import com.client.mystore.views.ZoomImageView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;

/**
 * Dedicated Full-Screen Invoice & Receipt Viewer Activity:
 * - High resolution display on dark background.
 * - Smooth pinch-to-zoom (up to 5x) and double-tap zoom.
 * - Free dragging/scrolling for long store receipts.
 * - Save / Download invoice image directly to the phone's gallery.
 * - Favorite star toggle.
 * - Viewing details, editing, and deleting invoice.
 */
public class InvoiceViewerActivity extends BaseActivity {

    public static final String EXTRA_INVOICE_ID = "extra_invoice_id";

    private DatabaseHelper databaseHelper;
    private long invoiceId = -1;
    private Invoice invoice;

    private ZoomImageView zivInvoice;
    private TextView tvViewerSupplier;
    private TextView tvViewerDate;
    private ImageButton btnViewerFavorite;
    private TextView tvBottomSupplier;
    private TextView tvBottomAmount;
    private TextView tvBottomNotes;

    private final ActivityResultLauncher<Intent> editLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadInvoiceData();
                    setResult(RESULT_OK);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invoice_viewer);

        databaseHelper = DatabaseHelper.getInstance(this);

        invoiceId = getIntent().getLongExtra(EXTRA_INVOICE_ID, -1);
        if (invoiceId == -1) {
            Toast.makeText(this, "فاتورة غير صالحة", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        loadInvoiceData();
    }

    private void initViews() {
        ImageButton btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());

        zivInvoice = findViewById(R.id.ziv_invoice);
        tvViewerSupplier = findViewById(R.id.tv_viewer_supplier);
        tvViewerDate = findViewById(R.id.tv_viewer_date);
        btnViewerFavorite = findViewById(R.id.btn_viewer_favorite);

        tvBottomSupplier = findViewById(R.id.tv_bottom_supplier);
        tvBottomAmount = findViewById(R.id.tv_bottom_amount);
        tvBottomNotes = findViewById(R.id.tv_bottom_notes);

        ImageButton btnDownload = findViewById(R.id.btn_viewer_download);
        ImageButton btnEdit = findViewById(R.id.btn_viewer_edit);
        ImageButton btnDelete = findViewById(R.id.btn_viewer_delete);

        btnViewerFavorite.setOnClickListener(v -> toggleFavorite());
        btnDownload.setOnClickListener(v -> saveImageToGallery());
        btnEdit.setOnClickListener(v -> openEditInvoice());
        btnDelete.setOnClickListener(v -> confirmDeleteInvoice());
    }

    private void loadInvoiceData() {
        invoice = databaseHelper.getInvoiceById(invoiceId);
        if (invoice == null) {
            Toast.makeText(this, "تعذر العثور على الفاتورة", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvViewerSupplier.setText(invoice.getSupplierName());
        String dateAndCat = invoice.getInvoiceDate();
        if (invoice.hasCategory()) {
            dateAndCat = dateAndCat + " • " + invoice.getCategoryName();
        }
        tvViewerDate.setText(dateAndCat);
        tvBottomSupplier.setText(invoice.getSupplierName());

        if (invoice.hasAmount()) {
            tvBottomAmount.setText(invoice.getFormattedAmount());
            tvBottomAmount.setVisibility(View.VISIBLE);
        } else {
            tvBottomAmount.setVisibility(View.GONE);
        }

        String notes = invoice.getNotes();
        if (notes != null && !notes.trim().isEmpty()) {
            tvBottomNotes.setText(notes);
            tvBottomNotes.setVisibility(View.VISIBLE);
        } else {
            tvBottomNotes.setVisibility(View.GONE);
        }

        updateFavoriteButton();

        // Load full-quality bitmap into ZoomImageView
        if (invoice.hasImage()) {
            Bitmap bmp = ImageUtils.loadBitmap(invoice.getImagePath());
            if (bmp != null) {
                zivInvoice.setImageBitmap(bmp);
            } else {
                zivInvoice.setImageResource(R.drawable.ic_receipt);
            }
        }
    }

    private void updateFavoriteButton() {
        if (invoice == null || btnViewerFavorite == null) return;
        if (invoice.isFavorite()) {
            btnViewerFavorite.setImageResource(R.drawable.ic_star_filled);
        } else {
            btnViewerFavorite.setImageResource(R.drawable.ic_star_outline);
        }
    }

    private void toggleFavorite() {
        if (invoice == null) return;
        boolean newState = !invoice.isFavorite();
        invoice.setFavorite(newState);
        databaseHelper.setInvoiceFavorite(invoice.getId(), newState);
        updateFavoriteButton();
        Toast.makeText(this, newState ? R.string.added_to_favorites : R.string.removed_from_favorites, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
    }

    private void saveImageToGallery() {
        if (invoice == null || !invoice.hasImage()) return;
        try {
            File source = new File(invoice.getImagePath());
            if (!source.exists()) {
                Toast.makeText(this, "ملف الصورة غير موجود", Toast.LENGTH_SHORT).show();
                return;
            }
            Bitmap bmp = BitmapFactory.decodeFile(source.getAbsolutePath());
            if (bmp != null) {
                String title = "Invoice_" + invoice.getSupplierName().replaceAll("\\s+", "_") + "_" + System.currentTimeMillis();
                String savedUri = MediaStore.Images.Media.insertImage(
                        getContentResolver(),
                        bmp,
                        title,
                        "فاتورة شراء من: " + invoice.getSupplierName()
                );
                if (savedUri != null) {
                    Toast.makeText(this, R.string.invoice_image_saved, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, R.string.invoice_image_save_failed, Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "فشل الحفظ: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void openEditInvoice() {
        Intent intent = new Intent(this, AddInvoiceActivity.class);
        intent.putExtra(AddInvoiceActivity.EXTRA_INVOICE_ID, invoiceId);
        editLauncher.launch(intent);
    }

    private void confirmDeleteInvoice() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_invoice_title)
                .setMessage(R.string.confirm_delete_invoice)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    databaseHelper.deleteInvoice(invoiceId);
                    if (invoice != null && invoice.hasImage()) {
                        ImageUtils.deleteImageFile(invoice.getImagePath());
                    }
                    Toast.makeText(this, R.string.invoice_deleted_success, Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
