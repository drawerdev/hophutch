// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

/**
 * An output stream that can tell where its data is being saved.
 */
public interface SavedOutput {

    /** A File or an android.net.Uri. */
    Object getSavedRef();
}
