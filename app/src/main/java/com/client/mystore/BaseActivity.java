package com.client.mystore;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.client.mystore.auth.AppAuthManager;
import com.client.mystore.update.AppLaunchCoordinator;
import com.client.mystore.update.UpdateManager;
import com.client.mystore.utils.ThemeManager;

import java.util.Locale;

/**
 * Base Activity providing centralized dynamic theme management, RTL/Arabic locale enforcement,
 * and mandatory session-level Google/GitHub authorization and remote update gate enforcement
 * across all protected screens.
 */
public abstract class BaseActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        Locale arabicLocale = Locale.forLanguageTag("ar");
        Locale.setDefault(arabicLocale);

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.setLocale(arabicLocale);
        config.setLayoutDirection(arabicLocale);

        Context context = newBase.createConfigurationContext(config);
        super.attachBaseContext(context);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);

        // Ensure RTL layout direction on window decor view
        if (getWindow() != null) {
            getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        }

        enforceApplicationGates();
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
}
