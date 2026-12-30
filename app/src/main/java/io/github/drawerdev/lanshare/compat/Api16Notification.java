// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;

/**
 * Transfer notification for API 16–25. Android 6.0 removed {@code setLatestEventInfo}, and a notification
 * built without it or a Builder has no content there.
 */
@TargetApi(16)
final class Api16Notification {

    private Api16Notification() {
    }

    @SuppressWarnings("deprecation")
    static Notification build(Context context, int icon, String title, String text, PendingIntent open,
                              int progress, int max) {
        Notification.Builder builder = new Notification.Builder(context)
                .setSmallIcon(icon)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(true);
        if (max > 0) {
            builder.setProgress(max, Math.max(0, progress), false);
        }
        return builder.build();
    }
}
