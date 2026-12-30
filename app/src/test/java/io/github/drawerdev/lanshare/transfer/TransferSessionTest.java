// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import org.junit.Assert;
import org.junit.Test;
import java.util.ArrayList;
import java.util.List;

public class TransferSessionTest {

    private static TransferSession session(long... sizes) {
        List<TransferItem> items = new ArrayList<TransferItem>();
        for (int i = 0; i < sizes.length; i++) {
            items.add(new TransferItem("f" + i, sizes[i], "application/octet-stream", null));
        }
        return new TransferSession("192.168.1.10", "Phone", false, items);
    }

    @Test
    public void cancelledSessionNeverChangesAgain() {
        TransferSession s = session(10L);
        s.cancel();
        Assert.assertFalse(s.setState(TransferSession.STATE_TRANSFERRING));
        Assert.assertFalse(s.fail(TransferSession.STATE_ERROR, TransferSession.FAIL_LOST, "x"));
        Assert.assertEquals(TransferSession.STATE_CANCELLED, s.getState());
        Assert.assertEquals(TransferSession.FAIL_NONE, s.getFailure());
        Assert.assertNull(s.getErrorMessage());
    }

    @Test
    public void cancelAfterTheEndDoesNothing() {
        TransferSession s = session(10L);
        Assert.assertTrue(s.setState(TransferSession.STATE_COMPLETED));
        s.cancel();
        Assert.assertEquals(TransferSession.STATE_COMPLETED, s.getState());
    }

    @Test
    public void failSetsStateReasonAndMessage() {
        TransferSession s = session(10L);
        Assert.assertTrue(s.fail(TransferSession.STATE_REJECTED, TransferSession.FAIL_BUSY, "busy"));
        Assert.assertEquals(TransferSession.STATE_REJECTED, s.getState());
        Assert.assertEquals(TransferSession.FAIL_BUSY, s.getFailure());
        Assert.assertEquals("busy", s.getErrorMessage());
    }

    @Test
    public void progressByIndexAndCompletedCount() {
        TransferSession s = session(100L, 200L);
        s.setState(TransferSession.STATE_TRANSFERRING);
        s.setItemProgress(1, 50L);
        s.setItemProgress(0, 30L);
        s.setItemProgress(5, 999L);
        Assert.assertEquals(80L, s.getBytesTransferred());
        Assert.assertEquals(0, s.getCompletedCount());
        s.getItems().get(0).setStatus(TransferItem.STATUS_COMPLETED);
        Assert.assertEquals(1, s.getCompletedCount());
        // No speed sample yet
        Assert.assertEquals(-1L, s.getSecondsLeft());
    }

    @Test
    public void waitSecondsAreRoundedUpAndNotNegative() {
        TransferSession s = session(1L);
        Assert.assertEquals(-1, s.getWaitSecondsLeft());
        s.startWaiting(60000L);
        int left = s.getWaitSecondsLeft();
        Assert.assertTrue(left > 50 && left <= 60);
        s.startWaiting(0L);
        Assert.assertEquals(0, s.getWaitSecondsLeft());
    }

    @Test
    public void copyForSendingStartsOver() {
        TransferItem item = new TransferItem("a", 10L, "text/plain", "content");
        item.setBytesTransferred(10L);
        item.setStatus(TransferItem.STATUS_COMPLETED);
        TransferItem copy = item.copyForSending();
        Assert.assertEquals(item.getId(), copy.getId());
        Assert.assertSame(item.getUriOrFile(), copy.getUriOrFile());
        Assert.assertEquals(0L, copy.getBytesTransferred());
        Assert.assertEquals(TransferItem.STATUS_PENDING, copy.getStatus());
    }
}
