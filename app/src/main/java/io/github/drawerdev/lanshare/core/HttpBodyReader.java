// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.IOException;
import java.io.InputStream;

/** Reads a small HTTP request body, coping with bodies that arrive in several pieces. */
public final class HttpBodyReader {

    /** Size of the single read made when the length is unknown. */
    public static final int UNKNOWN_LENGTH_READ = 4096;

    public static final class TooLargeException extends IOException {
        private static final long serialVersionUID = 1L;

        public TooLargeException(String message) {
            super(message);
        }
    }

    private HttpBodyReader() {
    }

    public static byte[] read(InputStream in, long contentLength, int maxBytes) throws IOException {
        if (contentLength > maxBytes) {
            throw new TooLargeException("Request body too large");
        }
        if (contentLength <= 0) {
            byte[] buf = new byte[Math.min(UNKNOWN_LENGTH_READ, Math.max(maxBytes, 0))];
            if (buf.length == 0) {
                return new byte[0];
            }
            int r = in.read(buf);
            if (r <= 0) {
                return new byte[0];
            }
            byte[] out = new byte[r];
            System.arraycopy(buf, 0, out, 0, r);
            return out;
        }
        int total = (int) contentLength;
        byte[] buf = new byte[total];
        int got = 0;
        while (got < total) {
            int r = in.read(buf, got, total - got);
            if (r < 0) {
                break;
            }
            got += r;
        }
        if (got == total) {
            return buf;
        }
        byte[] out = new byte[got];
        System.arraycopy(buf, 0, out, 0, got);
        return out;
    }
}
