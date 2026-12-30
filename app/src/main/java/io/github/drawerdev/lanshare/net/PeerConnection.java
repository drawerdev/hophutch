// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import io.github.drawerdev.lanshare.core.ConsentQueue;
import io.github.drawerdev.lanshare.core.Utf8;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.Socket;

/**
 * Wraps one socket and tells whether the peer waiting for a response is still there.
 * Used by its handler thread only.
 */
final class PeerConnection implements ConsentQueue.PeerCheck {

    private static final int AHEAD_SIZE = 8192;
    private static final int PEEK_TIMEOUT_MS = 10;
    private static final long FIRST_PROBE_GAP_MS = 250L;
    private static final int CONFIRM_PROBES = 2;
    /** Every response starts with these bytes, so some can safely be sent early. */
    private static final byte[] RESPONSE_HEAD = Utf8.encode("HTTP/1.1 ");

    private final Socket socket;
    private final InputStream rawIn;
    private final OutputStream rawOut;
    private final InputStream in = new PeekedInput();
    private final OutputStream out = new ResponseOutput();

    private final byte[] ahead = new byte[AHEAD_SIZE];
    private int aheadStart;
    private int aheadEnd;
    private boolean eof;
    private boolean gone;
    private boolean responding;
    private int probed;
    private long nextProbeNanos;
    private long probeGapMs = FIRST_PROBE_GAP_MS;

    PeerConnection(Socket socket) throws IOException {
        this.socket = socket;
        this.rawIn = socket.getInputStream();
        this.rawOut = socket.getOutputStream();
    }

    InputStream getInputStream() {
        return in;
    }

    OutputStream getOutputStream() {
        return out;
    }

    @Override
    public boolean isGone() {
        if (gone || responding) {
            return gone;
        }
        if (!eof) {
            peek();
        }
        if (!gone && eof && (probed == 0 || System.nanoTime() - nextProbeNanos >= 0)) {
            probe();
        }
        return gone;
    }

    /** For use right after an approval: waits a little for a closed peer to show itself. */
    boolean confirmGone() {
        isGone();
        for (int i = 0; i < CONFIRM_PROBES && eof && !gone && !responding; i++) {
            try {
                Thread.sleep(FIRST_PROBE_GAP_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            probe();
        }
        return gone;
    }

    /** Reads what has arrived into the look-ahead buffer, to notice an end of stream or a reset. */
    private void peek() {
        if (aheadStart > 0) {
            System.arraycopy(ahead, aheadStart, ahead, 0, aheadEnd - aheadStart);
            aheadEnd -= aheadStart;
            aheadStart = 0;
        }
        if (aheadEnd == ahead.length) {
            return;
        }
        try {
            int timeout = socket.getSoTimeout();
            socket.setSoTimeout(PEEK_TIMEOUT_MS);
            try {
                int read = rawIn.read(ahead, aheadEnd, ahead.length - aheadEnd);
                if (read < 0) {
                    eof = true;
                } else {
                    aheadEnd += read;
                }
            } finally {
                socket.setSoTimeout(timeout);
            }
        } catch (InterruptedIOException nothingYet) {
            // Still there, just silent.
        } catch (IOException e) {
            gone = true;
        }
    }

    /**
     * An end of stream alone does not tell a closed peer from one that only stopped sending.
     * A closed one answers a byte with a reset, which fails a later write.
     */
    private void probe() {
        if (probed >= RESPONSE_HEAD.length) {
            return;
        }
        try {
            rawOut.write(RESPONSE_HEAD[probed]);
            rawOut.flush();
            probed++;
        } catch (IOException e) {
            gone = true;
        }
        nextProbeNanos = System.nanoTime() + probeGapMs * 1000000L;
        probeGapMs *= 2;
    }

    private final class PeekedInput extends InputStream {
        @Override
        public int read() throws IOException {
            if (aheadStart < aheadEnd) {
                return ahead[aheadStart++] & 0xff;
            }
            if (eof) {
                return -1;
            }
            int b = rawIn.read();
            eof = b < 0;
            return b;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (length == 0) {
                return 0;
            }
            if (aheadStart < aheadEnd) {
                int n = Math.min(length, aheadEnd - aheadStart);
                System.arraycopy(ahead, aheadStart, buffer, offset, n);
                aheadStart += n;
                return n;
            }
            if (eof) {
                return -1;
            }
            int n = rawIn.read(buffer, offset, length);
            eof = n < 0;
            return n;
        }

        @Override
        public int available() throws IOException {
            int buffered = aheadEnd - aheadStart;
            return eof ? buffered : buffered + rawIn.available();
        }

        @Override
        public void close() throws IOException {
            rawIn.close();
        }
    }

    /** Leaves out the bytes that were already sent as probes. */
    private final class ResponseOutput extends OutputStream {
        private int skipped;

        @Override
        public void write(int b) throws IOException {
            responding = true;
            if (skipped < probed) {
                skipped++;
                return;
            }
            rawOut.write(b);
        }

        @Override
        public void write(byte[] buffer, int offset, int length) throws IOException {
            responding = true;
            int skip = Math.min(probed - skipped, length);
            skipped += skip;
            if (length > skip) {
                rawOut.write(buffer, offset + skip, length - skip);
            }
        }

        @Override
        public void flush() throws IOException {
            rawOut.flush();
        }

        @Override
        public void close() throws IOException {
            rawOut.close();
        }
    }
}
