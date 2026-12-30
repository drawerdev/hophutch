// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.compat.ApiCompat;

/**
 * Posts and cancels the "accept incoming request?" notification used while the app is in the background.
 * The text of a received message is never put into the notification (it shows on the lock screen).
 */
final class ConsentNotifier {

    /** The foreground service notification uses 1001. */
    private static final int NOTIFICATION_ID = 1002;

    private final Context context;

    ConsentNotifier(Context context) {
        this.context = context.getApplicationContext();
    }

    @SuppressLint("UnspecifiedImmutableFlag")
    void show(ConsentRequest request) {
        try {
            String body;
            if (request.isText()) {
                body = context.getString(R.string.notif_consent_text, request.getRemoteAlias());
            } else {
                body = context.getString(R.string.notif_consent_files,
                        request.getRemoteAlias(), request.getSession().getItemCount());
            }

            Intent intent = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
            if (intent == null) {
                intent = new Intent();
            }
            // Bring the main screen back even when a picker or the QR scanner is in front.
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent open = PendingIntent.getActivity(context, 1, intent, flags);

            Notification notification = ApiCompat.getConsentNoticePort().build(
                    context, context.getString(R.string.notif_consent_title), body, open);
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (notification != null && nm != null) {
                nm.notify(NOTIFICATION_ID, notification);
            }
        } catch (Throwable ignored) {
            // Without the notification permission (Android 13+) or on any failure the request still times out.
        }
    }

    void cancel() {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.cancel(NOTIFICATION_ID);
            }
        } catch (Throwable ignored) {
        }
    }
}
