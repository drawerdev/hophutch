// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import org.junit.Assert;
import org.junit.Test;

public class LocalIpResolverTest {

    @Test
    public void testIsLanAddress() {
        Assert.assertTrue(LocalIpResolver.isLanAddress("192.168.1.1"));
        Assert.assertTrue(LocalIpResolver.isLanAddress("192.168.0.100"));
        Assert.assertTrue(LocalIpResolver.isLanAddress("10.0.0.1"));
        Assert.assertTrue(LocalIpResolver.isLanAddress("172.16.0.1"));

        Assert.assertFalse(LocalIpResolver.isLanAddress("127.0.0.1"));
        Assert.assertFalse(LocalIpResolver.isLanAddress("0.0.0.0"));
        Assert.assertFalse(LocalIpResolver.isLanAddress(null));
        Assert.assertFalse(LocalIpResolver.isLanAddress(""));
        Assert.assertFalse(LocalIpResolver.isLanAddress("8.8.8.8"));
    }
}
