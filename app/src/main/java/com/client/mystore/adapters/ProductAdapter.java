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
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.google.android.material.card.MaterialCardView;
import com.client.mystore.R;
import com.client.mystore.models.Product;
import com.client.mystore.models.ProductImage;
import com.client.mystore.utils.SecurityManager;
import com.client.mystore.utils.SettingsManager;
import com.client.mystore.utils.ThemeManager;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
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

    private static final int VIEW_TYPE_GRID = 0;
    private static final int VIEW_TYPE_LIST = 1;

    // Selection mode state
    private boolean isSelectionMode = false;
    private boolean isGridMode = true;
    private int gridSpanCount = 2;
    private final Set<Long> selectedProductIds = new HashSet<>();
    private final Set<Long> bestSellerProductIds = new HashSet<>();

    public ProductAdapter(Context context, OnProductClickListener listener) {
        this.context = context;
        this.listener = listener;
        this.settingsManager = SettingsManager.getInstance(context);
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        return products.get(position).getId();
    }

    public void setBestSellerProductIds(Set<Long> ids) {
        setBestSellerProductIds(ids, true);
    }

    public void setBestSellerProductIds(Set<Long> ids, boolean notify) {
        bestSellerProductIds.clear();
        if (ids != null) {
            bestSellerProductIds.addAll(ids);
        }
        if (notify) {
            notifyDataSetChanged();
        }
    }

    public void setGridMode(boolean gridMode) {
        if (this.isGridMode != gridMode) {
            this.isGridMode = gridMode;
            notifyDataSetChanged();
        }
    }

    public void setGridSpanCount(int spanCount) {
        int clamped = Math.max(2, Math.min(4, spanCount));
        if (this.gridSpanCount != clamped) {
            this.gridSpanCount = clamped;
            notifyDataSetChanged();
        }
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
        final List<Product> oldList = new ArrayList<>(this.products);
        final List<Product> updatedList = newProducts != null ? new ArrayList<>(newProducts) : new ArrayList<>();
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldList.size();
            }

            @Override
            public int getNewListSize() {
                return updatedList.size();
            }

            @Override
            public boolean areItemsTheSame(int oldPos, int newPos) {
                return oldList.get(oldPos).getId() == updatedList.get(newPos).getId();
            }

            @Override
            public boolean areContentsTheSame(int oldPos, int newPos) {
                Product a = oldList.get(oldPos);
                Product b = updatedList.get(newPos);
                return Objects.equals(a.getName(), b.getName())
                        && Double.compare(a.getSellingPrice(), b.getSellingPrice()) == 0
                        && Double.compare(a.getPurchasePrice(), b.getPurchasePrice()) == 0
                        && a.getStockQuantity() == b.getStockQuantity()
                        && a.isFavorite() == b.isFavorite()
                        && Objects.equals(a.getCategoryName(), b.getCategoryName())
                        && Objects.equals(a.getImagePath(), b.getImagePath())
                        && Objects.equals(a.getColor(), b.getColor())
                        && Objects.equals(a.getSize(), b.getSize())
                        && Objects.equals(a.getBarcode(), b.getBarcode())
                        && Objects.equals(a.getDescription(), b.getDescription())
                        && Objects.equals(a.getUnit(), b.getUnit());
            }
        });
        this.products.clear();
        this.products.addAll(updatedList);
        diff.dispatchUpdatesTo(this);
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
        int idx = -1;
        for (int i = 0; i < products.size(); i++) {
            if (products.get(i).getId() == productId) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) {
            notifyItemChanged(idx);
        } else {
            notifyDataSetChanged();
        }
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

    @Override
    public int getItemViewType(int position) {
        return isGridMode ? VIEW_TYPE_GRID : VIEW_TYPE_LIST;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layoutRes = viewType == VIEW_TYPE_GRID ? R.layout.item_product_grid : R.layout.item_product;
        View view = LayoutInflater.from(context).inflate(layoutRes, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Product product = products.get(position);
        float density = context.getResources().getDisplayMetrics().density;

        if (holder.flImageContainer.getLayoutParams() != null) {
            if (isGridMode) {
                applyResponsiveGridDensity(holder, density);
            } else {
                int size = (int) ((settingsManager.isCardCompact() ? 88 : 104) * density);
                holder.flImageContainer.getLayoutParams().width = size;
                holder.flImageContainer.getLayoutParams().height = size;
            }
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

        // Product Name
        if (settingsManager.showCardName()) {
            holder.tvProductName.setVisibility(View.VISIBLE);
        } else {
            holder.tvProductName.setVisibility(View.GONE);
        }

        // Favorite Star Button
        if (!settingsManager.showCardFavorite() && !isSelectionMode) {
            holder.btnFavorite.setVisibility(View.GONE);
        } else if (!isSelectionMode) {
            holder.btnFavorite.setVisibility(View.VISIBLE);
        }
        if (product.isFavorite()) {
            holder.btnFavorite.setImageResource(R.drawable.ic_star_filled);
            holder.btnFavorite.setColorFilter(0xFFF59E0B);
        } else {
            holder.btnFavorite.setImageResource(R.drawable.ic_star_outline);
            holder.btnFavorite.setColorFilter(com.client.mystore.utils.ThemeManager.primaryDark(context));
        }
        holder.btnFavorite.setOnClickListener(v -> {
            if (!isSelectionMode && favoriteListener != null) {
                favoriteListener.onProductFavorite(product);
            }
        });

        // Best Seller Gold Badge
        if (holder.tvBestSellerBadge != null) {
            holder.tvBestSellerBadge.setVisibility(
                    settingsManager.showCardMostSold() && bestSellerProductIds.contains(product.getId())
                            ? View.VISIBLE : View.GONE);
        }

        // Category Chip (compact horizontal chip, clickable to filter)
        boolean hasCategory = settingsManager.showCardCategory()
                && product.getCategoryName() != null && !product.getCategoryName().trim().isEmpty();
        if (hasCategory) {
            if (holder.llChipCategory != null) holder.llChipCategory.setVisibility(View.VISIBLE);
            holder.tvCategoryBadge.setVisibility(View.VISIBLE);
            holder.tvCategoryBadge.setText(product.getCategoryName().trim());
            View catClickTarget = holder.llChipCategory != null ? holder.llChipCategory : holder.tvCategoryBadge;
            catClickTarget.setOnClickListener(v -> {
                if (!isSelectionMode && categoryBadgeClickListener != null) {
                    categoryBadgeClickListener.onCategoryBadgeClick(product.getCategoryId(), product.getCategoryName());
                }
            });
        } else {
            if (holder.llChipCategory != null) {
                holder.llChipCategory.setVisibility(View.GONE);
                holder.llChipCategory.setOnClickListener(null);
            }
            holder.tvCategoryBadge.setVisibility(View.GONE);
            holder.tvCategoryBadge.setOnClickListener(null);
        }

        // Options 3-dot Menu (never overlaps name/category/price)
        if (holder.btnProductMore != null) {
            holder.btnProductMore.setVisibility(isSelectionMode ? View.GONE : View.VISIBLE);
            holder.btnProductMore.setOnClickListener(v -> {
                android.widget.PopupMenu menu = new android.widget.PopupMenu(context, v);
                menu.getMenu().add(0, 1, 0, R.string.menu_view_details);
                menu.getMenu().add(0, 2, 1, product.isFavorite() ? R.string.menu_remove_favorite : R.string.menu_add_favorite);
                menu.getMenu().add(0, 3, 2, R.string.menu_multi_select);
                menu.setOnMenuItemClickListener(item -> {
                    int id = item.getItemId();
                    if (id == 1 && listener != null) {
                        listener.onProductClick(product);
                        return true;
                    } else if (id == 2 && favoriteListener != null) {
                        favoriteListener.onProductFavorite(product);
                        return true;
                    } else if (id == 3 && !isSelectionMode) {
                        setSelectionMode(true);
                        toggleSelection(product.getId());
                        if (selectionListener != null) selectionListener.onSelectionModeStarted();
                        return true;
                    }
                    return false;
                });
                menu.show();
            });
        }

        // Multi-Image Count Indicator
        if (paths.size() > 1) {
            holder.tvImageCountBadge.setVisibility(View.VISIBLE);
            holder.tvImageCountBadge.setText(context.getString(R.string.images_count_format, paths.size()));
        } else {
            holder.tvImageCountBadge.setVisibility(View.GONE);
        }

        // Selling Price & Purchase Price (compact horizontal row)
        boolean showSelling = settingsManager.showCardSellingPrice();
        if (showSelling) {
            if (holder.llSellingPrice != null) holder.llSellingPrice.setVisibility(View.VISIBLE);
            holder.tvSellingPrice.setVisibility(View.VISIBLE);
            holder.tvSellingPrice.setText(product.getFormattedSellingPrice(product.getCurrency()));
        } else {
            if (holder.llSellingPrice != null) holder.llSellingPrice.setVisibility(View.GONE);
            holder.tvSellingPrice.setVisibility(View.GONE);
        }

        boolean showPurchase = settingsManager.showCardPurchasePrice();
        if (showPurchase) {
            if (holder.llPurchasePrice != null) holder.llPurchasePrice.setVisibility(View.VISIBLE);
            holder.tvPurchasePrice.setVisibility(View.VISIBLE);
            SecurityManager securityManager = SecurityManager.getInstance(context);
            if (securityManager.isMaskPurchasePrice()) {
                holder.tvPurchasePrice.setText(context.getString(R.string.purchase_price_format, "••••••"));
            } else {
                holder.tvPurchasePrice.setText(context.getString(R.string.purchase_price_format, product.getFormattedPurchasePrice(product.getCurrency())));
            }
        } else {
            if (holder.llPurchasePrice != null) holder.llPurchasePrice.setVisibility(View.GONE);
            holder.tvPurchasePrice.setVisibility(View.GONE);
        }
        boolean hasPrices = showSelling || showPurchase;
        if (holder.flowPrices != null) {
            holder.flowPrices.setVisibility(hasPrices ? View.VISIBLE : View.GONE);
        }

        // Stock Quantity Chip
        boolean hasStockQty = settingsManager.showCardStockQty();
        if (holder.tvStockQty != null) {
            if (hasStockQty) {
                if (holder.llChipStock != null) holder.llChipStock.setVisibility(View.VISIBLE);
                holder.tvStockQty.setVisibility(View.VISIBLE);
                String stockText = (product.getUnit() != null && !product.getUnit().trim().isEmpty())
                        ? (product.getStockQuantity() + " " + product.getUnit().trim())
                        : context.getString(R.string.product_stock_format, product.getStockQuantity());
                holder.tvStockQty.setText(stockText);
            } else {
                if (holder.llChipStock != null) holder.llChipStock.setVisibility(View.GONE);
                holder.tvStockQty.setVisibility(View.GONE);
            }
        }

        // Color Chip
        boolean hasColor = settingsManager.showCardColor()
                && product.getColor() != null && !product.getColor().trim().isEmpty();
        if (holder.llChipColor != null && holder.tvCardColor != null) {
            if (hasColor) {
                holder.llChipColor.setVisibility(View.VISIBLE);
                holder.tvCardColor.setText(product.getColor().trim());
            } else {
                holder.llChipColor.setVisibility(View.GONE);
            }
        }

        // Size Chip
        boolean hasSize = settingsManager.showCardSize()
                && product.getSize() != null && !product.getSize().trim().isEmpty();
        if (holder.llChipSize != null && holder.tvCardSize != null) {
            if (hasSize) {
                holder.llChipSize.setVisibility(View.VISIBLE);
                holder.tvCardSize.setText(product.getSize().trim());
            } else {
                holder.llChipSize.setVisibility(View.GONE);
            }
        }

        // Barcode Chip
        boolean hasBarcode = settingsManager.showCardBarcode()
                && product.getBarcode() != null && !product.getBarcode().trim().isEmpty();
        if (holder.tvCardBarcode != null) {
            if (hasBarcode) {
                if (holder.llChipBarcode != null) holder.llChipBarcode.setVisibility(View.VISIBLE);
                holder.tvCardBarcode.setVisibility(View.VISIBLE);
                holder.tvCardBarcode.setText(product.getBarcode().trim());
            } else {
                if (holder.llChipBarcode != null) holder.llChipBarcode.setVisibility(View.GONE);
                holder.tvCardBarcode.setVisibility(View.GONE);
            }
        }

        // Description & QR Code (Bottom Extras Row)
        boolean hasDesc = settingsManager.showCardDescription()
                && product.getDescription() != null && !product.getDescription().trim().isEmpty();
        if (holder.tvCardDescription != null) {
            if (hasDesc) {
                holder.tvCardDescription.setVisibility(View.VISIBLE);
                holder.tvCardDescription.setText(product.getDescription().trim());
            } else {
                holder.tvCardDescription.setVisibility(View.GONE);
            }
        }
        boolean hasQr = false;
        if (holder.ivCardQr != null) {
            String qrPayload = settingsManager.showCardQrCode()
                    ? com.client.mystore.utils.ProductQrHelper.resolveIdentifier(product) : null;
            if (qrPayload != null) {
                android.graphics.Bitmap qrBmp = com.client.mystore.utils.ProductQrHelper.generateQrBitmap(qrPayload, 120);
                if (qrBmp != null) {
                    hasQr = true;
                    holder.ivCardQr.setVisibility(View.VISIBLE);
                    holder.ivCardQr.setImageBitmap(qrBmp);
                } else {
                    holder.ivCardQr.setVisibility(View.GONE);
                }
            } else {
                holder.ivCardQr.setVisibility(View.GONE);
            }
        }
        boolean hasExtras = hasDesc || hasQr;
        if (holder.llExtrasRow != null) {
            holder.llExtrasRow.setVisibility(hasExtras ? View.VISIBLE : View.GONE);
        }
        int pillBg;
        int pillColor;
        int topLabelRes;
        int bottomLabelRes;
        int themeDeep = com.client.mystore.utils.ThemeManager.primaryDeep(context);
        if (product.isOutOfStock()) {
            pillBg = isGridMode ? R.drawable.bg_doc_blue_pill_outline : R.drawable.bg_status_pill_error;
            pillColor = isGridMode ? themeDeep : ContextCompat.getColor(context, R.color.stitch_on_error_container);
            topLabelRes = R.string.stock_pill_out;
            bottomLabelRes = R.string.stock_pill_out;
        } else if (product.isLowStock()) {
            pillBg = isGridMode ? R.drawable.bg_doc_blue_pill_soft : R.drawable.bg_status_pill_warning;
            pillColor = isGridMode ? themeDeep : ContextCompat.getColor(context, R.color.stitch_on_tertiary_container);
            topLabelRes = R.string.stock_pill_low;
            bottomLabelRes = R.string.stock_pill_low;
        } else {
            pillBg = isGridMode ? R.drawable.bg_doc_blue_pill_solid : R.drawable.bg_status_pill_success;
            pillColor = isGridMode ? 0xFFFFFFFF : ContextCompat.getColor(context, R.color.stitch_on_secondary_container);
            topLabelRes = R.string.stock_pill_available;
            bottomLabelRes = R.string.stock_pill_in_stock;
        }
        if (holder.tvStockTopPill != null) {
            if (settingsManager.showCardStockStatus()) {
                holder.tvStockTopPill.setVisibility(View.VISIBLE);
                holder.tvStockTopPill.setText(topLabelRes);
                holder.tvStockTopPill.setBackgroundResource(pillBg);
                holder.tvStockTopPill.setTextColor(pillColor);
            } else {
                holder.tvStockTopPill.setVisibility(View.GONE);
            }
        }
        boolean hasListStatusPill = !isGridMode && settingsManager.showCardStockStatus();
        if (holder.tvStockStatusPill != null) {
            if (!hasListStatusPill) {
                holder.tvStockStatusPill.setVisibility(View.GONE);
            } else {
                holder.tvStockStatusPill.setVisibility(View.VISIBLE);
                holder.tvStockStatusPill.setText(bottomLabelRes);
                holder.tvStockStatusPill.setBackgroundResource(pillBg);
                holder.tvStockStatusPill.setTextColor(pillColor);
            }
        }
        boolean hasMetadata = hasStockQty || hasCategory || hasColor || hasSize || hasBarcode || hasListStatusPill;
        if (holder.flowMetadata != null) {
            holder.flowMetadata.setVisibility(hasMetadata ? View.VISIBLE : View.GONE);
        }
        if (holder.viewInfoDivider != null) {
            holder.viewInfoDivider.setVisibility(hasPrices && (hasMetadata || hasExtras) ? View.VISIBLE : View.GONE);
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

        // Reset any residual view transforms so ItemAnimator/GridLayoutManager positions cards cleanly
        holder.itemView.animate().cancel();
        holder.itemView.setAlpha(1f);
        holder.itemView.setTranslationX(0f);
        holder.itemView.setTranslationY(0f);
    }

    private void applyResponsiveGridDensity(@NonNull ViewHolder holder, float density) {
        int imgHeightDp;
        int cardMarginDp;
        int infoPaddingDp;
        float titleSp;
        float priceSp;
        float badgeSp;
        int favSizeDp;

        if (gridSpanCount >= 4) {
            imgHeightDp = 84;
            cardMarginDp = 2;
            infoPaddingDp = 6;
            titleSp = 10.5f;
            priceSp = 11f;
            badgeSp = 8.5f;
            favSizeDp = 24;
        } else if (gridSpanCount == 3) {
            imgHeightDp = 104;
            cardMarginDp = 3;
            infoPaddingDp = 8;
            titleSp = 11.5f;
            priceSp = 12f;
            badgeSp = 9f;
            favSizeDp = 28;
        } else {
            imgHeightDp = settingsManager.isCardCompact() ? 120 : 136;
            cardMarginDp = 5;
            infoPaddingDp = 8;
            titleSp = 13f;
            priceSp = 14.5f;
            badgeSp = 10.5f;
            favSizeDp = 30;
        }

        holder.flImageContainer.getLayoutParams().width = ViewGroup.LayoutParams.MATCH_PARENT;
        holder.flImageContainer.getLayoutParams().height = Math.round(imgHeightDp * density);
        holder.flImageContainer.setMinimumHeight(0);

        if (holder.cardProduct.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) holder.cardProduct.getLayoutParams();
            int m = Math.round(cardMarginDp * density);
            mlp.setMargins(m, m, m, m);
        }
        View infoTarget = holder.layoutProductInfoContent != null ? holder.layoutProductInfoContent : holder.layoutProductInfo;
        if (infoTarget != null) {
            int p = Math.round(infoPaddingDp * density);
            int topP = Math.round((infoPaddingDp + 4) * density);
            infoTarget.setPadding(p, topP, p, p);
        }
        holder.tvProductName.setTextSize(titleSp);
        holder.tvSellingPrice.setTextSize(priceSp);
        if (holder.tvCategoryBadge != null) holder.tvCategoryBadge.setTextSize(badgeSp);
        if (holder.tvStockStatusPill != null) holder.tvStockStatusPill.setTextSize(badgeSp);
        if (holder.tvStockTopPill != null) holder.tvStockTopPill.setTextSize(Math.max(8f, badgeSp - 0.5f));
        if (holder.tvBestSellerBadge != null) {
            holder.tvBestSellerBadge.setTextSize(gridSpanCount >= 4 ? 7.5f : (gridSpanCount == 3 ? 8f : 9f));
        }
        if (holder.btnFavorite != null && holder.btnFavorite.getLayoutParams() != null) {
            int favPx = Math.round(favSizeDp * density);
            holder.btnFavorite.getLayoutParams().width = favPx;
            holder.btnFavorite.getLayoutParams().height = favPx;
            int favPad = Math.round((gridSpanCount >= 4 ? 4 : (gridSpanCount == 3 ? 5 : 6)) * density);
            holder.btnFavorite.setPadding(favPad, favPad, favPad, favPad);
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
        holder.itemView.animate().cancel();
        holder.itemView.setAlpha(1f);
        holder.itemView.setTranslationX(0f);
        holder.itemView.setTranslationY(0f);
        holder.stopSlideshow();
        Glide.with(holder.ivProductImage).clear(holder.ivProductImage);
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView cardProduct;
        View flImageContainer;
        View layoutProductInfo;
        View layoutProductInfoContent;
        View flowPrices;
        View llSellingPrice;
        View llPurchasePrice;
        View viewInfoDivider;
        View flowMetadata;
        View llChipStock;
        View llChipCategory;
        View llChipColor;
        View llChipSize;
        View llChipBarcode;
        View llExtrasRow;
        ImageView ivProductImage;
        ImageView ivPlaceholder;
        CheckBox cbSelectProduct;
        TextView tvCategoryBadge;
        TextView tvImageCountBadge;
        TextView tvProductName;
        TextView tvSellingPrice;
        TextView tvPurchasePrice;
        TextView tvStockQty;
        TextView tvCardColor;
        TextView tvCardSize;
        TextView tvCardBarcode;
        TextView tvCardDescription;
        ImageView ivCardQr;
        TextView tvStockStatusPill;
        TextView tvStockTopPill;
        TextView tvBestSellerBadge;
        ImageButton btnFavorite;
        ImageButton btnProductMore;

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
                File nextFile = new File(nextPath);
                if (nextFile.exists()) {
                    Glide.with(ivProductImage)
                            .load(nextFile)
                            .override(400, 400)
                            .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                            .placeholder(R.drawable.ic_inventory_2)
                            .error(R.drawable.ic_inventory_2)
                            .into(ivProductImage);
                }
                slideshowHandler.postDelayed(this, 5000);
            }
        };

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardProduct = itemView.findViewById(R.id.card_product);
            flImageContainer = itemView.findViewById(R.id.fl_image_container);
            layoutProductInfo = itemView.findViewById(R.id.layout_product_info);
            layoutProductInfoContent = itemView.findViewById(R.id.layout_product_info_content);
            flowPrices = itemView.findViewById(R.id.flow_prices);
            llSellingPrice = itemView.findViewById(R.id.ll_selling_price);
            llPurchasePrice = itemView.findViewById(R.id.ll_purchase_price);
            viewInfoDivider = itemView.findViewById(R.id.view_info_divider);
            flowMetadata = itemView.findViewById(R.id.flow_metadata);
            llChipStock = itemView.findViewById(R.id.ll_chip_stock);
            llChipCategory = itemView.findViewById(R.id.ll_chip_category);
            llChipColor = itemView.findViewById(R.id.ll_chip_color);
            llChipSize = itemView.findViewById(R.id.ll_chip_size);
            llChipBarcode = itemView.findViewById(R.id.ll_chip_barcode);
            llExtrasRow = itemView.findViewById(R.id.ll_extras_row);
            ivProductImage = itemView.findViewById(R.id.iv_product_image);
            ivPlaceholder = itemView.findViewById(R.id.iv_image_placeholder);
            cbSelectProduct = itemView.findViewById(R.id.cb_select_product);
            btnFavorite = itemView.findViewById(R.id.btn_product_favorite);
            btnProductMore = itemView.findViewById(R.id.btn_product_more);
            tvCategoryBadge = itemView.findViewById(R.id.tv_category_badge);
            tvImageCountBadge = itemView.findViewById(R.id.tv_image_count_badge);
            tvProductName = itemView.findViewById(R.id.tv_product_name);
            tvSellingPrice = itemView.findViewById(R.id.tv_selling_price);
            tvPurchasePrice = itemView.findViewById(R.id.tv_purchase_price);
            tvStockQty = itemView.findViewById(R.id.tv_stock_qty);
            tvCardColor = itemView.findViewById(R.id.tv_card_color);
            tvCardSize = itemView.findViewById(R.id.tv_card_size);
            tvCardBarcode = itemView.findViewById(R.id.tv_card_barcode);
            tvCardDescription = itemView.findViewById(R.id.tv_card_description);
            ivCardQr = itemView.findViewById(R.id.iv_card_qr);
            tvStockStatusPill = itemView.findViewById(R.id.tv_stock_status_pill);
            tvStockTopPill = itemView.findViewById(R.id.tv_stock_top_pill);
            tvBestSellerBadge = itemView.findViewById(R.id.tv_best_seller_badge);
        }

        public void bindImages(List<String> paths, boolean showImage) {
            stopSlideshow();
            imagePaths.clear();
            currentImageIndex = 0;
            ivProductImage.animate().cancel();
            ivProductImage.setAlpha(1f);
            Glide.with(ivProductImage).clear(ivProductImage);

            if (!showImage) {
                flImageContainer.setVisibility(View.GONE);
                return;
            }

            flImageContainer.setVisibility(View.VISIBLE);
            if (paths == null || paths.isEmpty()) {
                ivProductImage.setVisibility(View.GONE);
                ivPlaceholder.setVisibility(View.VISIBLE);
                return;
            }

            imagePaths.addAll(paths);

            String firstPath = imagePaths.get(0);
            File firstFile = new File(firstPath);
            if (firstFile.exists()) {
                ivProductImage.setVisibility(View.VISIBLE);
                ivPlaceholder.setVisibility(View.GONE);
                Glide.with(ivProductImage)
                        .load(firstFile)
                        .override(400, 400)
                        .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                        .placeholder(R.drawable.ic_inventory_2)
                        .error(R.drawable.ic_inventory_2)
                        .into(ivProductImage);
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
