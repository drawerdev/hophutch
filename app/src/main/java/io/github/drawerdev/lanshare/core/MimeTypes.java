// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/** Keeps a MIME type given by another device or a provider safe to put in a header. */
public final class MimeTypes {

    private static final String FALLBACK = "application/octet-stream";
    private static final int MAX_NAME_LENGTH = 127;
    /** The characters besides letters and digits that RFC 6838 allows after the first one. */
    private static final String NAME_PUNCTUATION = "!#$&-^_.+";

    private MimeTypes() {
    }

    /**
     * Returns {@code type/subtype} without parameters and surrounding space,
     * or {@code application/octet-stream} if it is not a valid one.
     */
    public static String clean(String mimeType) {
        if (mimeType == null) {
            return FALLBACK;
        }
        int semicolon = mimeType.indexOf(';');
        String value = (semicolon < 0 ? mimeType : mimeType.substring(0, semicolon)).trim();
        int slash = value.indexOf('/');
        if (slash < 0 || !isName(value.substring(0, slash)) || !isName(value.substring(slash + 1))) {
            return FALLBACK;
        }
        return value;
    }

    private static boolean isName(String name) {
        if (name.length() == 0 || name.length() > MAX_NAME_LENGTH) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean alnum = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
            if (!alnum && (i == 0 || NAME_PUNCTUATION.indexOf(c) < 0)) {
                return false;
            }
        }
        return true;
    }
}
