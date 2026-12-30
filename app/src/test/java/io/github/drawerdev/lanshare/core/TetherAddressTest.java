// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;

public class TetherAddressTest {

    @Test
    public void testByNameAndStationAddress() {
        Assert.assertTrue(TetherAddress.isTether("wlan0", "192.168.43.1", "0.0.0.0"));
        Assert.assertTrue(TetherAddress.isTether("wlan1", "192.168.43.1", "192.168.1.5"));
        Assert.assertTrue(TetherAddress.isTether("softap0", "192.168.43.1", "0.0.0.0"));
        Assert.assertTrue(TetherAddress.isTether("rndis0", "192.168.42.129", "0.0.0.0"));
        Assert.assertTrue(TetherAddress.isTether("bt-pan", "192.168.44.1", "0.0.0.0"));
        // The joined Wi-Fi, whatever its name
        Assert.assertFalse(TetherAddress.isTether("wlan0", "192.168.1.5", "192.168.1.5"));
        Assert.assertFalse(TetherAddress.isTether("wlan1", "192.168.1.5", "192.168.1.5"));
        // Wired and unknown names are LAN
        Assert.assertFalse(TetherAddress.isTether("eth0", "192.168.1.5", "0.0.0.0"));
        Assert.assertFalse(TetherAddress.isTether("en0", "192.168.1.5", "0.0.0.0"));
        Assert.assertFalse(TetherAddress.isTether("xyz0", "192.168.1.5", "0.0.0.0"));
        Assert.assertFalse(TetherAddress.isTether("wlan0", "8.8.8.8", "0.0.0.0"));
        Assert.assertFalse(TetherAddress.isTether("", "192.168.43.1", "0.0.0.0"));
        Assert.assertFalse(TetherAddress.isTether(null, "192.168.43.1", "0.0.0.0"));
        Assert.assertFalse(TetherAddress.isTether("wlan0", "", "0.0.0.0"));
        Assert.assertFalse(TetherAddress.isTether("wlan0", null, null));
    }

    @Test
    public void testByConnectedNetworks() {
        List<String> connected = Arrays.asList("192.168.1.5");
        Assert.assertTrue(TetherAddress.isTether("192.168.43.1", connected));
        Assert.assertFalse(TetherAddress.isTether("192.168.1.5", connected));
        Assert.assertTrue(TetherAddress.isTether("10.0.0.1", Collections.<String>emptyList()));
        Assert.assertFalse(TetherAddress.isTether("127.0.0.1", connected));
        Assert.assertFalse(TetherAddress.isTether("", connected));
        Assert.assertFalse(TetherAddress.isTether((String) null, connected));
    }

    @Test
    public void testExcludedInterfaces() {
        Assert.assertTrue(TetherAddress.isExcludedInterface("ccmni0"));
        Assert.assertTrue(TetherAddress.isExcludedInterface("rmnet2"));
        Assert.assertTrue(TetherAddress.isExcludedInterface("v4-rmnet0"));
        Assert.assertTrue(TetherAddress.isExcludedInterface("pdp0"));
        Assert.assertTrue(TetherAddress.isExcludedInterface("wwan0"));
        Assert.assertTrue(TetherAddress.isExcludedInterface("clat4"));
        Assert.assertTrue(TetherAddress.isExcludedInterface("tun0"));
        Assert.assertFalse(TetherAddress.isExcludedInterface("wlan0"));
        Assert.assertFalse(TetherAddress.isExcludedInterface("eth0"));
        Assert.assertFalse(TetherAddress.isExcludedInterface(""));
        Assert.assertFalse(TetherAddress.isExcludedInterface(null));
    }

    @Test
    public void testSiteLocal() {
        Assert.assertTrue(TetherAddress.isSiteLocal("172.16.0.1"));
        Assert.assertTrue(TetherAddress.isSiteLocal("172.31.255.1"));
        Assert.assertFalse(TetherAddress.isSiteLocal("172.32.0.1"));
        Assert.assertFalse(TetherAddress.isSiteLocal("172.1.0.1"));
    }

    @Test
    public void testIntToIp() {
        Assert.assertEquals("0.0.0.0", TetherAddress.intToIp(0));
        Assert.assertEquals("192.168.43.1", TetherAddress.intToIp(0x012BA8C0));
        Assert.assertEquals("192.168.1.200", TetherAddress.intToIp(0xC801A8C0));
    }
}
