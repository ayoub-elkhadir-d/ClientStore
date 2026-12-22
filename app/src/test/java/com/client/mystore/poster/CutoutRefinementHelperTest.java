package com.client.mystore.poster;

import com.client.mystore.poster.cutout.CutoutRefinementHelper;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

public class CutoutRefinementHelperTest {

    @Test
    public void calculatesTightSubjectBoundsIgnoringTransparentMargins() {
        int w = 10;
        int h = 10;
        int[] pixels = new int[w * h];
        // Subject spans x=[3..6], y=[2..7]
        pixels[2 * w + 3] = 0xFF112233;
        pixels[7 * w + 6] = 0xFF445566;
        // Faint noise below threshold (alpha=8) should be ignored
        pixels[0] = 0x08FFFFFF;

        int[] bounds = CutoutRefinementHelper.calculateSubjectBounds(pixels, w, h, 14);
        assertArrayEquals(new int[]{3, 2, 6, 7}, bounds);
    }

    @Test
    public void returnsNullWhenImageIsFullyTransparent() {
        int[] pixels = new int[5 * 5];
        assertNull(CutoutRefinementHelper.calculateSubjectBounds(pixels, 5, 5, 14));
    }

    @Test
    public void borderFloodFillRemovesWhiteStudioBackgroundAndKeepsSubject() {
        int w = 20;
        int h = 20;
        int[] pixels = new int[w * h];
        // White studio background
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = 0xFFFFFFFF;
        }
        // Colored product in center [5..14, 5..14]
        for (int y = 5; y <= 14; y++) {
            for (int x = 5; x <= 14; x++) {
                pixels[y * w + x] = 0xFF1E3A8A;
            }
        }
        int[] out = CutoutRefinementHelper.removeBorderBackgroundPixels(pixels, w, h);
        org.junit.Assert.assertNotNull(out);
        // Corner pixel must be transparent
        assertEquals(0, (out[0] >>> 24) & 0xFF);
        // Center subject pixel must remain opaque
        assertEquals(255, (out[10 * w + 10] >>> 24) & 0xFF);
    }

    private static void assertEquals(int expected, int actual) {
        org.junit.Assert.assertEquals(expected, actual);
    }
}
