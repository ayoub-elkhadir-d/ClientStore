package com.client.mystore.adapters;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.Invoice;
import com.client.mystore.utils.ImageUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for displaying dedicated store purchase receipts & invoices in a grid gallery.
 * Supports thumbnail loading, favorite star toggle, and direct navigation to dedicated viewer.
 */
public class InvoiceAdapter extends RecyclerView.Adapter<InvoiceAdapter.InvoiceViewHolder> {

    public interface OnInvoiceClickListener {
        void onInvoiceClick(Invoice invoice);
        void onInvoiceLongClick(Invoice invoice);
        void onInvoiceFavoriteToggle(Invoice invoice);
    }

    private final Context context;
    private final OnInvoiceClickListener listener;
    private List<Invoice> invoiceList = new ArrayList<>();

    public InvoiceAdapter(Context context, OnInvoiceClickListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setInvoiceList(List<Invoice> list) {
        this.invoiceList = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public InvoiceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_invoice, parent, false);
        return new InvoiceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull InvoiceViewHolder holder, int position) {
        Invoice invoice = invoiceList.get(position);
        holder.bind(invoice);

        if (holder.itemView.getAnimation() == null) {
            float density = context.getResources().getDisplayMetrics().density;
            holder.itemView.setAlpha(0f);
            holder.itemView.setTranslationY(14 * density);
            holder.itemView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(180)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
    }

    @Override
    public int getItemCount() {
        return invoiceList.size();
    }

    class InvoiceViewHolder extends RecyclerView.ViewHolder {

        private final ImageView ivImage;
        private final ImageView ivPlaceholder;
        private final TextView tvDateBadge;
        private final ImageButton btnFavorite;
        private final TextView tvSupplier;
        private final TextView tvTitle;
        private final TextView tvAmount;
        private final TextView tvDate;

        InvoiceViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.iv_invoice_image);
            ivPlaceholder = itemView.findViewById(R.id.iv_invoice_placeholder);
            tvDateBadge = itemView.findViewById(R.id.tv_invoice_date_badge);
            btnFavorite = itemView.findViewById(R.id.btn_invoice_favorite);
            tvSupplier = itemView.findViewById(R.id.tv_invoice_supplier);
            tvTitle = itemView.findViewById(R.id.tv_invoice_title);
            tvAmount = itemView.findViewById(R.id.tv_invoice_amount);
            tvDate = itemView.findViewById(R.id.tv_invoice_date);

            itemView.setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && listener != null) {
                    listener.onInvoiceClick(invoiceList.get(pos));
                }
            });

            itemView.setOnLongClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && listener != null) {
                    listener.onInvoiceLongClick(invoiceList.get(pos));
                    return true;
                }
                return false;
            });

            btnFavorite.setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && listener != null) {
                    listener.onInvoiceFavoriteToggle(invoiceList.get(pos));
                }
            });
        }

        void bind(Invoice invoice) {
            tvSupplier.setText(invoice.getSupplierName());

            String subtitle = invoice.getTitle();
            if (invoice.hasCategory()) {
                if (subtitle != null && !subtitle.trim().isEmpty()) {
                    subtitle = invoice.getCategoryName() + " • " + subtitle;
                } else {
                    subtitle = invoice.getCategoryName();
                }
            }
            if (subtitle != null && !subtitle.trim().isEmpty()) {
                tvTitle.setText(subtitle);
                tvTitle.setVisibility(View.VISIBLE);
            } else {
                tvTitle.setVisibility(View.GONE);
            }

            if (invoice.hasAmount()) {
                tvAmount.setText(invoice.getFormattedAmount());
            } else {
                tvAmount.setText(R.string.price_not_specified);
            }

            String date = invoice.getInvoiceDate();
            tvDate.setText(date);
            tvDateBadge.setText(date);

            // Favorite star state
            if (invoice.isFavorite()) {
                btnFavorite.setImageResource(R.drawable.ic_star_filled);
            } else {
                btnFavorite.setImageResource(R.drawable.ic_star_outline);
            }

            // Thumbnail loading
            String imagePath = invoice.getImagePath();
            if (imagePath != null && !imagePath.trim().isEmpty()) {
                File file = new File(imagePath);
                if (file.exists()) {
                    Bitmap thumb = ImageUtils.loadThumbnail(imagePath, 300, 240);
                    if (thumb != null) {
                        ivImage.setImageBitmap(thumb);
                        ivImage.setVisibility(View.VISIBLE);
                        ivPlaceholder.setVisibility(View.GONE);
                    } else {
                        showPlaceholder();
                    }
                } else {
                    showPlaceholder();
                }
            } else {
                showPlaceholder();
            }
        }

        private void showPlaceholder() {
            ivImage.setVisibility(View.INVISIBLE);
            ivPlaceholder.setVisibility(View.VISIBLE);
        }
    }
}
