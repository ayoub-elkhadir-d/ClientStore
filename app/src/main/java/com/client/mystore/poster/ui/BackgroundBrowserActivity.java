package com.client.mystore.poster.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.BaseActivity;
import com.client.mystore.R;
import com.client.mystore.poster.bg.BackgroundLibraryManager;
import com.client.mystore.poster.model.PosterBackground;
import com.client.mystore.utils.LocaleManager;
import com.client.mystore.utils.concurrent.AppExecutors;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.Locale;

/**
 * Offline-capable Poster Background Browser supporting 20 categories, search,
 * downloaded/favorites/recent filters, batch download progress, and safe deletion.
 */
public class BackgroundBrowserActivity extends BaseActivity
        implements BackgroundBrowserAdapter.OnBackgroundActionListener {

    public static final String EXTRA_SELECTED_ASSET_ID = "extra_selected_asset_id";

    private BackgroundLibraryManager libraryManager;
    private BackgroundBrowserAdapter adapter;

    private TextView tvCountSubtitle;
    private LinearLayout layoutProgress;
    private ProgressBar pbBatch;
    private TextView tvProgress;
    private MaterialButton btnDownloadAll;

    private String selectedCategory = "ALL";
    private String searchQuery = "";
    private boolean downloadedOnly = false;
    private boolean favoritesOnly = false;
    private boolean recentOnly = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_background_browser);

        libraryManager = new BackgroundLibraryManager(this);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        tvCountSubtitle = findViewById(R.id.tv_bg_count_subtitle);
        layoutProgress = findViewById(R.id.layout_bg_progress);
        pbBatch = findViewById(R.id.pb_bg_batch);
        tvProgress = findViewById(R.id.tv_bg_progress);
        btnDownloadAll = findViewById(R.id.btn_download_all_bgs);

        RecyclerView rv = findViewById(R.id.rv_backgrounds);
        int spanCount = getResources().getConfiguration().screenWidthDp >= 600 ? 4 : 2;
        rv.setLayoutManager(new GridLayoutManager(this, spanCount));
        String lang = Locale.getDefault().getLanguage();
        adapter = new BackgroundBrowserAdapter(this, lang, this);
        rv.setAdapter(adapter);

        String preselected = getIntent().getStringExtra(EXTRA_SELECTED_ASSET_ID);
        if (preselected != null) adapter.setSelectedAssetId(preselected);

        setupSearch();
        setupQuickFilters();
        setupCategoryChips();

        btnDownloadAll.setOnClickListener(v -> startBatchDownloadAll());

        AppExecutors.getInstance().io().execute(() -> {
            libraryManager.ensureStarterPackReady();
            runOnUiThread(this::reloadGrid);
        });
    }

    private void setupSearch() {
        EditText etSearch = findViewById(R.id.et_bg_search);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                searchQuery = s != null ? s.toString() : "";
                reloadGrid();
            }
        });
    }

    private void setupQuickFilters() {
        ChipGroup cg = findViewById(R.id.cg_bg_filters);
        cg.setOnCheckedStateChangeListener((group, checkedIds) -> {
            int id = checkedIds.isEmpty() ? R.id.chip_bg_all : checkedIds.get(0);
            downloadedOnly = id == R.id.chip_bg_downloaded;
            favoritesOnly = id == R.id.chip_bg_favorites;
            recentOnly = id == R.id.chip_bg_recent;
            reloadGrid();
        });
    }

    private void setupCategoryChips() {
        ChipGroup cg = findViewById(R.id.cg_bg_categories);
        addCategoryChip(cg, "ALL", getString(R.string.poster_bg_cat_all), true);
        for (String cat : PosterBackground.ALL_CATEGORIES) {
            addCategoryChip(cg, cat, getCategoryLabel(cat), false);
        }
        cg.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                View chip = group.findViewById(checkedIds.get(0));
                if (chip != null && chip.getTag() instanceof String) {
                    selectedCategory = (String) chip.getTag();
                    reloadGrid();
                }
            }
        });
    }

    private void addCategoryChip(ChipGroup cg, String catKey, String label, boolean checked) {
        Chip chip = new Chip(this);
        chip.setId(View.generateViewId());
        chip.setTag(catKey);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(checked);
        cg.addView(chip);
    }

    private void reloadGrid() {
        AppExecutors.getInstance().io().execute(() -> {
            List<PosterBackground> items = libraryManager.getDao().query(
                    selectedCategory, searchQuery, downloadedOnly, favoritesOnly, recentOnly);
            int downloaded = libraryManager.getDao().getDownloadedCount();
            int total = libraryManager.getDao().getTotalCount();
            runOnUiThread(() -> {
                adapter.submitList(items);
                tvCountSubtitle.setText(String.format(Locale.US, "%d / %d", downloaded, total));
            });
        });
    }

    private void startBatchDownloadAll() {
        btnDownloadAll.setEnabled(false);
        layoutProgress.setVisibility(View.VISIBLE);
        AppExecutors.getInstance().io().execute(() -> {
            List<PosterBackground> all = libraryManager.getDao().query("ALL", null, false, false, false);
            libraryManager.downloadBatch(all, new BackgroundLibraryManager.BatchProgressListener() {
                @Override
                public void onProgress(int completed, int total, PosterBackground current) {
                    runOnUiThread(() -> {
                        pbBatch.setMax(total);
                        pbBatch.setProgress(completed);
                        tvProgress.setText(String.format(Locale.US, "%d / %d", completed, total));
                    });
                }

                @Override
                public void onComplete(int succeeded, int failed) {
                    runOnUiThread(() -> {
                        btnDownloadAll.setEnabled(true);
                        layoutProgress.setVisibility(View.GONE);
                        reloadGrid();
                        Toast.makeText(BackgroundBrowserActivity.this,
                                String.format(Locale.US, "%d / %d", succeeded, succeeded + failed),
                                Toast.LENGTH_SHORT).show();
                    });
                }
            });
        });
    }

    @Override
    public void onBackgroundClicked(PosterBackground bg) {
        adapter.setSelectedAssetId(bg.getAssetId());
        String lang = Locale.getDefault().getLanguage();
        String msg = getCategoryLabel(bg.getCategory()) + "\n"
                + bg.getWidth() + "×" + bg.getHeight() + " (" + bg.getAspectRatio() + ")\n"
                + bg.getSource() + "\n"
                + bg.getLicenseInfo();

        MaterialAlertDialogBuilder dlg = new MaterialAlertDialogBuilder(this)
                .setTitle(bg.getLocalizedTitle(lang))
                .setMessage(msg)
                .setNegativeButton(R.string.cancel, null);

        if (bg.isDownloaded()) {
            dlg.setPositiveButton(android.R.string.ok, (d, w) -> {
                AppExecutors.getInstance().io().execute(() -> {
                    libraryManager.getDao().markUsed(bg.getAssetId(), false);
                    runOnUiThread(() -> {
                        Intent res = new Intent();
                        res.putExtra(EXTRA_SELECTED_ASSET_ID, bg.getAssetId());
                        setResult(RESULT_OK, res);
                        finish();
                    });
                });
            });
            dlg.setNeutralButton(R.string.delete, (d, w) -> {
                AppExecutors.getInstance().io().execute(() -> {
                    boolean deleted = libraryManager.deleteDownloadedSafely(bg);
                    runOnUiThread(() -> {
                        if (!deleted) {
                            Toast.makeText(this, R.string.poster_bg_delete_blocked, Toast.LENGTH_SHORT).show();
                        }
                        reloadGrid();
                    });
                });
            });
        } else {
            dlg.setPositiveButton(R.string.poster_bg_status_available, (d, w) -> {
                AppExecutors.getInstance().io().execute(() -> {
                    libraryManager.downloadSingle(bg);
                    runOnUiThread(this::reloadGrid);
                });
            });
        }
        dlg.show();
    }

    @Override
    public void onFavoriteToggled(PosterBackground bg) {
        boolean next = !bg.isFavorite();
        bg.setFavorite(next);
        AppExecutors.getInstance().io().execute(() -> {
            libraryManager.getDao().setFavorite(bg.getAssetId(), next);
            runOnUiThread(this::reloadGrid);
        });
    }

    private String getCategoryLabel(String cat) {
        switch (cat) {
            case PosterBackground.CAT_MINIMAL_WHITE: return getString(R.string.poster_bg_cat_minimal_white);
            case PosterBackground.CAT_MINIMAL_DARK: return getString(R.string.poster_bg_cat_minimal_dark);
            case PosterBackground.CAT_LUXURY_BLACK_GOLD: return getString(R.string.poster_bg_cat_luxury_black_gold);
            case PosterBackground.CAT_BLUE_MODERN: return getString(R.string.poster_bg_cat_blue_modern);
            case PosterBackground.CAT_GREEN_NATURAL: return getString(R.string.poster_bg_cat_green_natural);
            case PosterBackground.CAT_WARM_BEIGE: return getString(R.string.poster_bg_cat_warm_beige);
            case PosterBackground.CAT_TECHNOLOGY: return getString(R.string.poster_bg_cat_technology);
            case PosterBackground.CAT_ELECTRONICS: return getString(R.string.poster_bg_cat_electronics);
            case PosterBackground.CAT_FASHION: return getString(R.string.poster_bg_cat_fashion);
            case PosterBackground.CAT_BEAUTY_COSMETICS: return getString(R.string.poster_bg_cat_beauty_cosmetics);
            case PosterBackground.CAT_FOOD_DRINKS: return getString(R.string.poster_bg_cat_food_drinks);
            case PosterBackground.CAT_HOME_FURNITURE: return getString(R.string.poster_bg_cat_home_furniture);
            case PosterBackground.CAT_JEWELRY_ACCESSORIES: return getString(R.string.poster_bg_cat_jewelry_accessories);
            case PosterBackground.CAT_SPORTS: return getString(R.string.poster_bg_cat_sports);
            case PosterBackground.CAT_SEASONAL_PROMO: return getString(R.string.poster_bg_cat_seasonal_promo);
            case PosterBackground.CAT_DISCOUNT_OFFERS: return getString(R.string.poster_bg_cat_discount_offers);
            case PosterBackground.CAT_STUDIO_DISPLAY: return getString(R.string.poster_bg_cat_studio_display);
            case PosterBackground.CAT_ABSTRACT_GEOMETRIC: return getString(R.string.poster_bg_cat_abstract_geometric);
            case PosterBackground.CAT_SOFT_GRADIENTS: return getString(R.string.poster_bg_cat_soft_gradients);
            case PosterBackground.CAT_NEUTRAL_TEXTURES: return getString(R.string.poster_bg_cat_neutral_textures);
            default: return cat;
        }
    }
}
