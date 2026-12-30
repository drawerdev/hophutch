// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/**
 * Pure Java validator and parser for PocketHop peer QR code URLs.
 * Accepts only {@code http://<private-ipv4>:<port>} with optional {@code /} or {@code /?pin=...}.
 * A {@code -} in the pin value separates the PIN (possibly empty) from a certificate fingerprint.
 */
public final class PeerQrParser {

    /**
     * Parsed peer endpoint containing a validated RFC 1918 IPv4 address and TCP port.
     */
    public static final class PeerEndpoint {
        public final String ip;
        public final int port;
        /** Certificate fingerprint of the peer's encrypted port, or null. */
        public final String fingerprint;

        public PeerEndpoint(String ip, int port, String fingerprint) {
            this.ip = ip;
            this.port = port;
            this.fingerprint = fingerprint;
        }

        /**
         * Returns the {@code ip:port} string for direct connection.
         */
        public String toAddress() {
            return ip + ":" + port;
        }
    }

    private static final String HTTP_PREFIX = "http://";
    private static final String PIN_QUERY_PREFIX = "/?pin=";

    private PeerQrParser() {
    }

    /**
     * Parses a scanned QR string into a private-LAN {@link PeerEndpoint}, or returns {@code null}
     * if the string does not strictly match the PocketHop peer URL format.
     *
     * @param raw raw string decoded from QR code
     * @return parsed endpoint or {@code null} if invalid/disallowed
     */
    public static PeerEndpoint parse(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (!s.startsWith(HTTP_PREFIX)) {
            return null;
        }

        String rest = s.substring(HTTP_PREFIX.length());
        if (rest.length() == 0 || hasDisallowedChars(rest)) {
            return null;
        }

        int slashIdx = rest.indexOf('/');
        String authority;
        String fingerprint = null;
        if (slashIdx >= 0) {
            authority = rest.substring(0, slashIdx);
            String tail = rest.substring(slashIdx);
            int dash = tail.startsWith(PIN_QUERY_PREFIX)
                    ? tail.indexOf('-', PIN_QUERY_PREFIX.length()) : -1;
            if (dash >= 0) {
                fingerprint = tail.substring(dash + 1);
                try {
                    Fingerprint.requireValid(fingerprint);
                } catch (IllegalArgumentException e) {
                    return null;
                }
                String head = tail.substring(0, dash);
                // The PIN may be empty here.
                if (!PIN_QUERY_PREFIX.equals(head) && !isValidTail(head)) {
                    return null;
                }
            } else if (!isValidTail(tail)) {
                return null;
            }
        } else {
            authority = rest;
        }

        int colonIdx = authority.indexOf(':');
        if (colonIdx <= 0 || colonIdx != authority.lastIndexOf(':') || colonIdx == authority.length() - 1) {
            return null;
        }

        String host = authority.substring(0, colonIdx);
        String portStr = authority.substring(colonIdx + 1);

        int port = parsePort(portStr);
        if (port < 1) {
            return null;
        }

        if (!isPrivateIpv4(host)) {
            return null;
        }

        return new PeerEndpoint(host, port, fingerprint);
    }

    private static boolean hasDisallowedChars(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c <= ' ' || c == 0x7F || c == '#' || c == '@') {
                return true;
            }
        }
        return false;
    }

    private static boolean isValidTail(String tail) {
        if ("/".equals(tail)) {
            return true;
        }
        if (!tail.startsWith(PIN_QUERY_PREFIX)) {
            return false;
        }
        String pin = tail.substring(PIN_QUERY_PREFIX.length());
        if (pin.length() == 0) {
            return false;
        }
        for (int i = 0; i < pin.length(); i++) {
            char c = pin.charAt(i);
            boolean ok = (c >= '0' && c <= '9')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')
                    || c == '_' || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private static int parsePort(String portStr) {
        if (portStr.length() == 0 || portStr.length() > 5 || portStr.charAt(0) == '0') {
            return -1;
        }
        int val = 0;
        for (int i = 0; i < portStr.length(); i++) {
            char c = portStr.charAt(i);
            if (c < '0' || c > '9') {
                return -1;
            }
            val = val * 10 + (c - '0');
        }
        if (val < 1 || val > 65535) {
            return -1;
        }
        return val;
    }

    public static boolean isPrivateIpv4(String host) {
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        int[] octets = new int[4];
        for (int i = 0; i < 4; i++) {
            int val = parseOctet(parts[i]);
            if (val < 0) {
                return false;
            }
            octets[i] = val;
        }
        int o0 = octets[0];
        int o1 = octets[1];
        return o0 == 10
                || (o0 == 172 && o1 >= 16 && o1 <= 31)
                || (o0 == 192 && o1 == 168);
    }

    private static int parseOctet(String part) {
        int len = part.length();
        if (len == 0 || len > 3) {
            return -1;
        }
        if (len > 1 && part.charAt(0) == '0') {
            return -1;
        }
        int val = 0;
        for (int i = 0; i < len; i++) {
            char c = part.charAt(i);
            if (c < '0' || c > '9') {
                return -1;
            }
            val = val * 10 + (c - '0');
        }
        return (val >= 0 && val <= 255) ? val : -1;
    }
}
