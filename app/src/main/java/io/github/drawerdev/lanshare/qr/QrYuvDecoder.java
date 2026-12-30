// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.qr;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Camera NV21 / YUV420SP luminance-plane extraction, rotation, and QR decoding helper
 * backed by ZXing core 2.3.0.
 */
public final class QrYuvDecoder {

    private static final Map<DecodeHintType, Object> HINTS;

    static {
        EnumMap<DecodeHintType, Object> map = new EnumMap<DecodeHintType, Object>(DecodeHintType.class);
        map.put(DecodeHintType.CHARACTER_SET, "UTF-8");
        map.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        map.put(DecodeHintType.POSSIBLE_FORMATS, Collections.singletonList(BarcodeFormat.QR_CODE));
        HINTS = Collections.unmodifiableMap(map);
    }

    private QrYuvDecoder() {
    }

    /**
     * Extracts the luminance (Y) plane from NV21 camera preview data.
     *
     * @param nv21   NV21 preview buffer
     * @param width  frame width
     * @param height frame height
     * @return copied Y plane buffer of length {@code width * height}
     */
    public static byte[] extractYPlane(byte[] nv21, int width, int height) {
        if (nv21 == null || width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Invalid NV21 buffer or dimensions");
        }
        int ySize = width * height;
        if (nv21.length < ySize) {
            throw new IllegalArgumentException("NV21 buffer smaller than width*height");
        }
        byte[] yPlane = new byte[ySize];
        System.arraycopy(nv21, 0, yPlane, 0, ySize);
        return yPlane;
    }

    /**
     * Rotates a luminance plane 90 degrees clockwise for portrait preview alignment.
     *
     * @param yPlane source luminance buffer
     * @param width  source width
     * @param height source height
     * @return rotated buffer with dimensions {@code height x width}
     */
    public static byte[] rotateYPlane90(byte[] yPlane, int width, int height) {
        if (yPlane == null || width <= 0 || height <= 0 || yPlane.length < width * height) {
            throw new IllegalArgumentException("Invalid Y plane buffer or dimensions");
        }
        byte[] rotated = new byte[width * height];
        int i = 0;
        for (int x = 0; x < width; x++) {
            for (int y = height - 1; y >= 0; y--) {
                rotated[i++] = yPlane[y * width + x];
            }
        }
        return rotated;
    }

    /**
     * Decodes a QR code directly from a luminance (Y) plane buffer, trying normal and
     * inverted polarity within the clamped crop rectangle.
     *
     * @return decoded text or {@code null} if no QR code was decoded
     */
    public static String decodeYPlane(byte[] yPlane, int width, int height,
                                      int cropLeft, int cropTop, int cropWidth, int cropHeight) {
        if (yPlane == null || width <= 0 || height <= 0 || yPlane.length < width * height) {
            return null;
        }

        if (cropLeft < 0) cropLeft = 0;
        if (cropTop < 0) cropTop = 0;
        if (cropLeft >= width || cropTop >= height || cropWidth <= 0 || cropHeight <= 0) {
            return null;
        }
        if (cropLeft + cropWidth > width) cropWidth = width - cropLeft;
        if (cropTop + cropHeight > height) cropHeight = height - cropTop;

        try {
            PlanarYUVLuminanceSource source = new PlanarYUVLuminanceSource(
                    yPlane, width, height, cropLeft, cropTop, cropWidth, cropHeight, false);
            String result = tryDecode(source);
            if (result != null && result.length() > 0) {
                return result;
            }
            try {
                LuminanceSource inverted = source.invert();
                result = tryDecode(inverted);
                if (result != null && result.length() > 0) {
                    return result;
                }
            } catch (Exception ignored) {
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String tryDecode(LuminanceSource source) {
        try {
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
            QRCodeReader reader = new QRCodeReader();
            Result result = reader.decode(bitmap, HINTS);
            if (result != null && result.getText() != null) {
                return result.getText();
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
