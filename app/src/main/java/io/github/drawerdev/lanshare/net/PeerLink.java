// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import io.github.drawerdev.lanshare.core.Fingerprint;
import io.github.drawerdev.lanshare.core.LinkPolicy;
import io.github.drawerdev.lanshare.core.PinnedTrustManager;
import io.github.drawerdev.lanshare.core.TlsConfig;
import io.github.drawerdev.lanshare.core.Utf8;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.security.GeneralSecurityException;
import java.security.cert.X509Certificate;
import java.util.Map;
import javax.net.ssl.SSLSocket;

/**
 * The way to one peer for one transfer, plain or encrypted as {@link LinkPolicy} decided. An
 * encrypted link never falls back to a plain one: it fails. Uploads over an encrypted link share a
 * connection while the peer keeps it open. Used by one thread.
 */
public final class PeerLink implements Closeable {

    private static final int BUFFER_SIZE = 32768;
    private static final int HANDSHAKE_TIMEOUT_MS = 10000;

    /** The peer's certificate is not the one the QR code named. */
    public static final class PeerMismatchException extends IOException {
        private static final long serialVersionUID = 1L;

        public PeerMismatchException(Throwable cause) {
            super(cause != null ? cause.getMessage() : "Fingerprint not checked");
            initCause(cause);
        }
    }

    /** Connected, but no encrypted connection could be made. */
    public static final class SecureConnectException extends IOException {
        private static final long serialVersionUID = 1L;

        public SecureConnectException(Throwable cause) {
            super(cause.getMessage());
            initCause(cause);
        }
    }

    private final String host;
    private final int port;
    private final boolean secure;
    private final int tlsPort;
    private final String fingerprint;
    /** An open connection the peer agreed to keep, or null. */
    private SSLSocket kept;
    /** Without a fingerprint: that of the first connection, which later ones must repeat. */
    private String firstSeen;
    private Runnable securedListener;

    public PeerLink(String host, int port, LinkPolicy.Mode mode, int tlsPort, String fingerprint) {
        if (mode == null || mode == LinkPolicy.Mode.REFUSE) {
            throw new IllegalArgumentException("Nothing may be sent: " + mode);
        }
        this.host = host;
        this.port = port;
        this.secure = mode != LinkPolicy.Mode.PLAIN;
        if (secure && (tlsPort < 1 || tlsPort > 65535)) {
            throw new IllegalArgumentException("No encrypted port");
        }
        if (mode == LinkPolicy.Mode.TLS_PINNED) {
            Fingerprint.requireValid(fingerprint);
        }
        this.tlsPort = tlsPort;
        this.fingerprint = mode == LinkPolicy.Mode.TLS_PINNED ? fingerprint : null;
    }

    /** Run after each handshake and certificate check that passed, before the request is written. */
    public void setSecuredListener(Runnable listener) {
        securedListener = listener;
    }

    /** Like {@link DirectHttpClient#sendPostJson}, on a connection of its own. */
    public DirectHttpClient.HttpResponse postJson(String path, String json, Map<String, String> extraHeaders,
            int timeoutMs, DirectHttpClient.CancelSignal cancel) throws IOException {
        if (!secure) {
            return DirectHttpClient.sendPostJson(host, port, path, json, extraHeaders, timeoutMs, cancel);
        }
        int timeout = timeoutMs > 0 ? timeoutMs : 15000;
        byte[] body = json != null ? Utf8.encode(json) : new byte[0];
        SSLSocket socket = open(timeout);
        try {
            OutputStream out = socket.getOutputStream();
            out.write(head(path, "application/json; charset=utf-8", body.length, false, extraHeaders));
            out.write(body);
            out.flush();
            return DirectHttpClient.parseResponse(cancel == null
                    ? socket.getInputStream() : DirectHttpClient.awaitResponse(socket, cancel, timeout));
        } finally {
            Utf8.closeQuietly(socket);
        }
    }

    /**
     * Like {@link DirectHttpClient#sendPostStream}. Over an encrypted link, a kept connection that
     * turns out closed before any of the stream was read is replaced once; after that nothing is
     * repeated. A stream shorter than contentLength fails.
     */
    public DirectHttpClient.HttpResponse postStream(String path, InputStream stream, long contentLength,
            String contentType, Map<String, String> extraHeaders, int timeoutMs,
            DirectHttpClient.StreamProgressListener listener) throws IOException {
        if (!secure) {
            return DirectHttpClient.sendPostStream(host, port, path, stream, contentLength, contentType,
                    extraHeaders, timeoutMs, listener);
        }
        int timeout = timeoutMs > 0 ? timeoutMs : 30000;
        byte[] head = head(path, contentType != null ? contentType : "application/octet-stream",
                contentLength, contentLength >= 0, extraHeaders);
        DirectHttpClient.checkCancelled(listener);

        SSLSocket socket = kept;
        kept = null;
        if (socket != null && !isStillOpen(socket)) {
            Utf8.closeQuietly(socket);
            socket = null;
        }
        boolean reused = socket != null;
        if (!reused) {
            socket = open(timeout);
        }

        boolean keep = false;
        try {
            OutputStream out;
            try {
                socket.setSoTimeout(timeout);
                out = writeHead(socket, head);
            } catch (IOException e) {
                if (!reused) {
                    throw e;
                }
                Utf8.closeQuietly(socket);
                socket = open(timeout);
                out = writeHead(socket, head);
            }
            writeBody(out, stream, contentLength, listener);
            DirectHttpClient.HttpResponse response = DirectHttpClient.parseResponse(socket.getInputStream());
            keep = contentLength >= 0 && response.statusCode == 200
                    && response.getHeader("content-length") != null
                    && "keep-alive".equalsIgnoreCase(response.getHeader("connection"));
            return response;
        } finally {
            if (keep) {
                kept = socket;
            } else {
                Utf8.closeQuietly(socket);
            }
        }
    }

    @Override
    public void close() {
        Utf8.closeQuietly(kept);
        kept = null;
    }

    /** Connects and finishes the handshake, so that no request is written to an unchecked peer. */
    private SSLSocket open(int timeoutMs) throws IOException {
        Socket raw = new Socket();
        SSLSocket socket = null;
        String expected = fingerprint != null ? fingerprint : firstSeen;
        PinnedTrustManager trust = new PinnedTrustManager(expected);
        boolean opened = false;
        try {
            raw.setSoTimeout(timeoutMs);
            DirectHttpClient.connect(raw, host, tlsPort, timeoutMs);
            try {
                // A new context for each connection: no session is resumed, so the certificate
                // is checked every time.
                TlsConfig config = TlsConfig.client(trust);
                socket = (SSLSocket) config.context.getSocketFactory().createSocket(raw, host, tlsPort, true);
                config.apply(socket);
                socket.setSoTimeout(Math.min(timeoutMs, HANDSHAKE_TIMEOUT_MS));
                socket.startHandshake();
            } catch (IOException e) {
                throw trust.isRejected() ? new PeerMismatchException(e) : new SecureConnectException(e);
            } catch (GeneralSecurityException e) {
                throw new SecureConnectException(e);
            } catch (RuntimeException e) {
                throw new SecureConnectException(e);
            }
            if (expected != null && !trust.isVerified()) {
                throw new PeerMismatchException(null);
            }
            if (expected == null) {
                firstSeen = fingerprintOf(socket);
            }
            if (securedListener != null) {
                securedListener.run();
            }
            socket.setSoTimeout(timeoutMs);
            opened = true;
            return socket;
        } finally {
            if (!opened) {
                Utf8.closeQuietly(socket);
                Utf8.closeQuietly(raw);
            }
        }
    }

    private static String fingerprintOf(SSLSocket socket) throws SecureConnectException {
        try {
            return Fingerprint.of((X509Certificate) socket.getSession().getPeerCertificates()[0]);
        } catch (IOException e) {
            throw new SecureConnectException(e);
        } catch (GeneralSecurityException e) {
            throw new SecureConnectException(e);
        } catch (RuntimeException e) {
            throw new SecureConnectException(e);
        }
    }

    /** False when the peer has closed a kept connection, or sent something nobody asked for. */
    private static boolean isStillOpen(SSLSocket socket) {
        try {
            socket.setSoTimeout(1);
            socket.getInputStream().read();
            return false;
        } catch (SocketTimeoutException silent) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private byte[] head(String path, String contentType, long contentLength, boolean keepAlive,
            Map<String, String> extraHeaders) {
        StringBuilder req = new StringBuilder(256);
        req.append("POST ").append(path).append(" HTTP/1.1\r\n");
        req.append("Host: ").append(host).append(":").append(tlsPort).append("\r\n");
        req.append("Content-Type: ").append(contentType).append("\r\n");
        req.append("Content-Length: ").append(contentLength).append("\r\n");
        req.append(keepAlive ? "Connection: keep-alive\r\n" : "Connection: close\r\n");
        if (extraHeaders != null) {
            for (Map.Entry<String, String> entry : extraHeaders.entrySet()) {
                req.append(entry.getKey()).append(": ").append(entry.getValue()).append("\r\n");
            }
        }
        req.append("\r\n");
        return Utf8.encode(req.toString());
    }

    private static OutputStream writeHead(SSLSocket socket, byte[] head) throws IOException {
        OutputStream out = socket.getOutputStream();
        out.write(head);
        out.flush();
        return out;
    }

    private static void writeBody(OutputStream out, InputStream stream, long contentLength,
            DirectHttpClient.StreamProgressListener listener) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        long sent = 0;
        while (contentLength < 0 || sent < contentLength) {
            DirectHttpClient.checkCancelled(listener);
            int want = contentLength < 0 ? buffer.length : (int) Math.min(buffer.length, contentLength - sent);
            int read = stream.read(buffer, 0, want);
            if (read < 0) {
                if (contentLength >= 0) {
                    throw new InterruptedIOException("File ended early");
                }
                break;
            }
            out.write(buffer, 0, read);
            sent += read;
            if (listener != null) {
                listener.onBytesSent(sent, contentLength < 0 ? sent : contentLength);
            }
        }
        out.flush();
    }
}
