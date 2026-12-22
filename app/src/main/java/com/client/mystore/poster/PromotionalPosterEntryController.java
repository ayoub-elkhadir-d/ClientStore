package com.client.mystore.poster;

import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import com.client.mystore.R;
import com.client.mystore.poster.ui.PosterWizardActivity;

import java.util.Set;

/**
 * Single entry controller for launching the Promotional Poster Wizard
 * from Product Details or single-product long-press selection.
 */
public final class PromotionalPosterEntryController {

    private PromotionalPosterEntryController() {
    }

    public static void openForProduct(Context context, long productId) {
        if (context == null || productId <= 0) return;
        Intent intent = new Intent(context, PosterWizardActivity.class);
        intent.putExtra(PosterWizardActivity.EXTRA_PRODUCT_ID, productId);
        context.startActivity(intent);
    }

    public static boolean openFromSelection(Context context, Set<Long> selectedIds) {
        if (context == null) return false;
        if (selectedIds == null || selectedIds.size() != 1) {
            Toast.makeText(context, R.string.poster_select_single_product_msg, Toast.LENGTH_SHORT).show();
            return false;
        }
        long productId = selectedIds.iterator().next();
        openForProduct(context, productId);
        return true;
    }
}
