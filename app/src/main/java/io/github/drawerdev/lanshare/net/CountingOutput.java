// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import io.github.drawerdev.lanshare.compat.DiscardableOutput;
import io.github.drawerdev.lanshare.transfer.IncomingTransfers;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;

/** Counts the bytes of a received file and stops the write once the transfer is cancelled. */
final class CountingOutput extends FilterOutputStream implements DiscardableOutput {

    private final IncomingTransfers.Receipt receipt;
    private long count = 0;

    CountingOutput(OutputStream out, IncomingTransfers.Receipt receipt) {
        super(out);
        this.receipt = receipt;
    }

    @Override
    public void write(int b) throws IOException {
        write(new byte[]{(byte) b}, 0, 1);
    }

    @Override
    public void write(byte[] b, int off, int len) throws IOException {
        if (receipt.isCancelled()) {
            throw new InterruptedIOException("Cancelled");
        }
        out.write(b, off, len);
        count += len;
        receipt.progress(count);
    }

    /**
     * Closes the file, which makes it visible to the user, unless the transfer was cancelled after the last
     * write (or without any write): then the file is discarded and the result is false.
     */
    boolean publish() throws IOException {
        if (receipt.isCancelled()) {
            discard();
            return false;
        }
        close();
        return true;
    }

    @Override
    public void close() throws IOException {
        out.close();
    }

    @Override
    public void discard() {
        DiscardableOutput.Util.discardQuietly(out);
    }
}
