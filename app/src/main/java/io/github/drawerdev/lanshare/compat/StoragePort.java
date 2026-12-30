// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Abstraction port for file storage operations across Android API generations.
 */
public interface StoragePort {

    /**
     * Opens an output stream to save an incoming file.
     *
     * @param context    application context
     * @param filename   sanitized file name
     * @param mimeType   MIME type (optional/fallback)
     * @param totalBytes expected total file size in bytes
     * @return output stream ready for writing
     * @throws IOException on I/O error
     */
    OutputStream openOutputStream(Context context, String filename, String mimeType, long totalBytes) throws IOException;

    /**
     * Opens an input stream for reading a shared file or content URI.
     *
     * @param context   application context
     * @param uriOrFile File or Uri object
     * @return input stream ready for reading
     * @throws IOException on I/O error
     */
    InputStream openInputStream(Context context, Object uriOrFile) throws IOException;

    /**
     * Returns available storage space in bytes for incoming files.
     *
     * @param context application context
     * @return available bytes
     */
    long getAvailableBytes(Context context);

    /**
     * Returns a human-readable description of the current destination directory.
     *
     * @param context application context
     * @return directory description
     */
    String getStorageDirectoryDescription(Context context);

    /**
     * Checks if storage has sufficient free space, accounting for FAT32 4GB single-file limit.
     *
     * @param context       application context
     * @param requiredBytes size required for download/incoming file
     * @return true if space is sufficient and fits filesystem limits
     */
    boolean checkStorageSpace(Context context, long requiredBytes);
}
