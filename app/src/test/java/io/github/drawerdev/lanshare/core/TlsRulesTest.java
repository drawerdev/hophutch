// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TlsRulesTest {

    @Test
    public void onlyThreeRoutesAreServed() {
        assertTrue(TlsRules.isServed("GET", "/api/info"));
        assertTrue(TlsRules.isServed("POST", "/api/p2p/prepare"));
        assertTrue(TlsRules.isServed("POST", "/api/upload-raw"));
        String[] others = {"/", "/index.html", "/api/auth", "/api/prepare", "/api/upload", "/api/files",
                "/api/download", "/api/zip", "/api/text", "/api/clipboard",
                "/api/localsend/v2/register", "/api/localsend/v2/prepare-upload",
                "/api/localsend/v2/upload", "/api/upload-raw/x"};
        for (String path : others) {
            assertFalse(path, TlsRules.isServed("GET", path));
            assertFalse(path, TlsRules.isServed("POST", path));
        }
        assertFalse(TlsRules.isServed("POST", "/api/info"));
        assertFalse(TlsRules.isServed("GET", "/api/upload-raw"));
        assertFalse(TlsRules.isServed("GET", "/api/p2p/prepare"));
    }

    @Test
    public void keepAliveNeedsTheHeaderAndALength() {
        assertTrue(TlsRules.wantsKeepAlive("keep-alive", 10));
        assertTrue(TlsRules.wantsKeepAlive("Keep-Alive", 0));
        assertFalse(TlsRules.wantsKeepAlive("keep-alive", -1));
        assertFalse(TlsRules.wantsKeepAlive("close", 10));
        assertFalse(TlsRules.wantsKeepAlive(null, 10));
    }
}
