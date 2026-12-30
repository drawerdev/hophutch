// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

public class BeaconMessageTest {

    @Test
    public void exactPayload() {
        Assert.assertEquals(
                "{\"app\":\"pockethop\",\"v\":1,\"id\":\"abc\",\"name\":\"Phone\",\"ip\":\"192.168.0.5\",\"port\":8080}",
                BeaconMessage.build("abc", "Phone", "192.168.0.5", 8080));
    }

    @Test
    public void carriesNoSecret() {
        String m = BeaconMessage.build("abc", "Phone", "192.168.0.5", 8080);
        Assert.assertFalse(m.contains("token"));
        Assert.assertFalse(m.contains("pin"));
    }

    @Test
    public void escapesQuoteAndBackslashInName() {
        String m = BeaconMessage.build("abc", "a\"b\\c", "10.0.0.1", 1);
        Assert.assertTrue(m.contains("\"name\":\"a\\\"b\\\\c\""));
    }
}
