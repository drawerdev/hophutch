// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;

/**
 * ConsentNoticePort implementation for API 9–15 using the legacy Notification constructor.
 */
public class LegacyConsentNoticeApi9 implements ConsentNoticePort {

    @Override
    @SuppressWarnings("deprecation")
    public Notification build(Context context, String title, String text, PendingIntent open) {
        try {
            int icon = context.getApplicationInfo().icon;
            if (icon == 0) {
                icon = android.R.drawable.stat_sys_download;
            }
            Notification notification = new Notification(icon, title, System.currentTimeMillis());
            notification.flags |= Notification.FLAG_AUTO_CANCEL;
            notification.defaults |= Notification.DEFAULT_SOUND;
            // setLatestEventInfo was removed from newer compileSdk, so it is called by reflection.
            try {
                java.lang.reflect.Method method = Notification.class.getMethod(
                        "setLatestEventInfo", Context.class, CharSequence.class, CharSequence.class, PendingIntent.class);
                method.invoke(notification, context, title, text, open);
            } catch (Throwable ignored) {
                notification.contentIntent = open;
            }
            return notification;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
