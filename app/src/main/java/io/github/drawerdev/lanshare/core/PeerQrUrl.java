// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/** Writes the URL shown as a QR code; {@link PeerQrParser} reads it back. */
public final class PeerQrUrl {

    private PeerQrUrl() {
    }

    /**
     * With a fingerprint the URL is {@code /?pin=<pin>-<fingerprint>}, the pin part possibly empty.
     * Version 1.0.0 accepts that form, and the browser page uses only what precedes the first '-'.
     */
    public static String build(String ip, int port, String pinOrNull, String fingerprintOrNull) {
        StringBuilder url = new StringBuilder("http://").append(ip).append(':').append(port);
        String pin = pinOrNull != null ? pinOrNull : "";
        if (fingerprintOrNull != null) {
            Fingerprint.requireValid(fingerprintOrNull);
            url.append("/?pin=").append(pin).append('-').append(fingerprintOrNull);
        } else if (pin.length() > 0) {
            url.append("/?pin=").append(pin);
        }
        return url.toString();
    }
}
