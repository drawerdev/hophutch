// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

public class PeerQrParserTest {

    @Test
    public void testValidPrivateLanQrUrls() {
        PeerQrParser.PeerEndpoint e1 = PeerQrParser.parse("http://192.168.1.50:8080");
        Assert.assertNotNull(e1);
        Assert.assertEquals("192.168.1.50", e1.ip);
        Assert.assertEquals(8080, e1.port);
        Assert.assertEquals("192.168.1.50:8080", e1.toAddress());

        PeerQrParser.PeerEndpoint e2 = PeerQrParser.parse("http://192.168.0.1:8080/");
        Assert.assertNotNull(e2);
        Assert.assertEquals("192.168.0.1:8080", e2.toAddress());

        PeerQrParser.PeerEndpoint e3 = PeerQrParser.parse("http://192.168.1.50:8080/?pin=1234");
        Assert.assertNotNull(e3);
        Assert.assertEquals("192.168.1.50:8080", e3.toAddress());

        PeerQrParser.PeerEndpoint e4 = PeerQrParser.parse("http://10.0.0.1:8080");
        Assert.assertNotNull(e4);
        Assert.assertEquals("10.0.0.1:8080", e4.toAddress());

        PeerQrParser.PeerEndpoint e5 = PeerQrParser.parse("http://10.255.255.254:53317/?pin=0000");
        Assert.assertNotNull(e5);
        Assert.assertEquals("10.255.255.254:53317", e5.toAddress());

        PeerQrParser.PeerEndpoint e6 = PeerQrParser.parse("http://172.16.0.1:8080");
        Assert.assertNotNull(e6);
        Assert.assertEquals("172.16.0.1:8080", e6.toAddress());

        PeerQrParser.PeerEndpoint e7 = PeerQrParser.parse("http://172.31.255.254:65535/");
        Assert.assertNotNull(e7);
        Assert.assertEquals("172.31.255.254:65535", e7.toAddress());

        PeerQrParser.PeerEndpoint e8 = PeerQrParser.parse("  http://192.168.10.20:9000/?pin=ab_12  ");
        Assert.assertNotNull(e8);
        Assert.assertEquals("192.168.10.20:9000", e8.toAddress());
    }

    @Test
    public void testRejectedQrStrings() {
        Assert.assertNull(PeerQrParser.parse(null));
        Assert.assertNull(PeerQrParser.parse(""));
        Assert.assertNull(PeerQrParser.parse("https://192.168.1.50:8080"));
        Assert.assertNull(PeerQrParser.parse("https://drawerdev.github.io/"));
        Assert.assertNull(PeerQrParser.parse("http://example.com:8080"));
        Assert.assertNull(PeerQrParser.parse("http://8.8.8.8:8080"));
        Assert.assertNull(PeerQrParser.parse("http://127.0.0.1:8080"));
        Assert.assertNull(PeerQrParser.parse("http://172.15.0.1:8080"));
        Assert.assertNull(PeerQrParser.parse("http://172.32.0.1:8080"));
        Assert.assertNull(PeerQrParser.parse("http://192.169.1.1:8080"));
        Assert.assertNull(PeerQrParser.parse("http://192.168.1.50"));
        Assert.assertNull(PeerQrParser.parse("http://192.168.1.50:0"));
        Assert.assertNull(PeerQrParser.parse("http://192.168.1.50:65536"));
        Assert.assertNull(PeerQrParser.parse("http://192.168.1.256:8080"));
        Assert.assertNull(PeerQrParser.parse("http://192.168.01.5:8080"));
        Assert.assertNull(PeerQrParser.parse("otpauth://totp/Example:user?secret=JBSWY3DPEHPK3PXP"));
        Assert.assertNull(PeerQrParser.parse("http://192.168.1.50:8080@evil.com/"));
        Assert.assertNull(PeerQrParser.parse("http://192.168.1.50:8080/other"));
        Assert.assertNull(PeerQrParser.parse("http://192.168.1.50:8080/?pin="));
        Assert.assertNull(PeerQrParser.parse("192.168.1.50:8080"));
    }

    private static final String PRINT = "47DEQpj8HBSa-_TImW-5JA";

    @Test
    public void builtUrlsReadBack() {
        assertBuilt("http://192.168.1.50:8080", null, null);
        assertBuilt("http://192.168.1.50:8080/?pin=1234", "1234", null);
        assertBuilt("http://192.168.1.50:8080/?pin=1234-" + PRINT, "1234", PRINT);
        assertBuilt("http://192.168.1.50:8080/?pin=-" + PRINT, null, PRINT);
        assertBuilt("http://192.168.1.50:8080/?pin=-" + PRINT, "", PRINT);
    }

    private static void assertBuilt(String expected, String pin, String print) {
        String url = PeerQrUrl.build("192.168.1.50", 8080, pin, print);
        Assert.assertEquals(expected, url);
        PeerQrParser.PeerEndpoint endpoint = PeerQrParser.parse(url);
        Assert.assertEquals("192.168.1.50:8080", endpoint.toAddress());
        Assert.assertEquals(print, endpoint.fingerprint);
        // Version 1.0.0 must still take it
        int slash = url.indexOf('/', "http://".length());
        Assert.assertTrue(url, slash < 0 || isValidTail100(url.substring(slash)));
    }

    @Test
    public void brokenFingerprintMakesTheWholeCodeUnreadable() {
        String[] tails = {"/?pin=-", "/?pin=1234-", "/?pin=1234-abc", "/?pin=1234-" + PRINT + "A",
                "/?pin=1234-" + PRINT.substring(1), "/?pin=1234-" + PRINT.substring(0, 21) + "B",
                "/?pin=12*4-" + PRINT, "/?pin=1234-" + PRINT + "-x"};
        for (String tail : tails) {
            Assert.assertNull(tail, PeerQrParser.parse("http://192.168.1.50:8080" + tail));
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void aBadFingerprintIsNeverWritten() {
        PeerQrUrl.build("192.168.1.50", 8080, null, "short");
    }

    /** A copy of the check that version 1.0.0 applies to what follows host and port. */
    private static boolean isValidTail100(String tail) {
        if ("/".equals(tail)) {
            return true;
        }
        if (!tail.startsWith("/?pin=")) {
            return false;
        }
        String pin = tail.substring("/?pin=".length());
        if (pin.length() == 0) {
            return false;
        }
        for (int i = 0; i < pin.length(); i++) {
            char c = pin.charAt(i);
            boolean ok = (c >= '0' && c <= '9')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')
                    || c == '_' || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }
}
