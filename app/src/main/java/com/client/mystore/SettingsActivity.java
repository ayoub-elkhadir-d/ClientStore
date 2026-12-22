package com.client.mystore;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.documentfile.provider.DocumentFile;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.client.mystore.auth.AppAuthManager;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.utils.AuthHelper;
import com.client.mystore.utils.BackupManager;
import com.client.mystore.utils.LocaleManager;
import com.client.mystore.utils.SecurityManager;
import com.client.mystore.utils.SettingsManager;
import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Activity for configuring user preferences: security & privacy,
 * 10 custom themes and light/dark modes, product card display,
 * currency symbol, and automatic backup settings.
 */
public class SettingsActivity extends BaseActivity {

    private SettingsManager settingsManager;
    private SecurityManager securityManager;

    // App Account & Sign Out
    private TextView tvSignedInAccount;
    private MaterialButton btnSignOut;

    // Security & Privacy
    private MaterialButton btnChangePassword;
    private SwitchMaterial switchRequirePasswordStartup;
    private SwitchMaterial switchProtectSensitive;
    private SwitchMaterial switchMaskPurchasePrice;
    private SwitchMaterial switchBiometricAuth;
    private TextView tvBiometricDesc;

    // Language
    private TextView tvCurrentLanguageBadge;
    private MaterialCardView cardLangAr, cardLangFr, cardLangEn;
    private View ivLangCheckAr, ivLangCheckFr, ivLangCheckEn;

    // Appearance & Themes
    private RadioGroup rgTheme;
    private RadioButton rbLight, rbDark, rbSystem;
    private SwitchMaterial switchCompactCard;

    // Card Display Checkboxes & Live Preview
    private CheckBox cbShowImage, cbShowName, cbShowSellingPrice, cbShowPurchasePrice;
    private CheckBox cbShowCategory, cbShowStockQty, cbShowStockStatus, cbShowFavorite;
    private CheckBox cbShowMostSold, cbShowBarcode, cbShowQrCode, cbShowColor, cbShowSize, cbShowDescription;
    private android.widget.FrameLayout flCardPreviewContainer;
    private boolean previewGridMode = true;

    // Currency
    private EditText etCurrencySymbol;

    // Backup Settings
    private SwitchMaterial switchAutoLocalBackup;
    private SwitchMaterial switchGoogleDriveBackup;
    private SwitchMaterial switchBackupWifiOnly;
    private SwitchMaterial switchShowBackupWarning;
    private EditText etThreshold;
    private SwitchMaterial switchBackupOnEdit;
    private SwitchMaterial switchBackupOnDelete;
    private EditText etMaxRetention;

    // Persistent SAF Backup Folder (Feature 5 & 8)
    private TextView tvBackupFolderPath;
    private MaterialButton btnChooseBackupFolder;
    private TextView tvBackupStatusSummary;
    private MaterialButton btnManualBackup;

    // General
    private SwitchMaterial switchConfirmDelete;

    private final ActivityResultLauncher<Uri> safFolderLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
                if (uri != null) {
                    try {
                        getContentResolver().takePersistableUriPermission(uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    } catch (Exception ignored) {
                    }
                    settingsManager.setSafBackupTreeUri(uri.toString());
                    DocumentFile doc = DocumentFile.fromTreeUri(this, uri);
                    String name = doc != null && doc.getName() != null ? doc.getName() : uri.getLastPathSegment();
                    settingsManager.setSafBackupDisplayName(name);
                    updateBackupFolderDisplay();
                    Toast.makeText(this, R.string.backup_folder_selected, Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        settingsManager = SettingsManager.getInstance(this);
        securityManager = SecurityManager.getInstance(this);

        initViews();
        loadSettings();
        setupListeners();
    }

    private void initViews() {
        ImageButton btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());

        // App Account & Sign Out
        tvSignedInAccount = findViewById(R.id.tv_signed_in_account);
        btnSignOut = findViewById(R.id.btn_sign_out);

        // Security
        btnChangePassword = findViewById(R.id.btn_change_password);
        switchRequirePasswordStartup = findViewById(R.id.switch_require_password_startup);
        switchProtectSensitive = findViewById(R.id.switch_protect_sensitive);
        switchMaskPurchasePrice = findViewById(R.id.switch_mask_purchase_price);
        switchBiometricAuth = findViewById(R.id.switch_biometric_auth);
        tvBiometricDesc = findViewById(R.id.tv_biometric_desc);

        // Language
        tvCurrentLanguageBadge = findViewById(R.id.tv_current_language_badge);
        cardLangAr = findViewById(R.id.card_lang_ar);
        cardLangFr = findViewById(R.id.card_lang_fr);
        cardLangEn = findViewById(R.id.card_lang_en);
        ivLangCheckAr = findViewById(R.id.iv_lang_check_ar);
        ivLangCheckFr = findViewById(R.id.iv_lang_check_fr);
        ivLangCheckEn = findViewById(R.id.iv_lang_check_en);

        // Themes & Appearance
        androidx.recyclerview.widget.RecyclerView rvAppThemes = findViewById(R.id.rv_app_themes);
        if (rvAppThemes != null) {
            rvAppThemes.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 2));
            com.client.mystore.adapters.ThemeAdapter themeAdapter = new com.client.mystore.adapters.ThemeAdapter(
                    this,
                    com.client.mystore.utils.ThemeManager.getActiveThemeId(this),
                    theme -> {
                        if (theme.key.equals(com.client.mystore.utils.ThemeManager.getActiveThemeId(this))) {
                            return;
                        }
                        com.client.mystore.utils.ThemeManager.setTheme(this, theme.key);
                        setResult(RESULT_OK);
                        Toast.makeText(this,
                                getString(R.string.theme_applied_toast, getString(theme.nameResId)),
                                Toast.LENGTH_SHORT).show();
                        recreate();
                    });
            rvAppThemes.setAdapter(themeAdapter);
        }
        rgTheme = findViewById(R.id.rg_theme);
        rbLight = findViewById(R.id.rb_theme_light);
        rbDark = findViewById(R.id.rb_theme_dark);
        rbSystem = findViewById(R.id.rb_theme_system);
        switchCompactCard = findViewById(R.id.switch_compact_card);

        // Product Card Display
        flCardPreviewContainer = findViewById(R.id.fl_card_preview_container);
        cbShowImage = findViewById(R.id.cb_show_image);
        cbShowName = findViewById(R.id.cb_show_name);
        cbShowSellingPrice = findViewById(R.id.cb_show_selling_price);
        cbShowPurchasePrice = findViewById(R.id.cb_show_purchase_price);
        cbShowCategory = findViewById(R.id.cb_show_category);
        cbShowStockQty = findViewById(R.id.cb_show_stock_qty);
        cbShowStockStatus = findViewById(R.id.cb_show_stock_status);
        cbShowFavorite = findViewById(R.id.cb_show_favorite);
        cbShowMostSold = findViewById(R.id.cb_show_most_sold);
        cbShowBarcode = findViewById(R.id.cb_show_barcode);
        cbShowQrCode = findViewById(R.id.cb_show_qr_code);
        cbShowColor = findViewById(R.id.cb_show_color);
        cbShowSize = findViewById(R.id.cb_show_size);
        cbShowDescription = findViewById(R.id.cb_show_description);

        // Currency
        etCurrencySymbol = findViewById(R.id.et_currency_symbol);

        // Backups
        switchAutoLocalBackup = findViewById(R.id.switch_auto_local_backup);
        switchGoogleDriveBackup = findViewById(R.id.switch_google_drive_backup);
        switchBackupWifiOnly = findViewById(R.id.switch_backup_wifi_only);
        switchShowBackupWarning = findViewById(R.id.switch_show_backup_warning);
        etThreshold = findViewById(R.id.et_new_products_threshold);
        switchBackupOnEdit = findViewById(R.id.switch_backup_on_edit);
        switchBackupOnDelete = findViewById(R.id.switch_backup_on_delete);
        etMaxRetention = findViewById(R.id.et_max_retention);

        tvBackupFolderPath = findViewById(R.id.tv_backup_folder_path);
        btnChooseBackupFolder = findViewById(R.id.btn_choose_backup_folder);
        tvBackupStatusSummary = findViewById(R.id.tv_backup_status_summary);
        btnManualBackup = findViewById(R.id.btn_manual_backup);

        // General
        switchConfirmDelete = findViewById(R.id.switch_confirm_delete);
    }

    private void loadSettings() {
        // App Account
        if (tvSignedInAccount != null) {
            String email = AppAuthManager.getInstance(this).getSignedInEmail();
            if (email != null && !email.isEmpty()) {
                tvSignedInAccount.setText(getString(R.string.settings_signed_in_as, email));
                tvSignedInAccount.setVisibility(View.VISIBLE);
            } else {
                tvSignedInAccount.setVisibility(View.GONE);
            }
        }

        // Language
        updateLanguageSelectionUi();
        if (cardLangAr != null) cardLangAr.setOnClickListener(v -> onLanguageSelected(LocaleManager.LANG_AR));
        if (cardLangFr != null) cardLangFr.setOnClickListener(v -> onLanguageSelected(LocaleManager.LANG_FR));
        if (cardLangEn != null) cardLangEn.setOnClickListener(v -> onLanguageSelected(LocaleManager.LANG_EN));

        // Security
        updatePasswordSecurityUi();
        switchProtectSensitive.setChecked(securityManager.isProtectSensitiveOperations());
        switchMaskPurchasePrice.setChecked(securityManager.isMaskPurchasePrice());

        // Biometrics
        if (!SecurityManager.isBiometricSupported(this)) {
            switchBiometricAuth.setEnabled(false);
            switchBiometricAuth.setChecked(false);
            if (tvBiometricDesc != null) {
                tvBiometricDesc.setText(R.string.biometric_not_available);
            }
        } else {
            switchBiometricAuth.setEnabled(true);
            switchBiometricAuth.setChecked(securityManager.isBiometricAuthEnabled(this));
        }

        // Appearance mode (Light / Dark / System Default)
        String appearanceMode = com.client.mystore.utils.ThemeManager.getAppearanceMode(this);
        if (com.client.mystore.utils.ThemeManager.APPEARANCE_DARK.equals(appearanceMode)) {
            rbDark.setChecked(true);
        } else if (com.client.mystore.utils.ThemeManager.APPEARANCE_SYSTEM.equals(appearanceMode) && rbSystem != null) {
            rbSystem.setChecked(true);
        } else {
            rbLight.setChecked(true);
        }

        switchCompactCard.setChecked(settingsManager.isCardCompact());

        // Card Display
        syncCardCheckboxesFromSettings();
        refreshCardPreview();

        // Currency
        etCurrencySymbol.setText(settingsManager.getCurrencySymbol());

        // Backups
        switchAutoLocalBackup.setChecked(settingsManager.isAutoLocalBackupEnabled());
        switchGoogleDriveBackup.setChecked(settingsManager.isGoogleDriveBackupEnabled());
        switchBackupWifiOnly.setChecked(settingsManager.isBackupWifiOnly());
        switchShowBackupWarning.setChecked(settingsManager.isShowBackupWarningBanner());
        etThreshold.setText(String.valueOf(settingsManager.getNewProductsThreshold()));
        switchBackupOnEdit.setChecked(settingsManager.isBackupOnEdit());
        switchBackupOnDelete.setChecked(settingsManager.isBackupOnDelete());
        etMaxRetention.setText(String.valueOf(settingsManager.getMaxRetainedBackups()));

        updateBackupFolderDisplay();
        updateBackupStatusSummary();

        // General
        switchConfirmDelete.setChecked(settingsManager.isConfirmOnDelete());
    }

    private void updateBackupFolderDisplay() {
        String displayName = settingsManager.getSafBackupDisplayName();
        if (displayName != null && !displayName.isEmpty()) {
            tvBackupFolderPath.setText(getString(R.string.local_backup_location, displayName));
            btnChooseBackupFolder.setText(R.string.btn_change_backup_folder);
        } else {
            tvBackupFolderPath.setText(R.string.local_backup_location_default);
            btnChooseBackupFolder.setText(R.string.choose_backup_folder);
        }
    }

    private void updateBackupStatusSummary() {
        if (tvBackupStatusSummary == null) return;
        StringBuilder sb = new StringBuilder();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault());

        long localTime = settingsManager.getLastLocalBackupTime();
        if (localTime > 0) {
            sb.append("آخر نسخة محلية: ").append(sdf.format(new Date(localTime)))
              .append(" (").append(settingsManager.getLastLocalBackupSize() / 1024).append(" KB)\n");
        } else {
            sb.append("آخر نسخة محلية: لا توجد\n");
        }

        long cloudTime = settingsManager.getLastCloudBackupTime();
        if (cloudTime > 0) {
            sb.append("آخر نسخة سحابية: ").append(sdf.format(new Date(cloudTime)))
              .append(" (").append(settingsManager.getLastCloudBackupSize() / 1024).append(" KB)\n");
        } else {
            sb.append("آخر نسخة سحابية: لا توجد\n");
        }

        int unsynced = DatabaseHelper.getInstance(this).getUnsyncedChangesCount();
        sb.append(getString(R.string.pending_changes_count, unsynced));

        tvBackupStatusSummary.setText(sb.toString());
    }

    private void handleManualBackup() {
        if (btnManualBackup == null) return;
        btnManualBackup.setEnabled(false);
        btnManualBackup.setText(R.string.backup_in_progress);

        BackupManager.performManualBackup(this, new BackupManager.ManualBackupCallback() {
            @Override
            public void onStarted() {
            }

            @Override
            public void onLocalSuccess(File backupFile) {
            }

            @Override
            public void onCloudUploading() {
            }

            @Override
            public void onCloudSuccess(File backupFile, String driveFileId) {
                runOnUiThread(() -> {
                    btnManualBackup.setEnabled(true);
                    btnManualBackup.setText(R.string.backup_now);
                    updateBackupStatusSummary();
                    Toast.makeText(SettingsActivity.this, R.string.backup_synced_success, Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onCloudFailed(File backupFile, String errorMessage) {
                runOnUiThread(() -> {
                    btnManualBackup.setEnabled(true);
                    btnManualBackup.setText(R.string.backup_now);
                    updateBackupStatusSummary();
                    Toast.makeText(SettingsActivity.this, errorMessage != null ? errorMessage : "فشل النسخ السحابي", Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    btnManualBackup.setEnabled(true);
                    btnManualBackup.setText(R.string.backup_now);
                    updateBackupStatusSummary();
                    Toast.makeText(SettingsActivity.this, message, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void setupListeners() {
        // Account Sign Out
        if (btnSignOut != null) {
            btnSignOut.setOnClickListener(v -> showSignOutConfirmationDialog());
        }

        // Security listeners
        btnChangePassword.setOnClickListener(v -> showChangePasswordDialog());

        if (switchRequirePasswordStartup != null) {
            switchRequirePasswordStartup.setOnClickListener(v -> {
                boolean targetState = switchRequirePasswordStartup.isChecked();
                // Temporarily revert switch until user creates/authenticates password
                switchRequirePasswordStartup.setChecked(!targetState);

                if (!securityManager.isPasswordSet()) {
                    if (targetState) {
                        Toast.makeText(SettingsActivity.this, R.string.create_password_first_hint, Toast.LENGTH_SHORT).show();
                        showChangePasswordDialog();
                    }
                    return;
                }

                AuthHelper.authenticate(this, "يرجى تأكيد الهوية لتغيير إعداد قفل التطبيق", new AuthHelper.AuthCallback() {
                    @Override
                    public void onSuccess() {
                        securityManager.setRequirePasswordOnStartup(targetState);
                        switchRequirePasswordStartup.setChecked(targetState);
                        Toast.makeText(SettingsActivity.this, "تم تحديث إعداد قفل التطبيق بنجاح", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onCancelled() {
                        switchRequirePasswordStartup.setChecked(!targetState);
                    }

                    @Override
                    public void onFailed() {
                        switchRequirePasswordStartup.setChecked(!targetState);
                    }
                });
            });
        }

        switchProtectSensitive.setOnCheckedChangeListener((buttonView, isChecked) ->
                securityManager.setProtectSensitiveOperations(isChecked));

        switchMaskPurchasePrice.setOnCheckedChangeListener((buttonView, isChecked) ->
                securityManager.setMaskPurchasePrice(isChecked));

        switchBiometricAuth.setOnCheckedChangeListener((buttonView, isChecked) ->
                securityManager.setAuthMethod(isChecked ? SecurityManager.AUTH_METHOD_BIOMETRIC : SecurityManager.AUTH_METHOD_PASSWORD));

        // Appearance Mode change (Light / Dark / System Default)
        rgTheme.setOnCheckedChangeListener((group, checkedId) -> {
            String newMode = com.client.mystore.utils.ThemeManager.APPEARANCE_LIGHT;
            if (checkedId == R.id.rb_theme_dark) {
                newMode = com.client.mystore.utils.ThemeManager.APPEARANCE_DARK;
            } else if (checkedId == R.id.rb_theme_system) {
                newMode = com.client.mystore.utils.ThemeManager.APPEARANCE_SYSTEM;
            }
            if (!newMode.equals(com.client.mystore.utils.ThemeManager.getAppearanceMode(this))) {
                com.client.mystore.utils.ThemeManager.setAppearanceMode(this, newMode);
                setResult(RESULT_OK);
                recreate();
            }
        });

        switchCompactCard.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsManager.setCardCompact(isChecked));

        // Card Display Checkboxes & Live Preview Actions
        bindCardCheckbox(cbShowImage, v -> settingsManager.setShowCardImage(v));
        bindCardCheckbox(cbShowName, v -> settingsManager.setShowCardName(v));
        bindCardCheckbox(cbShowSellingPrice, v -> settingsManager.setShowCardSellingPrice(v));
        bindCardCheckbox(cbShowPurchasePrice, v -> settingsManager.setShowCardPurchasePrice(v));
        bindCardCheckbox(cbShowCategory, v -> settingsManager.setShowCardCategory(v));
        bindCardCheckbox(cbShowStockQty, v -> settingsManager.setShowCardStockQty(v));
        bindCardCheckbox(cbShowStockStatus, v -> settingsManager.setShowCardStockStatus(v));
        bindCardCheckbox(cbShowFavorite, v -> settingsManager.setShowCardFavorite(v));
        bindCardCheckbox(cbShowMostSold, v -> settingsManager.setShowCardMostSold(v));
        bindCardCheckbox(cbShowBarcode, v -> settingsManager.setShowCardBarcode(v));
        bindCardCheckbox(cbShowQrCode, v -> settingsManager.setShowCardQrCode(v));
        bindCardCheckbox(cbShowColor, v -> settingsManager.setShowCardColor(v));
        bindCardCheckbox(cbShowSize, v -> settingsManager.setShowCardSize(v));
        bindCardCheckbox(cbShowDescription, v -> settingsManager.setShowCardDescription(v));

        View btnPrevGrid = findViewById(R.id.btn_preview_grid);
        View btnPrevList = findViewById(R.id.btn_preview_list);
        if (btnPrevGrid != null) btnPrevGrid.setOnClickListener(v -> { previewGridMode = true; refreshCardPreview(); });
        if (btnPrevList != null) btnPrevList.setOnClickListener(v -> { previewGridMode = false; refreshCardPreview(); });

        View btnSelAll = findViewById(R.id.btn_card_select_all);
        View btnClrAll = findViewById(R.id.btn_card_clear_all);
        View btnDef = findViewById(R.id.btn_card_restore_default);
        if (btnSelAll != null) btnSelAll.setOnClickListener(v -> {
            settingsManager.applyAllCardFields(true);
            syncCardCheckboxesFromSettings();
            refreshCardPreview();
        });
        if (btnClrAll != null) btnClrAll.setOnClickListener(v -> {
            settingsManager.applyAllCardFields(false);
            syncCardCheckboxesFromSettings();
            refreshCardPreview();
        });
        if (btnDef != null) btnDef.setOnClickListener(v -> {
            settingsManager.restoreDefaultCardFields();
            syncCardCheckboxesFromSettings();
            refreshCardPreview();
        });

        // Currency text watcher
        etCurrencySymbol.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (s != null && s.length() > 0) {
                    settingsManager.setCurrencySymbol(s.toString().trim());
                }
            }
        });

        // Backup toggles
        switchAutoLocalBackup.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsManager.setAutoLocalBackupEnabled(isChecked));

        switchGoogleDriveBackup.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsManager.setGoogleDriveBackupEnabled(isChecked));

        switchBackupWifiOnly.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsManager.setBackupWifiOnly(isChecked));

        switchShowBackupWarning.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsManager.setShowBackupWarningBanner(isChecked));

        btnChooseBackupFolder.setOnClickListener(v -> safFolderLauncher.launch(null));

        btnManualBackup.setOnClickListener(v -> handleManualBackup());

        etThreshold.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                try {
                    int val = Integer.parseInt(s.toString().trim());
                    settingsManager.setNewProductsThreshold(val);
                } catch (Exception ignored) {
                }
            }
        });

        switchBackupOnEdit.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsManager.setBackupOnEdit(isChecked));

        switchBackupOnDelete.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsManager.setBackupOnDelete(isChecked));

        etMaxRetention.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                try {
                    int val = Integer.parseInt(s.toString().trim());
                    settingsManager.setMaxRetainedBackups(val);
                } catch (Exception ignored) {
                }
            }
        });

        // General
        switchConfirmDelete.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsManager.setConfirmOnDelete(isChecked));
    }

    private void showChangePasswordDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_change_password, null);
        TextInputLayout tilCurrent = dialogView.findViewById(R.id.til_current_password);
        TextInputEditText etCurrent = dialogView.findViewById(R.id.et_current_password);
        TextInputLayout tilNew = dialogView.findViewById(R.id.til_new_password);
        TextInputEditText etNew = dialogView.findViewById(R.id.et_new_password);
        TextInputLayout tilConfirmNew = dialogView.findViewById(R.id.til_confirm_new_password);
        TextInputEditText etConfirmNew = dialogView.findViewById(R.id.et_confirm_new_password);

        boolean hasExistingPassword = securityManager.isPasswordSet();
        if (!hasExistingPassword) {
            tilCurrent.setVisibility(View.GONE);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(hasExistingPassword ? R.string.change_password_title : R.string.create_password_title)
                .setView(dialogView)
                .setPositiveButton(R.string.btn_save_password, null)
                .setNegativeButton(R.string.cancel, null)
                .create();

        dialog.show();

        Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        btnSave.setOnClickListener(v -> {
            tilCurrent.setError(null);
            tilNew.setError(null);
            tilConfirmNew.setError(null);

            if (hasExistingPassword) {
                String current = etCurrent.getText() != null ? etCurrent.getText().toString().trim() : "";
                if (current.isEmpty()) {
                    tilCurrent.setError(getString(R.string.password_empty_error));
                    return;
                }
                if (!securityManager.verifyPassword(current)) {
                    tilCurrent.setError(getString(R.string.password_incorrect_error));
                    return;
                }
            }

            String newPass = etNew.getText() != null ? etNew.getText().toString().trim() : "";
            if (newPass.isEmpty()) {
                tilNew.setError(getString(R.string.password_empty_error));
                return;
            }
            if (newPass.length() < 4) {
                tilNew.setError(getString(R.string.password_too_short_error));
                return;
            }

            String confirmNew = etConfirmNew.getText() != null ? etConfirmNew.getText().toString().trim() : "";
            if (!newPass.equals(confirmNew)) {
                tilConfirmNew.setError(getString(R.string.password_mismatch_error));
                return;
            }

            boolean updated = securityManager.setPassword(newPass);
            if (updated) {
                SecurityManager.setAppUnlocked(true);
                updatePasswordSecurityUi();
                dialog.dismiss();
                Toast.makeText(
                        SettingsActivity.this,
                        hasExistingPassword ? R.string.password_changed_success : R.string.password_created_success,
                        Toast.LENGTH_SHORT
                ).show();
            } else {
                Toast.makeText(SettingsActivity.this, "فشل حفظ كلمة المرور، يرجى المحاولة ثانية", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updatePasswordSecurityUi() {
        boolean hasPassword = securityManager.isPasswordSet();
        if (btnChangePassword != null) {
            btnChangePassword.setText(hasPassword ? R.string.pref_change_password_btn : R.string.create_password_title);
        }
        if (switchRequirePasswordStartup != null) {
            switchRequirePasswordStartup.setChecked(hasPassword && securityManager.isRequirePasswordOnStartup());
        }
    }

    private void showSignOutConfirmationDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_sign_out_confirm_title)
                .setMessage(R.string.settings_sign_out_confirm_message)
                .setPositiveButton(R.string.settings_sign_out_button, (dialog, which) -> {
                    if (btnSignOut != null) {
                        btnSignOut.setEnabled(false);
                    }
                    AppAuthManager.getInstance(this).signOut(this, () -> {
                        Toast.makeText(SettingsActivity.this, R.string.settings_signed_out_toast, Toast.LENGTH_SHORT).show();
                        Intent loginIntent = new Intent(SettingsActivity.this, AuthGateActivity.class);
                        loginIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(loginIntent);
                        finish();
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void updateLanguageSelectionUi() {
        String current = LocaleManager.getLanguageCode(this);
        if (tvCurrentLanguageBadge != null) {
            tvCurrentLanguageBadge.setText(LocaleManager.getNativeLanguageLabel(current));
        }
        applyLangCardState(cardLangAr, ivLangCheckAr, LocaleManager.LANG_AR.equals(current));
        applyLangCardState(cardLangFr, ivLangCheckFr, LocaleManager.LANG_FR.equals(current));
        applyLangCardState(cardLangEn, ivLangCheckEn, LocaleManager.LANG_EN.equals(current));
    }

    private void applyLangCardState(MaterialCardView card, View checkIcon, boolean selected) {
        if (card != null) {
            com.client.mystore.utils.ThemeManager.ThemePalette pal =
                    com.client.mystore.utils.ThemeManager.getPalette(this);
            card.setStrokeColor(selected ? pal.primaryDark : pal.border);
            card.setStrokeWidth(Math.round((selected ? 2f : 1f) * getResources().getDisplayMetrics().density));
            card.setCardBackgroundColor(selected ? pal.primarySoft : pal.inputBackground);
        }
        if (checkIcon != null) {
            checkIcon.setVisibility(selected ? View.VISIBLE : View.GONE);
        }
    }

    private void onLanguageSelected(String langCode) {
        String current = LocaleManager.getLanguageCode(this);
        if (current.equals(LocaleManager.normalizeLanguageCode(langCode))) {
            return;
        }
        LocaleManager.setLanguage(this, langCode);
        setResult(RESULT_OK);
        Toast.makeText(this, R.string.language_changed_toast, Toast.LENGTH_SHORT).show();
        recreate();
    }

    private void bindCardCheckbox(CheckBox cb, java.util.function.Consumer<Boolean> setter) {
        if (cb == null) return;
        cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
            setter.accept(isChecked);
            refreshCardPreview();
        });
    }

    private void syncCardCheckboxesFromSettings() {
        if (cbShowImage != null) cbShowImage.setChecked(settingsManager.showCardImage());
        if (cbShowName != null) cbShowName.setChecked(settingsManager.showCardName());
        if (cbShowSellingPrice != null) cbShowSellingPrice.setChecked(settingsManager.showCardSellingPrice());
        if (cbShowPurchasePrice != null) cbShowPurchasePrice.setChecked(settingsManager.showCardPurchasePrice());
        if (cbShowCategory != null) cbShowCategory.setChecked(settingsManager.showCardCategory());
        if (cbShowStockQty != null) cbShowStockQty.setChecked(settingsManager.showCardStockQty());
        if (cbShowStockStatus != null) cbShowStockStatus.setChecked(settingsManager.showCardStockStatus());
        if (cbShowFavorite != null) cbShowFavorite.setChecked(settingsManager.showCardFavorite());
        if (cbShowMostSold != null) cbShowMostSold.setChecked(settingsManager.showCardMostSold());
        if (cbShowBarcode != null) cbShowBarcode.setChecked(settingsManager.showCardBarcode());
        if (cbShowQrCode != null) cbShowQrCode.setChecked(settingsManager.showCardQrCode());
        if (cbShowColor != null) cbShowColor.setChecked(settingsManager.showCardColor());
        if (cbShowSize != null) cbShowSize.setChecked(settingsManager.showCardSize());
        if (cbShowDescription != null) cbShowDescription.setChecked(settingsManager.showCardDescription());
    }

    private void refreshCardPreview() {
        if (flCardPreviewContainer == null) return;
        flCardPreviewContainer.removeAllViews();

        com.client.mystore.models.Product sample = new com.client.mystore.models.Product();
        sample.setId(999L);
        sample.setName("Produit Exemple");
        sample.setCategoryName("Électronique");
        sample.setSellingPrice(120.0);
        sample.setPurchasePrice(80.0);
        sample.setCurrency(settingsManager.getCurrencySymbol());
        sample.setStockQuantity(18);
        sample.setMinStockAlert(5);
        sample.setBarcode("6111234567890");
        sample.setColor("Noir");
        sample.setSize("Standard");
        sample.setDescription("Aperçu dynamique des champs sélectionnés.");
        sample.setFavorite(true);

        com.client.mystore.adapters.ProductAdapter previewAdapter =
                new com.client.mystore.adapters.ProductAdapter(this, null);
        previewAdapter.setGridMode(previewGridMode);
        previewAdapter.setBestSellerProductIds(java.util.Collections.singleton(999L));
        previewAdapter.setProducts(java.util.Collections.singletonList(sample));

        com.client.mystore.adapters.ProductAdapter.ViewHolder vh =
                previewAdapter.onCreateViewHolder(flCardPreviewContainer, 0);
        previewAdapter.onBindViewHolder(vh, 0);
        if (previewGridMode) {
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                    Math.round(180 * getResources().getDisplayMetrics().density),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.CENTER_HORIZONTAL);
            flCardPreviewContainer.addView(vh.itemView, lp);
        } else {
            flCardPreviewContainer.addView(vh.itemView);
        }
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void afterTextChanged(Editable s) {
        }
    }
}
