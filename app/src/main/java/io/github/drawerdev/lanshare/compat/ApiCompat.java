// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import android.os.Build;
import java.io.File;
import java.util.Locale;

/**
 * Central API compatibility facade ensuring Dalvik VerifyError isolation across Android API 9–36.
 */
public final class ApiCompat {

    private ApiCompat() {
    }

    /**
     * Resolves the appropriate DiscoveryPort for the current Android version.
     *
     * @return DiscoveryPort instance
     */
    public static DiscoveryPort getDiscoveryPort() {
        if (Build.VERSION.SDK_INT >= 16) {
            return new Api16Discovery();
        }
        return new LegacyDiscoveryApi9();
    }

    /**
     * Resolves the appropriate StoragePort for the current Android version.
     *
     * @return StoragePort instance
     */
    public static StoragePort getStoragePort() {
        if (Build.VERSION.SDK_INT >= 29) {
            return new Api29MediaStore();
        } else if (Build.VERSION.SDK_INT >= 19) {
            return new Api19Storage();
        }
        return new LegacyStorageApi9();
    }

    /**
     * The folder of received files, when the app can list it itself (Android 9 and below) and it
     * holds a file. Android 10+ saves through MediaStore, and the system chooser's Downloads shows
     * those files.
     *
     * @param context application context
     * @return the folder, or null
     */
    public static File getReceivedFolder(Context context) {
        if (Build.VERSION.SDK_INT >= 29) {
            return null;
        }
        return LegacyStorageApi9.pickReceivedFolder(LegacyStorageApi9.getDownloadFolder(context),
                LegacyStorageApi9.getOldDownloadFolder(context));
    }

    /**
     * Resolves the appropriate NetworkIpPort for the current Android version.
     *
     * @return NetworkIpPort instance
     */
    public static NetworkIpPort getNetworkIpPort() {
        if (Build.VERSION.SDK_INT >= 23) {
            return new Api23Network();
        }
        return new LegacyNetworkApi9();
    }

    /**
     * Resolves the appropriate ClipboardPort for the current Android version.
     *
     * @return ClipboardPort instance
     */
    public static ClipboardPort getClipboardPort() {
        if (Build.VERSION.SDK_INT >= 11) {
            return new Api11Clipboard();
        }
        return new LegacyClipboardApi9();
    }

    /**
     * Resolves the appropriate WifiLockPort for the current Android version.
     *
     * @return WifiLockPort instance
     */
    public static WifiLockPort getWifiLockPort() {
        if (Build.VERSION.SDK_INT >= 29) {
            return new Api29WifiLock();
        } else if (Build.VERSION.SDK_INT >= 12) {
            return new Api12WifiLock();
        }
        return new LegacyWifiLockApi9();
    }

    /**
     * Resolves the appropriate ForegroundPort for the current Android version.
     *
     * @return ForegroundPort instance
     */
    public static ForegroundPort getForegroundPort() {
        if (Build.VERSION.SDK_INT >= 34) {
            return new Api34Foreground();
        } else if (Build.VERSION.SDK_INT >= 26) {
            return new Api26Foreground();
        }
        return new LegacyForegroundApi9();
    }

    /**
     * Resolves the appropriate ConsentNoticePort for the current Android version.
     *
     * @return ConsentNoticePort instance
     */
    public static ConsentNoticePort getConsentNoticePort() {
        if (Build.VERSION.SDK_INT >= 26) {
            return new Api26ConsentNotice();
        } else if (Build.VERSION.SDK_INT >= 16) {
            return new Api16ConsentNotice();
        }
        return new LegacyConsentNoticeApi9();
    }

    /**
     * Checks if write/storage permissions are satisfied.
     *
     * @param context application context
     * @return true if permission is granted or not required
     */
    public static boolean hasStoragePermission(Context context) {
        if (Build.VERSION.SDK_INT < 23) {
            return true;
        }
        if (Build.VERSION.SDK_INT >= 29) {
            // Android 10+ saves through MediaStore.Downloads (Api29MediaStore), which needs no
            // runtime permission. WRITE_EXTERNAL_STORAGE is declared only up to API 28, so asking
            // for it here would always be refused and the server would never start.
            return true;
        }
        return Api23Permission.hasStorageWritePermission(context);
    }

    /**
     * Checks if notification posting permission is granted.
     *
     * @param context application context
     * @return true if granted or not required
     */
    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT >= 33) {
            return Api33Permission.hasNotificationPermission(context);
        }
        return true;
    }

    /**
     * Checks if camera permission is granted.
     *
     * @param context application context
     * @return true if granted or not required
     */
    public static boolean hasCameraPermission(Context context) {
        if (Build.VERSION.SDK_INT < 23) {
            return true;
        }
        return Api23Permission.hasCameraPermission(context);
    }

    /**
     * Formats bytes into a human-readable size string (B, KB, MB, GB).
     *
     * @param bytes byte count
     * @return formatted string
     */
    public static String formatFileSize(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        } else if (bytes < 1048576L) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        } else if (bytes < 1073741824L) {
            return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
        } else {
            return String.format(Locale.US, "%.2f GB", bytes / 1073741824.0);
        }
    }

    /**
     * Formats speed in bytes/sec into a human-readable string (KB/s, MB/s).
     *
     * @param bytesPerSec speed in bytes per second
     * @return formatted string
     */
    public static String formatSpeed(double bytesPerSec) {
        if (bytesPerSec < 1024.0) {
            return String.format(Locale.US, "%.0f B/s", bytesPerSec);
        } else if (bytesPerSec < 1048576.0) {
            return String.format(Locale.US, "%.1f KB/s", bytesPerSec / 1024.0);
        } else {
            return String.format(Locale.US, "%.1f MB/s", bytesPerSec / 1048576.0);
        }
    }
}
