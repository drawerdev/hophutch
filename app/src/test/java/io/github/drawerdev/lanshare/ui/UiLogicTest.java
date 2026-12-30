// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.transfer.TransferSession;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public class UiLogicTest {

    @Test
    public void testEachFailureHasItsOwnText() {
        int[] failures = {TransferSession.FAIL_DECLINED, TransferSession.FAIL_NO_ANSWER,
                TransferSession.FAIL_BUSY, TransferSession.FAIL_NO_SPACE, TransferSession.FAIL_UNREACHABLE,
                TransferSession.FAIL_LOST, TransferSession.FAIL_PARTIAL, TransferSession.FAIL_OTHER};
        Set<Integer> titles = new HashSet<Integer>();
        for (int i = 0; i < failures.length; i++) {
            titles.add(UiLogic.failureText(failures[i])[0]);
        }
        assertEquals(failures.length, titles.size());
        assertArrayEquals(UiLogic.failureText(TransferSession.FAIL_OTHER),
                UiLogic.failureText(TransferSession.FAIL_NONE));
    }

    @Test
    public void testTimeLeft() {
        assertNull(UiLogic.timeLeft(-1));
        assertArrayEquals(new int[]{R.string.seconds_left, 0}, UiLogic.timeLeft(0));
        assertArrayEquals(new int[]{R.string.seconds_left, 59}, UiLogic.timeLeft(59));
        assertArrayEquals(new int[]{R.string.minutes_left, 1}, UiLogic.timeLeft(60));
        assertArrayEquals(new int[]{R.string.minutes_left, 2}, UiLogic.timeLeft(61));
    }

    @Test
    public void testDevicesKeepTheirPlaces() {
        assertEquals(Arrays.asList("b", "a", "c"),
                UiLogic.keepOrder(Arrays.asList("b", "a"), Arrays.asList("c", "a", "b")));
        assertEquals(Arrays.asList("a", "d"),
                UiLogic.keepOrder(Arrays.asList("b", "a"), Arrays.asList("d", "a")));
    }

    @Test
    public void testUnchangedRowsAtTheTopStay() {
        assertEquals(2, UiLogic.commonPrefix(Arrays.asList("a", "b"), Arrays.asList("a", "b", "c")));
        assertEquals(1, UiLogic.commonPrefix(Arrays.asList("a", "b", "c"), Arrays.asList("a", "c")));
        assertEquals(0, UiLogic.commonPrefix(new ArrayList<String>(), Arrays.asList("a")));
    }

    @Test
    public void testDuplicateNames() {
        assertTrue(UiLogic.isDuplicateName(Arrays.asList("x", "y", "x"), 2));
        assertFalse(UiLogic.isDuplicateName(Arrays.asList("x", "y", "x"), 1));
    }

    @Test
    public void testShareTarget() {
        assertEquals(UiLogic.SHARE_FILES, UiLogic.shareTarget(true, 1));
        assertEquals(UiLogic.SHARE_FILES, UiLogic.shareTarget(false, 2));
        assertEquals(UiLogic.SHARE_TEXT, UiLogic.shareTarget(true, 0));
        assertEquals(UiLogic.SHARE_NONE, UiLogic.shareTarget(false, 0));
    }

    @Test
    public void testTopSpace() {
        assertEquals(300, UiLogic.topSpace(1137, 460));
        assertEquals(51, UiLogic.topSpace(640, 460));
        assertEquals(4, UiLogic.topSpace(480, 460));
    }

    @Test
    public void testRabbitWidth() {
        assertEquals(360, UiLogic.rabbitWidth(600, 600, 1f, false));
        assertEquals(246, UiLogic.rabbitWidth(328, 300, 1f, false));
        assertEquals(115, UiLogic.rabbitWidth(328, 116, 1f, false));
        assertEquals(0, UiLogic.rabbitWidth(328, 88, 1f, false));
        assertEquals(0, UiLogic.rabbitWidth(600, 600, 1f, true));
    }

    @Test
    public void testHowWhatToSendWasOpened() {
        assertTrue(UiLogic.replacesItems(UiLogic.OPEN_NEW));
        assertTrue(UiLogic.replacesItems(UiLogic.OPEN_REPLACE));
        assertFalse(UiLogic.replacesItems(UiLogic.OPEN_ADD));
        assertFalse(UiLogic.whatReturnsToWho(UiLogic.OPEN_NEW));
        assertTrue(UiLogic.whatReturnsToWho(UiLogic.OPEN_REPLACE));
        assertTrue(UiLogic.whatReturnsToWho(UiLogic.OPEN_ADD));
    }

    @Test
    public void testChosenHint() {
        assertEquals(R.string.what_replaces, UiLogic.chosenHint(UiLogic.OPEN_NEW));
        assertEquals(R.string.what_replaces, UiLogic.chosenHint(UiLogic.OPEN_REPLACE));
        assertEquals(R.string.what_adds, UiLogic.chosenHint(UiLogic.OPEN_ADD));
    }

    @Test
    public void testListedItems() {
        assertEquals(2, UiLogic.visibleItems(2, false, false));
        assertEquals(3, UiLogic.visibleItems(7, false, false));
        assertEquals(1, UiLogic.visibleItems(5, true, false));
        assertEquals(7, UiLogic.visibleItems(7, false, true));
    }

    @Test
    public void testAddress() {
        assertArrayEquals(new String[]{"192.168.1.50", "8080"}, UiLogic.parseAddress(" 192.168.1.50:8080 "));
        assertNull(UiLogic.parseAddress("192.168.1.50"));
        assertNull(UiLogic.parseAddress(":8080"));
        assertNull(UiLogic.parseAddress("192.168.1.50:0"));
        assertNull(UiLogic.parseAddress("192.168.1.50:70000"));
        assertNull(UiLogic.parseAddress("http://192.168.1.50:8080"));
        assertNull(UiLogic.parseAddress(null));
    }

    @Test
    public void testPortAndIdleChoice() {
        assertEquals(-1, UiLogic.parsePort("80", 1024));
        assertEquals(-1, UiLogic.parsePort("abc", 1024));
        assertEquals(8081, UiLogic.parsePort("8081", 1024));
        assertEquals(5, UiLogic.idleMinutes(0));
        assertEquals(15, UiLogic.idleMinutes(1));
        assertEquals(30, UiLogic.idleMinutes(2));
        assertEquals(0, UiLogic.idleMinutes(3));
    }

    @Test
    public void testEveryLinkPolicyOutcomeHasItsWords() {
        assertEquals(0, UiLogic.linkText(TransferSession.LINK_UNKNOWN));
        assertEquals(R.string.link_pinned, UiLogic.linkText(TransferSession.LINK_PINNED));
        assertEquals(R.string.link_encrypted, UiLogic.linkText(TransferSession.LINK_ENCRYPTED));
        assertEquals(R.string.link_plain, UiLogic.linkText(TransferSession.LINK_PLAIN));
        assertEquals(R.string.fail_peer_unverified,
                UiLogic.failureText(TransferSession.FAIL_PEER_UNVERIFIED)[0]);
        assertEquals(R.string.fail_no_encryption,
                UiLogic.failureText(TransferSession.FAIL_NO_ENCRYPTION)[0]);
    }

    @Test
    public void testOnlyUrisOnTheDeviceAreTriedBeforeAdding() {
        assertTrue(UiLogic.isLocalUri("file", ""));
        assertTrue(UiLogic.isLocalUri("file", null));
        assertTrue(UiLogic.isLocalUri("content", "media"));
        assertTrue(UiLogic.isLocalUri("content", "com.android.providers.media.documents"));
        assertTrue(UiLogic.isLocalUri("content", "com.android.externalstorage.documents"));
        assertTrue(UiLogic.isLocalUri("content", "com.android.providers.downloads.documents"));
        assertFalse(UiLogic.isLocalUri("content", "com.example.cloud.documents"));
        assertFalse(UiLogic.isLocalUri("content", null));
        assertFalse(UiLogic.isLocalUri(null, null));
    }

    @Test
    public void testOnlyNoEncryptionOffersPlain() {
        for (int failure = TransferSession.FAIL_NONE; failure <= TransferSession.FAIL_NO_ENCRYPTION; failure++) {
            assertEquals(failure == TransferSession.FAIL_NO_ENCRYPTION, UiLogic.offersPlain(failure));
        }
    }
}
