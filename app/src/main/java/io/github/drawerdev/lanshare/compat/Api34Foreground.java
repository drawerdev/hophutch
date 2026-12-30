// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;

import android.app.Notification;
import android.app.Service;
import android.content.pm.ServiceInfo;

/**
 * ForegroundPort implementation for API 34+ specifying FOREGROUND_SERVICE_TYPE_DATA_SYNC.
 */
@TargetApi(34)
public class Api34Foreground extends Api26Foreground {

    @Override
    public void startForeground(Service service, int notificationId, String title, String content, int progress, int max) {
        try {
            Notification notification = Api26Notification.buildNotification(service, title, content, progress, max);
            // ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC = 1 (API 34+)
            service.startForeground(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } catch (Throwable ignored) {
            super.startForeground(service, notificationId, title, content, progress, max);
        }
    }
}
