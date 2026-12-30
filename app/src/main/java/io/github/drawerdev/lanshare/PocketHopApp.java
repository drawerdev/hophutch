// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare;

import android.app.Application;
import io.github.drawerdev.lanshare.transfer.TransferEngine;

/**
 * Main application class maintaining shared singleton state and low-memory handling
 * for low-RAM Dalvik devices (API 9+).
 */
public class PocketHopApp extends Application {

    private static PocketHopApp instance;
    private TransferEngine transferEngine;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        transferEngine = TransferEngine.getInstance(this);
    }

    public static PocketHopApp getInstance() {
        return instance;
    }

    public TransferEngine getTransferEngine() {
        if (transferEngine == null) {
            transferEngine = TransferEngine.getInstance(this);
        }
        return transferEngine;
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        // Memory conservation for low-RAM Dalvik devices
    }

    /**
     * API 14+ onTrimMemory callback. Primitive int argument avoids Dalvik VerifyError on API 9-13.
     *
     * @param level memory trim level constant
     */
    public void onTrimMemory(int level) {
        // The system calls this only on API 14+, where Application has the method.
        if (android.os.Build.VERSION.SDK_INT >= 14) {
            super.onTrimMemory(level);
        }
    }
}
