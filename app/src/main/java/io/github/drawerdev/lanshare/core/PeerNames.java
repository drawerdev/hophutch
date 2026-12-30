// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/** Decides which display name to keep when a peer is found again. */
public final class PeerNames {

    public static final String DEFAULT_NAME = "HopHutch";

    /** What 1.0.0 calls itself when it has no name. */
    private static final String OLD_DEFAULT_NAME = "PocketHop";

    private PeerNames() {
    }

    private static boolean isDefault(String name) {
        return name == null || name.length() == 0 || DEFAULT_NAME.equals(name) || OLD_DEFAULT_NAME.equals(name);
    }

    /** The name to show: a peer without a name of its own is shown with the current default. */
    public static String display(String name) {
        return isDefault(name) ? DEFAULT_NAME : name;
    }

    /** Keeps the old name when the new one is only the default (or empty) and the old one is not. */
    public static String choose(String oldName, String newName) {
        if (isDefault(newName) && !isDefault(oldName)) {
            return oldName;
        }
        return newName;
    }
}
