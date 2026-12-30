// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import android.net.Uri;
import io.github.drawerdev.lanshare.core.MimeTypes;
import java.io.File;
import java.util.List;
import java.util.UUID;

/**
 * Metadata and transfer progress state for an individual file or payload.
 */
public class TransferItem {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_TRANSFERRING = 1;
    public static final int STATUS_COMPLETED = 2;
    public static final int STATUS_FAILED = 3;
    public static final int STATUS_CANCELLED = 4;

    private final String id;
    private final String name;
    private volatile long size;
    private final String mimeType;
    private final Object uriOrFile;

    private volatile long bytesTransferred = 0;
    private volatile int status = STATUS_PENDING;
    private volatile String error = null;
    private volatile Object savedRef = null;
    private volatile Uri openUri = null;

    public TransferItem(String name, long size, String mimeType, Object uriOrFile) {
        this(UUID.randomUUID().toString(), name, size, mimeType, uriOrFile);
    }

    public TransferItem(String id, String name, long size, String mimeType, Object uriOrFile) {
        this.id = id != null ? id : UUID.randomUUID().toString();
        this.name = name != null && name.length() > 0 ? name : "unnamed_file";
        this.size = size;
        this.mimeType = MimeTypes.clean(mimeType);
        this.uriOrFile = uriOrFile;
    }

    public static TransferItem fromFile(File file) {
        if (file == null || !file.exists()) {
            throw new IllegalArgumentException("File must exist");
        }
        String name = file.getName();
        long size = file.length();
        String mime = guessMimeType(name);
        return new TransferItem(name, size, mime, file);
    }

    public static TransferItem fromUri(Uri uri, String displayName, long size, String mimeType) {
        if (uri == null) {
            throw new IllegalArgumentException("Uri cannot be null");
        }
        String mime = mimeType != null ? mimeType : guessMimeType(displayName);
        return new TransferItem(displayName, size, mime, uri);
    }

    /** The File or Uri a received item was saved to. */
    public Object getSavedRef() {
        return savedRef;
    }

    public void setSavedRef(Object savedRef) {
        this.savedRef = savedRef;
    }

    public Uri getOpenUri() {
        return openUri;
    }

    public void setOpenUri(Uri openUri) {
        this.openUri = openUri;
    }

    /** Same content with fresh progress and status, for sending again. */
    public TransferItem copyForSending() {
        return new TransferItem(id, name, size, mimeType, uriOrFile);
    }

    /**
     * Adds an item, or puts it in the place of the one already there for the same File or Uri.
     * It keeps its own id: the old one may belong to a send that takes its items off the list when it ends.
     */
    static void addOrReplace(List<TransferItem> items, TransferItem item) {
        for (int i = 0; item.uriOrFile != null && i < items.size(); i++) {
            if (item.uriOrFile.equals(items.get(i).uriOrFile)) {
                items.set(i, item);
                return;
            }
        }
        items.add(item);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    public String getMimeType() {
        return mimeType;
    }

    public Object getUriOrFile() {
        return uriOrFile;
    }

    public long getBytesTransferred() {
        return bytesTransferred;
    }

    public void setBytesTransferred(long bytesTransferred) {
        this.bytesTransferred = Math.min(bytesTransferred, size > 0 ? size : Long.MAX_VALUE);
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public int getProgressPercent() {
        if (size <= 0) {
            return status == STATUS_COMPLETED ? 100 : 0;
        }
        long p = (bytesTransferred * 100L) / size;
        return (int) Math.min(100L, Math.max(0L, p));
    }

    public boolean isFinished() {
        return status == STATUS_COMPLETED || status == STATUS_FAILED || status == STATUS_CANCELLED;
    }

    public static String guessMimeType(String filename) {
        if (filename == null) {
            return "application/octet-stream";
        }
        String lower = filename.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        } else if (lower.endsWith(".png")) {
            return "image/png";
        } else if (lower.endsWith(".gif")) {
            return "image/gif";
        } else if (lower.endsWith(".webp")) {
            return "image/webp";
        } else if (lower.endsWith(".mp4") || lower.endsWith(".m4v")) {
            return "video/mp4";
        } else if (lower.endsWith(".mkv")) {
            return "video/x-matroska";
        } else if (lower.endsWith(".mp3")) {
            return "audio/mpeg";
        } else if (lower.endsWith(".flac")) {
            return "audio/flac";
        } else if (lower.endsWith(".pdf")) {
            return "application/pdf";
        } else if (lower.endsWith(".zip")) {
            return "application/zip";
        } else if (lower.endsWith(".apk")) {
            return "application/vnd.android.package-archive";
        } else if (lower.endsWith(".txt") || lower.endsWith(".log") || lower.endsWith(".md")) {
            return "text/plain";
        }
        return "application/octet-stream";
    }
}
