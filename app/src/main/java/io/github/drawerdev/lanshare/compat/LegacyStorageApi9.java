// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;
import io.github.drawerdev.lanshare.core.NumberedName;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * StoragePort implementation for API 9–28 using standard File I/O in the public Downloads directory.
 */
public class LegacyStorageApi9 implements StoragePort {

    private static final long FAT32_MAX_FILE_SIZE = 4294967295L; // 4 GiB - 1 byte

    @Override
    public OutputStream openOutputStream(Context context, String filename, String mimeType, long totalBytes) throws IOException {
        File downloadDir = getDownloadFolder(context);
        if (!downloadDir.exists()) {
            if (!downloadDir.mkdirs() && !downloadDir.isDirectory()) {
                throw new IOException("Failed to create download folder: " + downloadDir.getAbsolutePath());
            }
        }

        File targetFile = resolveCollision(downloadDir, filename);
        return new DiscardableFileOutputStream(targetFile);
    }

    @Override
    public InputStream openInputStream(Context context, Object uriOrFile) throws IOException {
        if (uriOrFile instanceof byte[]) {
            return new ByteArrayInputStream((byte[]) uriOrFile);
        } else if (uriOrFile instanceof File) {
            return new FileInputStream((File) uriOrFile);
        } else if (uriOrFile instanceof Uri) {
            InputStream is = context.getContentResolver().openInputStream((Uri) uriOrFile);
            if (is == null) {
                throw new IOException("ContentResolver returned null for URI: " + uriOrFile);
            }
            return is;
        } else if (uriOrFile instanceof String) {
            return new FileInputStream(new File((String) uriOrFile));
        }
        throw new IOException("Unsupported input type: " + (uriOrFile != null ? uriOrFile.getClass().getName() : "null"));
    }

    @Override
    public long getAvailableBytes(Context context) {
        try {
            File folder = getDownloadFolder(context);
            if (!folder.exists()) {
                folder.mkdirs();
            }
            StatFs stat = new StatFs(folder.getPath());
            long blockSize = stat.getBlockSize();
            long availableBlocks = stat.getAvailableBlocks();
            return availableBlocks * blockSize;
        } catch (Throwable t) {
            return -1L;
        }
    }

    @Override
    public String getStorageDirectoryDescription(Context context) {
        return getDownloadFolder(context).getAbsolutePath();
    }

    @Override
    public boolean checkStorageSpace(Context context, long requiredBytes) {
        if (requiredBytes < 0) {
            return true;
        }
        // FAT32 physical file size ceiling check
        if (requiredBytes > FAT32_MAX_FILE_SIZE) {
            return false;
        }
        long available = getAvailableBytes(context);
        return available <= 0 || available >= requiredBytes;
    }

    public static File getDownloadFolder(Context context) {
        File publicDir = null;
        try {
            if (Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
                publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            }
        } catch (Throwable ignored) {
        }
        if (publicDir == null) {
            publicDir = context.getExternalFilesDir(null);
        }
        if (publicDir == null) {
            publicDir = context.getFilesDir();
        }
        return new File(publicDir, "HopHutch");
    }

    /** Where 1.0.0 saved received files, next to the current folder. It is left as it is. */
    static File getOldDownloadFolder(Context context) {
        return new File(getDownloadFolder(context).getParentFile(), "PocketHop");
    }

    /** The current folder if it holds a file, else the old one if it does, else null. */
    static File pickReceivedFolder(File current, File old) {
        if (hasFiles(current)) {
            return current;
        }
        return hasFiles(old) ? old : null;
    }

    /** True when the folder holds at least one visible file; false if it is missing or unreadable. */
    static boolean hasFiles(File dir) {
        File[] files = dir.listFiles();
        if (files == null) {
            return false;
        }
        for (int i = 0; i < files.length; i++) {
            if (files[i].isFile() && !files[i].isHidden()) {
                return true;
            }
        }
        return false;
    }

    private static File resolveCollision(File dir, String filename) {
        File file = new File(dir, filename);
        if (!file.exists()) {
            return file;
        }
        int counter = 1;
        while (file.exists() && counter < 1000) {
            file = new File(dir, NumberedName.of(filename, counter));
            counter++;
        }
        return file;
    }

    /** FileOutputStream that can delete its file when the upload turns out to be incomplete. */
    private static final class DiscardableFileOutputStream extends FileOutputStream
            implements DiscardableOutput, SavedOutput {
        private final File file;

        DiscardableFileOutputStream(File file) throws IOException {
            super(file);
            this.file = file;
        }

        @Override
        public Object getSavedRef() {
            return file;
        }

        @Override
        public void discard() {
            try {
                close();
            } catch (Throwable ignored) {
            }
            try {
                file.delete();
            } catch (Throwable ignored) {
            }
        }
    }
}
