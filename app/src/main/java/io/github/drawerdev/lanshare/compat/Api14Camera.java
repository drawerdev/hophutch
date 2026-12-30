// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;
import android.hardware.Camera;
import java.util.List;

/**
 * Camera focus helper for Android 4.0+ (API 14+) using continuous picture autofocus.
 */
@TargetApi(14)
@SuppressWarnings("deprecation")
public final class Api14Camera {

    private Api14Camera() {
    }

    /**
     * Enables {@code FOCUS_MODE_CONTINUOUS_PICTURE} if supported by the camera.
     *
     * @param params     camera parameters to update
     * @param focusModes supported focus modes list
     * @return true if continuous picture focus was applied
     */
    public static boolean setContinuousPictureFocus(Camera.Parameters params, List<String> focusModes) {
        if (params == null || focusModes == null) {
            return false;
        }
        if (focusModes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
            params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            return true;
        }
        return false;
    }
}
