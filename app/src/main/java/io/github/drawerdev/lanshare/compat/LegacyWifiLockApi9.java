// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import android.net.wifi.WifiManager;

/**
 * WifiLockPort implementation for API 9–11 using WIFI_MODE_FULL.
 */
public class LegacyWifiLockApi9 implements WifiLockPort {

    private WifiManager.WifiLock wifiLock;

    @Override
    public synchronized void acquire(Context context) {
        if (wifiLock != null && wifiLock.isHeld()) {
            return;
        }
        try {
            WifiManager wm = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL, "PocketHop:WifiLock");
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
