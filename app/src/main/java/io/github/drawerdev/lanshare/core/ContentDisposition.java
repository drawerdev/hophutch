// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/**
 * Builds the value of a Content-Disposition header for a download.
 * The result is pure printable ASCII, so it is safe to put in a header line.
 */
public final class ContentDisposition {

    private static final String HEX = "0123456789ABCDEF";

    private ContentDisposition() {
    }

    /**
     * Returns {@code attachment; filename="<ASCII>"; filename*=UTF-8''<RFC 5987>}.
     * The filename* part is left out when the plain name already says everything:
     * the old Android stock browser cannot read filename once anything follows it.
     */
    public static String attachment(String filename) {
        String clean = clean(filename);
        String ascii = asciiName(clean);
        String head = "attachment; filename=\"" + ascii + "\"";
        if (ascii.equals(clean)) {
            return head;
        }
        return head + "; filename*=UTF-8''" + rfc5987(clean);
    }

    /** Drops control characters and surrounding spaces; never returns an empty string. */
    private static String clean(String name) {
        if (name == null) {
            return "file";
        }
        StringBuilder sb = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean control = c < 0x20 || (c >= 0x7F && c <= 0x9F) || c == 0x2028 || c == 0x2029;
            if (!control) {
                sb.append(c);
            }
        }
        String s = sb.toString().trim();
        return s.length() == 0 ? "file" : s;
    }

    /** Replaces everything outside safe ASCII with '_' (a surrogate pair becomes one '_'). */
    private static String asciiPart(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isHighSurrogate(c) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) {
                sb.append('_');
                i++;
            } else if (c > 0x7E || c == '"' || c == '\\' || c == '/' || c == '%' || c == ';') {
                sb.append('_');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String asciiName(String clean) {
        // A leading dot alone (".bashrc") is a name, not an extension
        int dot = clean.lastIndexOf('.');
        String stem = dot > 0 ? clean.substring(0, dot) : clean;
        String ext = dot > 0 ? clean.substring(dot) : "";
        stem = asciiPart(stem);
        ext = asciiPart(ext);
        boolean alnum = false;
        for (int i = 0; i < stem.length(); i++) {
            char c = stem.charAt(i);
            if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                alnum = true;
                break;
            }
        }
        return (alnum ? stem : "file") + ext;
    }

    private static String rfc5987(String clean) {
        StringBuilder sb = new StringBuilder(clean.length() * 3);
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if (c == '"' || c == '\\' || c == '/') {
                sb.append('_');
            } else if (isAttrChar(c)) {
                sb.append(c);
            } else if (Character.isHighSurrogate(c) && i + 1 < clean.length()
                    && Character.isLowSurrogate(clean.charAt(i + 1))) {
                percent(sb, Utf8.encode(clean.substring(i, i + 2)));
                i++;
            } else if (Character.isHighSurrogate(c) || Character.isLowSurrogate(c)) {
                sb.append('_');
            } else {
                percent(sb, Utf8.encode(String.valueOf(c)));
            }
        }
        return sb.toString();
    }

    private static boolean isAttrChar(char c) {
        if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
            return true;
        }
        return "!#$&+-.^_`|~".indexOf(c) >= 0;
    }

    private static void percent(StringBuilder sb, byte[] bytes) {
        for (int i = 0; i < bytes.length; i++) {
            int b = bytes[i] & 0xFF;
            sb.append('%').append(HEX.charAt(b >> 4)).append(HEX.charAt(b & 15));
        }
    }
}
