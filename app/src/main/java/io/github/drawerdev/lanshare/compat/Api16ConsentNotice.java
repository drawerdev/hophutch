// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;

/**
 * ConsentNoticePort implementation for API 16–25 using Notification.Builder.
 */
@TargetApi(16)
public class Api16ConsentNotice implements ConsentNoticePort {

    @Override
    @SuppressWarnings("deprecation")
    public Notification build(Context context, String title, String text, PendingIntent open) {
        try {
            int icon = context.getApplicationInfo().icon;
            if (icon == 0) {
                icon = android.R.drawable.stat_sys_download;
            }
            // Android 5.0 and newer draw only the shape of this icon, so the app icon would be a blank square.
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                icon = io.github.drawerdev.lanshare.R.drawable.ic_stat_pockethop;
            }
            Notification.Builder builder = new Notification.Builder(context)
                    .setSmallIcon(icon)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setOngoing(false)
                    .setPriority(Notification.PRIORITY_HIGH)
                    .setDefaults(Notification.DEFAULT_SOUND);
            Notification notification = builder.build();
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                Api21NoticeColor.apply(context, notification);
            }
            return notification;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
