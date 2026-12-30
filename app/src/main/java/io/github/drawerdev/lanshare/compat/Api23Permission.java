// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;

/**
 * Runtime permission checking helpers for API 23+.
 */
@TargetApi(23)
public class Api23Permission {

    /**
     * Checks if a permission is granted on API 23+.
     *
     * @param context    application context
     * @param permission permission string
     * @return true if granted
     */
    public static boolean isPermissionGranted(Context context, String permission) {
        if (context == null || permission == null) {
            return false;
        }
        try {
            return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Checks if external storage write permission is granted.
     *
     * @param context application context
     * @return true if granted
     */
    public static boolean hasStorageWritePermission(Context context) {
        return isPermissionGranted(context, "android.permission.WRITE_EXTERNAL_STORAGE");
    }

    /**
     * Checks if external storage read permission is granted.
     *
     * @param context application context
     * @return true if granted
     */
    public static boolean hasStorageReadPermission(Context context) {
        return isPermissionGranted(context, "android.permission.READ_EXTERNAL_STORAGE");
    }

    /**
     * Checks if camera permission is granted on API 23+.
     *
     * @param context application context
     * @return true if granted
     */
    public static boolean hasCameraPermission(Context context) {
        return isPermissionGranted(context, "android.permission.CAMERA");
    }

    /**
     * Requests runtime permissions on API 23+.
     *
     * @param activity    calling activity
     * @param permissions permission strings
     * @param requestCode request code
     */
    public static void requestPermissions(Activity activity, String[] permissions, int requestCode) {
        if (activity == null || permissions == null || permissions.length == 0) {
            return;
        }
        activity.requestPermissions(permissions, requestCode);
    }

    /**
     * Requests camera runtime permission on API 23+.
     *
     * @param activity    calling activity
     * @param requestCode request code
     */
    public static void requestCameraPermission(Activity activity, int requestCode) {
        requestPermissions(activity, new String[]{"android.permission.CAMERA"}, requestCode);
    }
}
