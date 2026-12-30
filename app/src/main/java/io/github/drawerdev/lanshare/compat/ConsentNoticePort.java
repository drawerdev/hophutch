// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;

/**
 * Abstraction port for the "incoming request" notification shown while the app is in the background.
 */
public interface ConsentNoticePort {

    /**
     * Builds an auto-cancel, non-ongoing notification that opens the app when tapped.
     *
     * @param context application context
     * @param title   notification title
     * @param text    notification body (never the content of received text)
     * @param open    intent fired on tap
     * @return Notification, or null if it could not be built
     */
    Notification build(Context context, String title, String text, PendingIntent open);
}
