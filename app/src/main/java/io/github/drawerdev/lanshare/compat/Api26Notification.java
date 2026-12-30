// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/**
 * NotificationChannel and notification builder helpers for Android API 26+ (Android 8.0+).
 */
@TargetApi(26)
public class Api26Notification {

    public static final String CHANNEL_ID = "pockethop_transfers";

    /**
     * Ensures the transfer NotificationChannel is created on API 26+.
     *
     * @param context application context
     */
    public static void ensureChannelCreated(Context context) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel channel = nm.getNotificationChannel(CHANNEL_ID);
                if (channel == null) {
                    String channelName;
                    String channelDesc;
                    try {
                        channelName = context.getString(io.github.drawerdev.lanshare.R.string.notif_channel_name);
                        channelDesc = context.getString(io.github.drawerdev.lanshare.R.string.notif_channel_desc);
                    } catch (Throwable t) {
                        channelName = "File Transfers";
                        channelDesc = "PocketHop active transfer notifications";
                    }

                    channel = new NotificationChannel(
                            CHANNEL_ID,
                            channelName,
                            NotificationManager.IMPORTANCE_LOW);
                    channel.setDescription(channelDesc);
                    channel.setShowBadge(false);
                    channel.enableVibration(false);
                    channel.setSound(null, null);
                    nm.createNotificationChannel(channel);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Builds a Notification on API 26+ attached to the transfer NotificationChannel.
     *
     * @param context  application context
     * @param title    notification title
     * @param content  notification body content
     * @param progress current progress value (-1 for indeterminate)
     * @param max      max progress value (0 for no progress bar)
     * @return Notification instance
     */
    public static Notification buildNotification(Context context, String title, String content, int progress, int max) {
        ensureChannelCreated(context);

        Intent intent = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(context, 0, intent != null ? intent : new Intent(), flags);

        Notification.Builder builder = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(io.github.drawerdev.lanshare.R.drawable.ic_stat_pockethop)
                .setContentTitle(title != null ? title : "PocketHop")
                .setContentText(content != null ? content : "")
                .setContentIntent(pi)
                .setOngoing(true);
        builder.setColor(context.getColor(io.github.drawerdev.lanshare.R.color.accent_primary));

        if (max > 0) {
            builder.setProgress(max, progress >= 0 ? progress : 0, progress < 0);
        }

        return builder.build();
    }
}
