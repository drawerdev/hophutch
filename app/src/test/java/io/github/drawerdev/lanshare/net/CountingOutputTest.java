// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.github.drawerdev.lanshare.compat.DiscardableOutput;
import io.github.drawerdev.lanshare.transfer.IncomingTransfers;
import io.github.drawerdev.lanshare.transfer.TransferItem;
import io.github.drawerdev.lanshare.transfer.TransferSession;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Collections;
import org.junit.Test;

public class CountingOutputTest {

    /** Stands in for a storage stream: close() publishes the file, discard() deletes it. */
    private static final class FakeFile extends ByteArrayOutputStream implements DiscardableOutput {
        private int published;
        private int discarded;

        @Override
        public void close() {
            published++;
        }

        @Override
        public void discard() {
            discarded++;
        }
    }

    private final IncomingTransfers incoming = new IncomingTransfers(null);
    private final TransferSession session = new TransferSession("192.168.0.2", "Peer", true,
            Collections.singletonList(new TransferItem("a.txt", 4L, "text/plain", null)));
    private final FakeFile file = new FakeFile();

    private CountingOutput open() {
        incoming.register("t", session);
        return new CountingOutput(file, incoming.begin("t", "a.txt"));
    }

    @Test
    public void completeFileIsPublished() throws IOException {
        CountingOutput out = open();
        out.write(new byte[4], 0, 4);
        assertTrue(out.publish());
        assertEquals(1, file.published);
        assertEquals(0, file.discarded);
    }

    @Test
    public void cancelAfterTheLastWriteDiscardsTheFile() throws IOException {
        CountingOutput out = open();
        out.write(new byte[4], 0, 4);
        incoming.cancel(session);
        assertFalse(out.publish());
        assertEquals(0, file.published);
        assertEquals(1, file.discarded);
    }

    @Test
    public void cancelledEmptyFileIsDiscarded() throws IOException {
        CountingOutput out = open();
        incoming.cancel(session);
        assertFalse(out.publish());
        assertEquals(0, file.published);
        assertEquals(1, file.discarded);
    }
}
