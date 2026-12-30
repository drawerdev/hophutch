// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.junit.Test;

public class SubnetScanPlanTest {

    @Test
    public void ownAddressIsRecognized() {
        List<String> own = Arrays.asList(null, "192.168.2.108", "10.0.0.5");
        assertTrue(SubnetScanPlan.isOwnAddress("192.168.2.108", own));
        assertTrue(SubnetScanPlan.isOwnAddress("10.0.0.5", own));
        assertTrue(SubnetScanPlan.isOwnAddress("127.0.0.1", own));
        assertTrue(SubnetScanPlan.isOwnAddress("127.0.0.1", null));
        assertFalse(SubnetScanPlan.isOwnAddress("192.168.2.10", own));
        assertFalse(SubnetScanPlan.isOwnAddress("192.168.2.10", null));
        assertFalse(SubnetScanPlan.isOwnAddress(null, own));
    }

    @Test
    public void singleIpGives253Hosts() {
        List<String> hosts = SubnetScanPlan.hostsToProbe(Arrays.asList("192.168.2.108"));
        assertEquals(253, hosts.size());
        assertFalse(hosts.contains("192.168.2.108"));
        assertTrue(hosts.contains("192.168.2.1"));
        assertTrue(hosts.contains("192.168.2.254"));
    }

    @Test
    public void ignoresNonPrivateAndBroken() {
        List<String> hosts = SubnetScanPlan.hostsToProbe(
                Arrays.asList(null, "8.8.8.8", "100.64.1.2", "192.168.2", "abc", "192.168.1.300"));
        assertTrue(hosts.isEmpty());
    }

    @Test
    public void sameSubnetNoDuplicates() {
        List<String> hosts = SubnetScanPlan.hostsToProbe(Arrays.asList("10.0.0.5", "10.0.0.6"));
        assertEquals(hosts.size(), new HashSet<String>(hosts).size());
        assertEquals(252, hosts.size());
    }

    @Test
    public void thirdSubnetIsNotUsed() {
        List<String> hosts = SubnetScanPlan.hostsToProbe(
                Arrays.asList("192.168.1.2", "10.0.0.2", "172.16.5.5"));
        assertEquals(253 * 2, hosts.size());
        assertFalse(hosts.contains("172.16.5.1"));
        assertTrue(hosts.contains("10.0.0.1"));
    }

    @Test
    public void nullListGivesEmpty() {
        assertTrue(SubnetScanPlan.hostsToProbe(null).isEmpty());
    }

    @Test
    public void parseAlias() {
        assertEquals("Phone", SubnetScanPlan.parseAppAlias("{\"app\":\"PocketHop\",\"alias\":\"Phone\"}"));
        assertEquals("HopHutch", SubnetScanPlan.parseAppAlias("{\"app\":\"PocketHop\",\"alias\":\"\"}"));
        assertNull(SubnetScanPlan.parseAppAlias("{\"app\":\"Other\",\"alias\":\"x\"}"));
        assertNull(SubnetScanPlan.parseAppAlias("{broken"));
        assertNull(SubnetScanPlan.parseAppAlias(null));
    }

    @Test
    public void oldDefaultNameIsShownAsCurrentOne() {
        assertEquals("HopHutch", SubnetScanPlan.parseAppAlias("{\"app\":\"PocketHop\",\"alias\":\"PocketHop\"}"));
    }

    @Test
    public void appIdStaysAsIn100() {
        assertEquals("PocketHop", SubnetScanPlan.APP_ID);
    }

    @Test
    public void onlyLookingForDevicesCountsAsSearch() {
        assertTrue(SubnetScanPlan.isSearch("/api/info"));
        assertTrue(SubnetScanPlan.isSearch("/api/localsend/v2/register"));
        assertFalse(SubnetScanPlan.isSearch("/"));
        assertFalse(SubnetScanPlan.isSearch("/api/prepare"));
        assertFalse(SubnetScanPlan.isSearch("/api/localsend/v2/prepare-upload"));
    }

    @Test
    public void parseTlsPort() {
        String head = "{\"app\":\"PocketHop\",\"alias\":\"P\"";
        assertEquals(40123, SubnetScanPlan.parseTlsPort(head + ",\"tlsPort\":40123}"));
        assertEquals(65535, SubnetScanPlan.parseTlsPort(head + ",\"tlsPort\":65535}"));
        String[] none = {"}", ",\"tlsPort\":0}", ",\"tlsPort\":-1}", ",\"tlsPort\":65536}",
                ",\"tlsPort\":4294975377}", ",\"tlsPort\":80.5}", ",\"tlsPort\":\"40123\"}",
                ",\"tlsPort\":null}", ",\"tlsPort\":true}"};
        for (String tail : none) {
            assertEquals(tail, 0, SubnetScanPlan.parseTlsPort(head + tail));
        }
        assertEquals(0, SubnetScanPlan.parseTlsPort("{\"app\":\"Other\",\"tlsPort\":40123}"));
        assertEquals(0, SubnetScanPlan.parseTlsPort("{broken"));
        assertEquals(0, SubnetScanPlan.parseTlsPort(null));
    }
}
