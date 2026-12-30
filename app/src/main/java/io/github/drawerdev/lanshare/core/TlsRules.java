// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/** What the server's encrypted port serves, and when it may keep a connection open. */
public final class TlsRules {

    private static final String UPLOAD_PATH = "/api/upload-raw";

    private TlsRules() {
    }

    public static boolean isServed(String method, String path) {
        return ("GET".equals(method) && "/api/info".equals(path))
                || ("POST".equals(method) && "/api/p2p/prepare".equals(path))
                || isUpload(method, path);
    }

    /** The only request after which, or as which, a connection is kept. */
    public static boolean isUpload(String method, String path) {
        return "POST".equals(method) && UPLOAD_PATH.equals(path);
    }

    /**
     * Whether an upload asks to keep the connection and has a length, without which the end of its
     * body cannot be told. The server still closes unless the whole body was read and it answers 200.
     */
    public static boolean wantsKeepAlive(String connectionHeader, long contentLength) {
        return contentLength >= 0 && connectionHeader != null
                && "keep-alive".equalsIgnoreCase(connectionHeader.trim());
    }
}
