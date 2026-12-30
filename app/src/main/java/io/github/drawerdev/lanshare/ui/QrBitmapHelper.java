// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.graphics.Bitmap;
import io.github.drawerdev.lanshare.core.QrEncoder;

/**
 * Helper to render QR code boolean matrix into an integer-scaled sharp Bitmap.
 * Uses Bitmap.Config.RGB_565 to minimize memory consumption on low-RAM Dalvik devices.
 */
public final class QrBitmapHelper {

    private static final int DEFAULT_QUIET_ZONE = 2;
    private static final int DEFAULT_DARK_COLOR = 0xFF15171C;  // #15171C
    private static final int DEFAULT_LIGHT_COLOR = 0xFFFFFFFF; // #FFFFFF

    private QrBitmapHelper() {
    }

    /**
     * Encodes text and renders a crisp QR Bitmap.
     *
     * @param content    text or URL to encode
     * @param targetSize maximum pixel width/height desired
     * @return Sharp QR Bitmap or null if encoding failed
     */
    public static Bitmap createQrBitmap(String content, int targetSize) {
        if (content == null || content.length() == 0) {
            return null;
        }
        try {
            boolean[][] matrix = QrEncoder.encode(content);
            return renderMatrix(matrix, targetSize, DEFAULT_QUIET_ZONE, DEFAULT_DARK_COLOR, DEFAULT_LIGHT_COLOR);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Renders a 2D boolean QR matrix into a Bitmap using integer module scaling.
     *
     * @param matrix     square 2D boolean array [row][col] where true=dark, false=light
     * @param targetSize target display size in pixels
     * @param quietZone  margin in modules around the QR code
     * @param darkColor  color for dark modules (0xAARRGGBB)
     * @param lightColor color for light modules (0xAARRGGBB)
     * @return Crisp Bitmap
     */
    public static Bitmap renderMatrix(boolean[][] matrix, int targetSize, int quietZone, int darkColor, int lightColor) {
        if (matrix == null || matrix.length == 0 || matrix[0] == null || matrix[0].length == 0) {
            return null;
        }
        int moduleCount = matrix.length;
        int totalModules = moduleCount + (quietZone * 2);

        // Integer scaling factor guarantees zero subpixel blur
        int scale = targetSize / totalModules;
        if (scale < 1) {
            scale = 1;
        }

        // One pixel per module, then enlarged natively: filling every screen pixel here is slow on old devices
        int[] pixels = new int[totalModules * totalModules];

        for (int y = 0; y < totalModules; y++) {
            int moduleY = y - quietZone;
            int rowOffset = y * totalModules;

            for (int x = 0; x < totalModules; x++) {
                int moduleX = x - quietZone;

                boolean isDark = false;
                if (moduleY >= 0 && moduleY < moduleCount && moduleX >= 0 && moduleX < moduleCount) {
                    isDark = matrix[moduleY][moduleX];
                }

                pixels[rowOffset + x] = isDark ? darkColor : lightColor;
            }
        }

        Bitmap small = Bitmap.createBitmap(pixels, totalModules, totalModules, Bitmap.Config.RGB_565);
        int pixelSize = totalModules * scale;
        Bitmap scaled = Bitmap.createScaledBitmap(small, pixelSize, pixelSize, false);
        if (scaled != small) {
            small.recycle();
        }
        return scaled;
    }
}
