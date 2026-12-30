// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;

import android.content.Context;
import android.content.pm.PackageManager;

/**
 * Runtime permission helpers for Android API 33+ (Android 13+).
 */
@TargetApi(33)
public class Api33Permission {

    /**
     * Checks if notification permission is granted on Android 13+.
     *
     * @param context application context
     * @return true if granted
     */
    public static boolean hasNotificationPermission(Context context) {
        if (context == null) {
            return false;
        }
        try {
            return context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return true;
        }
    }

    /**
     * Checks if media reading permissions are granted on Android 13+.
     *
     * @param context application context
     * @return true if granted
     */
    public static boolean hasMediaPermissions(Context context) {
        if (context == null) {
            return false;
        }
        try {
            boolean images = context.checkSelfPermission("android.permission.READ_MEDIA_IMAGES") == PackageManager.PERMISSION_GRANTED;
            boolean video = context.checkSelfPermission("android.permission.READ_MEDIA_VIDEO") == PackageManager.PERMISSION_GRANTED;
            boolean audio = context.checkSelfPermission("android.permission.READ_MEDIA_AUDIO") == PackageManager.PERMISSION_GRANTED;
            return images || video || audio;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
