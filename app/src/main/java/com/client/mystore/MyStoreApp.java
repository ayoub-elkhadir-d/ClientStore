package com.client.mystore;

import android.app.Application;
import android.content.res.Configuration;
import android.content.res.Resources;

import androidx.annotation.NonNull;

import com.client.mystore.update.AppLaunchCoordinator;
import com.client.mystore.utils.LocaleManager;
import com.client.mystore.utils.SettingsManager;

/**
 * Application class for MyStore ("متجري").
 * Initializes application-level configurations such as theme mode, persisted language/locale,
 * and coordinated Google/GitHub authorization + mandatory remote update monitoring.
 */
public class MyStoreApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        LocaleManager.applyToApplication(this);
        com.client.mystore.utils.ThemeManager.applySavedAppearanceMode(this);
        AppLaunchCoordinator.getInstance(this).registerLifecycleMonitor(this);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        LocaleManager.applyToApplication(this);
    }
}
