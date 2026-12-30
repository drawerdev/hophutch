// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

public class HttpBodyReaderTest {

    /** Returns at most one byte per read call and counts the calls. */
    private static final class TrickleStream extends InputStream {
        private final byte[] data;
        int pos;
        int reads;

        TrickleStream(byte[] data) {
            this.data = data;
        }

        @Override
        public int read() {
            reads++;
            return pos < data.length ? (data[pos++] & 0xFF) : -1;
        }

        @Override
        public int read(byte[] b, int off, int len) {
            reads++;
            if (len == 0) {
                return 0;
            }
            if (pos >= data.length) {
                return -1;
            }
            b[off] = data[pos++];
            return 1;
        }
    }

    private static byte[] bytes(String s) throws IOException {
        return s.getBytes("UTF-8");
    }

    @Test
    public void testReadsAcrossManySmallReads() throws IOException {
        byte[] body = bytes("{\"hello\":\"world\"}");
        byte[] got = HttpBodyReader.read(new TrickleStream(body), body.length, 1024);
        Assert.assertArrayEquals(body, got);
    }

    @Test
    public void testStopsAtContentLength() throws IOException {
        TrickleStream in = new TrickleStream(bytes("abcdefXYZ"));
        byte[] got = HttpBodyReader.read(in, 6, 1024);
        Assert.assertEquals("abcdef", new String(got, "UTF-8"));
        Assert.assertEquals(6, in.pos);
    }

    @Test
    public void testEarlyEofReturnsPartial() throws IOException {
        byte[] got = HttpBodyReader.read(new ByteArrayInputStream(bytes("abc")), 10, 1024);
        Assert.assertEquals("abc", new String(got, "UTF-8"));
    }

    @Test
    public void testTooLarge() throws IOException {
        TrickleStream in = new TrickleStream(bytes("abc"));
        try {
            HttpBodyReader.read(in, 2000, 1024);
            Assert.fail("expected TooLargeException");
        } catch (HttpBodyReader.TooLargeException expected) {
            Assert.assertEquals(0, in.reads);
        }
    }

    @Test
    public void testExactlyMaxIsAllowed() throws IOException {
        byte[] body = new byte[16];
        Assert.assertEquals(16, HttpBodyReader.read(new ByteArrayInputStream(body), 16, 16).length);
    }

    @Test
    public void testUnknownLengthSingleRead() throws IOException {
        TrickleStream in = new TrickleStream(bytes("abcdef"));
        byte[] got = HttpBodyReader.read(in, -1, 1024);
        Assert.assertEquals(1, in.reads);
        Assert.assertEquals("a", new String(got, "UTF-8"));
    }

    @Test
    public void testUnknownLengthEmpty() throws IOException {
        byte[] got = HttpBodyReader.read(new ByteArrayInputStream(new byte[0]), 0, 1024);
        Assert.assertEquals(0, got.length);
    }
}
