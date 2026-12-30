// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;

/**
 * ClipboardPort implementation for Android API 9–10 using android.text.ClipboardManager.
 */
public class LegacyClipboardApi9 implements ClipboardPort {

    @Override
    @SuppressWarnings("deprecation")
    public String getText(Context context) {
        try {
            android.text.ClipboardManager cm = (android.text.ClipboardManager)
                    context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasText()) {
                CharSequence cs = cm.getText();
                return cs != null ? cs.toString() : "";
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean setText(Context context, String text) {
        try {
            android.text.ClipboardManager cm = (android.text.ClipboardManager)
                    context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setText(text != null ? text : "");
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
