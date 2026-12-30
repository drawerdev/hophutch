// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Sliding-window streaming multipart/form-data parser with O(1) heap allocation.
 * Never loads entire file contents into memory; streams bytes directly to an OutputStream callback.
 * Configurable fixed buffer size (default 16KB). Compatible with Android API 9+.
 */
public final class MultipartStreamParser {

    public static final int DEFAULT_BUFFER_SIZE = 16384; // 16KB

    /**
     * Callback for streaming parts as they are parsed.
     */
    public interface PartCallback {
        /**
         * Called when a new part header has been parsed.
         *
         * @param name        form field name
         * @param filename    uploaded filename (or null if normal form field)
         * @param contentType MIME content type (or null if unspecified)
         * @return destination OutputStream to write part body bytes into (or null to discard)
         * @throws IOException on write error
         */
        OutputStream onPartStart(String name, String filename, String contentType) throws IOException;

        /**
         * Called when all bytes for the part have been written.
         *
         * @param name         form field name
         * @param filename     uploaded filename (or null if normal form field)
         * @param bytesWritten total bytes written for this part
         * @throws IOException on handling error
         */
        void onPartEnd(String name, String filename, long bytesWritten) throws IOException;
    }

    private final int bufferSize;

    public MultipartStreamParser() {
        this(DEFAULT_BUFFER_SIZE);
    }

    public MultipartStreamParser(int bufferSize) {
        if (bufferSize < 2048) {
            throw new IllegalArgumentException("Buffer size must be at least 2048 bytes");
        }
        this.bufferSize = bufferSize;
    }

    /**
     * Parses a multipart/form-data stream.
     *
     * @param in       input stream of HTTP request body
     * @param boundary multipart boundary string (without leading dashes)
     * @param callback streaming part callback
     * @throws IOException on I/O error or malformed stream
     */
    public void parse(InputStream in, String boundary, PartCallback callback) throws IOException {
        if (in == null || boundary == null || boundary.length() == 0 || callback == null) {
            throw new IllegalArgumentException("Invalid input parameters");
        }

        byte[] delim = Utf8.encode("\r\n--" + boundary);
        byte[] initialDelim = Utf8.encode("--" + boundary);

        ByteBufferStream reader = new ByteBufferStream(in, bufferSize);

        // 1. Skip to initial boundary
        if (!reader.skipTo(initialDelim)) {
            return; // Empty stream or boundary not found
        }

        // 2. Read delimiter tail: could be CRLF, LF, or "--" (closing boundary)
        int c1 = reader.read();
        if (c1 == '-') {
            int c2 = reader.read();
            if (c2 == '-') {
                return; // Immediately closed
            }
        } else if (c1 == '\r') {
            reader.read(); // skip '\n'
        }

        // 3. Loop over parts
        while (true) {
            // Read part headers
            String headers = reader.readHeaders();
            if (headers == null || headers.length() == 0) {
                break;
            }

            String name = extractHeaderParam(headers, "Content-Disposition", "name");
            String filename = extractHeaderParam(headers, "Content-Disposition", "filename");
            String contentType = extractHeaderValue(headers, "Content-Type");

            OutputStream out = callback.onPartStart(name, filename, contentType);
            long bytesWritten = 0;
            boolean delimiterFound = false;

            // Stream part payload until delim ("\r\n--" + boundary)
            while (true) {
                reader.ensureBuffered(delim.length);
                if (reader.available() == 0) {
                    break;
                }

                int matchPos = reader.indexOf(delim);
                if (matchPos >= 0) {
                    int safeCount = matchPos - reader.head;
                    if (safeCount > 0) {
                        if (out != null) {
                            reader.writeTo(out, safeCount);
                        } else {
                            reader.skip(safeCount);
                        }
                        bytesWritten += safeCount;
                    }
                    if (out != null) {
                        out.flush();
                    }
                    reader.skip(delim.length); // skip delim
                    delimiterFound = true;
                    break; // Part finished!
                } else {
                    int partial = reader.longestSuffixMatch(delim);
                    int safeCount = reader.available() - partial;
                    if (safeCount > 0) {
                        if (out != null) {
                            reader.writeTo(out, safeCount);
                        } else {
                            reader.skip(safeCount);
                        }
                        bytesWritten += safeCount;
                    }
                    reader.compact();
                    if (!reader.refill()) {
                        // EOF reached without delimiter
                        if (partial > 0) {
                            if (out != null) {
                                reader.writeTo(out, partial);
                            } else {
                                reader.skip(partial);
                            }
                            bytesWritten += partial;
                        }
                        break;
                    }
                }
            }

            if (!delimiterFound) {
                throw new IOException("Multipart stream truncated");
            }
            callback.onPartEnd(name, filename, bytesWritten);

            // Check if boundary was closing boundary ("--")
            int b1 = reader.read();
            if (b1 == '-') {
                int b2 = reader.read();
                if (b2 == '-') {
                    break; // All parts parsed!
                }
            } else if (b1 == '\r') {
                reader.read(); // skip '\n'
            }
        }
    }

    private static final class ByteBufferStream {
        private final InputStream in;
        private final byte[] buf;
        int head = 0;
        int tail = 0;
        private boolean eof = false;

        public ByteBufferStream(InputStream in, int size) {
            this.in = in;
            this.buf = new byte[size];
        }

        public int available() {
            return tail - head;
        }

        public int read() throws IOException {
            if (head >= tail) {
                if (!refill()) {
                    return -1;
                }
            }
            return buf[head++] & 0xFF;
        }

        public void skip(int count) {
            head = Math.min(head + count, tail);
        }

        public void writeTo(OutputStream out, int count) throws IOException {
            out.write(buf, head, count);
            head += count;
        }

        public void compact() {
            if (head > 0) {
                int rem = tail - head;
                if (rem > 0) {
                    System.arraycopy(buf, head, buf, 0, rem);
                }
                tail = rem;
                head = 0;
            }
        }

        public boolean refill() throws IOException {
            if (eof) {
                return false;
            }
            if (head > 0) {
                compact();
            }
            int r = in.read(buf, tail, buf.length - tail);
            if (r < 0) {
                eof = true;
                return false;
            }
            tail += r;
            return true;
        }

        public void ensureBuffered(int needed) throws IOException {
            while ((tail - head) < needed && !eof) {
                if (!refill()) {
                    break;
                }
            }
        }

        public boolean skipTo(byte[] target) throws IOException {
            int matchIdx = 0;
            while (true) {
                int b = read();
                if (b == -1) {
                    return false;
                }
                if (b == (target[matchIdx] & 0xFF)) {
                    matchIdx++;
                    if (matchIdx == target.length) {
                        return true;
                    }
                } else {
                    if (b == (target[0] & 0xFF)) {
                        matchIdx = 1;
                    } else {
                        matchIdx = 0;
                    }
                }
            }
        }

        public String readHeaders() throws IOException {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            int state = 0;
            while (true) {
                int b = read();
                if (b == -1) {
                    if (baos.size() == 0) return null;
                    break;
                }
                baos.write(b);
                if (baos.size() > 8192) {
                    throw new IOException("Part header exceeds 8KB");
                }

                if (b == '\r') {
                    if (state == 0 || state == 2) state++;
                    else state = 1;
                } else if (b == '\n') {
                    if (state == 1) state = 2;
                    else if (state == 3) break; // \r\n\r\n
                    else if (state == 0) state = 2;
                    else if (state == 2) break; // \n\n
                    else state = 0;
                } else {
                    state = 0;
                }
            }
            return Utf8.decode(baos.toByteArray());
        }

        public int indexOf(byte[] target) {
            if (target.length == 0 || (tail - head) < target.length) {
                return -1;
            }
            byte first = target[0];
            int max = tail - target.length;

            for (int i = head; i <= max; i++) {
                if (buf[i] != first) {
                    while (++i <= max && buf[i] != first) ;
                }
                if (i <= max) {
                    int j = i + 1;
                    int end = j + target.length - 1;
                    for (int k = 1; j < end && buf[j] == target[k]; j++, k++) ;
                    if (j == end) {
                        return i;
                    }
                }
            }
            return -1;
        }

        public int longestSuffixMatch(byte[] target) {
            int avail = tail - head;
            int maxMatch = Math.min(avail, target.length - 1);
            for (int len = maxMatch; len > 0; len--) {
                boolean match = true;
                for (int i = 0; i < len; i++) {
                    if (buf[tail - len + i] != target[i]) {
                        match = false;
                        break;
                    }
                }
                if (match) {
                    return len;
                }
            }
            return 0;
        }
    }

    public static String extractHeaderParam(String headers, String headerName, String paramName) {
        String line = getHeaderLine(headers, headerName);
        if (line == null) {
            return null;
        }

        String search = paramName + "=";
        int idx = line.indexOf(search);
        if (idx < 0) {
            return null;
        }

        int valStart = idx + search.length();
        if (valStart >= line.length()) {
            return "";
        }

        if (line.charAt(valStart) == '"') {
            int valEnd = line.indexOf('"', valStart + 1);
            if (valEnd >= 0) {
                return line.substring(valStart + 1, valEnd);
            }
            return line.substring(valStart + 1);
        } else {
            int semi = line.indexOf(';', valStart);
            if (semi >= 0) {
                return line.substring(valStart, semi).trim();
            }
            return line.substring(valStart).trim();
        }
    }

    public static String extractHeaderValue(String headers, String headerName) {
        String line = getHeaderLine(headers, headerName);
        if (line == null) {
            return null;
        }
        int semi = line.indexOf(';');
        if (semi >= 0) {
            return line.substring(0, semi).trim();
        }
        return line.trim();
    }

    private static String getHeaderLine(String headers, String headerName) {
        String[] lines = headers.split("\r?\n");
        String prefix = headerName.toLowerCase() + ":";
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i].trim();
            if (l.toLowerCase().startsWith(prefix)) {
                return l.substring(prefix.length()).trim();
            }
        }
        return null;
    }
}
