// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.qr;

import io.github.drawerdev.lanshare.core.PeerQrParser;
import io.github.drawerdev.lanshare.core.QrEncoder;
import org.junit.Assert;
import org.junit.Test;

public class QrYuvDecoderTest {

    @Test
    public void testDecodeYPlaneNormalInvertedAndRotated() {
        String url = "http://192.168.1.50:8080/?pin=1234";
        boolean[][] matrix = QrEncoder.encode(url);
        int modules = matrix.length;
        int quiet = 4;
        int scale = 4;
        int size = (modules + quiet * 2) * scale;

        byte[] yPlane = new byte[size * size];
        byte[] invertedPlane = new byte[size * size];
        for (int i = 0; i < yPlane.length; i++) {
            yPlane[i] = (byte) 240;
            invertedPlane[i] = (byte) 16;
        }

        for (int my = 0; my < modules; my++) {
            for (int mx = 0; mx < modules; mx++) {
                if (matrix[my][mx]) {
                    int baseX = (mx + quiet) * scale;
                    int baseY = (my + quiet) * scale;
                    for (int dy = 0; dy < scale; dy++) {
                        for (int dx = 0; dx < scale; dx++) {
                            int idx = (baseY + dy) * size + (baseX + dx);
                            yPlane[idx] = (byte) 16;
                            invertedPlane[idx] = (byte) 240;
                        }
                    }
                }
            }
        }

        String decoded = QrYuvDecoder.decodeYPlane(yPlane, size, size, 0, 0, size, size);
        Assert.assertEquals(url, decoded);

        String decodedInv = QrYuvDecoder.decodeYPlane(invertedPlane, size, size, 0, 0, size, size);
        Assert.assertEquals(url, decodedInv);

        byte[] nv21 = new byte[size * size + (size * size) / 2];
        System.arraycopy(yPlane, 0, nv21, 0, yPlane.length);
        byte[] extracted = QrYuvDecoder.extractYPlane(nv21, size, size);
        byte[] rotated = QrYuvDecoder.rotateYPlane90(extracted, size, size);
        String decodedRotated = QrYuvDecoder.decodeYPlane(rotated, size, size, 0, 0, size, size);
        Assert.assertEquals(url, decodedRotated);

        PeerQrParser.PeerEndpoint endpoint = PeerQrParser.parse(decodedRotated);
        Assert.assertNotNull(endpoint);
        Assert.assertEquals("192.168.1.50:8080", endpoint.toAddress());
    }
}
