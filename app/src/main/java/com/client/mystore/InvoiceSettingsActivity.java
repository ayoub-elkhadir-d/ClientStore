package com.client.mystore;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.client.mystore.utils.LocalBackupManager;
import com.client.mystore.utils.StoreProfileManager;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

/**
 * Store Profile & Moroccan Invoice Legal Settings Activity.
 */
public class InvoiceSettingsActivity extends BaseActivity {

    private StoreProfileManager profile;
    private ImageView ivLogo;
    private String logoPath = "";

    private EditText etStoreName, etOwner, etTagline, etAddress, etPhone, etEmail;
    private EditText etIce, etRc, etIf, etTp, etDefaultTva;
    private EditText etBankName, etRib, etPrefix, etNextSerial;
    private SwitchMaterial switchVat;

    private final ActivityResultLauncher<String> pickLogoLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    saveLogoFromUri(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_invoice_settings);
        profile = StoreProfileManager.getInstance(this);

        ivLogo = findViewById(R.id.iv_store_logo_preview);
        etStoreName = findViewById(R.id.et_store_name);
        etOwner = findViewById(R.id.et_store_owner);
        etTagline = findViewById(R.id.et_store_tagline);
        etAddress = findViewById(R.id.et_store_address);
        etPhone = findViewById(R.id.et_store_phone);
        etEmail = findViewById(R.id.et_store_email);
        etIce = findViewById(R.id.et_store_ice);
        etRc = findViewById(R.id.et_store_rc);
        etIf = findViewById(R.id.et_store_if);
        etTp = findViewById(R.id.et_store_tp);
        switchVat = findViewById(R.id.switch_vat_registered);
        etDefaultTva = findViewById(R.id.et_store_default_tva);
        etBankName = findViewById(R.id.et_store_bank_name);
        etRib = findViewById(R.id.et_store_rib);
        etPrefix = findViewById(R.id.et_store_invoice_prefix);
        etNextSerial = findViewById(R.id.et_store_next_serial);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_pick_store_logo).setOnClickListener(v -> pickLogoLauncher.launch("image/*"));
        findViewById(R.id.btn_save_store_settings).setOnClickListener(v -> saveSettings());

        initInvoiceDesignsSection();
        populateFields();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCurrentDesignLabel();
    }

    private void initInvoiceDesignsSection() {
        refreshCurrentDesignLabel();

        findViewById(R.id.btn_settings_manage_templates).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, SavedTemplatesActivity.class)));

        findViewById(R.id.btn_settings_customize_design).setOnClickListener(v -> {
            com.client.mystore.models.InvoiceTemplate def =
                    new com.client.mystore.database.TemplateDao(this).getDefaultTemplate();
            android.content.Intent i = new android.content.Intent(this, InvoiceDesignEditorActivity.class);
            if (def != null && def.getEditorVersion() >= 1) {
                i.putExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_ID, def.getId());
                i.putExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_NAME, def.getName());
                i.putExtra(InvoiceDesignEditorActivity.EXTRA_TEMPLATE_JSON, def.getBlocksJson());
            }
            startActivity(i);
        });

        findViewById(R.id.btn_settings_new_design).setOnClickListener(v -> {
            android.content.Intent i = new android.content.Intent(this, InvoiceDesignEditorActivity.class);
            i.putExtra(InvoiceDesignEditorActivity.EXTRA_CREATE_NEW, true);
            startActivity(i);
        });

        findViewById(R.id.btn_settings_restore_default).setOnClickListener(v ->
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle("استعادة التصميم الأصلي")
                        .setMessage("هل تريد استعادة تصميم FACTURE الرسمي كتصميم افتراضي للفواتير؟")
                        .setPositiveButton("استعادة", (d, w) -> {
                            com.client.mystore.database.TemplateDao dao =
                                    new com.client.mystore.database.TemplateDao(this);
                            com.client.mystore.models.editor.InvoiceDocument doc =
                                    com.client.mystore.utils.editor.FactureDefaultTemplateFactory
                                            .createApprovedFacture(com.client.mystore.models.PaperConfig.load(this));
                            com.client.mystore.models.InvoiceTemplate tpl = new com.client.mystore.models.InvoiceTemplate();
                            tpl.setName("القالب الرسمي FACTURE");
                            tpl.setDefault(true);
                            tpl.setPaperSize(doc.getPaperPreset());
                            tpl.setEditorVersion(1);
                            tpl.setBlocksJson(doc.toJsonString());
                            dao.saveTemplate(tpl);
                            refreshCurrentDesignLabel();
                            Toast.makeText(this, "تمت استعادة التصميم الأصلي", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("إلغاء", null)
                        .show());
    }

    private void refreshCurrentDesignLabel() {
        android.widget.TextView tv = findViewById(R.id.tv_current_invoice_design);
        if (tv == null) return;
        com.client.mystore.models.InvoiceTemplate def =
                new com.client.mystore.database.TemplateDao(this).getDefaultTemplate();
        String name = (def != null && !def.getName().isEmpty()) ? def.getName() : "القالب الرسمي FACTURE";
        tv.setText("تصميم الفاتورة الحالي: " + name);
    }

    private void populateFields() {
        logoPath = profile.getLogoPath();
        if (!logoPath.isEmpty() && new File(logoPath).exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(logoPath);
            if (bmp != null) ivLogo.setImageBitmap(bmp);
        }
        etStoreName.setText(profile.getStoreName());
        etOwner.setText(profile.getOwnerName());
        etTagline.setText(profile.getTagline());
        etAddress.setText(profile.getAddress());
        etPhone.setText(profile.getPhone());
        etEmail.setText(profile.getEmail());
        etIce.setText(profile.getIce());
        etRc.setText(profile.getRc());
        etIf.setText(profile.getIfNumber());
        etTp.setText(profile.getTpNumber());
        switchVat.setChecked(profile.isVatRegistered());
        etDefaultTva.setText(String.format(Locale.US, "%.0f", profile.getDefaultTvaRate()));
        etBankName.setText(profile.getBankName());
        etRib.setText(profile.getRibNumber());
        etPrefix.setText(profile.getInvoicePrefix());
        etNextSerial.setText(String.valueOf(profile.getNextInvoiceSerial()));
    }

    private void saveLogoFromUri(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return;
            File dir = LocalBackupManager.getStoreAssetsDirectory(this);
            File dest = new File(dir, "store_logo.png");
            try (FileOutputStream fos = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) > 0) {
                    fos.write(buf, 0, len);
                }
            }
            logoPath = dest.getAbsolutePath();
            Bitmap bmp = BitmapFactory.decodeFile(logoPath);
            if (bmp != null) ivLogo.setImageBitmap(bmp);
        } catch (Exception e) {
            Toast.makeText(this, "تعذر حفظ الشعار", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveSettings() {
        String storeName = etStoreName.getText().toString().trim();
        if (storeName.isEmpty()) {
            etStoreName.setError(getString(R.string.store_name_hint));
            return;
        }
        profile.setStoreName(storeName);
        profile.setOwnerName(etOwner.getText().toString().trim());
        profile.setTagline(etTagline.getText().toString().trim());
        profile.setAddress(etAddress.getText().toString().trim());
        profile.setPhone(etPhone.getText().toString().trim());
        profile.setEmail(etEmail.getText().toString().trim());
        profile.setLogoPath(logoPath);
        profile.setIce(etIce.getText().toString().trim());
        profile.setRc(etRc.getText().toString().trim());
        profile.setIfNumber(etIf.getText().toString().trim());
        profile.setTpNumber(etTp.getText().toString().trim());
        profile.setVatRegistered(switchVat.isChecked());

        try {
            double tva = Double.parseDouble(etDefaultTva.getText().toString().trim());
            profile.setDefaultTvaRate(Math.max(0.0, tva));
        } catch (NumberFormatException ignored) {}

        profile.setBankName(etBankName.getText().toString().trim());
        profile.setRibNumber(etRib.getText().toString().trim());
        profile.setInvoicePrefix(etPrefix.getText().toString().trim());
        try {
            int serial = Integer.parseInt(etNextSerial.getText().toString().trim());
            profile.setNextInvoiceSerial(Math.max(1, serial));
        } catch (NumberFormatException ignored) {}

        Toast.makeText(this, R.string.store_settings_saved, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }
}
