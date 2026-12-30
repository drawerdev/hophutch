// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** Reports that data is still flowing to a browser, so that a long download does not count as idle. */
final class ActivityOutput extends FilterOutputStream {

    private final Runnable onWritten;

    ActivityOutput(OutputStream out, Runnable onWritten) {
        super(out);
        this.onWritten = onWritten;
    }

    @Override
    public void write(int b) throws IOException {
        out.write(b);
        onWritten.run();
    }

    // Reported after the write: a receiver that stopped reading blocks it and still counts as idle.
    @Override
    public void write(byte[] b, int off, int len) throws IOException {
        out.write(b, off, len);
        onWritten.run();
    }
}
