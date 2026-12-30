// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/** Opens the system screen where the user can turn on the hotspot. The app never turns it on. */
public final class TetherSettings {

    private TetherSettings() {
    }

    /** Returns false when no settings screen could be opened. */
    public static boolean open(Context context) {
        Intent[] intents = {
            new Intent("android.settings.TETHER_SETTINGS"),
            new Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings"),
            new Intent(Settings.ACTION_WIRELESS_SETTINGS),
            new Intent(Settings.ACTION_SETTINGS)
        };
        for (int i = 0; i < intents.length; i++) {
            try {
                context.startActivity(intents[i]);
                return true;
            } catch (ActivityNotFoundException e) {
                // try the next one
            } catch (SecurityException e) {
                // not open to other apps on this device
            }
        }
        return false;
    }
}
