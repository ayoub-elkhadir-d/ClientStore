package com.client.mystore;

import android.app.Application;
import android.content.res.Configuration;
import android.content.res.Resources;

import androidx.annotation.NonNull;

import com.client.mystore.update.AppLaunchCoordinator;
import com.client.mystore.utils.SettingsManager;

import java.util.Locale;

/**
 * Application class for MyStore ("متجري").
 * Initializes application-level configurations such as theme mode, Arabic locale,
 * and coordinated Google/GitHub authorization + mandatory remote update monitoring.
 */
public class MyStoreApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        enforceArabicLocale();
        SettingsManager settings = SettingsManager.getInstance(this);
        SettingsManager.applyTheme(settings.getThemeMode());
        AppLaunchCoordinator.getInstance(this).registerLifecycleMonitor(this);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        enforceArabicLocale();
    }

    @SuppressWarnings("deprecation")
    private void enforceArabicLocale() {
        Locale arabic = Locale.forLanguageTag("ar");
        Locale.setDefault(arabic);
        Resources res = getResources();
        Configuration config = new Configuration(res.getConfiguration());
        config.setLocale(arabic);
        config.setLayoutDirection(arabic);
        res.updateConfiguration(config, res.getDisplayMetrics());
    }
}
