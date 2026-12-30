// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.app.Service;

/**
 * Abstraction port for keeping transfer service alive via foreground notification.
 */
public interface ForegroundPort {

    /**
     * Starts the service in foreground with an active progress notification.
     *
     * @param service        target foreground service
     * @param notificationId unique notification ID
     * @param title          notification title
     * @param content        notification body content
     * @param progress       current progress value (-1 for indeterminate)
     * @param max            maximum progress value
     */
    void startForeground(Service service, int notificationId, String title, String content, int progress, int max);

    /**
     * Stops foreground state and dismisses foreground notification.
     *
     * @param service target foreground service
     */
    void stopForeground(Service service);

    /**
     * Updates an ongoing notification.
     *
     * @param service        target foreground service
     * @param notificationId unique notification ID
     * @param title          notification title
     * @param content        notification body content
     * @param progress       current progress value (-1 for indeterminate)
     * @param max            maximum progress value
     */
    void updateNotification(Service service, int notificationId, String title, String content, int progress, int max);
}
