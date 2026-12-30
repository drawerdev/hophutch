// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import io.github.drawerdev.lanshare.core.UploadGrants;
import org.junit.Assert;
import org.junit.Test;
import java.util.ArrayList;
import java.util.List;

public class IncomingTransfersTest {

    private static final class FakeClock implements UploadGrants.Clock {
        long now = 1000L;

        @Override
        public long nowMillis() {
            return now;
        }
    }

    private final FakeClock clock = new FakeClock();
    private final IncomingTransfers incoming = new IncomingTransfers(null, clock);

    private static TransferSession session(String... names) {
        List<TransferItem> items = new ArrayList<TransferItem>();
        for (String name : names) {
            items.add(new TransferItem(name, 10L, "application/octet-stream", null));
        }
        TransferSession s = new TransferSession("192.168.1.10", "PC", true, items);
        s.setState(TransferSession.STATE_APPROVED);
        return s;
    }

    @Test
    public void oneTokenWithTwoFiles() {
        TransferSession s = session("a", "b");
        incoming.register("t", s);
        IncomingTransfers.Receipt a = incoming.begin("t", "a");
        Assert.assertEquals(TransferSession.STATE_TRANSFERRING, s.getState());
        a.progress(4L);
        Assert.assertEquals(4L, s.getBytesTransferred());
        a.done("saved");
        a.failed(); // only the first call counts
        Assert.assertEquals("saved", s.getItems().get(0).getSavedRef());
        Assert.assertTrue(incoming.hasActive());
        incoming.begin("t", "b").done(null);
        Assert.assertEquals(TransferSession.STATE_COMPLETED, s.getState());
        Assert.assertEquals(20L, s.getBytesTransferred());
        Assert.assertFalse(incoming.hasActive());
        Assert.assertNull(incoming.begin("t", "a"));
    }

    @Test
    public void oneTokenPerFileInParallel() {
        TransferSession s = session("a", "b");
        incoming.register("t1", s);
        incoming.register("t2", s);
        IncomingTransfers.Receipt a = incoming.begin("t1", "a");
        IncomingTransfers.Receipt b = incoming.begin("t2", "b");
        a.progress(3L);
        b.progress(5L);
        Assert.assertEquals(8L, s.getBytesTransferred());
        b.done(null);
        a.done(null);
        Assert.assertEquals(TransferSession.STATE_COMPLETED, s.getState());
    }

    @Test
    public void sameNameTwice() {
        TransferSession s = session("a", "a");
        incoming.register("t", s);
        IncomingTransfers.Receipt first = incoming.begin("t", "a");
        IncomingTransfers.Receipt second = incoming.begin("t", "a");
        Assert.assertNotSame(first.getItem(), second.getItem());
        first.done(null);
        second.done(null);
        Assert.assertEquals(TransferSession.STATE_COMPLETED, s.getState());
    }

    @Test
    public void partialAndTotalFailure() {
        TransferSession s = session("a", "b");
        incoming.register("t", s);
        incoming.begin("t", "a").done(null);
        incoming.begin("t", "b").failed();
        Assert.assertEquals(TransferSession.STATE_ERROR, s.getState());
        Assert.assertEquals(TransferSession.FAIL_PARTIAL, s.getFailure());

        TransferSession lost = session("c");
        incoming.register("u", lost);
        incoming.begin("u", "c").failed();
        Assert.assertEquals(TransferSession.FAIL_LOST, lost.getFailure());
    }

    @Test
    public void cancel() {
        TransferSession s = session("a", "b");
        incoming.register("t1", s);
        incoming.register("t2", s);
        IncomingTransfers.Receipt a = incoming.begin("t1", "a");
        List<String> tokens = incoming.cancel(s);
        Assert.assertEquals(2, tokens.size());
        Assert.assertTrue(a.isCancelled());
        a.failed();
        Assert.assertEquals(TransferSession.STATE_CANCELLED, s.getState());
        Assert.assertFalse(incoming.hasActive());
        Assert.assertNull(incoming.begin("t2", "b"));

        TransferSession other = session("c");
        incoming.register("u", other);
        other.cancel();
        Assert.assertTrue(incoming.begin("u", "c").isCancelled());
    }

    @Test
    public void cancelAll() {
        TransferSession s = session("a");
        incoming.register("t", s);
        incoming.cancelAll();
        Assert.assertEquals(TransferSession.STATE_CANCELLED, s.getState());
        Assert.assertFalse(incoming.hasActive());
    }

    @Test
    public void quietSessionExpires() {
        TransferSession s = session("a", "b");
        incoming.register("t", s);
        IncomingTransfers.Receipt a = incoming.begin("t", "a");
        clock.now += 100000L;
        incoming.expireStalled(30000L);
        Assert.assertFalse(s.isFinished()); // a file is still coming in
        a.done(null);
        clock.now += 29999L;
        incoming.expireStalled(30000L);
        Assert.assertFalse(s.isFinished());
        clock.now += 1L;
        Assert.assertEquals(1, incoming.expireStalled(30000L).size()); // the token to revoke
        Assert.assertEquals(TransferSession.STATE_ERROR, s.getState());
        Assert.assertEquals(TransferSession.FAIL_PARTIAL, s.getFailure());
        Assert.assertEquals(TransferItem.STATUS_FAILED, s.getItems().get(1).getStatus());
    }

    @Test
    public void unknownToken() {
        Assert.assertNull(incoming.begin("nope", "a"));
    }
}
