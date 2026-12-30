// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/**
 * Builds the names used when a file name is taken: "a.txt", "a (1).txt", "a (2).txt", ...
 */
public final class NumberedName {

    private NumberedName() {
    }

    /** Returns {@code filename} for {@code n <= 0}, otherwise the name with " (n)" before the extension. */
    public static String of(String filename, int n) {
        if (n <= 0) {
            return filename;
        }
        String name = filename;
        String ext = "";
        int dot = filename.lastIndexOf('.');
        if (dot > 0) {
            name = filename.substring(0, dot);
            ext = filename.substring(dot);
        }
        return name + " (" + n + ")" + ext;
    }
}
