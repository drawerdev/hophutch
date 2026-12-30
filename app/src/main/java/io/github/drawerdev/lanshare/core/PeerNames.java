// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/** Decides which display name to keep when a peer is found again. */
public final class PeerNames {

    public static final String DEFAULT_NAME = "PocketHop";

    private PeerNames() {
    }

    /** Keeps the old name when the new one is only the default (or empty) and the old one is not. */
    public static String choose(String oldName, String newName) {
        boolean newIsDefault = newName == null || newName.length() == 0 || DEFAULT_NAME.equals(newName);
        boolean oldIsReal = oldName != null && oldName.length() > 0 && !DEFAULT_NAME.equals(oldName);
        if (newIsDefault && oldIsReal) {
            return oldName;
        }
        return newName;
    }
}
