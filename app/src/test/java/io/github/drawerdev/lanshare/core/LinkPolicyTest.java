// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import static io.github.drawerdev.lanshare.core.LinkPolicy.Mode.PLAIN;
import static io.github.drawerdev.lanshare.core.LinkPolicy.Mode.REFUSE;
import static io.github.drawerdev.lanshare.core.LinkPolicy.Mode.TLS_PINNED;
import static io.github.drawerdev.lanshare.core.LinkPolicy.Mode.TLS_UNVERIFIED;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The rows of the table in the design, in order. "Cannot connect" is PeerLink's part. */
public class LinkPolicyTest {

    private static final String PRINT = "47DEQpj8HBSa-_TImW-5JA";

    private static LinkPolicy.Mode decide(boolean self, String print, int tlsPort, boolean plain) {
        return LinkPolicy.decide(self, print, tlsPort, plain);
    }

    @Test
    public void qrWithFingerprintAndBothSupport() {
        assertEquals(TLS_PINNED, decide(true, PRINT, 40000, false));
        assertEquals(TLS_PINNED, decide(true, PRINT, 40000, true));
    }

    @Test
    public void qrWithFingerprintButPeerOffersNothing() {
        assertEquals(REFUSE, decide(true, PRINT, 0, false));
        assertEquals(REFUSE, decide(true, PRINT, 0, true));
    }

    @Test
    public void qrWithFingerprintOnAnOldSender() {
        assertEquals(PLAIN, decide(false, PRINT, 40000, false));
        assertEquals(PLAIN, decide(false, PRINT, 0, false));
    }

    @Test
    public void listOrAddressAndBothSupport() {
        assertEquals(TLS_UNVERIFIED, decide(true, null, 40000, false));
    }

    @Test
    public void listOrAddressAndPeerOffersNothing() {
        assertEquals(PLAIN, decide(true, null, 0, false));
        assertEquals(PLAIN, decide(false, null, 40000, false));
        assertEquals(PLAIN, decide(false, null, 0, false));
    }

    @Test
    public void userChoosesPlainAfterAFailedConnection() {
        assertEquals(PLAIN, decide(true, null, 40000, true));
    }
}
