// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import org.junit.Assert;
import org.junit.Test;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class TransferModelTest {

    @Test
    public void testTransferItemMimeGuessing() {
        Assert.assertEquals("image/jpeg", TransferItem.guessMimeType("photo.jpg"));
        Assert.assertEquals("image/png", TransferItem.guessMimeType("screenshot.png"));
        Assert.assertEquals("video/mp4", TransferItem.guessMimeType("video.mp4"));
        Assert.assertEquals("application/pdf", TransferItem.guessMimeType("document.pdf"));
        Assert.assertEquals("application/zip", TransferItem.guessMimeType("archive.zip"));
        Assert.assertEquals("application/vnd.android.package-archive", TransferItem.guessMimeType("app.apk"));
        Assert.assertEquals("text/plain", TransferItem.guessMimeType("notes.txt"));
        Assert.assertEquals("application/octet-stream", TransferItem.guessMimeType("unknown.dat"));
    }

    @Test
    public void testTransferItemProgress() {
        TransferItem item = new TransferItem("test.dat", 1000L, "application/octet-stream", null);
        Assert.assertEquals(0, item.getProgressPercent());
        Assert.assertFalse(item.isFinished());

        item.setBytesTransferred(500L);
        Assert.assertEquals(50, item.getProgressPercent());

        item.setBytesTransferred(1000L);
        item.setStatus(TransferItem.STATUS_COMPLETED);
        Assert.assertEquals(100, item.getProgressPercent());
        Assert.assertTrue(item.isFinished());
    }

    @Test
    public void testTransferSessionAggregates() {
        List<TransferItem> items = new ArrayList<TransferItem>();
        items.add(new TransferItem("item1.jpg", 1000L, "image/jpeg", null));
        items.add(new TransferItem("item2.png", 2000L, "image/png", null));

        TransferSession session = new TransferSession("192.168.1.10", "Phone", true, items);
        Assert.assertEquals(3000L, session.getTotalBytes());
        Assert.assertEquals(2, session.getItemCount());
        Assert.assertEquals(TransferSession.STATE_WAITING_APPROVAL, session.getState());

        session.setState(TransferSession.STATE_TRANSFERRING);
        session.setCurrentItemIndex(0);
        session.updateProgress(500L);

        Assert.assertEquals(500L, session.getBytesTransferred());
        Assert.assertEquals(16, session.getOverallProgressPercent());

        session.setCurrentItemIndex(1);
        session.updateProgress(1500L);
        Assert.assertEquals(2000L, session.getBytesTransferred());
        Assert.assertEquals(66, session.getOverallProgressPercent());

        session.cancel();
        Assert.assertEquals(TransferSession.STATE_CANCELLED, session.getState());
        Assert.assertTrue(session.isFinished());
    }

    @Test
    public void testSameFilePickedTwiceIsOneItem() {
        List<TransferItem> items = new ArrayList<TransferItem>();
        TransferItem.addOrReplace(items, new TransferItem("a.txt", 10L, "text/plain", new File("/sdcard/Download/a.txt")));
        TransferItem.addOrReplace(items, new TransferItem("b.txt", 5L, "text/plain", new File("/sdcard/Download/b.txt")));
        // Picked again after it grew
        TransferItem again = new TransferItem("a.txt", 20L, "text/plain", new File("/sdcard/Download/a.txt"));
        TransferItem.addOrReplace(items, again);

        Assert.assertEquals(2, items.size());
        Assert.assertSame(again, items.get(0));
        Assert.assertEquals("b.txt", items.get(1).getName());
    }

    @Test
    public void testDifferentSourcesStaySeparate() {
        List<TransferItem> items = new ArrayList<TransferItem>();
        // Same name and size in different folders
        TransferItem.addOrReplace(items, new TransferItem("a.txt", 10L, "text/plain", new File("/sdcard/A/a.txt")));
        TransferItem.addOrReplace(items, new TransferItem("a.txt", 10L, "text/plain", new File("/sdcard/B/a.txt")));
        // Texts written in the app
        TransferItem.addOrReplace(items, new TransferItem("text.txt", 2L, "text/plain", new byte[]{'h', 'i'}));
        TransferItem.addOrReplace(items, new TransferItem("text.txt", 2L, "text/plain", new byte[]{'h', 'i'}));
        TransferItem.addOrReplace(items, new TransferItem("x", 0L, null, null));
        TransferItem.addOrReplace(items, new TransferItem("x", 0L, null, null));
        Assert.assertEquals(6, items.size());
    }

    @Test
    public void testTransferItemUnknownSize() {
        TransferItem item = new TransferItem("photo.jpg", -1L, "image/jpeg", null);
        Assert.assertEquals(-1L, item.getSize());
        Assert.assertEquals(0, item.getProgressPercent());

        item.setSize(4096L);
        Assert.assertEquals(4096L, item.getSize());
        item.setBytesTransferred(2048L);
        Assert.assertEquals(50, item.getProgressPercent());
    }
}
