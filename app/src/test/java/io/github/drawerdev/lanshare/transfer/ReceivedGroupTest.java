// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import org.junit.Assert;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ReceivedGroupTest {

    /** A transfer of {@code total} files of which the first {@code done} arrived, left in {@code state}. */
    private static TransferSession session(boolean incoming, int total, int done, int state) {
        List<TransferItem> items = new ArrayList<TransferItem>();
        for (int i = 0; i < total; i++) {
            TransferItem item = new TransferItem("f" + i, 10L, "application/octet-stream", null);
            if (i < done) {
                item.setStatus(TransferItem.STATUS_COMPLETED);
            }
            items.add(item);
        }
        TransferSession s = new TransferSession("192.168.1.10", "Phone", incoming, items);
        s.setState(state);
        return s;
    }

    private static TransferSession received(int total, int done, int state) {
        return session(true, total, done, state);
    }

    @Test
    public void sendsAreLeftOut() {
        TransferSession in = received(1, 1, TransferSession.STATE_COMPLETED);
        TransferSession out = session(false, 1, 1, TransferSession.STATE_COMPLETED);
        Assert.assertEquals(Arrays.asList(in), ReceivedGroup.of(Arrays.asList(out, in)).getSessions());
    }

    @Test
    public void cancelledIsKeptOnlyWhenSomethingArrived() {
        TransferSession none = received(2, 0, TransferSession.STATE_CANCELLED);
        TransferSession some = received(2, 1, TransferSession.STATE_CANCELLED);
        Assert.assertEquals(Arrays.asList(some), ReceivedGroup.of(Arrays.asList(none, some)).getSessions());
    }

    @Test
    public void oldestComesFirst() {
        TransferSession older = received(1, 1, TransferSession.STATE_COMPLETED);
        TransferSession newer = received(1, 1, TransferSession.STATE_COMPLETED);
        ReceivedGroup group = ReceivedGroup.of(Arrays.asList(newer, older));
        Assert.assertEquals(Arrays.asList(older, newer), group.getSessions());
        Assert.assertEquals(Arrays.asList(older), group.without(newer));
        Assert.assertEquals(2, group.size());
    }

    @Test
    public void totalsCountFinishedTransfersOnly() {
        ReceivedGroup group = ReceivedGroup.of(Arrays.asList(
                received(5, 2, TransferSession.STATE_TRANSFERRING),
                received(3, 1, TransferSession.STATE_ERROR),
                received(2, 2, TransferSession.STATE_COMPLETED)));
        Assert.assertEquals(5, group.getItemCount());
        Assert.assertEquals(3, group.getCompletedCount());
    }

    @Test
    public void newestFinishedSkipsRunningOnes() {
        TransferSession older = received(1, 1, TransferSession.STATE_COMPLETED);
        TransferSession newer = received(1, 1, TransferSession.STATE_COMPLETED);
        TransferSession running = received(1, 0, TransferSession.STATE_TRANSFERRING);
        Assert.assertSame(newer, ReceivedGroup.of(Arrays.asList(running, newer, older)).newestFinished());
    }

    @Test
    public void newestFinishedIsNullWhenNoneHasFinished() {
        ReceivedGroup group = ReceivedGroup.of(Arrays.asList(
                received(1, 0, TransferSession.STATE_TRANSFERRING),
                received(1, 0, TransferSession.STATE_CANCELLED)));
        Assert.assertNull(group.newestFinished());
    }
}
