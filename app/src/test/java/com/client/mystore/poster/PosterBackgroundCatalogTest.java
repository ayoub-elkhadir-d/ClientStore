package com.client.mystore.poster;

import com.client.mystore.poster.bg.PosterBackgroundCatalog;
import com.client.mystore.poster.model.PosterBackground;

import org.junit.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class PosterBackgroundCatalogTest {

    @Test
    public void catalogContains100UniqueVerifiedAssetsAcross20Categories() {
        List<PosterBackground> all = PosterBackgroundCatalog.buildInitialCatalog();
        assertEquals(100, all.size());
        assertEquals(20, PosterBackground.ALL_CATEGORIES.length);

        Set<String> ids = new HashSet<>();
        Map<String, Integer> catCounts = new HashMap<>();
        for (PosterBackground bg : all) {
            assertNotNull(bg.getAssetId());
            assertTrue("Duplicate assetId: " + bg.getAssetId(), ids.add(bg.getAssetId()));
            assertFalse(bg.getLocalizedTitle("en").isEmpty());
            assertFalse(bg.getLocalizedTitle("fr").isEmpty());
            assertFalse(bg.getLocalizedTitle("ar").isEmpty());
            assertNotNull(bg.getLicenseInfo());
            assertTrue(bg.getLicenseInfo().contains("Commercial"));
            assertTrue(bg.getWidth() >= 1080);
            assertTrue(bg.getHeight() >= 1350);
            catCounts.put(bg.getCategory(), catCounts.getOrDefault(bg.getCategory(), 0) + 1);
        }

        for (String cat : PosterBackground.ALL_CATEGORIES) {
            assertEquals("Category " + cat + " count", Integer.valueOf(5), catCounts.get(cat));
        }
    }
}
