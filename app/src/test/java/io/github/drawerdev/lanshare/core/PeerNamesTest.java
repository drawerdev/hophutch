// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PeerNamesTest {

    @Test
    public void keepsOldRealNameWhenNewIsDefault() {
        assertEquals("SO-02J", PeerNames.choose("SO-02J", "HopHutch"));
        assertEquals("SO-02J", PeerNames.choose("SO-02J", "PocketHop"));
        assertEquals("SO-02J", PeerNames.choose("SO-02J", null));
        assertEquals("SO-02J", PeerNames.choose("SO-02J", ""));
    }

    @Test
    public void usesNewNameOtherwise() {
        assertEquals("Pixel", PeerNames.choose("SO-02J", "Pixel"));
        assertEquals("Pixel", PeerNames.choose("PocketHop", "Pixel"));
        assertEquals("Pixel", PeerNames.choose("HopHutch", "Pixel"));
        assertEquals("PocketHop", PeerNames.choose("PocketHop", "PocketHop"));
        assertEquals("PocketHop", PeerNames.choose(null, "PocketHop"));
        assertNull(PeerNames.choose(null, null));
        assertEquals("Pixel", PeerNames.choose(null, "Pixel"));
    }

    @Test
    public void bothDefaultNamesAreNoName() {
        assertEquals("HopHutch", PeerNames.DEFAULT_NAME);
        assertEquals("HopHutch", PeerNames.display("PocketHop"));
        assertEquals("HopHutch", PeerNames.display("HopHutch"));
        assertEquals("HopHutch", PeerNames.display(""));
        assertEquals("HopHutch", PeerNames.display(null));
        assertEquals("Pixel", PeerNames.display("Pixel"));
    }
}
