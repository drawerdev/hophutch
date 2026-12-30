// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;

import android.content.ClipData;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * StoragePort implementation for API 19+ supporting Storage Access Framework (SAF) URI resolution.
 */
@TargetApi(19)
public class Api19Storage extends LegacyStorageApi9 {

    @Override
    public InputStream openInputStream(Context context, Object uriOrFile) throws IOException {
        if (uriOrFile instanceof Uri) {
            Uri uri = (Uri) uriOrFile;
            ContentResolver resolver = context.getContentResolver();
            InputStream is = resolver.openInputStream(uri);
            if (is == null) {
                throw new IOException("Failed to open stream for SAF URI: " + uri);
            }
            return is;
        } else if (uriOrFile instanceof File) {
            return new FileInputStream((File) uriOrFile);
        } else if (uriOrFile instanceof String) {
            return new FileInputStream(new File((String) uriOrFile));
        }
        return super.openInputStream(context, uriOrFile);
    }

    /**
     * Queries display name from a Content/SAF URI.
     *
     * @param context application context
     * @param uri     target URI
     * @return display name or null if unavailable
     */
    public static String queryDisplayName(Context context, Uri uri) {
        if (uri == null) {
            return null;
        }
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    uri,
                    new String[]{OpenableColumns.DISPLAY_NAME},
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (col >= 0) {
                    return cursor.getString(col);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return uri.getLastPathSegment();
    }

    /**
     * Queries file size in bytes from a Content/SAF URI.
     *
     * @param context application context
     * @param uri     target URI
     * @return size in bytes or -1 if unknown
     */
    public static long queryFileSize(Context context, Uri uri) {
        if (uri == null) {
            return -1L;
        }
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    uri,
                    new String[]{OpenableColumns.SIZE},
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (col >= 0 && !cursor.isNull(col)) {
                    long size = cursor.getLong(col);
                    if (size > 0) {
                        return size;
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Throwable ignored) {
                }
            }
        }

        // Fallback to AssetFileDescriptor for gallery / media URIs where OpenableColumns.SIZE is missing
        AssetFileDescriptor afd = null;
        try {
            afd = context.getContentResolver().openAssetFileDescriptor(uri, "r");
            if (afd != null) {
                long len = afd.getLength();
                if (len >= 0) {
                    return len;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (afd != null) {
                try {
                    afd.close();
                } catch (Throwable ignored) {
                }
            }
        }

        return -1L;
    }

    /**
     * Safely takes persistable read permission for an ACTION_OPEN_DOCUMENT URI on API 19+.
     *
     * @param context application context
     * @param data    source Intent
     * @param uri     target URI
     */
    public static void tryTakePersistableReadPermission(Context context, Intent data, Uri uri) {
        if (context == null || uri == null) {
            return;
        }
        try {
            if (data != null && (data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) == 0) {
                return;
            }
            context.getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Extracts list of URIs from an Intent (supporting ClipData on API 16+ / 19+ and single getData()).
     * Encapsulated in Api19Storage to protect callers from Dalvik VerifyError on API 9-15.
     *
     * @param data Intent from onActivityResult
     * @return list of URIs
     */
    public static List<Uri> extractUris(Intent data) {
        List<Uri> uris = new ArrayList<Uri>();
        if (data == null) {
            return uris;
        }
        ClipData clipData = data.getClipData();
        if (clipData != null) {
            int count = clipData.getItemCount();
            for (int i = 0; i < count; i++) {
                ClipData.Item item = clipData.getItemAt(i);
                if (item != null) {
                    Uri uri = item.getUri();
                    if (uri != null && !uris.contains(uri)) {
                        uris.add(uri);
                    }
                }
            }
        }
        if (uris.isEmpty() && data.getData() != null) {
            uris.add(data.getData());
        }
        return uris;
    }
}
