// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class NumberedNameTest {

    @Test
    public void zeroKeepsTheName() {
        assertEquals("a.txt", NumberedName.of("a.txt", 0));
    }

    @Test
    public void numberGoesBeforeTheExtension() {
        assertEquals("ph_big_300m (2).bin", NumberedName.of("ph_big_300m.bin", 2));
        assertEquals("archive.tar (1).gz", NumberedName.of("archive.tar.gz", 1));
    }

    @Test
    public void namesWithoutExtensionOrWithLeadingDot() {
        assertEquals("README (1)", NumberedName.of("README", 1));
        assertEquals(".hidden (1)", NumberedName.of(".hidden", 1));
    }
}
