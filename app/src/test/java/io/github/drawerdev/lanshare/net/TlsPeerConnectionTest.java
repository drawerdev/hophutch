// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import io.github.drawerdev.lanshare.core.Fingerprint;
import io.github.drawerdev.lanshare.core.PinnedTrustManager;
import io.github.drawerdev.lanshare.core.SelfSignedCert;
import io.github.drawerdev.lanshare.core.TlsConfig;
import io.github.drawerdev.lanshare.core.Utf8;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

/** The waiting and leaving cases of {@link PeerConnectionTest}, over TLS. */
public class TlsPeerConnectionTest {

    private static final String RESPONSE = "HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\nhello";

    private Socket rawClient;
    private SSLSocket client;
    private SSLSocket server;
    private PeerConnection peer;

    @Before
    public void connect() throws Exception {
        SelfSignedCert identity = SelfSignedCert.create();
        TlsConfig serving = TlsConfig.server(identity);
        SSLServerSocket listening = (SSLServerSocket) serving.context.getServerSocketFactory()
                .createServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        try {
            serving.apply(listening);
            TlsConfig dialing = TlsConfig.client(
                    new PinnedTrustManager(Fingerprint.of(identity.certificate)));
            rawClient = new Socket("127.0.0.1", listening.getLocalPort());
            rawClient.setSoTimeout(10000);
            client = (SSLSocket) dialing.context.getSocketFactory()
                    .createSocket(rawClient, "127.0.0.1", listening.getLocalPort(), true);
            dialing.apply(client);
            server = (SSLSocket) listening.accept();
            server.setSoTimeout(12345);
            final Throwable[] failed = new Throwable[1];
            Thread handshake = new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        client.startHandshake();
                    } catch (Throwable t) {
                        failed[0] = t;
                    }
                }
            });
            handshake.start();
            server.startHandshake();
            handshake.join(10000);
            Assert.assertNull(failed[0]);
            peer = new PeerConnection(server);
        } finally {
            listening.close();
        }
    }

    @After
    public void close() {
        Utf8.closeQuietly(rawClient);
        Utf8.closeQuietly(server);
    }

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
    public void aWaitingPeerIsNotGoneAndGetsTheResponse() throws Exception {
        Assert.assertFalse(goneWithin(1000));
        Assert.assertEquals(12345, server.getSoTimeout());
        Assert.assertFalse(peer.confirmGone());
        OutputStream out = peer.getOutputStream();
        out.write(Utf8.encode(RESPONSE));
        out.flush();
        server.close();
        Assert.assertEquals(RESPONSE, readAll(client.getInputStream()));
    }

    @Test(timeout = 20000)
    public void aClosedPeerIsGone() throws Exception {
        client.close();
        Assert.assertTrue(goneWithin(8000));
    }

    @Test(timeout = 20000)
    public void aResetPeerIsGone() throws Exception {
        rawClient.setSoLinger(true, 0);
        rawClient.close();
        Assert.assertTrue(goneWithin(8000));
    }

    @Test(timeout = 20000)
    public void confirmGoneNoticesAClosedPeer() throws Exception {
        client.close();
        Assert.assertTrue(peer.confirmGone());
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
        InputStream in = peer.getInputStream();
        byte[] six = new byte[6];
        for (int done = 0; done < six.length;) {
            int n = in.read(six, done, six.length - done);
            Assert.assertTrue(n > 0);
            done += n;
        }
        Assert.assertEquals("abcdef", Utf8.decode(six));
    }
}
