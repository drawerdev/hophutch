// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import io.github.drawerdev.lanshare.core.LinkPolicy;
import io.github.drawerdev.lanshare.net.PeerLink;
import java.io.IOException;

/** How one send connects to its peer. Android-free. */
public final class SendRoute {

    /** Asks the peer for its encrypted port; 0 means it has none. */
    public interface TlsPortQuery {
        int read() throws IOException;
    }

    public final LinkPolicy.Mode mode;
    public final int tlsPort;

    private SendRoute(LinkPolicy.Mode mode, int tlsPort) {
        this.mode = mode;
        this.tlsPort = tlsPort;
    }

    /**
     * A device that cannot encrypt does not ask. A failed question is passed on: it is never taken
     * to mean that the peer has no encryption.
     */
    public static SendRoute choose(boolean selfSupported, String fingerprint, boolean allowPlain,
            TlsPortQuery query) throws IOException {
        int tlsPort = selfSupported ? query.read() : 0;
        return new SendRoute(LinkPolicy.decide(selfSupported, fingerprint, tlsPort, allowPlain), tlsPort);
    }

    /**
     * The link for this route, which must not be {@code REFUSE}. The session learns that it is
     * plain at once, and that it is encrypted or checked only after a handshake has passed.
     */
    public PeerLink open(String host, int port, String fingerprint, final TransferSession session,
            final Runnable changed) {
        PeerLink link = new PeerLink(host, port, mode, tlsPort, fingerprint);
        if (mode == LinkPolicy.Mode.PLAIN) {
            session.setLink(TransferSession.LINK_PLAIN);
            changed.run();
        } else {
            final int secured = mode == LinkPolicy.Mode.TLS_PINNED
                    ? TransferSession.LINK_PINNED : TransferSession.LINK_ENCRYPTED;
            link.setSecuredListener(new Runnable() {
                @Override
                public void run() {
                    session.setLink(secured);
                    changed.run();
                }
            });
        }
        return link;
    }
}
