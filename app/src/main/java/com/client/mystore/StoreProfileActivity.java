package com.client.mystore;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.client.mystore.utils.LocalBackupManager;
import com.client.mystore.utils.StoreProfileManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Dedicated Store Business Profile Screen ("معلومات المتجر"):
 * Manages persistent store logo, name, phone, and location used in all invoice templates.
 */
public class StoreProfileActivity extends BaseActivity {

    private StoreProfileManager profile;
    private ImageView ivLogo;
    private View btnRemoveLogo;
    private EditText etStoreName, etPhone, etAddress, etFax, etEmail;
    private EditText etIce, etRc, etIf, etTp, etCnss, etCapital;
    private EditText etRib, etBank, etAgence;
    private String logoPath = "";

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

        setContentView(R.layout.activity_store_profile);
        profile = StoreProfileManager.getInstance(this);

        ivLogo = findViewById(R.id.iv_profile_logo_preview);
        btnRemoveLogo = findViewById(R.id.btn_profile_remove_logo);
        etStoreName = findViewById(R.id.et_profile_store_name);
        etPhone = findViewById(R.id.et_profile_store_phone);
        etAddress = findViewById(R.id.et_profile_store_address);
        etFax = findViewById(R.id.et_profile_fax);
        etEmail = findViewById(R.id.et_profile_email);
        etIce = findViewById(R.id.et_profile_ice);
        etRc = findViewById(R.id.et_profile_rc);
        etIf = findViewById(R.id.et_profile_if);
        etTp = findViewById(R.id.et_profile_tp);
        etCnss = findViewById(R.id.et_profile_cnss);
        etCapital = findViewById(R.id.et_profile_capital);
        etRib = findViewById(R.id.et_profile_rib);
        etBank = findViewById(R.id.et_profile_bank);
        etAgence = findViewById(R.id.et_profile_agence);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_profile_pick_logo).setOnClickListener(v -> pickLogoLauncher.launch("image/*"));
        btnRemoveLogo.setOnClickListener(v -> removeLogo());
        findViewById(R.id.btn_profile_save).setOnClickListener(v -> saveProfile());

        loadProfile();
    }

    private void loadProfile() {
        logoPath = profile.getLogoPath();
        refreshLogoPreview();
        etStoreName.setText(profile.getStoreName());
        etPhone.setText(profile.getPhone());
        etAddress.setText(profile.getAddress());
        etFax.setText(profile.getFax());
        etEmail.setText(profile.getEmail());
        etIce.setText(profile.getIce());
        etRc.setText(profile.getRc());
        etIf.setText(profile.getIfNumber());
        etTp.setText(profile.getTpNumber());
        etCnss.setText(profile.getCnss());
        etCapital.setText(profile.getCapital());
        etRib.setText(profile.getRibNumber());
        etBank.setText(profile.getBankName());
        etAgence.setText(profile.getBankAgence());
    }

    private void refreshLogoPreview() {
        if (logoPath != null && !logoPath.isEmpty() && new File(logoPath).exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(logoPath);
            if (bmp != null) {
                ivLogo.setImageBitmap(bmp);
                ivLogo.setScaleType(ImageView.ScaleType.CENTER_CROP);
                btnRemoveLogo.setVisibility(View.VISIBLE);
                return;
            }
        }
        ivLogo.setImageResource(R.drawable.ic_store);
        ivLogo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        btnRemoveLogo.setVisibility(View.GONE);
    }

    private void saveLogoFromUri(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return;
            File dir = LocalBackupManager.getStoreAssetsDirectory(this);
            File dest = new File(dir, "store_logo_" + System.currentTimeMillis() + ".png");
            try (FileOutputStream fos = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) > 0) {
                    fos.write(buf, 0, len);
                }
            }
            logoPath = dest.getAbsolutePath();
            refreshLogoPreview();
        } catch (Exception e) {
            Toast.makeText(this, "تعذر حفظ شعار المتجر", Toast.LENGTH_SHORT).show();
        }
    }

    private void removeLogo() {
        logoPath = "";
        refreshLogoPreview();
    }

    private void saveProfile() {
        String storeName = etStoreName.getText().toString().trim();
        if (storeName.isEmpty()) {
            etStoreName.setError("يرجى إدخال اسم المتجر");
            etStoreName.requestFocus();
            return;
        }
        profile.setStoreName(storeName);
        profile.setPhone(etPhone.getText().toString().trim());
        profile.setAddress(etAddress.getText().toString().trim());
        profile.setFax(etFax.getText().toString().trim());
        profile.setEmail(etEmail.getText().toString().trim());
        profile.setIce(etIce.getText().toString().trim());
        profile.setRc(etRc.getText().toString().trim());
        profile.setIfNumber(etIf.getText().toString().trim());
        profile.setTpNumber(etTp.getText().toString().trim());
        profile.setCnss(etCnss.getText().toString().trim());
        profile.setCapital(etCapital.getText().toString().trim());
        profile.setRibNumber(etRib.getText().toString().trim());
        profile.setBankName(etBank.getText().toString().trim());
        profile.setBankAgence(etAgence.getText().toString().trim());
        profile.setLogoPath(logoPath);

        Toast.makeText(this, "تم حفظ معلومات المتجر بنجاح", Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }
}
