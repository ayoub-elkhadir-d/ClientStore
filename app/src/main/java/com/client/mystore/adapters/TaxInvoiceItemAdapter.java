package com.client.mystore.adapters;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.models.TaxInvoiceItem;

import java.util.List;
import java.util.Locale;

/**
 * Editable line-item adapter for Tax Invoices (Facture avec TVA).
 * Supports direct numeric quantity editing, +/- shortcuts, unit, unit price,
 * per-line discount (DH / %), per-line VAT rate or exempt status, and removal.
 */
public class TaxInvoiceItemAdapter extends RecyclerView.Adapter<TaxInvoiceItemAdapter.VH> {

    public interface OnLinesChangedListener {
        void onLinesChanged();
    }

    private final List<TaxInvoiceItem> items;
    private final OnLinesChangedListener listener;

    public TaxInvoiceItemAdapter(List<TaxInvoiceItem> items, OnLinesChangedListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_tax_invoice_line, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        TaxInvoiceItem item = items.get(position);
        h.isBinding = true;

        h.etDesignation.setText(item.getDesignation());
        h.etQty.setText(formatNumber(item.getQuantity()));
        h.etUnit.setText(item.getUnit());
        h.etPrice.setText(item.getUnitPrice() > 0 ? String.format(Locale.US, "%.2f", item.getUnitPrice()) : "");
        h.etDiscount.setText(item.getDiscountValue() > 0 ? formatNumber(item.getDiscountValue()) : "");
        h.btnDiscType.setText(TaxInvoiceItem.DISCOUNT_PERCENT.equals(item.getDiscountType()) ? "%" : "DH");
        h.btnVat.setText(item.isExempt()
                ? h.itemView.getContext().getString(R.string.tax_form_vat_exempt)
                : formatVatLabel(item.getVatRate()));
        h.tvLineTotal.setText(String.format(Locale.US, "%.2f DH", item.getLineNetHt()));

        h.isBinding = false;

        h.btnMinus.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            TaxInvoiceItem cur = items.get(pos);
            double next = Math.max(0.0, cur.getQuantity() - 1.0);
            cur.setQuantity(next);
            h.isBinding = true;
            h.etQty.setText(formatNumber(next));
            h.isBinding = false;
            notifyChange();
            h.tvLineTotal.setText(String.format(Locale.US, "%.2f DH", cur.getLineNetHt()));
        });

        h.btnPlus.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            TaxInvoiceItem cur = items.get(pos);
            double next = cur.getQuantity() + 1.0;
            cur.setQuantity(next);
            h.isBinding = true;
            h.etQty.setText(formatNumber(next));
            h.isBinding = false;
            notifyChange();
            h.tvLineTotal.setText(String.format(Locale.US, "%.2f DH", cur.getLineNetHt()));
        });

        h.btnDiscType.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            TaxInvoiceItem cur = items.get(pos);
            boolean toPercent = !TaxInvoiceItem.DISCOUNT_PERCENT.equals(cur.getDiscountType());
            cur.setDiscountType(toPercent ? TaxInvoiceItem.DISCOUNT_PERCENT : TaxInvoiceItem.DISCOUNT_FIXED);
            h.btnDiscType.setText(toPercent ? "%" : "DH");
            notifyChange();
            h.tvLineTotal.setText(String.format(Locale.US, "%.2f DH", cur.getLineNetHt()));
        });

        h.btnVat.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            TaxInvoiceItem curItem = items.get(pos);
            int[] rates = {20, 14, 10, 7, 0, -1, -2};
            String exemptLabel = v.getContext().getString(R.string.tax_form_vat_exempt);
            String customLabel = v.getContext().getString(R.string.tax_form_vat_custom);
            String[] labels = {"TVA 20%", "TVA 14%", "TVA 10%", "TVA 7%", "TVA 0%", exemptLabel, customLabel};
            int selectedRate = curItem.isExempt() ? -1 : (int) Math.round(curItem.getVatRate());
            java.util.List<com.client.mystore.utils.CustomSelectPopup.Option> opts = new java.util.ArrayList<>();
            for (int i = 0; i < rates.length; i++) {
                opts.add(new com.client.mystore.utils.CustomSelectPopup.Option(
                        rates[i], labels[i], "", R.drawable.ic_receipt));
            }
            com.client.mystore.utils.CustomSelectPopup.show(
                    v, v.getContext().getString(R.string.tax_form_vat_rate_title), opts, selectedRate, false, opt -> {
                        int p = h.getAdapterPosition();
                        if (p == RecyclerView.NO_POSITION) return;
                        TaxInvoiceItem cur = items.get(p);
                        if (opt.index == -2) {
                            showCustomVatDialog(v.getContext(), cur, h);
                            return;
                        }
                        if (opt.index == -1) {
                            cur.setExempt(true);
                            cur.setVatRate(0.0);
                            h.btnVat.setText(exemptLabel);
                        } else {
                            cur.setExempt(false);
                            cur.setVatRate(opt.index);
                            h.btnVat.setText(formatVatLabel(opt.index));
                        }
                        notifyChange();
                        h.tvLineTotal.setText(String.format(Locale.US, "%.2f DH", cur.getLineNetHt()));
                    });
        });

        h.btnRemove.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            items.remove(pos);
            notifyItemRemoved(pos);
            notifyChange();
        });

        h.bindWatchers(items, this::notifyChange);
    }

    private void notifyChange() {
        if (listener != null) listener.onLinesChanged();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static String formatNumber(double v) {
        if (Math.abs(v - Math.round(v)) < 0.001) {
            return String.valueOf(Math.round(v));
        }
        return String.format(Locale.US, "%.2f", v);
    }

    private static String formatVatLabel(double rate) {
        if (Math.abs(rate - Math.rint(rate)) < 0.001) {
            return String.format(Locale.US, "TVA %.0f%%", rate);
        }
        return String.format(Locale.US, "TVA %s%%", new java.text.DecimalFormat("0.##",
                java.text.DecimalFormatSymbols.getInstance(Locale.US)).format(rate));
    }

    private void showCustomVatDialog(android.content.Context ctx, TaxInvoiceItem cur, VH h) {
        EditText input = new EditText(ctx);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setText(formatNumber(cur.getVatRate()));
        input.setSelection(input.getText().length());
        int pad = Math.round(18 * ctx.getResources().getDisplayMetrics().density);
        android.widget.FrameLayout box = new android.widget.FrameLayout(ctx);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);

        new androidx.appcompat.app.AlertDialog.Builder(ctx)
                .setTitle(R.string.tax_form_vat_custom_title)
                .setView(box)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String raw = input.getText() != null ? input.getText().toString().trim().replace(",", ".") : "";
                    try {
                        double rate = Double.parseDouble(raw);
                        if (Double.isNaN(rate) || Double.isInfinite(rate) || rate < 0.0) {
                            android.widget.Toast.makeText(ctx, R.string.tax_form_vat_custom_error,
                                    android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        cur.setExempt(false);
                        cur.setVatRate(rate);
                        h.btnVat.setText(formatVatLabel(rate));
                        notifyChange();
                        h.tvLineTotal.setText(String.format(Locale.US, "%.2f DH", cur.getLineNetHt()));
                    } catch (NumberFormatException e) {
                        android.widget.Toast.makeText(ctx, R.string.tax_form_vat_custom_error,
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    static class VH extends RecyclerView.ViewHolder {
        final EditText etDesignation, etQty, etUnit, etPrice, etDiscount;
        final ImageButton btnMinus, btnPlus, btnRemove;
        final TextView btnDiscType, btnVat, tvLineTotal;
        boolean isBinding = false;
        private boolean watchersAttached = false;

        VH(@NonNull View itemView) {
            super(itemView);
            etDesignation = itemView.findViewById(R.id.et_line_designation);
            etQty = itemView.findViewById(R.id.et_line_qty);
            etUnit = itemView.findViewById(R.id.et_line_unit);
            etPrice = itemView.findViewById(R.id.et_line_price);
            etDiscount = itemView.findViewById(R.id.et_line_discount);
            btnMinus = itemView.findViewById(R.id.btn_line_qty_minus);
            btnPlus = itemView.findViewById(R.id.btn_line_qty_plus);
            btnRemove = itemView.findViewById(R.id.btn_line_remove);
            btnDiscType = itemView.findViewById(R.id.btn_line_disc_type);
            btnVat = itemView.findViewById(R.id.btn_line_vat);
            tvLineTotal = itemView.findViewById(R.id.tv_line_total);
        }

        void bindWatchers(List<TaxInvoiceItem> items, Runnable onChanged) {
            if (watchersAttached) return;
            watchersAttached = true;

            etDesignation.addTextChangedListener(new SimpleWatcher(() -> {
                if (isBinding) return;
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    items.get(pos).setDesignation(etDesignation.getText().toString());
                }
            }));

            etUnit.addTextChangedListener(new SimpleWatcher(() -> {
                if (isBinding) return;
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    items.get(pos).setUnit(etUnit.getText().toString());
                }
            }));

            etQty.addTextChangedListener(new SimpleWatcher(() -> {
                if (isBinding) return;
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    TaxInvoiceItem cur = items.get(pos);
                    cur.setQuantity(parseDouble(etQty.getText().toString()));
                    onChanged.run();
                    tvLineTotal.setText(String.format(Locale.US, "%.2f DH", cur.getLineNetHt()));
                }
            }));

            etPrice.addTextChangedListener(new SimpleWatcher(() -> {
                if (isBinding) return;
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    TaxInvoiceItem cur = items.get(pos);
                    cur.setUnitPrice(parseDouble(etPrice.getText().toString()));
                    onChanged.run();
                    tvLineTotal.setText(String.format(Locale.US, "%.2f DH", cur.getLineNetHt()));
                }
            }));

            etDiscount.addTextChangedListener(new SimpleWatcher(() -> {
                if (isBinding) return;
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    TaxInvoiceItem cur = items.get(pos);
                    cur.setDiscountValue(parseDouble(etDiscount.getText().toString()));
                    onChanged.run();
                    tvLineTotal.setText(String.format(Locale.US, "%.2f DH", cur.getLineNetHt()));
                }
            }));
        }

        private static double parseDouble(String s) {
            try {
                if (s == null || s.trim().isEmpty()) return 0.0;
                return Double.parseDouble(s.trim().replace(",", "."));
            } catch (NumberFormatException e) {
                return 0.0;
            }
        }
    }

    private static class SimpleWatcher implements TextWatcher {
        private final Runnable callback;

        SimpleWatcher(Runnable callback) {
            this.callback = callback;
        }

        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
        @Override public void afterTextChanged(Editable s) {
            callback.run();
        }
    }
}
