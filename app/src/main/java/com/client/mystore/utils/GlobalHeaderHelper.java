package com.client.mystore.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.client.mystore.R;

import java.io.File;

/**
 * Shared helper for binding the store owner's profile logo into the global header.
 * Preserves aspect ratio inside rounded/circular containers and falls back gracefully
 * to a clean neutral store placeholder if no logo is configured or the file is invalid.
 */
public final class GlobalHeaderHelper {

    private GlobalHeaderHelper() {
    }

    public static void applyStoreLogo(Context context, ImageView target) {
        if (context == null || target == null) return;
        StoreProfileManager profile = StoreProfileManager.getInstance(context);
        String logoPath = profile.getLogoPath();

        if (logoPath != null && !logoPath.trim().isEmpty()) {
            File f = new File(logoPath);
            if (f.exists() && f.isFile()) {
                target.setImageTintList(null);
                target.setPadding(0, 0, 0, 0);
                target.setScaleType(ImageView.ScaleType.CENTER_CROP);
                Glide.with(target)
                        .load(f)
                        .override(160, 160)
                        .centerCrop()
                        .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                        .error(R.drawable.ic_store)
                        .into(target);
                return;
            }
        }

        Glide.with(target).clear(target);

        // Clean neutral fallback when no profile logo exists or file cannot be decoded
        int pad = Math.round(7 * context.getResources().getDisplayMetrics().density);
        target.setPadding(pad, pad, pad, pad);
        target.setScaleType(ImageView.ScaleType.FIT_CENTER);
        target.setImageResource(R.drawable.ic_store);
        target.setImageTintList(android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.header_icon)));
    }
}
