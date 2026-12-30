// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import io.github.drawerdev.lanshare.core.NumberedName;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * StoragePort implementation for API 29+ (Android 10+) using MediaStore.Downloads with IS_PENDING.
 */
@TargetApi(29)
public class Api29MediaStore extends Api19Storage {

    private static final String RELATIVE_DOWNLOAD_PATH = "Download/PocketHop";
    private static final int MAX_NAME_ATTEMPTS = 20;

    @Override
    public OutputStream openOutputStream(final Context context, String filename, String mimeType, long totalBytes) throws IOException {
        final ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType != null && mimeType.length() > 0 ? mimeType : "application/octet-stream");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_DOWNLOAD_PATH);
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);

        // Android 10 rejects a name that is still held by a stale row (e.g. a leftover pending
        // entry whose file is gone) instead of renaming; try numbered names before giving up.
        Uri uri = null;
        for (int n = 0; n <= MAX_NAME_ATTEMPTS && uri == null; n++) {
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, NumberedName.of(filename, n));
            try {
                uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            } catch (Throwable t) {
                uri = null;
            }
        }

        if (uri == null) {
            return super.openOutputStream(context, filename, mimeType, totalBytes);
        }

        final Uri finalUri = uri;
        OutputStream rawOut = resolver.openOutputStream(finalUri, "w");
        if (rawOut == null) {
            throw new IOException("Failed to open output stream for MediaStore URI: " + finalUri);
        }

        return new PendingMediaOutput(rawOut, resolver, finalUri);
    }

    @Override
    public String getStorageDirectoryDescription(Context context) {
        return "Downloads/PocketHop";
    }

    /** Output into a pending MediaStore row; close() publishes it, discard() deletes it. */
    private static final class PendingMediaOutput extends FilterOutputStream
            implements DiscardableOutput, SavedOutput {
        private final ContentResolver resolver;
        private final Uri uri;
        private boolean isClosed = false;

        PendingMediaOutput(OutputStream raw, ContentResolver resolver, Uri uri) {
            super(raw);
            this.resolver = resolver;
            this.uri = uri;
        }

        // FilterOutputStream writes arrays one byte at a time; pass them through whole.
        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            out.write(b, off, len);
        }

        @Override
        public void close() throws IOException {
            if (!isClosed) {
                isClosed = true;
                try {
                    super.close();
                } finally {
                    try {
                        ContentValues completedValues = new ContentValues();
                        completedValues.put(MediaStore.MediaColumns.IS_PENDING, 0);
                        resolver.update(uri, completedValues, null, null);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }

        @Override
        public Object getSavedRef() {
            return uri;
        }

        @Override
        public void discard() {
            if (isClosed) {
                return;
            }
            isClosed = true;
            try {
                out.close();
            } catch (Throwable ignored) {
            }
            try {
                resolver.delete(uri, null, null);
            } catch (Throwable ignored) {
            }
        }
    }
}
