// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import io.github.drawerdev.lanshare.core.Utf8;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class PeerConnectionTest {

    private static final String RESPONSE = "HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\nhello";

    private Socket client;
    private Socket server;
    private PeerConnection peer;

    @Before
    public void connect() throws IOException {
        ServerSocket listening = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        try {
            client = new Socket("127.0.0.1", listening.getLocalPort());
            client.setSoTimeout(10000);
            server = listening.accept();
            server.setSoTimeout(12345);
            peer = new PeerConnection(server);
        } finally {
            listening.close();
        }
    }

    @After
    public void close() {
        Utf8.closeQuietly(client);
        Utf8.closeQuietly(server);
    }

    /** Asks repeatedly for the given time; true as soon as the peer is reported gone. */
    private boolean goneWithin(long ms) throws InterruptedException {
        long end = System.nanoTime() + ms * 1000000L;
        do {
            if (peer.isGone()) {
                return true;
            }
            Thread.sleep(50);
        } while (System.nanoTime() < end);
        return false;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] buffer = new byte[64];
        int n;
        while ((n = in.read(buffer)) >= 0) {
            all.write(buffer, 0, n);
        }
        return Utf8.decode(all.toByteArray());
    }

    @Test(timeout = 20000)
    public void aWaitingPeerIsNotGoneAndTheTimeoutIsRestored() throws Exception {
        Assert.assertFalse(goneWithin(1000));
        Assert.assertEquals(12345, server.getSoTimeout());
        Assert.assertFalse(peer.confirmGone());
    }

    @Test(timeout = 20000)
    public void aClosedPeerIsGone() throws Exception {
        client.close();
        Assert.assertTrue(goneWithin(8000));
    }

    @Test(timeout = 20000)
    public void aResetPeerIsGone() throws Exception {
        client.setSoLinger(true, 0);
        client.close();
        Assert.assertTrue(goneWithin(8000));
    }

    @Test(timeout = 20000)
    public void confirmGoneNoticesAClosedPeer() throws Exception {
        client.close();
        Assert.assertTrue(peer.confirmGone());
    }

    @Test(timeout = 20000)
    public void aHalfClosedPeerStaysAndGetsTheResponseUnchanged() throws Exception {
        client.shutdownOutput();
        Assert.assertFalse(goneWithin(2500));
        Assert.assertFalse(peer.confirmGone());
        OutputStream out = peer.getOutputStream();
        byte[] response = Utf8.encode(RESPONSE);
        // Split so that the skipped head crosses single-byte and array writes.
        out.write(response[0]);
        out.write(response, 1, 2);
        out.write(response, 3, response.length - 3);
        out.flush();
        Assert.assertFalse(peer.isGone());
        server.close();
        Assert.assertEquals(RESPONSE, readAll(client.getInputStream()));
    }

    @Test(timeout = 20000)
    public void dataArrivingWhileWaitingIsReadLaterInOrder() throws Exception {
        OutputStream send = client.getOutputStream();
        send.write(Utf8.encode("abc"));
        send.flush();
        Assert.assertFalse(goneWithin(300));
        send.write(Utf8.encode("def"));
        send.flush();
        Assert.assertFalse(goneWithin(300));
        send.write(Utf8.encode("ghi"));
        client.shutdownOutput();
        InputStream in = peer.getInputStream();
        Assert.assertEquals('a', in.read());
        Assert.assertTrue(in.available() > 0);
        Assert.assertEquals("bcdefghi", readAll(in));
        Assert.assertEquals(-1, in.read());
    }
}
