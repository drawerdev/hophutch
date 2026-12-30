// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Parses HTTP/1.1 requests, headers, query parameters, cookies, and Range requests.
 * Includes CSRF and DNS-rebinding protection via Host / Origin / Referer validation.
 * Compatible with Android API 9+.
 */
public final class HttpRequestParser {

    public static final int MAX_HEADER_BYTES = 32768; // 32KB max header size

    public static final class HttpParseException extends IOException {
        private final int statusCode;

        public HttpParseException(String message, int statusCode) {
            super(message);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }
    }

    /**
     * HTTP Byte-Range representation (RFC 7233).
     */
    public static final class Range {
        private final long start;
        private final long end;
        private final boolean suffix;

        public Range(long start, long end, boolean suffix) {
            this.start = start;
            this.end = end;
            this.suffix = suffix;
        }

        public long getStart() {
            return start;
        }

        public long getEnd() {
            return end;
        }

        public boolean isSuffix() {
            return suffix;
        }

        public boolean isSatisfiable(long totalLength) {
            if (totalLength <= 0) {
                return false;
            }
            if (suffix) {
                return start > 0;
            }
            return start >= 0 && start < totalLength && (end < 0 || end >= start);
        }

        public long resolveStart(long totalLength) {
            if (suffix) {
                return Math.max(0, totalLength - start);
            }
            return Math.max(0, start);
        }

        public long resolveEnd(long totalLength) {
            if (suffix) {
                return Math.max(0, totalLength - 1);
            }
            if (end < 0 || end >= totalLength) {
                return Math.max(0, totalLength - 1);
            }
            return end;
        }

        public long resolveLength(long totalLength) {
            long resolvedStart = resolveStart(totalLength);
            long resolvedEnd = resolveEnd(totalLength);
            return (resolvedEnd >= resolvedStart) ? (resolvedEnd - resolvedStart + 1) : 0;
        }
    }

    /**
     * Parsed HTTP Request object.
     */
    public static final class HttpRequest {
        private final String method;
        private final String target;
        private final String path;
        private final String query;
        private final String httpVersion;
        private final Map<String, String> headers;
        private final Map<String, String> queryParams;
        private final Map<String, String> cookies;
        private final Range range;

        public HttpRequest(String method, String target, String path, String query, String httpVersion,
                           Map<String, String> headers, Map<String, String> queryParams,
                           Map<String, String> cookies, Range range) {
            this.method = method;
            this.target = target;
            this.path = path;
            this.query = query;
            this.httpVersion = httpVersion;
            this.headers = Collections.unmodifiableMap(headers);
            this.queryParams = Collections.unmodifiableMap(queryParams);
            this.cookies = Collections.unmodifiableMap(cookies);
            this.range = range;
        }

        public String getMethod() {
            return method;
        }

        public String getTarget() {
            return target;
        }

        public String getPath() {
            return path;
        }

        public String getQuery() {
            return query;
        }

        public String getHttpVersion() {
            return httpVersion;
        }

        public String getHeader(String name) {
            if (name == null) {
                return null;
            }
            return headers.get(name.toLowerCase());
        }

        public Map<String, String> getHeaders() {
            return headers;
        }

        public String getQueryParam(String name) {
            if (name == null) {
                return null;
            }
            return queryParams.get(name);
        }

        public Map<String, String> getQueryParams() {
            return queryParams;
        }

        public String getCookie(String name) {
            if (name == null) {
                return null;
            }
            return cookies.get(name);
        }

        public Map<String, String> getCookies() {
            return cookies;
        }

        public Range getRange() {
            return range;
        }

        public long getContentLength() {
            String val = getHeader("content-length");
            if (val == null) {
                return -1;
            }
            try {
                return Long.parseLong(val.trim());
            } catch (NumberFormatException e) {
                return -1;
            }
        }

        public String getContentType() {
            return getHeader("content-type");
        }

        /**
         * Validates the Host header against bound local IP and port to prevent DNS rebinding attacks.
         *
         * @param boundIp   local bound IP address (e.g. 192.168.1.100)
         * @param boundPort local bound port (e.g. 8080)
         * @return true if Host matches local bound address or localhost
         */
        public boolean isHostAllowed(String boundIp, int boundPort) {
            String host = getHeader("host");
            if (host == null || host.length() == 0) {
                return false;
            }

            // Strip optional port from host header
            String hostName = host.trim();
            int port = -1;
            int colon = hostName.lastIndexOf(':');
            if (colon >= 0 && !hostName.endsWith("]")) {
                try {
                    port = Integer.parseInt(hostName.substring(colon + 1));
                    hostName = hostName.substring(0, colon);
                } catch (NumberFormatException ignored) {
                }
            }

            // If port was specified in Host, it must match boundPort (or standard 80 if boundPort is 80)
            if (port != -1 && port != boundPort) {
                return false;
            }

            // Remove square brackets for IPv6
            if (hostName.startsWith("[") && hostName.endsWith("]")) {
                hostName = hostName.substring(1, hostName.length() - 1);
            }

            // Allowed hosts: boundIp, 127.0.0.1, localhost, ::1
            if ("localhost".equalsIgnoreCase(hostName)
                    || "127.0.0.1".equals(hostName)
                    || "::1".equals(hostName)) {
                return true;
            }

            if (boundIp != null && boundIp.equalsIgnoreCase(hostName)) {
                return true;
            }

            return false;
        }

        /**
         * Validates Origin / Referer against bound IP / port for CSRF protection.
         *
         * @param boundIp   local bound IP address
         * @param boundPort local bound port
         * @return true if valid or absent (for safe methods)
         */
        public boolean isOriginAllowed(String boundIp, int boundPort) {
            String origin = getHeader("origin");
            if (origin != null && origin.length() > 0) {
                return validateOriginUrl(origin.trim(), boundIp, boundPort);
            }

            String referer = getHeader("referer");
            if (referer != null && referer.length() > 0) {
                return validateOriginUrl(referer.trim(), boundIp, boundPort);
            }

            // Safe if neither is sent, or if it's a GET / HEAD request
            return true;
        }

        private boolean validateOriginUrl(String url, String boundIp, int boundPort) {
            try {
                URI uri = new URI(url);
                String host = uri.getHost();
                if (host == null) {
                    return false;
                }
                int port = uri.getPort();
                if (port == -1) {
                    port = "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
                }
                if (port != boundPort) {
                    return false;
                }
                if ("localhost".equalsIgnoreCase(host)
                        || "127.0.0.1".equals(host)
                        || "::1".equals(host)) {
                    return true;
                }
                return boundIp != null && boundIp.equalsIgnoreCase(host);
            } catch (Throwable e) {
                return false;
            }
        }
    }

    private HttpRequestParser() {
    }

    /**
     * Parses an incoming HTTP request stream up to the end of headers.
     *
     * @param in client input stream
     * @return parsed HttpRequest
     * @throws IOException on I/O failure or invalid HTTP format
     */
    public static HttpRequest parse(InputStream in) throws IOException {
        ByteArrayOutputStream headerBytes = new ByteArrayOutputStream();
        int totalRead = 0;
        int state = 0; // 0: initial, 1: \r, 2: \r\n, 3: \r\n\r, 4: \r\n\r\n

        while (true) {
            int b = in.read();
            if (b == -1) {
                if (totalRead == 0) {
                    return null; // Clean connection close
                }
                break;
            }
            headerBytes.write(b);
            totalRead++;
            if (totalRead > MAX_HEADER_BYTES) {
                throw new HttpParseException("HTTP headers exceed " + MAX_HEADER_BYTES + " bytes", 431);
            }

            if (b == '\r') {
                if (state == 0 || state == 2) {
                    state++;
                } else {
                    state = 1;
                }
            } else if (b == '\n') {
                if (state == 1) {
                    state = 2;
                } else if (state == 3) {
                    state = 4;
                    break; // Header end (\r\n\r\n)
                } else if (state == 0) {
                    // Raw LF
                    state = 2;
                } else if (state == 2) {
                    // \n\n without CR
                    break;
                } else {
                    state = 0;
                }
            } else {
                state = 0;
            }
        }

        String rawHeader = Utf8.decode(headerBytes.toByteArray());
        return parseString(rawHeader);
    }

    /**
     * Parses raw HTTP header text.
     *
     * @param rawHeaders text containing request line and headers
     * @return parsed HttpRequest
     * @throws HttpParseException on syntax error
     */
    public static HttpRequest parseString(String rawHeaders) throws HttpParseException {
        if (rawHeaders == null || rawHeaders.length() == 0) {
            throw new HttpParseException("Empty request", 400);
        }

        String[] lines = rawHeaders.split("\r?\n");
        if (lines.length == 0 || lines[0].trim().length() == 0) {
            throw new HttpParseException("Missing request line", 400);
        }

        // Request line: METHOD TARGET HTTP/VERSION
        String requestLine = lines[0].trim();
        String[] parts = requestLine.split("\\s+");
        if (parts.length < 3) {
            throw new HttpParseException("Invalid HTTP request line: " + requestLine, 400);
        }

        String method = parts[0].toUpperCase();
        String target = parts[1];
        String version = parts[2].toUpperCase();

        if (!version.startsWith("HTTP/")) {
            throw new HttpParseException("Unsupported protocol version: " + version, 505);
        }

        // Split target into path and query
        String path = target;
        String query = "";
        int qIdx = target.indexOf('?');
        if (qIdx >= 0) {
            path = target.substring(0, qIdx);
            query = target.substring(qIdx + 1);
        }

        // Parse query params
        Map<String, String> queryParams = parseQueryParams(query);

        // Parse headers
        Map<String, String> headers = new HashMap<String, String>();
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0) {
                break; // End of headers
            }
            int colon = line.indexOf(':');
            if (colon > 0) {
                String headerName = line.substring(0, colon).trim().toLowerCase();
                String headerVal = line.substring(colon + 1).trim();
                headers.put(headerName, headerVal);
            }
        }

        // Parse cookies
        Map<String, String> cookies = parseCookies(headers.get("cookie"));

        // Parse Range
        Range range = parseRange(headers.get("range"));

        return new HttpRequest(method, target, path, query, version, headers, queryParams, cookies, range);
    }

    private static Map<String, String> parseQueryParams(String query) {
        if (query == null || query.length() == 0) {
            return Collections.emptyMap();
        }
        Map<String, String> params = new HashMap<String, String>();
        String[] pairs = query.split("&");
        for (int i = 0; i < pairs.length; i++) {
            String pair = pairs[i];
            if (pair.length() == 0) {
                continue;
            }
            int eq = pair.indexOf('=');
            if (eq >= 0) {
                String key = Utf8.urlDecode(pair.substring(0, eq).trim());
                String val = Utf8.urlDecode(pair.substring(eq + 1).trim());
                params.put(key, val);
            } else {
                params.put(Utf8.urlDecode(pair.trim()), "");
            }
        }
        return params;
    }

    private static Map<String, String> parseCookies(String cookieHeader) {
        if (cookieHeader == null || cookieHeader.length() == 0) {
            return Collections.emptyMap();
        }
        Map<String, String> cookies = new HashMap<String, String>();
        String[] pairs = cookieHeader.split(";");
        for (int i = 0; i < pairs.length; i++) {
            String pair = pairs[i].trim();
            if (pair.length() == 0) {
                continue;
            }
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String key = pair.substring(0, eq).trim();
                String val = pair.substring(eq + 1).trim();
                cookies.put(key, val);
            }
        }
        return cookies;
    }

    private static Range parseRange(String rangeHeader) {
        if (rangeHeader == null || !rangeHeader.startsWith("bytes=")) {
            return null;
        }
        String spec = rangeHeader.substring(6).trim();
        // Support single range (first range if multiple specified)
        int comma = spec.indexOf(',');
        if (comma >= 0) {
            spec = spec.substring(0, comma).trim();
        }

        int dash = spec.indexOf('-');
        if (dash < 0) {
            return null;
        }

        try {
            if (dash == 0) {
                // Suffix length: bytes=-500
                long suffix = Long.parseLong(spec.substring(1).trim());
                return new Range(suffix, -1, true);
            } else if (dash == spec.length() - 1) {
                // Open-ended: bytes=1000-
                long start = Long.parseLong(spec.substring(0, dash).trim());
                return new Range(start, -1, false);
            } else {
                // Closed: bytes=100-200
                long start = Long.parseLong(spec.substring(0, dash).trim());
                long end = Long.parseLong(spec.substring(dash + 1).trim());
                if (end < start) {
                    return null;
                }
                return new Range(start, end, false);
            }
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
