// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Copies an upload body and tells whether it arrived completely.
 */
public final class BodyCopier {

    private BodyCopier() {
    }

    /**
     * Copies from {@code in} to {@code out}.
     * With a positive {@code length}, exactly that many bytes are expected: the result is false
     * if the stream ended earlier. With {@code length <= 0} the size is unknown and the copy
     * runs until EOF, which counts as complete.
     */
    public static boolean copy(InputStream in, OutputStream out, long length) throws IOException {
        byte[] buf = new byte[32768];
        long remaining = length;
        while (length <= 0 || remaining > 0) {
            int toRead = length > 0 ? (int) Math.min(buf.length, remaining) : buf.length;
            int r = in.read(buf, 0, toRead);
            if (r < 0) {
                return length <= 0;
            }
            out.write(buf, 0, r);
            if (length > 0) {
                remaining -= r;
            }
        }
        return true;
    }
}
