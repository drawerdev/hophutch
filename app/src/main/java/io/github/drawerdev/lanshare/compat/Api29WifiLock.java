// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import android.net.wifi.WifiManager;

/**
 * WifiLockPort implementation for API 29+ using WIFI_MODE_FULL_LOW_LATENCY.
 */
public class Api29WifiLock implements WifiLockPort {

    private WifiManager.WifiLock wifiLock;

    @Override
    public synchronized void acquire(Context context) {
        if (wifiLock != null && wifiLock.isHeld()) {
            return;
        }
        try {
            WifiManager wm = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                // WifiManager.WIFI_MODE_FULL_LOW_LATENCY = 4 (API 29+)
                wifiLock = wm.createWifiLock(4, "PocketHop:WifiLockLowLatency");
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
