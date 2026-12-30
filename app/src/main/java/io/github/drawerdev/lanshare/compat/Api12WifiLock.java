// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import android.net.wifi.WifiManager;

/**
 * WifiLockPort implementation for API 12–28 using WIFI_MODE_FULL_HIGH_PERF.
 */
public class Api12WifiLock implements WifiLockPort {

    private WifiManager.WifiLock wifiLock;

    @Override
    public synchronized void acquire(Context context) {
        if (wifiLock != null && wifiLock.isHeld()) {
            return;
        }
        try {
            WifiManager wm = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                // WifiManager.WIFI_MODE_FULL_HIGH_PERF = 3 (API 12+)
                wifiLock = wm.createWifiLock(3, "PocketHop:WifiLockHighPerf");
                wifiLock.setReferenceCounted(false);
                wifiLock.acquire();
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public synchronized void release() {
        if (wifiLock != null) {
            try {
                if (wifiLock.isHeld()) {
                    wifiLock.release();
                }
            } catch (Throwable ignored) {
            } finally {
                wifiLock = null;
            }
        }
    }
}
