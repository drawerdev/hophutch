// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;

/**
 * ForegroundPort implementation for API 26+ using NotificationChannel and Service.startForeground.
 */
public class Api26Foreground implements ForegroundPort {

    @Override
    public void startForeground(Service service, int notificationId, String title, String content, int progress, int max) {
        try {
            Notification notification = Api26Notification.buildNotification(service, title, content, progress, max);
            service.startForeground(notificationId, notification);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void stopForeground(Service service) {
        try {
            service.stopForeground(true);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void updateNotification(Service service, int notificationId, String title, String content, int progress, int max) {
        try {
            Notification notification = Api26Notification.buildNotification(service, title, content, progress, max);
            NotificationManager nm = (NotificationManager) service.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(notificationId, notification);
            }
        } catch (Throwable ignored) {
        }
    }
}
