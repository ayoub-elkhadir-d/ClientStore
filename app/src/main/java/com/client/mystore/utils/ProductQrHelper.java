package com.client.mystore.utils;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.client.mystore.models.Product;

/**
 * Lightweight, zero-dependency deterministic matrix/QR-style code renderer
 * for displaying a scannable-style visual identifier with quiet-zone padding.
 */
public final class ProductQrHelper {

    private ProductQrHelper() {
    }

    /**
     * Resolves a stable identifier string for the product (barcode first, then PROD-{id}).
     * Returns null when the product has neither a barcode nor a valid ID.
     */
    public static String resolveIdentifier(Product product) {
        if (product == null) return null;
        if (product.getBarcode() != null && !product.getBarcode().trim().isEmpty()) {
            return product.getBarcode().trim();
        }
        if (product.getId() > 0) {
            return "PROD-" + product.getId();
        }
        return null;
    }

    /**
     * Generates a crisp 21x21 module matrix bitmap with a 2-module white quiet zone.
     */
    public static Bitmap generateQrBitmap(String payload, int sizePx) {
        if (payload == null || payload.trim().isEmpty() || sizePx <= 0) return null;
        final int modules = 21;
        final int quiet = 2;
        final int total = modules + quiet * 2;
        boolean[][] grid = new boolean[modules][modules];

        drawFinder(grid, 0, 0);
        drawFinder(grid, modules - 7, 0);
        drawFinder(grid, 0, modules - 7);

        for (int i = 8; i < modules - 8; i++) {
            grid[6][i] = (i % 2 == 0);
            grid[i][6] = (i % 2 == 0);
        }

        byte[] bytes = payload.getBytes();
        int hash = 0x811C9DC5;
        for (byte b : bytes) {
            hash ^= (b & 0xFF);
            hash *= 0x01000193;
        }
        int bitIdx = 0;
        for (int y = 0; y < modules; y++) {
            for (int x = 0; x < modules; x++) {
                if (isReserved(x, y, modules)) continue;
                int b = bytes[bitIdx % bytes.length] & 0xFF;
                int shift = bitIdx % 8;
                int mix = ((b >> shift) ^ ((hash >> (bitIdx % 24)) & 1) ^ ((x + y) & 1));
                grid[y][x] = (mix & 1) == 1;
                bitIdx++;
            }
        }

        Bitmap bmp = Bitmap.createBitmap(total, total, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < total; y++) {
            for (int x = 0; x < total; x++) {
                int gx = x - quiet;
                int gy = y - quiet;
                boolean dark = gx >= 0 && gx < modules && gy >= 0 && gy < modules && grid[gy][gx];
                bmp.setPixel(x, y, dark ? Color.BLACK : Color.WHITE);
            }
        }
        return Bitmap.createScaledBitmap(bmp, sizePx, sizePx, false);
    }

    private static void drawFinder(boolean[][] grid, int ox, int oy) {
        for (int y = 0; y < 7; y++) {
            for (int x = 0; x < 7; x++) {
                boolean border = (x == 0 || x == 6 || y == 0 || y == 6);
                boolean center = (x >= 2 && x <= 4 && y >= 2 && y <= 4);
                grid[oy + y][ox + x] = border || center;
            }
        }
    }

    private static boolean isReserved(int x, int y, int m) {
        if (x < 8 && y < 8) return true;
        if (x >= m - 8 && y < 8) return true;
        if (x < 8 && y >= m - 8) return true;
        return x == 6 || y == 6;
    }
}
