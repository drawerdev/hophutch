// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import io.github.drawerdev.lanshare.core.Utf8;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import org.junit.Test;

public class RangeFileSenderTest {

    private static final byte[] DATA = Utf8.encode("0123456789");

    private static final class Source extends ByteArrayInputStream {
        boolean closed;

        Source() {
            super(DATA);
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private static String send(InputStream in, String range) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        RangeFileSender.sendFile(in, null, "a.txt", DATA.length, "text/plain", range, out, null);
        return out.toString("UTF-8");
    }

    private static String body(String response) {
        return response.substring(response.indexOf("\r\n\r\n") + 4);
    }

    @Test
    public void testWholeFile() throws IOException {
        Source in = new Source();
        String response = send(in, null);
        assertTrue(response.startsWith("HTTP/1.1 200 OK\r\n"));
        assertTrue(response.contains("\r\nContent-Length: 10\r\n"));
        assertEquals("0123456789", body(response));
        assertTrue(in.closed);
    }

    @Test
    public void testFirstTwoBytes() throws IOException {
        Source in = new Source();
        String response = send(in, "bytes=0-1");
        assertTrue(response.startsWith("HTTP/1.1 206 Partial Content\r\n"));
        assertTrue(response.contains("\r\nContent-Range: bytes 0-1/10\r\n"));
        assertEquals("01", body(response));
        assertTrue(in.closed);
    }

    @Test
    public void testFromOffset() throws IOException {
        Source in = new Source();
        String response = send(in, "bytes=5-");
        assertTrue(response.contains("\r\nContent-Range: bytes 5-9/10\r\n"));
        assertTrue(response.contains("\r\nContent-Length: 5\r\n"));
        assertEquals("56789", body(response));
        assertTrue(in.closed);
    }

    @Test
    public void testStartPastTheEnd() throws IOException {
        Source in = new Source();
        String response = send(in, "bytes=10-");
        assertTrue(response.startsWith("HTTP/1.1 416 "));
        assertEquals("", body(response));
        assertTrue(in.closed);
    }

    @Test
    public void testReadFailureAddsNothingToTheBody() throws IOException {
        final boolean[] closed = new boolean[1];
        InputStream in = new InputStream() {
            private int count;

            @Override
            public int read() throws IOException {
                if (count == 3) {
                    throw new IOException("gone");
                }
                return DATA[count++];
            }

            @Override
            public void close() {
                closed[0] = true;
            }
        };
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            RangeFileSender.sendFile(in, null, "a.txt", DATA.length, "text/plain", null, out, null);
            fail();
        } catch (RangeFileSender.BodyException expected) {
            String response = out.toString("UTF-8");
            assertEquals(0, response.lastIndexOf("HTTP/1.1"));
            assertTrue("012".startsWith(body(response)));
        }
        assertTrue(closed[0]);
    }
}
