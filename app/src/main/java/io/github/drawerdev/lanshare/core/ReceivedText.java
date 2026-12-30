// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/**
 * Decisions about received text that is shown on the result screen.
 * Pure Java, no Android dependency.
 */
public final class ReceivedText {

    public static final String FILE_NAME = "shared_text.txt";
    public static final String MIME_TYPE = "text/plain";
    /** A saved file larger than this is only listed, never read for the screen. */
    public static final int MAX_FILE_BYTES = 256 * 1024;

    private ReceivedText() {
    }

    /** True when a saved file is text to show. */
    public static boolean isTextFile(String name, String mimeType, long size) {
        return FILE_NAME.equals(name) && MIME_TYPE.equals(mimeType) && size >= 1 && size <= MAX_FILE_BYTES;
    }

    /** The whole stream, or null when it is longer than MAX_FILE_BYTES. Does not close it. */
    public static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) != -1) {
            if (out.size() + n > MAX_FILE_BYTES) {
                return null;
            }
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    /**
     * The address to open when the whole text is one http or https URL, otherwise null.
     * The scheme comes back in lower case, because Android matches it case-sensitively.
     */
    public static String url(String text) {
        if (text == null) {
            return null;
        }
        String s = text.trim();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c) || Character.isSpaceChar(c) || Character.isISOControl(c)
                    || TextExchange.isBidiControl(c)) {
                return null;
            }
        }
        int colon = s.indexOf("://");
        if (colon < 0) {
            return null;
        }
        String scheme = s.substring(0, colon).toLowerCase(Locale.US);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            return null;
        }
        int start = colon + 3;
        int end = start;
        while (end < s.length() && "/?#".indexOf(s.charAt(end)) < 0) {
            end++;
        }
        String host = s.substring(start, end);
        host = host.substring(host.lastIndexOf('@') + 1);
        if (host.startsWith("[")) {
            if (host.indexOf(']') < 2) {
                return null;
            }
        } else if (host.length() == 0 || host.charAt(0) == ':') {
            return null;
        }
        return scheme + s.substring(colon);
    }
}
