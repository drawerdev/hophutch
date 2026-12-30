// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.IOException;

public class Utf8Test {

    @Test
    public void testEncodeAndDecodeAscii() {
        String original = "Hello, PocketHop!";
        byte[] bytes = Utf8.encode(original);
        String decoded = Utf8.decode(bytes);
        Assert.assertEquals(original, decoded);
    }

    @Test
    public void testEncodeAndDecodeJapanese() {
        String original = "ローカルLANファイル転送 🚀 こんにちは世界";
        byte[] bytes = Utf8.encode(original);
        String decoded = Utf8.decode(bytes);
        Assert.assertEquals(original, decoded);
    }

    @Test
    public void testEncodeAndDecodeNullAndEmpty() {
        Assert.assertEquals(0, Utf8.encode(null).length);
        Assert.assertEquals(0, Utf8.encode("").length);
        Assert.assertEquals("", Utf8.decode(null));
        Assert.assertEquals("", Utf8.decode(new byte[0]));
    }

    @Test
    public void testDecodeRange() {
        byte[] bytes = Utf8.encode("0123456789");
        Assert.assertEquals("234", Utf8.decode(bytes, 2, 3));
        Assert.assertEquals("", Utf8.decode(bytes, -1, 5));
        Assert.assertEquals("", Utf8.decode(bytes, 5, 0));
        Assert.assertEquals("89", Utf8.decode(bytes, 8, 100)); // clamped
    }

    @Test
    public void testUrlEncodeDecode() {
        String original = "file name (1) + test & special=ok.jpg";
        String encoded = Utf8.urlEncode(original);
        String decoded = Utf8.urlDecode(encoded);
        Assert.assertEquals(original, decoded);
    }

    @Test
    public void testCloseQuietly() {
        Closeable good = new ByteArrayInputStream(new byte[4]);
        Utf8.closeQuietly(good);

        Closeable throwing = new Closeable() {
            @Override
            public void close() throws IOException {
                throw new IOException("Simulated close failure");
            }
        };
        // Should not throw
        Utf8.closeQuietly(throwing);
        Utf8.closeQuietly((Closeable) null);
    }
}
