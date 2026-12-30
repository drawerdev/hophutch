// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Storage helpers for API 21+ ACTION_OPEN_DOCUMENT_TREE without AndroidX DocumentFile dependency.
 */
@TargetApi(21)
public class Api21DocumentTree {

    /**
     * Persists read and write permissions for a user-selected tree URI.
     *
     * @param context application context
     * @param treeUri user-selected tree URI
     */
    public static void takePersistablePermissions(Context context, Uri treeUri) {
        if (context == null || treeUri == null) {
            return;
        }
        try {
            int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
            context.getContentResolver().takePersistableUriPermission(treeUri, takeFlags);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Creates a document file inside a user-selected tree directory.
     *
     * @param context     application context
     * @param treeUri     tree URI
     * @param mimeType    MIME type
     * @param displayName target filename
     * @return newly created document URI, or null on failure
     */
    public static Uri createDocumentInTree(Context context, Uri treeUri, String mimeType, String displayName) {
        if (context == null || treeUri == null || displayName == null) {
            return null;
        }
        try {
            String treeDocId = DocumentsContract.getTreeDocumentId(treeUri);
            Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId);
            String targetMime = mimeType != null && mimeType.length() > 0 ? mimeType : "application/octet-stream";
            return DocumentsContract.createDocument(context.getContentResolver(), docUri, targetMime, displayName);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Opens an OutputStream for writing to a document created in a tree.
     *
     * @param context application context
     * @param fileUri document URI
     * @return OutputStream
     * @throws IOException on I/O error
     */
    public static OutputStream openOutputStream(Context context, Uri fileUri) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        OutputStream os = resolver.openOutputStream(fileUri, "w");
        if (os == null) {
            throw new IOException("Failed to open output stream for tree document: " + fileUri);
        }
        return os;
    }
}
