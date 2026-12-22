package com.client.mystore.utils;

import android.view.View;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.client.mystore.R;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

/**
 * Reusable helper for configuring the global circular primary FloatingActionButton
 * consistently across Activities and sections.
 */
public final class PrimaryFabHelper {

    private PrimaryFabHelper() {
    }

    public static void configure(@Nullable FloatingActionButton fab,
                                 boolean visible,
                                 @StringRes int contentDescRes,
                                 @Nullable View.OnClickListener clickListener) {
        configure(fab, visible, R.drawable.ic_add, contentDescRes, clickListener);
    }

    public static void configure(@Nullable FloatingActionButton fab,
                                 boolean visible,
                                 @DrawableRes int iconRes,
                                 @StringRes int contentDescRes,
                                 @Nullable View.OnClickListener clickListener) {
        if (fab == null) return;
        if (!visible) {
            fab.hide();
            fab.setOnClickListener(null);
            return;
        }
        if (iconRes != 0) {
            fab.setImageResource(iconRes);
        }
        if (contentDescRes != 0) {
            fab.setContentDescription(fab.getContext().getString(contentDescRes));
        }
        if (clickListener != null) {
            fab.setOnClickListener(clickListener);
        }
        fab.show();
    }
}
