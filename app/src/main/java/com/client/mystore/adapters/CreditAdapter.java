package com.client.mystore.adapters;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.CreditRecord;
import com.client.mystore.utils.ImageUtils;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.imageview.ShapeableImageView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for displaying Credit and Debt transactions in an organized, compact format.
 */
public class CreditAdapter extends RecyclerView.Adapter<CreditAdapter.CreditViewHolder> {

    public interface OnCreditActionListener {
        void onCreditClick(CreditRecord credit);
        void onEditCredit(CreditRecord credit);
        void onDeleteCredit(CreditRecord credit);
        void onTogglePaid(CreditRecord credit);
        void onCreditFavoriteToggle(CreditRecord credit);
        void onInvoiceClick(CreditRecord credit);
    }

    private final Context context;
    private List<CreditRecord> creditList;
    private final OnCreditActionListener listener;

    public CreditAdapter(Context context, OnCreditActionListener listener) {
        this.context = context;
        this.creditList = new ArrayList<>();
        this.listener = listener;
    }

    public void setCreditList(List<CreditRecord> list) {
        this.creditList = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CreditViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_credit, parent, false);
        return new CreditViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CreditViewHolder holder, int position) {
        CreditRecord credit = creditList.get(position);
        holder.bind(credit);
    }

    @Override
    public int getItemCount() {
        return creditList.size();
    }

    class CreditViewHolder extends RecyclerView.ViewHolder {

        private final MaterialCardView cardCredit;
        private final TextView tvCreditPersonName;
        private final TextView tvCreditTypeBadge;
        private final TextView tvCreditTitle;
        private final TextView tvCreditAmount;
        private final TextView tvCreditStatusBadge;
        private final TextView tvCreditDueDate;
        private final ShapeableImageView ivInvoiceThumb;
        private final ImageButton btnTogglePaid;
        private final ImageButton btnFavorite;
        private final ImageButton btnCreditOptions;

        public CreditViewHolder(@NonNull View itemView) {
            super(itemView);
            cardCredit = itemView.findViewById(R.id.card_credit);
            tvCreditPersonName = itemView.findViewById(R.id.tv_credit_person_name);
            tvCreditTypeBadge = itemView.findViewById(R.id.tv_credit_type_badge);
            tvCreditTitle = itemView.findViewById(R.id.tv_credit_title);
            tvCreditAmount = itemView.findViewById(R.id.tv_credit_amount);
            tvCreditStatusBadge = itemView.findViewById(R.id.tv_credit_status_badge);
            tvCreditDueDate = itemView.findViewById(R.id.tv_credit_due_date);
            ivInvoiceThumb = itemView.findViewById(R.id.iv_invoice_thumb);
            btnTogglePaid = itemView.findViewById(R.id.btn_toggle_paid);
            btnFavorite = itemView.findViewById(R.id.btn_credit_favorite);
            btnCreditOptions = itemView.findViewById(R.id.btn_credit_options);
        }

        public void bind(CreditRecord credit) {
            // 1. Person Name
            String person = credit.getPersonName();
            if (person != null && !person.trim().isEmpty()) {
                tvCreditPersonName.setText(person.trim());
            } else if (credit.getTitle() != null && !credit.getTitle().trim().isEmpty()) {
                tvCreditPersonName.setText(credit.getTitle().trim());
            } else {
                tvCreditPersonName.setText(credit.isLent() ? R.string.credit_lent_title : R.string.credit_borrowed_title);
            }

            // 2. Title / Description
            String title = credit.getTitle();
            if (title != null && !title.trim().isEmpty()) {
                tvCreditTitle.setText(title.trim());
                tvCreditTitle.setVisibility(View.VISIBLE);
            } else if (credit.getCreditDate() != null && !credit.getCreditDate().trim().isEmpty()) {
                tvCreditTitle.setText(context.getString(R.string.credit_date_label) + ": " + credit.getCreditDate());
                tvCreditTitle.setVisibility(View.VISIBLE);
            } else {
                tvCreditTitle.setVisibility(View.GONE);
            }

            // 3. Amount & Credit Type Badge ("كنسالو" vs "عليا")
            tvCreditAmount.setText(credit.getFormattedAmount());

            GradientDrawable typeBadgeBg = new GradientDrawable();
            typeBadgeBg.setCornerRadius(12f);

            if (credit.isLent()) {
                // Lent = Money receivable (Green)
                tvCreditTypeBadge.setText("كنسالو");
                tvCreditTypeBadge.setTextColor(Color.parseColor("#10B981"));
                typeBadgeBg.setColor(Color.parseColor("#1A10B981"));
                tvCreditAmount.setTextColor(Color.parseColor("#10B981"));
            } else {
                // Borrowed = Money payable (Amber)
                tvCreditTypeBadge.setText("عليا");
                tvCreditTypeBadge.setTextColor(Color.parseColor("#D97706"));
                typeBadgeBg.setColor(Color.parseColor("#1AD97706"));
                tvCreditAmount.setTextColor(Color.parseColor("#D97706"));
            }
            tvCreditTypeBadge.setBackground(typeBadgeBg);

            // 4. Payment Status Badge ("تم السداد" vs "غير مسدد")
            GradientDrawable statusBadgeBg = new GradientDrawable();
            statusBadgeBg.setCornerRadius(12f);

            if (credit.isPaid()) {
                tvCreditStatusBadge.setText(R.string.credit_paid);
                tvCreditStatusBadge.setTextColor(Color.parseColor("#10B981"));
                statusBadgeBg.setColor(Color.parseColor("#1A10B981"));
                btnTogglePaid.setColorFilter(Color.parseColor("#10B981"));
                btnTogglePaid.setImageResource(R.drawable.ic_check);
            } else {
                tvCreditStatusBadge.setText(R.string.credit_unpaid);
                tvCreditStatusBadge.setTextColor(Color.parseColor("#EF4444"));
                statusBadgeBg.setColor(Color.parseColor("#1AEF4444"));
                btnTogglePaid.setColorFilter(ContextCompat.getColor(context, R.color.text_secondary));
                btnTogglePaid.setImageResource(R.drawable.ic_check);
            }
            tvCreditStatusBadge.setBackground(statusBadgeBg);

            // 5. Due Date Indicator
            if (credit.hasDueDate()) {
                if (credit.isOverdue()) {
                    tvCreditDueDate.setText(context.getString(R.string.due_date_overdue) + ": " + credit.getDueDate());
                    tvCreditDueDate.setTextColor(Color.parseColor("#EF4444"));
                } else if (credit.isDueToday()) {
                    tvCreditDueDate.setText(R.string.due_date_today);
                    tvCreditDueDate.setTextColor(Color.parseColor("#D97706"));
                } else {
                    tvCreditDueDate.setText(String.format(context.getString(R.string.due_date_future), credit.getDueDate()));
                    tvCreditDueDate.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
                }
            } else {
                tvCreditDueDate.setText(R.string.no_due_date);
                tvCreditDueDate.setTextColor(ContextCompat.getColor(context, R.color.text_tertiary));
            }

            // 6. Invoice Attachment Thumbnail
            if (credit.hasInvoice()) {
                ivInvoiceThumb.setVisibility(View.VISIBLE);
                File file = new File(credit.getInvoiceImagePath());
                if (file.exists()) {
                    Bitmap bmp = ImageUtils.loadThumbnail(credit.getInvoiceImagePath(), 80, 80);
                    if (bmp != null) {
                        ivInvoiceThumb.setImageBitmap(bmp);
                    } else {
                        ivInvoiceThumb.setImageResource(R.drawable.ic_receipt);
                    }
                } else {
                    ivInvoiceThumb.setImageResource(R.drawable.ic_receipt);
                }
                ivInvoiceThumb.setOnClickListener(v -> {
                    if (listener != null) listener.onInvoiceClick(credit);
                });
            } else {
                ivInvoiceThumb.setVisibility(View.GONE);
            }

            // 7. Action Listeners
            cardCredit.setOnClickListener(v -> {
                if (listener != null) listener.onCreditClick(credit);
            });

            btnTogglePaid.setOnClickListener(v -> {
                if (listener != null) listener.onTogglePaid(credit);
            });

            if (credit.isFavorite()) {
                btnFavorite.setImageResource(R.drawable.ic_star_filled);
            } else {
                btnFavorite.setImageResource(R.drawable.ic_star_outline);
            }
            btnFavorite.setOnClickListener(v -> {
                if (listener != null) listener.onCreditFavoriteToggle(credit);
            });

            btnCreditOptions.setOnClickListener(v -> showCreditOptionsDialog(credit));
        }

        private void showCreditOptionsDialog(CreditRecord credit) {
            String togglePaidOption = credit.isPaid()
                    ? context.getString(R.string.mark_as_unpaid)
                    : context.getString(R.string.mark_as_paid);

            CharSequence[] options = new CharSequence[]{
                    context.getString(R.string.edit),
                    togglePaidOption,
                    context.getString(R.string.delete)
            };

            new MaterialAlertDialogBuilder(context)
                    .setTitle(credit.getPersonName())
                    .setItems(options, (dialog, which) -> {
                        if (which == 0) {
                            if (listener != null) listener.onEditCredit(credit);
                        } else if (which == 1) {
                            if (listener != null) listener.onTogglePaid(credit);
                        } else if (which == 2) {
                            if (listener != null) listener.onDeleteCredit(credit);
                        }
                    })
                    .show();
        }
    }
}
