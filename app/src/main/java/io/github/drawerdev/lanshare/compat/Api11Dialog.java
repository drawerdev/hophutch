// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Build;

/**
 * Dialogs with the look of the device. The app theme goes back to Android 2.3, so on newer
 * versions its dialogs would look that old too.
 */
@TargetApi(11)
public final class Api11Dialog {

    private Api11Dialog() {
    }

    @SuppressWarnings("deprecation")
    public static AlertDialog.Builder builder(Context context, boolean dark) {
        int theme;
        if (Build.VERSION.SDK_INT >= 22) {
            theme = dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                    : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        } else if (Build.VERSION.SDK_INT >= 14) {
            theme = dark ? AlertDialog.THEME_DEVICE_DEFAULT_DARK : AlertDialog.THEME_DEVICE_DEFAULT_LIGHT;
        } else {
            theme = dark ? AlertDialog.THEME_HOLO_DARK : AlertDialog.THEME_HOLO_LIGHT;
        }
        return new AlertDialog.Builder(context, theme);
    }

    /** The context that views placed in the dialog must be made with. */
    public static Context context(AlertDialog.Builder builder) {
        return builder.getContext();
    }
}
