package com.client.mystore.poster.export;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;

import androidx.core.content.FileProvider;

import com.client.mystore.models.Product;
import com.client.mystore.utils.StoreProfileManager;

import java.io.File;
import java.util.Locale;

/**
 * Secure FileProvider content:// URI sharing helper for WhatsApp and Android Sharesheet.
 * Never uses file:// URIs and never sends messages automatically.
 */
public final class PosterShareHelper {

    public static final String AUTHORITY_SUFFIX = ".fileprovider";
    public static final String WHATSAPP_PKG = "com.whatsapp";
    public static final String WHATSAPP_BUSINESS_PKG = "com.whatsapp.w4b";

    private PosterShareHelper() {
    }

    public static Uri getShareUri(Context context, File file) {
        return FileProvider.getUriForFile(context, context.getPackageName() + AUTHORITY_SUFFIX, file);
    }

    public static String findInstalledWhatsAppPackage(Context context) {
        PackageManager pm = context.getPackageManager();
        if (isPackageInstalled(pm, WHATSAPP_PKG)) return WHATSAPP_PKG;
        if (isPackageInstalled(pm, WHATSAPP_BUSINESS_PKG)) return WHATSAPP_BUSINESS_PKG;
        return null;
    }

    private static boolean isPackageInstalled(PackageManager pm, String pkg) {
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static Intent buildShareIntent(Context context, File file, String mimeType,
                                          String optionalMessage, String targetPackage) {
        Uri uri = getShareUri(context, file);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(mimeType != null ? mimeType : "image/*");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        if (optionalMessage != null && !optionalMessage.trim().isEmpty()) {
            intent.putExtra(Intent.EXTRA_TEXT, optionalMessage.trim());
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (targetPackage != null && !targetPackage.isEmpty()) {
            intent.setPackage(targetPackage);
        }
        return intent;
    }

    public static String buildDefaultMessage(Product product, StoreProfileManager store) {
        StringBuilder sb = new StringBuilder();
        if (product != null) {
            if (product.getName() != null && !product.getName().trim().isEmpty()) {
                sb.append(product.getName().trim());
            }
            if (product.getSellingPrice() > 0) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(String.format(Locale.US, "%.2f DH", product.getSellingPrice()));
            }
            if (product.getDescription() != null && !product.getDescription().trim().isEmpty()) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(product.getDescription().trim());
            }
        }
        if (store != null) {
            if (!store.getStoreName().trim().isEmpty()) {
                if (sb.length() > 0) sb.append("\n\n");
                sb.append(store.getStoreName().trim());
            }
            if (!store.getPhone().trim().isEmpty()) {
                sb.append(" • ").append(store.getPhone().trim());
            }
        }
        return sb.toString();
    }
}
