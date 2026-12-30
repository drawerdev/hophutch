// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import org.junit.Assert;
import org.junit.Test;

public class ApiCompatTest {

    @Test
    public void testFormatFileSize() {
        Assert.assertEquals("500 B", ApiCompat.formatFileSize(500L));
        Assert.assertEquals("1.0 KB", ApiCompat.formatFileSize(1024L));
        Assert.assertEquals("1.5 MB", ApiCompat.formatFileSize(1572864L));
        Assert.assertEquals("2.00 GB", ApiCompat.formatFileSize(2147483648L));
    }

    @Test
    public void testFormatSpeed() {
        Assert.assertEquals("500 B/s", ApiCompat.formatSpeed(500.0));
        Assert.assertEquals("100.0 KB/s", ApiCompat.formatSpeed(102400.0));
        Assert.assertEquals("5.0 MB/s", ApiCompat.formatSpeed(5242880.0));
    }

    @Test
    public void testConsentNoticePortResolves() {
        // Unit tests run with SDK_INT 0, so the legacy (API 9) implementation is chosen.
        ConsentNoticePort port = ApiCompat.getConsentNoticePort();
        Assert.assertNotNull(port);
        Assert.assertTrue(port instanceof LegacyConsentNoticeApi9);
        Assert.assertEquals("pockethop_consent", Api26ConsentNotice.CHANNEL_ID);
    }

    @Test
    public void testDiscoveredPeerEquality() {
        DiscoveryPort.DiscoveredPeer peer1 = new DiscoveryPort.DiscoveredPeer("192.168.1.1:8080", "Peer A", "192.168.1.1", 8080, false);
        DiscoveryPort.DiscoveredPeer peer2 = new DiscoveryPort.DiscoveredPeer("192.168.1.1:8080", "Peer A Updated", "192.168.1.1", 8080, false);
        DiscoveryPort.DiscoveredPeer peer3 = new DiscoveryPort.DiscoveredPeer("192.168.1.2:8080", "Peer B", "192.168.1.2", 8080, false);

        Assert.assertEquals(peer1, peer2);
        Assert.assertNotEquals(peer1, peer3);
        Assert.assertEquals(peer1.hashCode(), peer2.hashCode());
    }
}
