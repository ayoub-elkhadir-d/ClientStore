package com.client.mystore.utils;

import androidx.annotation.DrawableRes;

import com.client.mystore.R;

/**
 * Utility to map category names to clean, recognizable vector icons
 * for horizontal category navigation.
 */
public class CategoryIconHelper {

    @DrawableRes
    public static int getIconForCategory(long categoryId, String categoryName) {
        if (categoryId <= 0 || categoryName == null || categoryName.trim().isEmpty()) {
            return R.drawable.ic_cat_all;
        }

        String lower = categoryName.trim().toLowerCase();

        if (lower.contains("كل") || lower.contains("all")) {
            return R.drawable.ic_cat_all;
        } else if (lower.contains("إلكترون") || lower.contains("الكترون") || lower.contains("هاتف") || lower.contains("حاسوب") || lower.contains("جوال") || lower.contains("شاحن") || lower.contains("سماع")) {
            return R.drawable.ic_cat_electronics;
        } else if (lower.contains("ملابس") || lower.contains("أزياء") || lower.contains("قميص") || lower.contains("ثياب") || lower.contains("فستان") || lower.contains("بنطلون")) {
            return R.drawable.ic_cat_clothes;
        } else if (lower.contains("حذاء") || lower.contains("أحذية") || lower.contains("احذية") || lower.contains("سبيدري")) {
            return R.drawable.ic_cat_shoes;
        } else if (lower.contains("غذاء") || lower.contains("غذائ") || lower.contains("طعام") || lower.contains("أكل") || lower.contains("بقالة") || lower.contains("مشروب")) {
            return R.drawable.ic_cat_food;
        } else if (lower.contains("تجميل") || lower.contains("عطر") || lower.contains("عطور") || lower.contains("مكياج") || lower.contains("عناية") || lower.contains("بشرة")) {
            return R.drawable.ic_cat_beauty;
        } else if (lower.contains("أداة") || lower.contains("أدوات") || lower.contains("ادوات") || lower.contains("صيانة") || lower.contains("معدات") || lower.contains("بناء")) {
            return R.drawable.ic_cat_tools;
        } else if (lower.contains("أثاث") || lower.contains("اثاث") || lower.contains("منزل") || lower.contains("ديكور") || lower.contains("مفروشات")) {
            return R.drawable.ic_cat_furniture;
        } else if (lower.contains("فاتورة") || lower.contains("فواتير") || lower.contains("سند") || lower.contains("وصل") || lower.contains("شراء")) {
            return R.drawable.ic_receipt;
        }

        return R.drawable.ic_category;
    }
}
