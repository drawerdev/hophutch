// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;

/**
 * ConsentNoticePort implementation for API 26+ with its own high-importance channel.
 */
@TargetApi(26)
public class Api26ConsentNotice implements ConsentNoticePort {

    public static final String CHANNEL_ID = "pockethop_consent";

    @Override
    public Notification build(Context context, String title, String text, PendingIntent open) {
        try {
            ensureChannelCreated(context);
            Notification.Builder builder = new Notification.Builder(context, CHANNEL_ID)
                    .setSmallIcon(io.github.drawerdev.lanshare.R.drawable.ic_stat_pockethop)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setOngoing(false);
            builder.setColor(context.getColor(io.github.drawerdev.lanshare.R.color.accent_primary));
            return builder.build();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void ensureChannelCreated(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL_ID) != null) {
            return;
        }
        String name;
        String desc;
        try {
            name = context.getString(io.github.drawerdev.lanshare.R.string.notif_consent_channel_name);
            desc = context.getString(io.github.drawerdev.lanshare.R.string.notif_consent_channel_desc);
        } catch (Throwable t) {
            name = "Incoming requests";
            desc = "Asks before accepting incoming files or text";
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(desc);
        nm.createNotificationChannel(channel);
    }
}
