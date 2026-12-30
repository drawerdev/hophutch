// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;

/**
 * Abstraction port for Wi-Fi radio power lock management during active transfers.
 */
public interface WifiLockPort {

    /**
     * Acquires Wi-Fi lock with appropriate power mode for the current Android version.
     *
     * @param context application context
     */
    void acquire(Context context);

    /**
     * Releases active Wi-Fi lock if held.
     */
    void release();
}
