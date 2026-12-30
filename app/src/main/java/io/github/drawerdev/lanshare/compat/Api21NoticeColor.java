// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;
import android.app.Notification;
import android.content.Context;

/**
 * Accent color behind the small notification icon (API 21+).
 */
@TargetApi(21)
public final class Api21NoticeColor {

    private Api21NoticeColor() {
    }

    @SuppressWarnings("deprecation")
    public static void apply(Context context, Notification notification) {
        notification.color = context.getResources().getColor(io.github.drawerdev.lanshare.R.color.accent_primary);
    }
}
