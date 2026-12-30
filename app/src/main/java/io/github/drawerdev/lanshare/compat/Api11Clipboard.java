// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

/**
 * ClipboardPort implementation for Android API 11+ using android.content.ClipboardManager.
 */
@TargetApi(11)
public class Api11Clipboard implements ClipboardPort {

    @Override
    public String getText(Context context) {
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData clip = cm.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    ClipData.Item item = clip.getItemAt(0);
                    CharSequence text = item.coerceToText(context);
                    return text != null ? text.toString() : "";
                }
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    @Override
    public boolean setText(Context context, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                ClipData clip = ClipData.newPlainText("PocketHop", text != null ? text : "");
                cm.setPrimaryClip(clip);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
