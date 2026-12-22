package com.client.mystore.poster.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.BaseActivity;
import com.client.mystore.R;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.Product;
import com.client.mystore.poster.model.PosterStyleCatalog;

/**
 * Visual gallery of 15+ distinct promotional poster styles.
 */
public class PosterTemplateGalleryActivity extends BaseActivity {

    public static final String EXTRA_PRODUCT_ID = "extra_product_id";
    public static final String EXTRA_SELECTED_STYLE_ID = "extra_selected_style_id";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_poster_template_gallery);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        long productId = getIntent().getLongExtra(EXTRA_PRODUCT_ID, -1L);
        Product product = productId > 0 ? DatabaseHelper.getInstance(this).getProductById(productId) : null;

        RecyclerView rv = findViewById(R.id.rv_poster_templates);
        rv.setLayoutManager(new GridLayoutManager(this, 2));
        rv.setAdapter(new PosterTemplateAdapter(this, PosterStyleCatalog.getAll(), product, style -> {
            Intent data = new Intent();
            data.putExtra(EXTRA_SELECTED_STYLE_ID, style.id);
            setResult(RESULT_OK, data);
            finish();
        }));
    }
}
