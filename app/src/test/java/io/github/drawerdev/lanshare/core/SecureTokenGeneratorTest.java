// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class SecureTokenGeneratorTest {

    @Test
    public void testGeneratePin4() {
        for (int i = 0; i < 50; i++) {
            String pin = SecureTokenGenerator.generatePin4();
            Assert.assertNotNull(pin);
            Assert.assertEquals(4, pin.length());
            Assert.assertTrue(pin.matches("^[0-9]{4}$"));
        }
    }

    @Test
    public void testGeneratePin6() {
        for (int i = 0; i < 50; i++) {
            String pin = SecureTokenGenerator.generatePin6();
            Assert.assertNotNull(pin);
            Assert.assertEquals(6, pin.length());
            Assert.assertTrue(pin.matches("^[0-9]{6}$"));
        }
    }

    @Test
    public void testGenerateSessionToken() {
        Set<String> seen = new HashSet<String>();
        for (int i = 0; i < 100; i++) {
            String token = SecureTokenGenerator.generateSessionToken();
            Assert.assertNotNull(token);
            Assert.assertEquals(32, token.length());
            Assert.assertTrue("Token must be lowercase hex: " + token, token.matches("^[0-9a-f]{32}$"));
            Assert.assertTrue("Tokens must be unique: " + token, seen.add(token));
        }
    }

    @Test
    public void testNextBytes() {
        byte[] b1 = new byte[32];
        byte[] b2 = new byte[32];
        SecureTokenGenerator.nextBytes(b1);
        SecureTokenGenerator.nextBytes(b2);

        boolean differs = false;
        for (int i = 0; i < 32; i++) {
            if (b1[i] != b2[i]) {
                differs = true;
                break;
            }
        }
        Assert.assertTrue("Two random buffers should not be identical", differs);
    }
}
