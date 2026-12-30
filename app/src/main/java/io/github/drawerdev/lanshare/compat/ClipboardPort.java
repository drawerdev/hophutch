// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;

/**
 * Abstraction port for clipboard reading and writing across Android versions.
 */
public interface ClipboardPort {

    /**
     * Reads plain text from system clipboard.
     *
     * @param context application context
     * @return clipboard text or empty string if none
     */
    String getText(Context context);

    /**
     * Sets plain text to system clipboard.
     *
     * @param context application context
     * @param text    plain text to copy
     * @return false if it could not be set
     */
    boolean setText(Context context, String text);
}
