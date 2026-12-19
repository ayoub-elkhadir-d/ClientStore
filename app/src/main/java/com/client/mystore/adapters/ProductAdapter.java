package com.client.mystore.adapters;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.client.mystore.R;
import com.client.mystore.models.Product;
import com.client.mystore.models.ProductImage;
import com.client.mystore.utils.ImageUtils;
import com.client.mystore.utils.SecurityManager;
import com.client.mystore.utils.SettingsManager;
import com.client.mystore.utils.ThemeManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Adapter for displaying products in an asymmetric staggered grid.
 * Features:
 * - Subtle asymmetric height layout (170dp vs 205dp) for a dynamic marketplace look.
 * - Automatic image slideshow cycling every 5s for multi-image products with subtle crossfade.
 * - Lifecycle-aware animation (pauses off-screen, resumes on attach, no leaks).
 * - High performance cached thumbnail loading and subtle entrance transitions.
 */
public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ViewHolder> {

    public interface OnProductClickListener {
        void onProductClick(Product product);
    }

    public interface OnSelectionListener {
        void onSelectionModeStarted();
        void onSelectionChanged(int count);
    }

    public interface OnCategoryBadgeClickListener {
        void onCategoryBadgeClick(long categoryId, String categoryName);
    }

    public interface OnProductFavoriteListener {
        void onProductFavorite(Product product);
    }

    private final Context context;
    private final List<Product> products = new ArrayList<>();
    private final OnProductClickListener listener;
    private OnSelectionListener selectionListener;
    private OnCategoryBadgeClickListener categoryBadgeClickListener;
    private OnProductFavoriteListener favoriteListener;
    private final SettingsManager settingsManager;

    // Selection mode state
    private boolean isSelectionMode = false;
    private final Set<Long> selectedProductIds = new HashSet<>();

    public ProductAdapter(Context context, OnProductClickListener listener) {
        this.context = context;
        this.listener = listener;
        this.settingsManager = SettingsManager.getInstance(context);
    }

    public void setOnSelectionListener(OnSelectionListener selectionListener) {
        this.selectionListener = selectionListener;
    }

    public void setOnCategoryBadgeClickListener(OnCategoryBadgeClickListener categoryBadgeClickListener) {
        this.categoryBadgeClickListener = categoryBadgeClickListener;
    }

    public void setOnProductFavoriteListener(OnProductFavoriteListener favoriteListener) {
        this.favoriteListener = favoriteListener;
    }

    public void setProducts(List<Product> newProducts) {
        this.products.clear();
        if (newProducts != null) {
            this.products.addAll(newProducts);
        }
        notifyDataSetChanged();
    }

    public boolean isSelectionMode() {
        return isSelectionMode;
    }

    public void setSelectionMode(boolean enabled) {
        this.isSelectionMode = enabled;
        if (!enabled) {
            selectedProductIds.clear();
        }
        notifyDataSetChanged();
    }

    public void toggleSelection(long productId) {
        if (selectedProductIds.contains(productId)) {
            selectedProductIds.remove(productId);
        } else {
            selectedProductIds.add(productId);
        }
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(selectedProductIds.size());
        }
    }

    public void selectAll() {
        selectedProductIds.clear();
        for (Product p : products) {
            selectedProductIds.add(p.getId());
        }
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(selectedProductIds.size());
        }
    }

    public void clearSelection() {
        selectedProductIds.clear();
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(0);
        }
    }

    public Set<Long> getSelectedProductIds() {
        return new HashSet<>(selectedProductIds);
    }

    public int getSelectedCount() {
        return selectedProductIds.size();
    }

    public int getTotalCount() {
        return products.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_product, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Product product = products.get(position);
        float density = context.getResources().getDisplayMetrics().density;

        // Equal Product Card Dimensions: consistent height across all cards
        int targetHeight = settingsManager.isCardCompact() ? 120 : 150;
        int p = (int) (10 * density);
        holder.layoutProductInfo.setPadding(p, p, p, p);

        if (holder.flImageContainer.getLayoutParams() != null) {
            holder.flImageContainer.getLayoutParams().height = (int) (targetHeight * density);
        }

        // Product Name
        holder.tvProductName.setText(product.getName());

        // Prepare multi-image paths for slideshow
        List<String> paths = new ArrayList<>();
        if (product.getImagePath() != null && !product.getImagePath().trim().isEmpty()) {
            paths.add(product.getImagePath().trim());
        }
        if (product.getImages() != null) {
            for (ProductImage pi : product.getImages()) {
                if (pi != null && pi.getImagePath() != null && !pi.getImagePath().trim().isEmpty() && !paths.contains(pi.getImagePath().trim())) {
                    paths.add(pi.getImagePath().trim());
                }
            }
        }
        holder.bindImages(paths, settingsManager.showCardImage());

        // Multi-Selection Checkbox & Card Highlight
        if (isSelectionMode) {
            holder.cbSelectProduct.setVisibility(View.VISIBLE);
            holder.btnFavorite.setVisibility(View.GONE);
            boolean isSelected = selectedProductIds.contains(product.getId());
            holder.cbSelectProduct.setChecked(isSelected);

            if (isSelected) {
                int primaryColor = ThemeManager.getThemeColor(context, com.google.android.material.R.attr.colorPrimary);
                holder.cardProduct.setStrokeColor(primaryColor);
                holder.cardProduct.setStrokeWidth((int) (2.0f * density));
            } else {
                holder.cardProduct.setStrokeColor(ContextCompat.getColor(context, R.color.card_stroke));
                holder.cardProduct.setStrokeWidth((int) (1.0f * density));
            }
        } else {
            holder.cbSelectProduct.setVisibility(View.GONE);
            holder.btnFavorite.setVisibility(View.VISIBLE);
            holder.cardProduct.setStrokeColor(ContextCompat.getColor(context, R.color.card_stroke));
            holder.cardProduct.setStrokeWidth((int) (1.0f * density));
        }

        // Favorite Star Button
        if (product.isFavorite()) {
            holder.btnFavorite.setImageResource(R.drawable.ic_star_filled);
        } else {
            holder.btnFavorite.setImageResource(R.drawable.ic_star_outline);
        }
        holder.btnFavorite.setOnClickListener(v -> {
            if (!isSelectionMode && favoriteListener != null) {
                favoriteListener.onProductFavorite(product);
            }
        });

        // Category Badge
        if (settingsManager.showCardCategory() && product.getCategoryName() != null && !product.getCategoryName().trim().isEmpty()) {
            holder.tvCategoryBadge.setVisibility(View.VISIBLE);
            holder.tvCategoryBadge.setText(product.getCategoryName());
            holder.tvCategoryBadge.setOnClickListener(v -> {
                if (!isSelectionMode && categoryBadgeClickListener != null) {
                    categoryBadgeClickListener.onCategoryBadgeClick(product.getCategoryId(), product.getCategoryName());
                }
            });
        } else {
            holder.tvCategoryBadge.setVisibility(View.GONE);
            holder.tvCategoryBadge.setOnClickListener(null);
        }

        // Color Indicator
        String color = product.getColor();
        if (settingsManager.showCardColor() && color != null && !color.trim().isEmpty()) {
            holder.tvColorIndicator.setVisibility(View.VISIBLE);
            holder.tvColorIndicator.setText(color.trim());
        } else {
            holder.tvColorIndicator.setVisibility(View.GONE);
        }

        // Size Indicator
        String size = product.getSize();
        if (settingsManager.showCardSize() && size != null && !size.trim().isEmpty()) {
            holder.tvSizeIndicator.setVisibility(View.VISIBLE);
            holder.tvSizeIndicator.setText(size.trim());
        } else {
            holder.tvSizeIndicator.setVisibility(View.GONE);
        }

        // Multi-Image Count Indicator
        if (paths.size() > 1) {
            holder.tvImageCountBadge.setVisibility(View.VISIBLE);
            holder.tvImageCountBadge.setText(paths.size() + " صور");
        } else {
            holder.tvImageCountBadge.setVisibility(View.GONE);
        }

        // Selling Price
        if (settingsManager.showCardSellingPrice()) {
            holder.tvSellingPrice.setVisibility(View.VISIBLE);
            holder.tvSellingPrice.setText(product.getFormattedSellingPrice(product.getCurrency()));
        } else {
            holder.tvSellingPrice.setVisibility(View.GONE);
        }

        // Purchase Price
        if (settingsManager.showCardPurchasePrice()) {
            holder.tvPurchasePrice.setVisibility(View.VISIBLE);
            SecurityManager securityManager = SecurityManager.getInstance(context);
            if (securityManager.isMaskPurchasePrice()) {
                holder.tvPurchasePrice.setText(context.getString(R.string.purchase_price_format, "••••••"));
            } else {
                holder.tvPurchasePrice.setText(context.getString(R.string.purchase_price_format, product.getFormattedPurchasePrice(product.getCurrency())));
            }
        } else {
            holder.tvPurchasePrice.setVisibility(View.GONE);
        }

        // Click handling (selection toggle vs normal details opening)
        holder.itemView.setOnClickListener(v -> {
            if (isSelectionMode) {
                toggleSelection(product.getId());
            } else if (listener != null) {
                listener.onProductClick(product);
            }
        });

        // Long click handling (enter selection mode)
        holder.itemView.setOnLongClickListener(v -> {
            if (!isSelectionMode) {
                setSelectionMode(true);
                toggleSelection(product.getId());
                if (selectionListener != null) {
                    selectionListener.onSelectionModeStarted();
                }
            } else {
                toggleSelection(product.getId());
            }
            return true;
        });

        // Subtle, lightweight entrance animation for smooth scrolling
        if (holder.itemView.getAnimation() == null && !isSelectionMode) {
            holder.itemView.setAlpha(0f);
            holder.itemView.setTranslationY(14 * density);
            holder.itemView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(180)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    @Override
    public void onViewAttachedToWindow(@NonNull ViewHolder holder) {
        super.onViewAttachedToWindow(holder);
        holder.startSlideshow();
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull ViewHolder holder) {
        super.onViewDetachedFromWindow(holder);
        holder.stopSlideshow();
    }

    @Override
    public void onViewRecycled(@NonNull ViewHolder holder) {
        super.onViewRecycled(holder);
        holder.stopSlideshow();
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView cardProduct;
        View flImageContainer;
        View layoutProductInfo;
        ImageView ivProductImage;
        ImageView ivPlaceholder;
        CheckBox cbSelectProduct;
        TextView tvCategoryBadge;
        TextView tvColorIndicator;
        TextView tvSizeIndicator;
        TextView tvImageCountBadge;
        TextView tvProductName;
        TextView tvSellingPrice;
        TextView tvPurchasePrice;
        ImageButton btnFavorite;

        private final Handler slideshowHandler = new Handler(Looper.getMainLooper());
        private final List<String> imagePaths = new ArrayList<>();
        private int currentImageIndex = 0;
        private boolean isSlideshowRunning = false;

        private final Runnable slideshowRunnable = new Runnable() {
            @Override
            public void run() {
                if (imagePaths.size() <= 1) return;
                currentImageIndex = (currentImageIndex + 1) % imagePaths.size();
                String nextPath = imagePaths.get(currentImageIndex);
                Bitmap nextBitmap = ImageUtils.loadThumbnail(nextPath, 400, 400);
                if (nextBitmap != null) {
                    ivProductImage.animate()
                            .alpha(0f)
                            .setDuration(200)
                            .withEndAction(() -> {
                                ivProductImage.setImageBitmap(nextBitmap);
                                ivProductImage.animate().alpha(1f).setDuration(200).start();
                            })
                            .start();
                }
                slideshowHandler.postDelayed(this, 5000);
            }
        };

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardProduct = itemView.findViewById(R.id.card_product);
            flImageContainer = itemView.findViewById(R.id.fl_image_container);
            layoutProductInfo = itemView.findViewById(R.id.layout_product_info);
            ivProductImage = itemView.findViewById(R.id.iv_product_image);
            ivPlaceholder = itemView.findViewById(R.id.iv_image_placeholder);
            cbSelectProduct = itemView.findViewById(R.id.cb_select_product);
            btnFavorite = itemView.findViewById(R.id.btn_product_favorite);
            tvCategoryBadge = itemView.findViewById(R.id.tv_category_badge);
            tvColorIndicator = itemView.findViewById(R.id.tv_color_indicator);
            tvSizeIndicator = itemView.findViewById(R.id.tv_size_indicator);
            tvImageCountBadge = itemView.findViewById(R.id.tv_image_count_badge);
            tvProductName = itemView.findViewById(R.id.tv_product_name);
            tvSellingPrice = itemView.findViewById(R.id.tv_selling_price);
            tvPurchasePrice = itemView.findViewById(R.id.tv_purchase_price);
        }

        public void bindImages(List<String> paths, boolean showImage) {
            stopSlideshow();
            imagePaths.clear();
            currentImageIndex = 0;
            ivProductImage.animate().cancel();
            ivProductImage.setAlpha(1f);

            if (!showImage || paths == null || paths.isEmpty()) {
                flImageContainer.setVisibility(View.GONE);
                return;
            }

            flImageContainer.setVisibility(View.VISIBLE);
            imagePaths.addAll(paths);

            String firstPath = imagePaths.get(0);
            Bitmap bitmap = ImageUtils.loadThumbnail(firstPath, 400, 400);
            if (bitmap != null) {
                ivProductImage.setVisibility(View.VISIBLE);
                ivProductImage.setImageBitmap(bitmap);
                ivPlaceholder.setVisibility(View.GONE);
            } else {
                ivProductImage.setVisibility(View.GONE);
                ivPlaceholder.setVisibility(View.VISIBLE);
            }

            if (imagePaths.size() > 1) {
                startSlideshow();
            }
        }

        public void startSlideshow() {
            if (imagePaths.size() > 1 && !isSlideshowRunning) {
                isSlideshowRunning = true;
                slideshowHandler.removeCallbacks(slideshowRunnable);
                slideshowHandler.postDelayed(slideshowRunnable, 5000);
            }
        }

        public void stopSlideshow() {
            isSlideshowRunning = false;
            slideshowHandler.removeCallbacks(slideshowRunnable);
        }
    }
}
