// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;

/**
 * ForegroundPort implementation for API 9–25 using legacy Notification and Service.startForeground.
 */
public class LegacyForegroundApi9 implements ForegroundPort {

    @Override
    @SuppressWarnings("deprecation")
    public void startForeground(Service service, int notificationId, String title, String content, int progress, int max) {
        Notification notification = buildNotification(service, title, content, progress, max);
        if (notification != null) {
            try {
                service.startForeground(notificationId, notification);
            } catch (Throwable ignored) {
            }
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
        Notification notification = buildNotification(service, title, content, progress, max);
        if (notification != null) {
            try {
                NotificationManager nm = (NotificationManager) service.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    nm.notify(notificationId, notification);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    @SuppressLint("UnspecifiedImmutableFlag")
    @SuppressWarnings("deprecation")
    private static Notification buildNotification(Context context, String title, String content, int progress, int max) {
        try {
            int icon = context.getApplicationInfo().icon;
            if (icon == 0) {
                icon = android.R.drawable.stat_sys_download;
            }
            // Android 5.0 and newer draw only the shape of this icon, so the app icon would be a blank square.
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                icon = io.github.drawerdev.lanshare.R.drawable.ic_stat_pockethop;
            }
            Intent intent = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
            int flags = 0;
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent pi = PendingIntent.getActivity(context, 0, intent != null ? intent : new Intent(), flags);

            String body = content != null ? content : "";

            Notification notification;
            if (android.os.Build.VERSION.SDK_INT >= 16) {
                notification = Api16Notification.build(context, icon, title, body, pi, progress, max);
            } else {
                notification = new Notification(icon, title, System.currentTimeMillis());
                notification.flags |= Notification.FLAG_ONGOING_EVENT;
                notification.contentIntent = pi;
                // Reflection: setLatestEventInfo is gone from the SDK this is compiled against
                Notification.class.getMethod("setLatestEventInfo",
                        Context.class, CharSequence.class, CharSequence.class, PendingIntent.class)
                        .invoke(notification, context, title, body, pi);
            }
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                Api21NoticeColor.apply(context, notification);
            }
            return notification;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
