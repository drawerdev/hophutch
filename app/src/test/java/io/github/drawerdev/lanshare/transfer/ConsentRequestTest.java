// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import io.github.drawerdev.lanshare.core.Utf8;
import java.util.ArrayList;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;

public class ConsentRequestTest {

    private static String files(String alias, String name, long size) {
        List<TransferItem> items = new ArrayList<TransferItem>();
        items.add(new TransferItem(name, size, "text/plain", null));
        return ConsentRequest.forFiles(new TransferSession("10.0.0.2", alias, true, items)).getContentKey();
    }

    private static String text(String alias, String text) {
        return ConsentRequest.forText("10.0.0.2", alias, text).getContentKey();
    }

    @Test(timeout = 10000)
    public void theSameFilesGiveTheSameKey() {
        Assert.assertEquals(files("phone", "a.txt", 3), files("phone", "a.txt", 3));
    }

    @Test(timeout = 10000)
    public void nameSizeAndAliasAllCount() {
        String key = files("phone", "a.txt", 3);
        Assert.assertNotEquals(key, files("phone", "b.txt", 3));
        Assert.assertNotEquals(key, files("phone", "a.txt", 4));
        Assert.assertNotEquals(key, files("tablet", "a.txt", 3));
    }

    @Test(timeout = 10000)
    public void textIsComparedInFullButNotKeptInTheKey() {
        StringBuilder start = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            start.append('x');
        }
        String key = text("phone", start + "a");
        Assert.assertEquals(key, text("phone", start + "a"));
        Assert.assertNotEquals(key, text("phone", start + "b"));
        Assert.assertNotEquals(key, text("tablet", start + "a"));
        Assert.assertTrue(key.length() < 100);
    }

    @Test(timeout = 10000)
    public void textCarriesAFinishedIncomingSessionWithTheFullText() {
        StringBuilder full = new StringBuilder("\u3042\n");
        for (int i = 0; i < 1000; i++) {
            full.append('x');
        }
        ConsentRequest request = ConsentRequest.forText("10.0.0.2", "phone", full.toString());
        Assert.assertTrue(request.isText());
        Assert.assertEquals(201, request.getTextPreview().length());
        Assert.assertEquals(full.length(), request.getTextLength());

        TransferSession session = request.getSession();
        Assert.assertTrue(session.isIncoming());
        Assert.assertEquals(TransferSession.STATE_COMPLETED, session.getState());
        Assert.assertEquals("phone", session.getRemoteAlias());
        Assert.assertEquals(1, session.getItemCount());
        Assert.assertEquals(1, session.getCompletedCount());
        TransferItem item = session.getItems().get(0);
        Assert.assertEquals("shared_text.txt", item.getName());
        Assert.assertEquals("text/plain", item.getMimeType());
        byte[] expected = Utf8.encode(full.toString());
        Assert.assertArrayEquals(expected, (byte[]) item.getUriOrFile());
        Assert.assertEquals(expected.length, item.getSize());
        Assert.assertEquals(expected.length, session.getBytesTransferred());
    }

    @Test(timeout = 10000)
    public void filesAreNotText() {
        List<TransferItem> items = new ArrayList<TransferItem>();
        items.add(new TransferItem("shared_text.txt", 3, "text/plain", null));
        TransferSession session = new TransferSession("10.0.0.2", "phone", true, items);
        ConsentRequest request = ConsentRequest.forFiles(session);
        Assert.assertFalse(request.isText());
        Assert.assertSame(session, request.getSession());
        Assert.assertEquals(TransferSession.STATE_WAITING_APPROVAL, session.getState());
    }

    @Test
    public void encryptionIsKeptByTheSession() {
        TransferSession session = new TransferSession("192.168.0.5", "Phone", true, null);
        ConsentRequest request = ConsentRequest.forFiles(session);
        Assert.assertFalse(request.isEncrypted());
        request.setEncrypted(true);
        Assert.assertTrue(request.isEncrypted());
        Assert.assertTrue(session.isEncrypted());
    }
}
