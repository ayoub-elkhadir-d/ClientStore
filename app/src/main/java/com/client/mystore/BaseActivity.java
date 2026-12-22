package com.client.mystore;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.client.mystore.auth.AppAuthManager;
import com.client.mystore.update.AppLaunchCoordinator;
import com.client.mystore.update.UpdateManager;
import com.client.mystore.utils.ButtonPressAnimator;
import com.client.mystore.utils.FormInputDecorator;
import com.client.mystore.utils.LocaleManager;
import com.client.mystore.utils.ThemeManager;

/**
 * Base Activity providing centralized dynamic theme management, RTL/LTR locale enforcement,
 * and mandatory session-level Google/GitHub authorization and remote update gate enforcement
 * across all protected screens.
 */
public abstract class BaseActivity extends AppCompatActivity {

    private final ButtonPressAnimator buttonPressAnimator = new ButtonPressAnimator();
    private String appliedLanguageCode;
    private String appliedThemeId;
    private String appliedAppearanceMode;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleManager.wrapContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        appliedThemeId = ThemeManager.getActiveThemeId(this);
        appliedAppearanceMode = ThemeManager.getAppearanceMode(this);
        appliedLanguageCode = LocaleManager.getLanguageCode(this);
        super.onCreate(savedInstanceState);

        if (getWindow() != null) {
            getWindow().getDecorView().setLayoutDirection(LocaleManager.getLayoutDirection(this));
        }

        enforceApplicationGates();
    }

    @Override
    protected void onResume() {
        super.onResume();
        String currentLang = LocaleManager.getLanguageCode(this);
        String currentTheme = ThemeManager.getActiveThemeId(this);
        String currentAppearance = ThemeManager.getAppearanceMode(this);
        if (((appliedLanguageCode != null && !appliedLanguageCode.equals(currentLang))
                || (appliedThemeId != null && !appliedThemeId.equals(currentTheme))
                || (appliedAppearanceMode != null && !appliedAppearanceMode.equals(currentAppearance)))
                && !isFinishing()) {
            recreate();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        enforceApplicationGates();
    }

    /**
     * Ensures no protected application screen can be opened or restored without passing both
     * Google/GitHub account authorization and the mandatory remote update gate in the current process.
     */
    private void enforceApplicationGates() {
        if (this instanceof AuthGateActivity || this instanceof MandatoryUpdateActivity || isFinishing()) {
            return;
        }

        if (!AppAuthManager.getInstance(this).isSessionAuthorized()) {
            redirectThroughGate(AuthGateActivity.class, true);
            return;
        }

        if (UpdateManager.getInstance(this).isMandatoryUpdatePending()) {
            redirectThroughGate(MandatoryUpdateActivity.class, false);
            return;
        }

        if (!AppLaunchCoordinator.getInstance(this).isLaunchGatePassed()) {
            redirectThroughGate(AuthGateActivity.class, true);
        }
    }

    private void redirectThroughGate(Class<?> gateActivityClass, boolean forwardExtras) {
        if (getWindow() != null) {
            getWindow().getDecorView().setVisibility(View.INVISIBLE);
        }
        Intent gateIntent = new Intent(this, gateActivityClass);
        if (forwardExtras) {
            Intent incoming = getIntent();
            if (incoming != null && incoming.getExtras() != null) {
                gateIntent.putExtras(incoming.getExtras());
            }
        }
        gateIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(gateIntent);
        finish();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (getWindow() != null) {
            buttonPressAnimator.handleTouchEvent(getWindow().getDecorView(), ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        if (getWindow() != null) {
            buttonPressAnimator.handleGenericMotionEvent(getWindow().getDecorView(), ev);
        }
        return super.dispatchGenericMotionEvent(ev);
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        if (getWindow() != null) {
            FormInputDecorator.applyToRoot(getWindow().getDecorView());
        }
    }

    @Override
    protected void onPause() {
        buttonPressAnimator.clearAll();
        super.onPause();
    }
}
