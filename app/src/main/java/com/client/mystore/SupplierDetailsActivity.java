package com.client.mystore;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.adapters.SupplierPurchaseAdapter;
import com.client.mystore.adapters.SupplierTransactionAdapter;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.database.SupplierDao;
import com.client.mystore.database.SupplierPurchaseDao;
import com.client.mystore.models.Product;
import com.client.mystore.models.Supplier;
import com.client.mystore.models.SupplierPurchase;
import com.client.mystore.models.SupplierTransaction;
import com.client.mystore.utils.ImageUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Redesigned Supplier Details Financial Dashboard, Linked Products, Purchase History, and Payment Ledger.
 */
public class SupplierDetailsActivity extends BaseActivity {

    public static final String EXTRA_SUPPLIER_ID = "extra_supplier_id";
    private static final int PREVIEW_LIMIT = 5;

    private long supplierId = -1;
    private DatabaseHelper databaseHelper;
    private SupplierDao supplierDao;
    private SupplierPurchaseDao purchaseDao;
    private Supplier supplier;

    private TextView tvAvatar, tvName, tvCompany, tvPhone, tvPaymentModePill;
    private TextView tvHeroStatusPill, tvHeroModePill;
    private View btnCall, dividerPhone;
    private TextView tvKpiGoods, tvKpiPaid, tvKpiRemaining, tvKpiProducts;
    private TextView tvKpiSuppliedQty, tvKpiSoldQty, tvKpiUnsoldQty, tvKpiPayable;
    private TextView tvNoProducts, tvNoPurchases, tvNoTransactions;
    private TextView tvViewAllProducts, tvViewAllPurchases, tvViewAllPayments;
    private RecyclerView rvProducts, rvPurchases, rvTransactions;
    private SupplierPurchaseAdapter purchaseAdapter;
    private SupplierTransactionAdapter txAdapter;

    private boolean showAllProducts = false;
    private boolean showAllPurchases = false;
    private boolean showAllPayments = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;

        setContentView(R.layout.activity_supplier_details);
        databaseHelper = DatabaseHelper.getInstance(this);
        supplierDao = new SupplierDao(this);
        purchaseDao = new SupplierPurchaseDao(this);

        if (getIntent() != null) {
            supplierId = getIntent().getLongExtra(EXTRA_SUPPLIER_ID, -1);
        }
        if (supplierId <= 0) {
            finish();
            return;
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_sup_add_stock).setOnClickListener(v -> {
            Intent intent = new Intent(this, AddStockPurchaseActivity.class);
            intent.putExtra(AddStockPurchaseActivity.EXTRA_SUPPLIER_ID, supplierId);
            startActivity(intent);
        });
        findViewById(R.id.btn_supplier_pay).setOnClickListener(v -> {
            Intent intent = new Intent(this, RecordSupplierPaymentActivity.class);
            intent.putExtra(RecordSupplierPaymentActivity.EXTRA_SUPPLIER_ID, supplierId);
            startActivity(intent);
        });

        tvAvatar = findViewById(R.id.tv_sup_hero_avatar);
        tvName = findViewById(R.id.tv_sup_hero_name);
        tvCompany = findViewById(R.id.tv_sup_hero_company);
        tvPhone = findViewById(R.id.tv_sup_hero_phone);
        tvHeroStatusPill = findViewById(R.id.tv_sup_hero_status_pill);
        tvHeroModePill = findViewById(R.id.tv_sup_hero_mode_pill);
        btnCall = findViewById(R.id.btn_sup_hero_call);
        dividerPhone = findViewById(R.id.divider_sup_hero_phone);
        tvPaymentModePill = findViewById(R.id.tv_sup_payment_mode_pill);

        tvKpiGoods = findViewById(R.id.tv_sup_kpi_goods);
        tvKpiPaid = findViewById(R.id.tv_sup_kpi_paid);
        tvKpiRemaining = findViewById(R.id.tv_sup_kpi_remaining);
        tvKpiProducts = findViewById(R.id.tv_sup_kpi_products);
        tvKpiSuppliedQty = findViewById(R.id.tv_sup_kpi_supplied_qty);
        tvKpiSoldQty = findViewById(R.id.tv_sup_kpi_sold_qty);
        tvKpiUnsoldQty = findViewById(R.id.tv_sup_kpi_unsold_qty);
        tvKpiPayable = findViewById(R.id.tv_sup_kpi_payable);

        tvNoProducts = findViewById(R.id.tv_sup_no_products);
        tvNoPurchases = findViewById(R.id.tv_sup_no_purchases);
        tvNoTransactions = findViewById(R.id.tv_sup_no_transactions);

        tvViewAllProducts = findViewById(R.id.tv_sup_view_all_products);
        tvViewAllPurchases = findViewById(R.id.tv_sup_view_all_purchases);
        tvViewAllPayments = findViewById(R.id.tv_sup_view_all_payments);

        rvProducts = findViewById(R.id.rv_supplier_products);
        rvProducts.setLayoutManager(new LinearLayoutManager(this));

        rvPurchases = findViewById(R.id.rv_supplier_purchases);
        rvPurchases.setLayoutManager(new LinearLayoutManager(this));
        purchaseAdapter = new SupplierPurchaseAdapter(this);
        rvPurchases.setAdapter(purchaseAdapter);

        rvTransactions = findViewById(R.id.rv_supplier_transactions);
        rvTransactions.setLayoutManager(new LinearLayoutManager(this));
        txAdapter = new SupplierTransactionAdapter(this, tx -> {
            if (tx.hasReceiptImage()) {
                Intent intent = new Intent(this, ImageViewerActivity.class);
                ArrayList<String> paths = new ArrayList<>();
                paths.add(tx.getReceiptImagePath());
                intent.putStringArrayListExtra(ImageViewerActivity.EXTRA_IMAGE_PATHS, paths);
                intent.putExtra(ImageViewerActivity.EXTRA_INITIAL_POSITION, 0);
                startActivity(intent);
            }
        });
        rvTransactions.setAdapter(txAdapter);

        if (btnCall != null) {
            btnCall.setOnClickListener(v -> {
                if (supplier != null && !supplier.getPhone().trim().isEmpty()) {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + supplier.getPhone())));
                }
            });
        }

        if (tvViewAllProducts != null) {
            tvViewAllProducts.setOnClickListener(v -> {
                showAllProducts = !showAllProducts;
                loadData();
            });
        }
        if (tvViewAllPurchases != null) {
            tvViewAllPurchases.setOnClickListener(v -> {
                showAllPurchases = !showAllPurchases;
                loadData();
            });
        }
        if (tvViewAllPayments != null) {
            tvViewAllPayments.setOnClickListener(v -> {
                showAllPayments = !showAllPayments;
                loadData();
            });
        }

        loadData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    private void loadData() {
        supplier = supplierDao.getSupplierById(supplierId);
        if (supplier == null) {
            finish();
            return;
        }

        tvAvatar.setText(supplier.getAvatarInitial());
        tvName.setText(supplier.getFullName().isEmpty() ? supplier.getCompanyName() : supplier.getFullName());
        String comp = supplier.getCompanyName();
        if (!supplier.getAddress().isEmpty()) {
            comp = comp.isEmpty() ? supplier.getAddress() : (comp + " • " + supplier.getAddress());
        }
        if (!comp.isEmpty()) {
            tvCompany.setText(comp);
            tvCompany.setVisibility(View.VISIBLE);
        } else {
            tvCompany.setVisibility(View.GONE);
        }

        boolean hasPhone = !supplier.getPhone().trim().isEmpty();
        tvPhone.setText(supplier.getPhone());
        tvPhone.setVisibility(hasPhone ? View.VISIBLE : View.GONE);
        if (btnCall != null) btnCall.setVisibility(hasPhone ? View.VISIBLE : View.GONE);
        if (dividerPhone != null) dividerPhone.setVisibility(hasPhone ? View.VISIBLE : View.GONE);

        String modeLabel = supplier.isDeferredOnSale() ? "دفع بعد البيع" : "دفع فوري";
        if (tvHeroModePill != null) tvHeroModePill.setText(modeLabel);
        if (tvPaymentModePill != null) tvPaymentModePill.setText(modeLabel);

        if (tvHeroStatusPill != null) {
            String status = supplier.getPaymentStatus();
            if (Supplier.STATUS_PAID.equals(status)) {
                tvHeroStatusPill.setText(R.string.supplier_status_paid);
                tvHeroStatusPill.setBackgroundResource(R.drawable.bg_status_pill_success);
                tvHeroStatusPill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_secondary_container));
            } else if (Supplier.STATUS_PARTIAL.equals(status)) {
                tvHeroStatusPill.setText(R.string.supplier_status_partial);
                tvHeroStatusPill.setBackgroundResource(R.drawable.bg_status_pill_warning);
                tvHeroStatusPill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_tertiary_container));
            } else {
                tvHeroStatusPill.setText(R.string.supplier_status_unpaid);
                tvHeroStatusPill.setBackgroundResource(R.drawable.bg_status_pill_error);
                tvHeroStatusPill.setTextColor(ContextCompat.getColor(this, R.color.stitch_on_error_container));
            }
        }

        tvKpiGoods.setText(formatMoney(supplier.getTotalPurchaseValue()));
        tvKpiPaid.setText(formatMoney(supplier.getTotalPaid()));
        tvKpiRemaining.setText(formatMoney(supplier.getOutstandingBalance()));
        tvKpiProducts.setText(String.valueOf(supplier.getLinkedProductsCount()));

        if (tvKpiSuppliedQty != null) tvKpiSuppliedQty.setText(String.valueOf(supplier.getTotalSuppliedQty()));
        if (tvKpiSoldQty != null) tvKpiSoldQty.setText(String.valueOf(supplier.getTotalSoldQty()));
        if (tvKpiUnsoldQty != null) tvKpiUnsoldQty.setText(String.valueOf(supplier.getTotalUnsoldQty()));
        if (tvKpiPayable != null) {
            tvKpiPayable.setText(formatMoney(supplier.getOutstandingBalance()));
        }

        // Purchases (dedicated section)
        List<SupplierPurchase> allPurchases = purchaseDao.getPurchasesForSupplier(supplierId);
        Map<Long, SupplierProductStats> statsByProduct = new HashMap<>();
        Set<Long> purchasedProdIds = new HashSet<>();
        for (SupplierPurchase sp : allPurchases) {
            purchasedProdIds.add(sp.getProductId());
            SupplierProductStats st = statsByProduct.get(sp.getProductId());
            if (st == null) {
                st = new SupplierProductStats();
                st.latestUnitCost = sp.getUnitCost();
                statsByProduct.put(sp.getProductId(), st);
            }
            st.suppliedQty += sp.getSuppliedQty();
            st.soldQty += sp.getSoldQty();
            st.remainingQty += sp.getRemainingQty();
            st.remainingPayable += sp.getRemainingPayable();
        }

        if (tvViewAllPurchases != null) {
            boolean hasMorePurchases = allPurchases.size() > PREVIEW_LIMIT;
            tvViewAllPurchases.setVisibility(hasMorePurchases ? View.VISIBLE : View.GONE);
            tvViewAllPurchases.setText(showAllPurchases ? R.string.details_show_less : R.string.details_show_more);
        }
        List<SupplierPurchase> shownPurchases = (!showAllPurchases && allPurchases.size() > PREVIEW_LIMIT)
                ? allPurchases.subList(0, PREVIEW_LIMIT)
                : allPurchases;
        purchaseAdapter.setPurchases(shownPurchases);
        if (tvNoPurchases != null) {
            tvNoPurchases.setVisibility(allPurchases.isEmpty() ? View.VISIBLE : View.GONE);
        }

        // Products supplied by this supplier
        List<Product> allProducts = databaseHelper.searchProducts(null, 0, false);
        List<Product> linked = new ArrayList<>();
        for (Product p : allProducts) {
            if ((p.getSupplierId() != null && p.getSupplierId() == supplierId)
                    || purchasedProdIds.contains(p.getId())) {
                linked.add(p);
            }
        }
        if (tvViewAllProducts != null) {
            boolean hasMoreProds = linked.size() > PREVIEW_LIMIT;
            tvViewAllProducts.setVisibility(hasMoreProds ? View.VISIBLE : View.GONE);
            tvViewAllProducts.setText(showAllProducts ? R.string.details_show_less : R.string.details_show_more);
        }
        List<Product> shownProducts = (!showAllProducts && linked.size() > PREVIEW_LIMIT)
                ? linked.subList(0, PREVIEW_LIMIT)
                : linked;
        rvProducts.setAdapter(new LinkedProductAdapter(shownProducts, statsByProduct));
        tvNoProducts.setVisibility(linked.isEmpty() ? View.VISIBLE : View.GONE);

        // Payment history (separate section)
        List<SupplierTransaction> allPayments = supplierDao.getSupplierTransactions(supplierId, SupplierTransaction.TYPE_PAYMENT);
        if (tvViewAllPayments != null) {
            boolean hasMorePayments = allPayments.size() > PREVIEW_LIMIT;
            tvViewAllPayments.setVisibility(hasMorePayments ? View.VISIBLE : View.GONE);
            tvViewAllPayments.setText(showAllPayments ? R.string.details_show_less : R.string.details_show_more);
        }
        List<SupplierTransaction> shownPayments = (!showAllPayments && allPayments.size() > PREVIEW_LIMIT)
                ? allPayments.subList(0, PREVIEW_LIMIT)
                : allPayments;
        txAdapter.setTransactions(shownPayments);
        tvNoTransactions.setVisibility(allPayments.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String formatMoney(double val) {
        if (Math.abs(val - Math.round(val)) < 0.005) {
            return String.format(Locale.US, "%,d د.م", Math.round(val));
        }
        return String.format(Locale.US, "%,.2f د.م", val);
    }

    private static class SupplierProductStats {
        int suppliedQty;
        int soldQty;
        int remainingQty;
        double latestUnitCost;
        double remainingPayable;
    }

    private class LinkedProductAdapter extends RecyclerView.Adapter<LinkedProductAdapter.VH> {
        private final List<Product> products;
        private final Map<Long, SupplierProductStats> statsMap;

        LinkedProductAdapter(List<Product> products, Map<Long, SupplierProductStats> statsMap) {
            this.products = products;
            this.statsMap = statsMap;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_supplier_product, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Product p = products.get(position);
            h.tvName.setText(p.getName());

            SupplierProductStats st = statsMap.get(p.getId());
            double unitCost = (st != null && st.latestUnitCost > 0) ? st.latestUnitCost : p.getPurchasePrice();
            h.tvPrice.setText(String.format(Locale.US, "سعر الشراء: %.2f د.م", unitCost));

            if (st != null) {
                h.tvSupplied.setText(String.valueOf(st.suppliedQty));
                h.tvSold.setText(String.valueOf(st.soldQty));
                h.tvRemaining.setText(String.valueOf(st.remainingQty));
            } else {
                h.tvSupplied.setText("0");
                h.tvSold.setText("0");
                h.tvRemaining.setText(String.valueOf(p.getStockQuantity()));
            }

            String img = p.getPrimaryImagePath();
            if (img != null && !img.isEmpty()) {
                java.io.File imgFile = new java.io.File(img);
                if (imgFile.exists()) {
                    h.ivThumb.setColorFilter(null);
                    com.bumptech.glide.Glide.with(h.ivThumb)
                            .load(imgFile)
                            .override(120, 120)
                            .centerCrop()
                            .placeholder(R.drawable.ic_inventory_2)
                            .error(R.drawable.ic_inventory_2)
                            .into(h.ivThumb);
                } else {
                    com.bumptech.glide.Glide.with(h.ivThumb).clear(h.ivThumb);
                    h.ivThumb.setImageResource(R.drawable.ic_inventory_2);
                    h.ivThumb.setColorFilter(0xFF94A3B8);
                }
            } else {
                com.bumptech.glide.Glide.with(h.ivThumb).clear(h.ivThumb);
                h.ivThumb.setImageResource(R.drawable.ic_inventory_2);
                h.ivThumb.setColorFilter(0xFF94A3B8);
            }

            h.itemView.setOnClickListener(v -> {
                Intent i = new Intent(SupplierDetailsActivity.this, ProductDetailsActivity.class);
                i.putExtra(ProductDetailsActivity.EXTRA_PRODUCT_ID, p.getId());
                startActivity(i);
            });
        }

        @Override
        public int getItemCount() {
            return products.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ImageView ivThumb;
            final TextView tvName, tvPrice, tvSupplied, tvSold, tvRemaining;

            VH(@NonNull View itemView) {
                super(itemView);
                ivThumb = itemView.findViewById(R.id.iv_sup_prod_thumb);
                tvName = itemView.findViewById(R.id.tv_sup_prod_name);
                tvPrice = itemView.findViewById(R.id.tv_sup_prod_price);
                tvSupplied = itemView.findViewById(R.id.tv_sup_prod_supplied);
                tvSold = itemView.findViewById(R.id.tv_sup_prod_sold);
                tvRemaining = itemView.findViewById(R.id.tv_sup_prod_remaining);
            }
        }
    }
}
