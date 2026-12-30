// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import android.os.Build;
import io.github.drawerdev.lanshare.core.ContentDisposition;
import io.github.drawerdev.lanshare.core.Utf8;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;

/**
 * Handles HTTP/1.1 file streaming with Range (206 Partial Content) support and API 9 32-bit off_t guards.
 */
public final class RangeFileSender {

    private static final int BUFFER_SIZE = 32768; // 32 KB buffer

    public interface StreamProgressListener {
        void onBytesSent(long bytesSent);
    }

    /** A failure after the response has begun: nothing more may be written to it. */
    public static final class BodyException extends IOException {
        BodyException(Throwable cause) {
            initCause(cause);
        }
    }

    private RangeFileSender() {
    }

    /**
     * Sends a file or stream over an HTTP output stream, supporting Range 206 requests.
     *
     * @param in               stream already opened on the target, at its start; always closed here
     * @param uriOrFile        target file or content URI
     * @param filename         file display name
     * @param totalLength      total file size in bytes
     * @param mimeType         MIME type string
     * @param rangeHeader      HTTP Range header string (nullable)
     * @param out              Socket output stream
     * @param progressListener progress callback (nullable)
     * @throws BodyException if it fails once the response has begun
     * @throws IOException   on network or file error before that
     */
    public static void sendFile(InputStream in, Object uriOrFile, String filename, long totalLength,
                                String mimeType, String rangeHeader, OutputStream out,
                                StreamProgressListener progressListener) throws IOException {
        try {
            send(in, uriOrFile, filename, totalLength, mimeType, rangeHeader, out, progressListener);
        } finally {
            Utf8.closeQuietly(in);
        }
    }

    private static void send(InputStream in, Object uriOrFile, String filename, long totalLength,
                             String mimeType, String rangeHeader, OutputStream out,
                             StreamProgressListener progressListener) throws IOException {

        long start = 0;
        long end = totalLength - 1;
        boolean isRange = false;

        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            String spec = rangeHeader.substring(6).trim();
            int dash = spec.indexOf('-');
            if (dash >= 0) {
                try {
                    String startStr = spec.substring(0, dash).trim();
                    String endStr = spec.substring(dash + 1).trim();
                    if (startStr.length() > 0) {
                        start = Long.parseLong(startStr);
                    }
                    if (endStr.length() > 0) {
                        end = Long.parseLong(endStr);
                    }
                    isRange = true;
                } catch (NumberFormatException ignored) {
                }
            }
        }

        if (totalLength > 0 && start >= totalLength) {
            byte[] err = Utf8.encode("HTTP/1.1 416 Range Not Satisfiable\r\n"
                    + "Content-Range: bytes */" + totalLength + "\r\n"
                    + "Content-Length: 0\r\n\r\n");
            out.write(err);
            out.flush();
            return;
        }

        if (end < start || end >= totalLength) {
            end = totalLength > 0 ? totalLength - 1 : 0;
        }

        long contentLength = totalLength > 0 ? (end - start + 1) : totalLength;
        String mime = (mimeType != null && mimeType.length() > 0) ? mimeType : "application/octet-stream";

        StringBuilder header = new StringBuilder(256);
        if (isRange && totalLength > 0) {
            header.append("HTTP/1.1 206 Partial Content\r\n");
            header.append("Content-Range: bytes ").append(start).append("-").append(end).append("/").append(totalLength).append("\r\n");
        } else {
            header.append("HTTP/1.1 200 OK\r\n");
        }

        header.append("Content-Type: ").append(mime).append("\r\n");
        if (totalLength > 0) {
            header.append("Content-Length: ").append(contentLength).append("\r\n");
        }
        header.append("Accept-Ranges: bytes\r\n");
        if (filename != null && filename.length() > 0) {
            header.append("Content-Disposition: ").append(ContentDisposition.attachment(filename)).append("\r\n");
        }
        header.append("Connection: close\r\n\r\n");

        // API 9 32-bit off_t safety: if seeking > 2GB on legacy Android with File
        boolean seekFile = start > 0 && uriOrFile instanceof File && ((File) uriOrFile).exists();
        // Large seek on early Dalvik off_t might fail, use buffered skip
        boolean skipByRead = seekFile && Build.VERSION.SDK_INT <= 15 && start > Integer.MAX_VALUE;

        // Opened before the response begins, so that a failure can still be answered
        RandomAccessFile raf = seekFile && !skipByRead ? new RandomAccessFile((File) uriOrFile, "r") : null;
        try {
            out.write(Utf8.encode(header.toString()));
            out.flush();

            if (skipByRead) {
                streamWithSkip(in, start, contentLength, out, progressListener);
                return;
            }

            if (raf != null) {
                raf.seek(start);
                byte[] buffer = new byte[BUFFER_SIZE];
                long remaining = contentLength;

                while (remaining > 0) {
                    int toRead = (int) Math.min(buffer.length, remaining);
                    int read = raf.read(buffer, 0, toRead);
                    if (read < 0) {
                        break;
                    }
                    out.write(buffer, 0, read);
                    remaining -= read;
                    if (progressListener != null) {
                        progressListener.onBytesSent(read);
                    }
                }
                out.flush();
                return;
            }

            // Generic stream for Content URIs or start == 0
            if (start > 0) {
                long skipped = 0;
                while (skipped < start) {
                    long s = in.skip(start - skipped);
                    if (s <= 0) {
                        if (in.read() < 0) {
                            break;
                        }
                        skipped++;
                    } else {
                        skipped += s;
                    }
                }
            }

            byte[] buffer = new byte[BUFFER_SIZE];
            long remaining = contentLength;
            while (remaining > 0 || totalLength <= 0) {
                int toRead = totalLength > 0 ? (int) Math.min(buffer.length, remaining) : buffer.length;
                int read = in.read(buffer, 0, toRead);
                if (read < 0) {
                    break;
                }
                out.write(buffer, 0, read);
                if (totalLength > 0) {
                    remaining -= read;
                }
                if (progressListener != null) {
                    progressListener.onBytesSent(read);
                }
            }
            out.flush();
        } catch (Throwable t) {
            throw new BodyException(t);
        } finally {
            if (raf != null) {
                try {
                    raf.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void streamWithSkip(InputStream in, long start, long length, OutputStream out,
                                       StreamProgressListener listener) throws IOException {
        long skipped = 0;
        byte[] discard = new byte[BUFFER_SIZE];
        while (skipped < start) {
            int toSkip = (int) Math.min(discard.length, start - skipped);
            int r = in.read(discard, 0, toSkip);
            if (r < 0) {
                break;
            }
            skipped += r;
        }

        byte[] buffer = new byte[BUFFER_SIZE];
        long remaining = length;
        while (remaining > 0) {
            int toRead = (int) Math.min(buffer.length, remaining);
            int read = in.read(buffer, 0, toRead);
            if (read < 0) {
                break;
            }
            out.write(buffer, 0, read);
            remaining -= read;
            if (listener != null) {
                listener.onBytesSent(read);
            }
        }
        out.flush();
    }
}
