// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class UploadGrantsTest {

    private static final String IP = "192.168.0.5";
    private static final long MIN = 60 * 1000L;

    private static final class FakeClock implements UploadGrants.Clock {
        long now = 1000L;

        @Override
        public long nowMillis() {
            return now;
        }
    }

    private static List<String> names(String... n) {
        return new ArrayList<String>(Arrays.asList(n));
    }

    @Test
    public void issuedTokenPassesFromSameIp() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt"));
        assertNotNull(g.check(t, IP));
        assertEquals(IP, g.check(t, IP).getClientIp());
    }

    @Test
    public void differentIpIsRejected() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt"));
        assertNull(g.check(t, "192.168.0.6"));
        assertFalse(g.consume(t, "192.168.0.6", "a.txt"));
        assertNotNull(g.check(t, IP));
    }

    @Test
    public void unknownAndNullTokensAreRejected() {
        UploadGrants g = new UploadGrants(new FakeClock());
        g.issue(IP, names("a.txt"));
        assertNull(g.check("nope", IP));
        assertNull(g.check(null, IP));
        assertFalse(g.consume("nope", IP, "a.txt"));
        assertFalse(g.consume(null, IP, "a.txt"));
    }

    @Test
    public void nullArgumentsAreRejected() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt"));
        assertNull(g.check(t, null));
        assertFalse(g.consume(t, null, "a.txt"));
        assertFalse(g.consume(t, IP, null));
    }

    @Test
    public void clearRevokesGrants() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt"));
        g.clear();
        assertNull(g.check(t, IP));
        assertFalse(g.consume(t, IP, "a.txt"));
    }

    @Test
    public void onlyApprovedNamesAreConsumed() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt", "b.txt"));
        assertTrue(g.consume(t, IP, "a.txt"));
        assertFalse(g.consume(t, IP, "c.txt"));
        assertTrue(g.consume(t, IP, "b.txt"));
    }

    @Test
    public void eachNameIsUsableOnce() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt", "b.txt"));
        assertTrue(g.consume(t, IP, "a.txt"));
        assertFalse(g.consume(t, IP, "a.txt"));
        assertNotNull(g.check(t, IP));
    }

    @Test
    public void duplicateNamesAreUsableTwice() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt", "a.txt"));
        assertTrue(g.consume(t, IP, "a.txt"));
        assertTrue(g.consume(t, IP, "a.txt"));
        assertFalse(g.consume(t, IP, "a.txt"));
    }

    @Test
    public void grantIsGoneAfterLastName() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt"));
        assertTrue(g.consume(t, IP, "a.txt"));
        assertNull(g.check(t, IP));
    }

    @Test
    public void unapprovedNameUsesUpNothing() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt"));
        assertFalse(g.consume(t, IP, "evil.txt"));
        assertNotNull(g.check(t, IP));
        assertTrue(g.consume(t, IP, "a.txt"));
    }

    @Test
    public void issueCopiesTheList() {
        UploadGrants g = new UploadGrants(new FakeClock());
        List<String> list = names("a.txt");
        String t = g.issue(IP, list);
        list.add("b.txt");
        assertFalse(g.consume(t, IP, "b.txt"));
    }

    @Test
    public void grantExpiresWhenIdle() {
        FakeClock c = new FakeClock();
        UploadGrants g = new UploadGrants(c);
        String t = g.issue(IP, names("a.txt"));
        c.now += UploadGrants.IDLE_TIMEOUT_MS;
        assertNotNull(g.check(t, IP));
        c.now += 1;
        assertNull(g.check(t, IP));
        assertFalse(g.consume(t, IP, "a.txt"));
    }

    @Test
    public void consumeRefreshesIdleTimer() {
        FakeClock c = new FakeClock();
        UploadGrants g = new UploadGrants(c);
        String t = g.issue(IP, names("a.txt", "b.txt", "c.txt"));
        c.now += 9 * MIN;
        assertTrue(g.consume(t, IP, "a.txt"));
        c.now += 9 * MIN;
        assertTrue(g.consume(t, IP, "b.txt"));
        c.now += 11 * MIN;
        assertFalse(g.consume(t, IP, "c.txt"));
    }

    @Test
    public void expiredTokenStaysRejectedAfterNewIssue() {
        FakeClock c = new FakeClock();
        UploadGrants g = new UploadGrants(c);
        String old = g.issue(IP, names("a.txt"));
        c.now += 11 * MIN;
        String fresh = g.issue(IP, names("b.txt"));
        assertNull(g.check(old, IP));
        assertNotNull(g.check(fresh, IP));
    }

    @Test
    public void singleFileNameOnlyWhenExactlyOneLeft() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt", "b.txt"));
        UploadGrants.Grant grant = g.check(t, IP);
        assertNull(grant.getSingleFileName());
        assertTrue(g.consume(t, IP, "a.txt"));
        assertEquals("b.txt", grant.getSingleFileName());
        assertEquals("b.txt", g.check(t, IP).getSingleFileName());
    }

    @Test
    public void singleNameConvenienceIssue() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, "photo.jpg");
        assertEquals("photo.jpg", g.check(t, IP).getSingleFileName());
    }

    @Test
    public void emptyNameListIsNeverValid() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, new ArrayList<String>());
        assertNull(g.check(t, IP));
        assertFalse(g.consume(t, IP, "a.txt"));
    }

    @Test
    public void tokensAreDistinct() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String a = g.issue(IP, names("a.txt"));
        String b = g.issue(IP, names("a.txt"));
        assertFalse(a.equals(b));
    }

    @Test
    public void revokedTokenIsRejected() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt"));
        g.revoke(t);
        g.revoke(null);
        assertNull(g.check(t, IP));
    }

    @Test
    public void encryptedGrantDoesNotPassTheUnencryptedPort() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, names("a.txt"), true);
        assertNull(g.check(t, IP));
        assertNull(g.check(t, IP, false));
        assertFalse(g.consume(t, IP, "a.txt"));
        assertFalse(g.consume(t, IP, "a.txt", false));
        assertNotNull(g.check(t, IP, true));
        assertTrue(g.consume(t, IP, "a.txt", true));
    }

    @Test
    public void unencryptedGrantDoesNotPassTheEncryptedPort() {
        UploadGrants g = new UploadGrants(new FakeClock());
        String t = g.issue(IP, "a.txt");
        assertNull(g.check(t, IP, true));
        assertFalse(g.consume(t, IP, "a.txt", true));
        assertTrue(g.consume(t, IP, "a.txt"));
    }
}
