package com.client.mystore;

import android.os.Bundle;
import android.view.View;

public class TaxInvoicePlaceholderActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tax_invoice_placeholder);

        View btnBack = findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }
        View btnPlaceholderBack = findViewById(R.id.btn_placeholder_back);
        if (btnPlaceholderBack != null) {
            btnPlaceholderBack.setOnClickListener(v -> finish());
        }
    }
}
