// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.app.Service;

/**
 * Coordination helper for Android 15+ (API 35+) foreground service onTimeout callback.
 */
public class Api35ServiceTimeout {

    public interface TimeoutHandler {
        void onServiceTimeout(int startId, int fgsType);
    }

    /**
     * Handles service timeout on API 35+, executing clean shutdown before calling stopSelf.
     *
     * @param service target foreground service
     * @param startId start ID passed by the system
     * @param fgsType foreground service type passed by the system
     * @param handler timeout handler
     */
    public static void handleTimeout(Service service, int startId, int fgsType, TimeoutHandler handler) {
        if (handler != null) {
            try {
                handler.onServiceTimeout(startId, fgsType);
            } catch (Throwable ignored) {
            }
        }
        if (service != null) {
            try {
                service.stopSelf(startId);
            } catch (Throwable ignored) {
            }
        }
    }
}
