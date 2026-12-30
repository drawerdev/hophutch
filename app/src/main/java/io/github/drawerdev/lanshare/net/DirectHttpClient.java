// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import io.github.drawerdev.lanshare.core.SubnetScanPlan;
import io.github.drawerdev.lanshare.core.Utf8;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.io.PushbackInputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/**
 * Raw Socket HTTP/1.1 client supporting 64-bit Content-Length streaming across all Android versions.
 * Avoids HttpURLConnection.setFixedLengthStreamingMode(long) API 19 limitation.
 */
public final class DirectHttpClient {

    private static final int BUFFER_SIZE = 32768;
    private static final int CANCEL_CHECK_MS = 500;
    private static final int INFO_TIMEOUT_MS = 5000;

    public interface StreamProgressListener {
        void onBytesSent(long bytesSent, long totalBytes);
    }

    /** Optional: a StreamProgressListener that also implements this can abort an upload in flight. */
    public interface CancelSignal {
        boolean isCancelled();
    }

    public static class HttpResponse {
        public final int statusCode;
        public final String statusMessage;
        public final Map<String, String> headers;
        public final byte[] body;

        public HttpResponse(int statusCode, String statusMessage, Map<String, String> headers, byte[] body) {
            this.statusCode = statusCode;
            this.statusMessage = statusMessage;
            this.headers = headers;
            this.body = body != null ? body : new byte[0];
        }

        public String getBodyString() {
            return Utf8.decode(body);
        }

        public String getHeader(String name) {
            if (headers == null || name == null) {
                return null;
            }
            return headers.get(name.toLowerCase(Locale.US));
        }
    }

    private static final int MAX_CONNECT_TIMEOUT_MS = 10000;

    /** The peer could not be connected to at all. */
    public static final class ConnectFailedException extends IOException {
        public ConnectFailedException(IOException cause) {
            super(cause.getMessage());
            initCause(cause);
        }
    }

    private DirectHttpClient() {
    }

    static void connect(Socket socket, String host, int port, int timeoutMs) throws ConnectFailedException {
        int timeout = Math.min(timeoutMs > 0 ? timeoutMs : 15000, MAX_CONNECT_TIMEOUT_MS);
        try {
            socket.connect(new InetSocketAddress(host, port), timeout);
        } catch (IOException e) {
            throw new ConnectFailedException(e);
        }
    }

    public static HttpResponse sendGet(String host, int port, String path,
                                       Map<String, String> extraHeaders, int timeoutMs) throws IOException {
        Socket socket = null;
        try {
            socket = new Socket();
            socket.setSoTimeout(timeoutMs > 0 ? timeoutMs : 15000);
            socket.connect(new InetSocketAddress(host, port), timeoutMs > 0 ? timeoutMs : 15000);

            OutputStream out = socket.getOutputStream();
            StringBuilder req = new StringBuilder(256);
            req.append("GET ").append(path).append(" HTTP/1.1\r\n");
            req.append("Host: ").append(host).append(":").append(port).append("\r\n");
            req.append("Connection: close\r\n");
            if (extraHeaders != null) {
                Iterator<Map.Entry<String, String>> it = extraHeaders.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<String, String> entry = it.next();
                    req.append(entry.getKey()).append(": ").append(entry.getValue()).append("\r\n");
                }
            }
            req.append("\r\n");

            out.write(Utf8.encode(req.toString()));
            out.flush();

            return parseResponse(socket.getInputStream());
        } finally {
            Utf8.closeQuietly(socket);
        }
    }

    /**
     * Asks a PocketHop peer's {@code /api/info} for its encrypted port; 0 means it has none.
     *
     * @throws IOException when there is no answer to read it from; that does not mean "none"
     */
    public static int readTlsPort(String host, int port) throws IOException {
        Socket socket = null;
        try {
            socket = new Socket();
            socket.setSoTimeout(INFO_TIMEOUT_MS);
            connect(socket, host, port, INFO_TIMEOUT_MS);

            OutputStream out = socket.getOutputStream();
            out.write(Utf8.encode("GET /api/info HTTP/1.1\r\nHost: " + host + ":" + port
                    + "\r\nConnection: close\r\n\r\n"));
            out.flush();

            HttpResponse response = parseResponse(socket.getInputStream());
            String body = response.getBodyString();
            if (response.statusCode != 200 || SubnetScanPlan.parsePocketHopAlias(body) == null) {
                throw new IOException("Not an answer from PocketHop (HTTP " + response.statusCode + ")");
            }
            return SubnetScanPlan.parseTlsPort(body);
        } finally {
            Utf8.closeQuietly(socket);
        }
    }

    public static HttpResponse sendPostJson(String host, int port, String path, String json,
                                            Map<String, String> extraHeaders, int timeoutMs) throws IOException {
        return sendPostJson(host, port, path, json, extraHeaders, timeoutMs, null);
    }

    /** With a signal, cancelling closes the connection while the answer is still awaited. */
    public static HttpResponse sendPostJson(String host, int port, String path, String json,
                                            Map<String, String> extraHeaders, int timeoutMs,
                                            CancelSignal cancel) throws IOException {
        byte[] bodyBytes = json != null ? Utf8.encode(json) : new byte[0];
        Socket socket = null;
        try {
            socket = new Socket();
            socket.setSoTimeout(timeoutMs > 0 ? timeoutMs : 15000);
            connect(socket, host, port, timeoutMs);

            OutputStream out = socket.getOutputStream();
            StringBuilder req = new StringBuilder(256);
            req.append("POST ").append(path).append(" HTTP/1.1\r\n");
            req.append("Host: ").append(host).append(":").append(port).append("\r\n");
            req.append("Content-Type: application/json; charset=utf-8\r\n");
            req.append("Content-Length: ").append(bodyBytes.length).append("\r\n");
            req.append("Connection: close\r\n");
            if (extraHeaders != null) {
                Iterator<Map.Entry<String, String>> it = extraHeaders.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<String, String> entry = it.next();
                    req.append(entry.getKey()).append(": ").append(entry.getValue()).append("\r\n");
                }
            }
            req.append("\r\n");

            out.write(Utf8.encode(req.toString()));
            if (bodyBytes.length > 0) {
                out.write(bodyBytes);
            }
            out.flush();

            if (cancel == null) {
                return parseResponse(socket.getInputStream());
            }
            return parseResponse(awaitResponse(socket, cancel, timeoutMs > 0 ? timeoutMs : 15000));
        } finally {
            Utf8.closeQuietly(socket);
        }
    }

    /** Waits in short slices for the first byte of the response, then puts it back. */
    static InputStream awaitResponse(Socket socket, CancelSignal cancel, int timeoutMs)
            throws IOException {
        PushbackInputStream in = new PushbackInputStream(socket.getInputStream(), 1);
        long deadline = System.nanoTime() + timeoutMs * 1000000L;
        while (true) {
            if (cancel.isCancelled()) {
                throw new InterruptedIOException("Cancelled");
            }
            long left = (deadline - System.nanoTime()) / 1000000L;
            if (left <= 0) {
                throw new SocketTimeoutException("Read timed out");
            }
            socket.setSoTimeout((int) Math.min(CANCEL_CHECK_MS, left));
            try {
                int first = in.read();
                socket.setSoTimeout(timeoutMs);
                if (first >= 0) {
                    in.unread(first);
                }
                return in;
            } catch (SocketTimeoutException waiting) {
                // Look at the signal again.
            }
        }
    }

    public static HttpResponse sendPostStream(String host, int port, String path, InputStream stream,
                                              long contentLength, String contentType,
                                              Map<String, String> extraHeaders, int timeoutMs,
                                              StreamProgressListener listener) throws IOException {
        Socket socket = null;
        try {
            socket = new Socket();
            socket.setSoTimeout(timeoutMs > 0 ? timeoutMs : 30000);
            connect(socket, host, port, timeoutMs);

            OutputStream out = socket.getOutputStream();
            StringBuilder req = new StringBuilder(256);
            req.append("POST ").append(path).append(" HTTP/1.1\r\n");
            req.append("Host: ").append(host).append(":").append(port).append("\r\n");
            req.append("Content-Type: ").append(contentType != null ? contentType : "application/octet-stream").append("\r\n");
            req.append("Content-Length: ").append(contentLength).append("\r\n");
            req.append("Connection: close\r\n");
            if (extraHeaders != null) {
                Iterator<Map.Entry<String, String>> it = extraHeaders.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<String, String> entry = it.next();
                    req.append(entry.getKey()).append(": ").append(entry.getValue()).append("\r\n");
                }
            }
            req.append("\r\n");

            out.write(Utf8.encode(req.toString()));
            out.flush();

            byte[] buffer = new byte[BUFFER_SIZE];
            long remaining = contentLength;
            long totalSent = 0;

            if (contentLength >= 0) {
                while (remaining > 0) {
                    checkCancelled(listener);
                    int toRead = (int) Math.min(buffer.length, remaining);
                    int read = stream.read(buffer, 0, toRead);
                    if (read < 0) {
                        break;
                    }
                    out.write(buffer, 0, read);
                    remaining -= read;
                    totalSent += read;
                    if (listener != null) {
                        listener.onBytesSent(totalSent, contentLength);
                    }
                }
            } else {
                int read;
                while ((read = stream.read(buffer)) != -1) {
                    checkCancelled(listener);
                    out.write(buffer, 0, read);
                    totalSent += read;
                    if (listener != null) {
                        listener.onBytesSent(totalSent, totalSent);
                    }
                }
            }
            out.flush();

            return parseResponse(socket.getInputStream());
        } finally {
            Utf8.closeQuietly(socket);
        }
    }

    static void checkCancelled(StreamProgressListener listener) throws IOException {
        if (listener instanceof CancelSignal && ((CancelSignal) listener).isCancelled()) {
            throw new InterruptedIOException("Cancelled");
        }
    }

    static HttpResponse parseResponse(InputStream in) throws IOException {
        // Read response line
        String statusLine = readLine(in);
        if (statusLine == null || statusLine.length() == 0) {
            throw new IOException("Premature EOF reading HTTP response line");
        }

        String[] parts = statusLine.split(" ", 3);
        int code = 500;
        String message = "";
        if (parts.length >= 2) {
            try {
                code = Integer.parseInt(parts[1]);
            } catch (NumberFormatException ignored) {
            }
            if (parts.length >= 3) {
                message = parts[2];
            }
        }

        Map<String, String> headers = new HashMap<String, String>();
        String line;
        long contentLength = -1;
        while ((line = readLine(in)) != null && line.length() > 0) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                String key = line.substring(0, colon).trim().toLowerCase(Locale.US);
                String val = line.substring(colon + 1).trim();
                headers.put(key, val);
                if ("content-length".equals(key)) {
                    try {
                        contentLength = Long.parseLong(val);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }

        byte[] body;
        if (contentLength > 0 && contentLength < 10485760L) { // max 10MB in memory for response body
            body = new byte[(int) contentLength];
            int offset = 0;
            while (offset < body.length) {
                int r = in.read(body, offset, body.length - offset);
                if (r < 0) break;
                offset += r;
            }
        } else if (contentLength == 0) {
            body = new byte[0];
        } else {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int r;
            while ((r = in.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
            body = baos.toByteArray();
        }

        return new HttpResponse(code, message, headers, body);
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) >= 0) {
            if (b == '\n') {
                break;
            } else if (b != '\r') {
                baos.write(b);
            }
        }
        if (baos.size() == 0 && b < 0) {
            return null;
        }
        return Utf8.decode(baos.toByteArray());
    }
}
