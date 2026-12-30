// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/** Decides how the sending side connects to a peer. */
public final class LinkPolicy {

    public enum Mode {
        /** Encrypted, and the certificate must match the fingerprint from the QR code. */
        TLS_PINNED,
        /** Encrypted, but nothing says who the peer is. */
        TLS_UNVERIFIED,
        /** Send nothing: the QR code promised encryption and the peer does not offer it. */
        REFUSE,
        PLAIN
    }

    private LinkPolicy() {
    }

    /**
     * @param selfSupported whether this device can encrypt
     * @param fingerprint   the fingerprint from the peer's QR code, or null
     * @param tlsPort       the peer's encrypted port, or 0 if it says it has none
     * @param userChosePlain whether the user chose to send without encryption; ignored with a fingerprint
     */
    public static Mode decide(boolean selfSupported, String fingerprint, int tlsPort, boolean userChosePlain) {
        if (!selfSupported) {
            return Mode.PLAIN;
        }
        if (fingerprint != null) {
            return tlsPort > 0 ? Mode.TLS_PINNED : Mode.REFUSE;
        }
        return tlsPort > 0 && !userChosePlain ? Mode.TLS_UNVERIFIED : Mode.PLAIN;
    }
}
