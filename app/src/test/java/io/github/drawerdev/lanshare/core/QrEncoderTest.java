// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

public class QrEncoderTest {

    @Test
    public void testEncodeShortUrl() {
        String url = "http://192.168.1.50:8080/?pin=1234";
        QrEncoder.QrMatrix matrix = QrEncoder.encodeToMatrix(url);
        Assert.assertNotNull(matrix);

        int size = matrix.getSize();
        // 36 bytes should fit in Version 2 (25x25) or Version 3 (29x29)
        Assert.assertTrue("Size should be >= 21 and <= 57, got: " + size, size >= 21 && size <= 57);

        // Check top-left finder pattern
        Assert.assertTrue(matrix.get(0, 0));
        Assert.assertTrue(matrix.get(6, 0));
        Assert.assertTrue(matrix.get(0, 6));
        Assert.assertTrue(matrix.get(6, 6));
        Assert.assertFalse(matrix.get(1, 1));
        Assert.assertFalse(matrix.get(5, 1));
        Assert.assertFalse(matrix.get(1, 5));
        Assert.assertFalse(matrix.get(5, 5));
        Assert.assertTrue(matrix.get(3, 3)); // Center dot

        // Check top-right finder pattern
        Assert.assertTrue(matrix.get(size - 7, 0));
        Assert.assertTrue(matrix.get(size - 1, 0));
        Assert.assertTrue(matrix.get(size - 7, 6));
        Assert.assertTrue(matrix.get(size - 1, 6));

        // Check bottom-left finder pattern
        Assert.assertTrue(matrix.get(0, size - 7));
        Assert.assertTrue(matrix.get(6, size - 7));
        Assert.assertTrue(matrix.get(0, size - 1));
        Assert.assertTrue(matrix.get(6, size - 1));

        // Check timing patterns alternate on row 6 and col 6
        for (int i = 8; i < size - 8; i++) {
            boolean expected = (i % 2 == 0);
            Assert.assertEquals("Timing row 6 module at " + i, expected, matrix.get(i, 6));
            Assert.assertEquals("Timing col 6 module at " + i, expected, matrix.get(6, i));
        }

        // Check dark module at (col 8, row size - 8)
        Assert.assertTrue(matrix.get(8, size - 8));
    }

    @Test
    public void testVersionScaling() {
        // Version 1 can fit up to 14 bytes
        String shortData = "Hello1234"; // 9 bytes
        QrEncoder.QrMatrix m1 = QrEncoder.encodeToMatrix(shortData);
        Assert.assertEquals(21, m1.getSize());

        // Version 4 can fit up to 62 bytes
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            sb.append("A");
        }
        QrEncoder.QrMatrix m4 = QrEncoder.encodeToMatrix(sb.toString());
        Assert.assertTrue(m4.getSize() >= 29);

        // Version 10 can fit up to 213 bytes
        StringBuilder sb10 = new StringBuilder();
        for (int i = 0; i < 185; i++) {
            sb10.append("B");
        }
        QrEncoder.QrMatrix m10 = QrEncoder.encodeToMatrix(sb10.toString());
        Assert.assertEquals(57, m10.getSize());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testDataOverflowThrows() {
        // Exceed Version 10 capacity (213 bytes)
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 250; i++) {
            sb.append("X");
        }
        QrEncoder.encodeToMatrix(sb.toString());
    }

    @Test
    public void testEncodeBooleanArray() {
        boolean[][] grid = QrEncoder.encode("test");
        Assert.assertNotNull(grid);
        Assert.assertEquals(grid.length, grid[0].length);
        Assert.assertTrue(grid.length >= 21);
    }
}
