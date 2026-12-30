// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import io.github.drawerdev.lanshare.transfer.TransferItem;
import java.io.File;

/** Opens a received file or address in another app. */
public final class OpenFile {

    public static final int OPENED = 0;
    /** There is no address that another app may read yet. */
    public static final int NOT_READY = 1;
    public static final int NO_APP = 2;

    private OpenFile() {
    }

    /** The address must already be known to be a plain http or https URL. */
    public static int openUrl(Context context, String url) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            return OPENED;
        } catch (Exception e) {
            return NO_APP;
        }
    }

    public static int open(Context context, TransferItem item) {
        Uri uri = item.getOpenUri();
        if (uri == null) {
            Object saved = item.getSavedRef();
            if (saved instanceof Uri) {
                uri = (Uri) saved;
            } else if (saved instanceof File && Build.VERSION.SDK_INT < 24) {
                // Android 7+ refuses file: addresses handed to other apps
                uri = Uri.fromFile((File) saved);
            }
        }
        if (uri == null) {
            return NOT_READY;
        }
        String mime = item.getMimeType();
        if ("application/octet-stream".equals(mime)) {
            mime = TransferItem.guessMimeType(item.getName());
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(intent);
            return OPENED;
        } catch (Exception e) {
            return NO_APP;
        }
    }
}
