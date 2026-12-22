package com.client.mystore;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.client.mystore.database.TaxInvoiceDao;
import com.client.mystore.models.CustomerFinancialSummary;
import com.client.mystore.models.CustomerPayment;
import com.client.mystore.models.SalesInvoice;
import com.client.mystore.models.TaxCustomer;
import com.client.mystore.models.TaxInvoice;
import com.google.android.material.card.MaterialCardView;

import java.util.Locale;

/**
 * Displays a customer's financial summary (Total Invoiced, Paid, Outstanding, Count)
 * and interactive invoice & payment history.
 */
public class CustomerDetailsActivity extends BaseActivity {

    public static final String EXTRA_CUSTOMER_ID = "extra_customer_id";

    private long customerId;
    private TaxInvoiceDao taxInvoiceDao;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_details);

        customerId = getIntent() != null ? getIntent().getLongExtra(EXTRA_CUSTOMER_ID, -1) : -1;
        taxInvoiceDao = new TaxInvoiceDao(this);

        findViewById(R.id.btn_cust_det_back).setOnClickListener(v -> finish());
        bindSummary();
    }

    @Override
    protected void onResume() {
        super.onResume();
        bindSummary();
    }

    private void bindSummary() {
        CustomerFinancialSummary summary = taxInvoiceDao.getCustomerFinancialSummary(customerId);
        TaxCustomer cust = summary.getCustomer();
        if (cust == null) {
            finish();
            return;
        }

        TextView tvName = findViewById(R.id.tv_cust_det_name);
        TextView tvMeta = findViewById(R.id.tv_cust_det_meta);
        TextView tvInvoiced = findViewById(R.id.tv_cust_total_invoiced);
        TextView tvPaid = findViewById(R.id.tv_cust_total_paid);
        TextView tvOutstanding = findViewById(R.id.tv_cust_outstanding);
        TextView tvInvCount = findViewById(R.id.tv_cust_inv_count);
        LinearLayout container = findViewById(R.id.container_cust_history);
        TextView tvEmpty = findViewById(R.id.tv_cust_history_empty);

        tvName.setText(cust.getName());
        StringBuilder meta = new StringBuilder();
        if (!cust.getPhone().isEmpty()) meta.append(cust.getPhone());
        if (!cust.getAddress().isEmpty()) {
            if (meta.length() > 0) meta.append(" • ");
            meta.append(cust.getAddress());
        }
        if (!cust.getEmail().isEmpty()) {
            if (meta.length() > 0) meta.append(" • ");
            meta.append(cust.getEmail());
        }
        tvMeta.setText(meta.toString());
        tvMeta.setVisibility(meta.length() > 0 ? View.VISIBLE : View.GONE);

        String currency = "DH";
        tvInvoiced.setText(String.format(Locale.US, "%.2f %s", summary.getTotalInvoiced(), currency));
        tvPaid.setText(String.format(Locale.US, "%.2f %s", summary.getTotalPaid(), currency));
        tvOutstanding.setText(String.format(Locale.US, "%.2f %s", summary.getOutstandingBalance(), currency));
        tvInvCount.setText(String.valueOf(summary.getInvoiceCount()));

        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (TaxInvoice inv : summary.getTaxInvoices()) {
            MaterialCardView card = buildHistoryCard(inflater,
                    inv.getInvoiceNumber(),
                    inv.getInvoiceDate(),
                    String.format(Locale.US, "%.2f %s", inv.getTotalTtc(), currency),
                    inv.getPaymentStatus(),
                    v -> {
                        Intent intent = new Intent(this, TaxInvoiceDetailsActivity.class);
                        intent.putExtra(TaxInvoiceDetailsActivity.EXTRA_TAX_INVOICE_ID, inv.getId());
                        startActivity(intent);
                    });
            container.addView(card);
        }

        for (SalesInvoice si : summary.getSalesReceipts()) {
            String status = SalesInvoice.DOC_TYPE_DELIVERY_NOTE.equals(si.getDocType())
                    ? "" : si.getStatus();
            MaterialCardView card = buildHistoryCard(inflater,
                    si.getInvoiceNumber(),
                    si.getCreatedAtLabel(),
                    String.format(Locale.US, "%.2f %s", si.getAmountPaid() > 0 ? si.getAmountPaid() : si.getTotalNet(), currency),
                    status,
                    v -> {
                        Intent intent = new Intent(this, SalesInvoiceDetailsActivity.class);
                        intent.putExtra(SalesInvoiceDetailsActivity.EXTRA_SALES_INVOICE_ID, si.getId());
                        startActivity(intent);
                    });
            container.addView(card);
        }

        for (CustomerPayment cp : summary.getPayments()) {
            if (cp.getSalesInvoiceId() > 0) continue; // already listed above via SalesReceipts
            MaterialCardView card = buildHistoryCard(inflater,
                    cp.getReceiptNumber().isEmpty() ? ("#" + cp.getId()) : cp.getReceiptNumber(),
                    cp.getPaymentDate(),
                    String.format(Locale.US, "%.2f %s", cp.getAmount(), currency),
                    TaxInvoice.STATUS_PAID,
                    null);
            container.addView(card);
        }

        tvEmpty.setVisibility(container.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private MaterialCardView buildHistoryCard(LayoutInflater inflater, String title, String date,
                                              String amount, String status, View.OnClickListener clickListener) {
        MaterialCardView card = (MaterialCardView) inflater.inflate(
                R.layout.item_tax_customer_picker, findViewById(R.id.container_cust_history), false);
        TextView tvTitle = card.findViewById(R.id.tv_picker_cust_name);
        TextView tvSub = card.findViewById(R.id.tv_picker_cust_meta);
        View btnHist = card.findViewById(R.id.btn_picker_cust_history);
        btnHist.setVisibility(View.GONE);

        StringBuilder line = new StringBuilder(title);
        if (date != null && !date.isEmpty()) line.append(" • ").append(date);
        tvTitle.setText(line.toString());

        String statusLabel = "";
        if (TaxInvoice.STATUS_PAID.equals(status)) statusLabel = getString(R.string.pay_status_paid);
        else if (TaxInvoice.STATUS_PARTIAL.equals(status)) statusLabel = getString(R.string.pay_status_partial);
        else if (TaxInvoice.STATUS_UNPAID.equals(status)) statusLabel = getString(R.string.pay_status_unpaid);

        tvSub.setText(statusLabel.isEmpty() ? amount : (amount + " • " + statusLabel));
        if (clickListener != null) {
            card.setOnClickListener(clickListener);
        } else {
            card.setClickable(false);
        }
        return card;
    }
}
