// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import io.github.drawerdev.lanshare.core.Fingerprint;
import io.github.drawerdev.lanshare.core.HttpRequestParser;
import io.github.drawerdev.lanshare.core.LinkPolicy;
import io.github.drawerdev.lanshare.core.SelfSignedCert;
import io.github.drawerdev.lanshare.core.TlsConfig;
import io.github.drawerdev.lanshare.core.Utf8;
import io.github.drawerdev.lanshare.transfer.SendRoute;
import io.github.drawerdev.lanshare.transfer.TransferItem;
import io.github.drawerdev.lanshare.transfer.TransferSession;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

/** The client side against a scripted peer; HttpPortalServer itself needs a device. */
public class PeerLinkTest {

    /** Answer and keep the connection. */
    private static final int KEEP = 0;
    /** Answer "keep-alive" and close anyway, as an idle time-out does. */
    private static final int KEEP_THEN_CLOSE = 1;
    /** Read part of the body and close. */
    private static final int DROP_MID_BODY = 2;

    private static final class Peer implements Runnable {
        final ServerSocket listening;
        final boolean tls;
        String fingerprint;
        /** What to do with each request, then KEEP. */
        final List<Integer> script = new ArrayList<Integer>();
        /** Connections from this number on are closed before the handshake. */
        volatile int refuseFrom = Integer.MAX_VALUE;
        volatile int connections;
        /** Bytes of requests that reached the application. */
        volatile long received;
        final List<String> targets = new ArrayList<String>();
        final List<Long> bodies = new ArrayList<Long>();

        Peer(boolean tls) throws Exception {
            this.tls = tls;
            InetAddress local = InetAddress.getByName("127.0.0.1");
            if (tls) {
                SelfSignedCert identity = SelfSignedCert.create();
                TlsConfig config = TlsConfig.server(identity);
                SSLServerSocket socket = (SSLServerSocket) config.context.getServerSocketFactory()
                        .createServerSocket(0, 16, local);
                config.apply(socket);
                listening = socket;
                fingerprint = Fingerprint.of(identity.certificate);
            } else {
                listening = new ServerSocket(0, 16, local);
            }
            Thread thread = new Thread(this);
            thread.setDaemon(true);
            thread.start();
        }

        int port() {
            return listening.getLocalPort();
        }

        @Override
        public void run() {
            while (!listening.isClosed()) {
                Socket socket = null;
                try {
                    socket = listening.accept();
                    connections++;
                    if (connections >= refuseFrom) {
                        continue;
                    }
                    socket.setSoTimeout(5000);
                    if (tls) {
                        ((SSLSocket) socket).startHandshake();
                    }
                    serve(socket);
                } catch (Exception ignored) {
                    // The test looks at what arrived.
                } finally {
                    Utf8.closeQuietly(socket);
                }
            }
        }

        private void serve(Socket socket) throws IOException {
            InputStream in = socket.getInputStream();
            while (true) {
                HttpRequestParser.HttpRequest request = HttpRequestParser.parse(in);
                if (request == null) {
                    return;
                }
                int action = KEEP;
                synchronized (targets) {
                    targets.add(request.getMethod() + " " + request.getPath() + " "
                            + request.getHeader("connection"));
                    if (!script.isEmpty()) {
                        action = script.remove(0);
                    }
                }
                long length = request.getContentLength();
                long done = 0;
                byte[] buffer = new byte[4096];
                while (done < length) {
                    if (action == DROP_MID_BODY && done > 0) {
                        return;
                    }
                    int n = in.read(buffer, 0, (int) Math.min(buffer.length, length - done));
                    if (n < 0) {
                        return;
                    }
                    done += n;
                    received += n;
                }
                synchronized (targets) {
                    bodies.add(done);
                }
                boolean keep = "keep-alive".equals(request.getHeader("connection"));
                OutputStream out = socket.getOutputStream();
                out.write(Utf8.encode("HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: "
                        + (keep ? "keep-alive" : "close") + "\r\n\r\nok"));
                out.flush();
                if (!keep || action == KEEP_THEN_CLOSE) {
                    return;
                }
            }
        }

        int requests() {
            synchronized (targets) {
                return targets.size();
            }
        }

        void close() {
            Utf8.closeQuietly(listening);
        }
    }

    /** Counts what was taken out of the file. */
    private static final class CountingSource extends ByteArrayInputStream {
        CountingSource(int size) {
            super(new byte[size]);
        }

        synchronized int taken() {
            return pos;
        }
    }

    private final List<Peer> peers = new ArrayList<Peer>();

    private Peer peer(boolean tls) throws Exception {
        Peer peer = new Peer(tls);
        peers.add(peer);
        return peer;
    }

    @After
    public void close() {
        for (Peer peer : peers) {
            peer.close();
        }
    }

    /** The plain port is a live peer of its own, so that a fallback to it would be seen. */
    private static PeerLink link(Peer plain, Peer secure, String fingerprint) {
        return new PeerLink("127.0.0.1", plain.port(),
                fingerprint == null ? LinkPolicy.Mode.TLS_UNVERIFIED : LinkPolicy.Mode.TLS_PINNED,
                secure.port(), fingerprint);
    }

    private static int upload(PeerLink link, InputStream source, long length) throws IOException {
        return link.postStream("/api/upload-raw?name=a", source, length, null, null, 5000, null).statusCode;
    }

    private static String wrongFingerprint() throws Exception {
        return Fingerprint.of(SelfSignedCert.create().certificate);
    }

    @Test(timeout = 60000)
    public void rightFingerprintAndUnverifiedBothArrive() throws Exception {
        Peer plain = peer(false);
        Peer secure = peer(true);
        for (String fingerprint : new String[] {secure.fingerprint, null}) {
            PeerLink link = link(plain, secure, fingerprint);
            try {
                DirectHttpClient.HttpResponse response =
                        link.postJson("/api/p2p/prepare", "{}", null, 5000, null);
                Assert.assertEquals("ok", response.getBodyString());
                Assert.assertEquals(200, upload(link, new CountingSource(100000), 100000));
            } finally {
                link.close();
            }
        }
        Assert.assertEquals(4, secure.requests());
        Assert.assertEquals(0, plain.connections);
    }

    @Test(timeout = 60000)
    public void wrongFingerprintSendsNothing() throws Exception {
        Peer plain = peer(false);
        Peer secure = peer(true);
        PeerLink link = link(plain, secure, wrongFingerprint());
        try {
            link.postJson("/api/p2p/prepare", "{}", null, 5000, null);
            Assert.fail("sent");
        } catch (PeerLink.PeerMismatchException expected) {
            Assert.assertNotNull(expected.getCause());
        }
        CountingSource source = new CountingSource(10);
        try {
            upload(link, source, 10);
            Assert.fail("sent");
        } catch (PeerLink.PeerMismatchException expected) {
            Assert.assertEquals(0, source.taken());
        }
        link.close();
        Thread.sleep(200);
        Assert.assertEquals(0, secure.requests());
        Assert.assertEquals(0, secure.received);
        Assert.assertEquals(0, plain.connections);
    }

    @Test(timeout = 60000)
    public void aPeerThatOnlySpeaksPlainTextGetsNoRequest() throws Exception {
        Peer plain = peer(false);
        Peer notTls = peer(false);
        for (String fingerprint : new String[] {wrongFingerprint(), null}) {
            PeerLink link = link(plain, notTls, fingerprint);
            try {
                link.postJson("/api/p2p/prepare", "{}", null, 3000, null);
                Assert.fail("sent");
            } catch (PeerLink.SecureConnectException expected) {
                Assert.assertNotNull(expected.getCause());
            }
            try {
                upload(link, new CountingSource(10), 10);
                Assert.fail("sent");
            } catch (PeerLink.SecureConnectException expected) {
                // No fallback.
            }
        }
        for (String target : notTls.targets) {
            Assert.assertFalse(target, target.contains("/api/"));
        }
        Assert.assertEquals(0, plain.connections);
    }

    @Test(timeout = 60000, expected = DirectHttpClient.ConnectFailedException.class)
    public void nothingListeningIsAConnectFailure() throws Exception {
        Peer plain = peer(false);
        Peer secure = peer(true);
        secure.close();
        link(plain, secure, null).postJson("/api/p2p/prepare", "{}", null, 3000, null);
    }

    @Test(timeout = 60000)
    public void twentyUploadsShareOneConnection() throws Exception {
        Peer secure = peer(true);
        PeerLink link = link(peer(false), secure, secure.fingerprint);
        for (int i = 0; i < 20; i++) {
            int size = i == 5 ? 0 : 5000 + i;
            Assert.assertEquals(200, upload(link, new CountingSource(size), size));
        }
        link.close();
        Assert.assertEquals(20, secure.requests());
        Assert.assertEquals(1, secure.connections);
        Assert.assertEquals("POST /api/upload-raw keep-alive", secure.targets.get(19));
    }

    @Test(timeout = 60000)
    public void aKeptConnectionClosedMeanwhileIsReplaced() throws Exception {
        Peer secure = peer(true);
        secure.script.add(KEEP_THEN_CLOSE);
        PeerLink link = link(peer(false), secure, secure.fingerprint);
        Assert.assertEquals(200, upload(link, new CountingSource(100), 100));
        Thread.sleep(300);
        CountingSource second = new CountingSource(200);
        Assert.assertEquals(200, upload(link, second, 200));
        link.close();
        Assert.assertEquals(2, secure.connections);
        Assert.assertEquals(200L, secure.bodies.get(1).longValue());
    }

    @Test(timeout = 60000)
    public void theReconnectionIsTriedOnlyOnce() throws Exception {
        Peer secure = peer(true);
        secure.script.add(KEEP_THEN_CLOSE);
        secure.refuseFrom = 2;
        PeerLink link = link(peer(false), secure, secure.fingerprint);
        upload(link, new CountingSource(100), 100);
        Thread.sleep(300);
        CountingSource second = new CountingSource(200);
        try {
            upload(link, second, 200);
            Assert.fail("expected a failure");
        } catch (PeerLink.SecureConnectException expected) {
            Assert.assertEquals(0, second.taken());
        }
        Thread.sleep(200);
        Assert.assertEquals(2, secure.connections);
    }

    @Test(timeout = 60000)
    public void breakingDuringTheBodyIsNeitherRepeatedNorSuccess() throws Exception {
        Peer secure = peer(true);
        secure.script.add(KEEP);
        secure.script.add(DROP_MID_BODY);
        PeerLink link = link(peer(false), secure, secure.fingerprint);
        upload(link, new CountingSource(100), 100);
        CountingSource big = new CountingSource(32 * 1024 * 1024);
        try {
            upload(link, big, 32 * 1024 * 1024);
            Assert.fail("expected a failure");
        } catch (IOException expected) {
            Assert.assertTrue(big.taken() > 0);
        }
        Thread.sleep(200);
        Assert.assertEquals(1, secure.connections);
        Assert.assertEquals(2, secure.requests());
        Assert.assertEquals(1, secure.bodies.size());
    }

    @Test(timeout = 60000)
    public void aFileShorterThanAnnouncedFails() throws Exception {
        Peer secure = peer(true);
        PeerLink link = link(peer(false), secure, secure.fingerprint);
        try {
            upload(link, new CountingSource(100), 200);
            Assert.fail("expected a failure");
        } catch (IOException expected) {
            Assert.assertEquals("File ended early", expected.getMessage());
        }
        Thread.sleep(200);
        Assert.assertTrue(secure.bodies.isEmpty());
    }

    private static final class CancelAfter
            implements DirectHttpClient.StreamProgressListener, DirectHttpClient.CancelSignal {
        private volatile boolean cancelled;

        @Override
        public void onBytesSent(long bytesSent, long totalBytes) {
            cancelled = true;
        }

        @Override
        public boolean isCancelled() {
            return cancelled;
        }
    }

    @Test(timeout = 60000)
    public void cancellingAnUploadStopsIt() throws Exception {
        Peer secure = peer(true);
        PeerLink link = link(peer(false), secure, secure.fingerprint);
        try {
            link.postStream("/api/upload-raw?name=a", new CountingSource(1000000), 1000000, null, null,
                    5000, new CancelAfter());
            Assert.fail("expected a cancellation");
        } catch (InterruptedIOException e) {
            Assert.assertEquals("Cancelled", e.getMessage());
        }
        Thread.sleep(200);
        Assert.assertTrue(secure.bodies.isEmpty());
    }

    @Test(timeout = 60000)
    public void aPlainLinkSendsAsBefore() throws Exception {
        Peer plain = peer(false);
        PeerLink link = new PeerLink("127.0.0.1", plain.port(), LinkPolicy.Mode.PLAIN, 0, null);
        link.postJson("/api/p2p/prepare", "{}", null, 5000, null);
        upload(link, new CountingSource(10), 10);
        link.close();
        Assert.assertEquals("POST /api/upload-raw close", plain.targets.get(1));
        Assert.assertEquals(2, plain.connections);
    }

    @Test
    public void unusableArgumentsAreRefused() {
        LinkPolicy.Mode[] modes = {LinkPolicy.Mode.REFUSE, LinkPolicy.Mode.TLS_PINNED,
                LinkPolicy.Mode.TLS_UNVERIFIED, null};
        int[] tlsPorts = {40000, 40000, 0, 40000};
        for (int i = 0; i < modes.length; i++) {
            try {
                new PeerLink("127.0.0.1", 8080, modes[i], tlsPorts[i], null);
                Assert.fail("accepted " + modes[i]);
            } catch (IllegalArgumentException expected) {
                // Refused.
            }
        }
    }

    /** One plain connection answered with the given text. */
    private static int tlsPortFrom(final String reply) throws Exception {
        final ServerSocket listening = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                Socket socket = null;
                try {
                    socket = listening.accept();
                    HttpRequestParser.parse(socket.getInputStream());
                    socket.getOutputStream().write(Utf8.encode(reply));
                } catch (IOException ignored) {
                    // The client reports it.
                } finally {
                    Utf8.closeQuietly(socket);
                }
            }
        });
        thread.start();
        try {
            return DirectHttpClient.readTlsPort("127.0.0.1", listening.getLocalPort());
        } finally {
            thread.join(5000);
            Utf8.closeQuietly(listening);
        }
    }

    private static String ok(String body) {
        return "HTTP/1.1 200 OK\r\nContent-Length: " + body.length() + "\r\n\r\n" + body;
    }

    @Test(timeout = 30000)
    public void readsTheEncryptedPort() throws Exception {
        Assert.assertEquals(40123, tlsPortFrom(ok("{\"app\":\"PocketHop\",\"tlsPort\":40123}")));
        Assert.assertEquals(0, tlsPortFrom(ok("{\"app\":\"PocketHop\"}")));
    }

    @Test(timeout = 30000)
    public void anUnreadableInfoIsNotTakenForNone() throws Exception {
        String[] replies = {"", ok("{\"app\":\"Other\"}"), ok("{broken"),
                "HTTP/1.1 500 Error\r\nContent-Length: 0\r\n\r\n",
                "HTTP/1.1 200 OK\r\nContent-Length: 40\r\n\r\n{\"app\":\"PocketHop\""};
        for (String reply : replies) {
            try {
                int port = tlsPortFrom(reply);
                Assert.fail(reply + " gave " + port);
            } catch (IOException expected) {
                // As it should.
            }
        }
    }

    /** A TLS server that shows another certificate on each connection. */
    private static ServerSocket changingCertificates() throws Exception {
        final TlsConfig[] configs = {
                TlsConfig.server(SelfSignedCert.create()), TlsConfig.server(SelfSignedCert.create())};
        final ServerSocket listening = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; !listening.isClosed(); i++) {
                    Socket raw = null;
                    try {
                        raw = listening.accept();
                        raw.setSoTimeout(5000);
                        TlsConfig config = configs[i % 2];
                        SSLSocket socket = (SSLSocket) config.context.getSocketFactory()
                                .createSocket(raw, "127.0.0.1", listening.getLocalPort(), true);
                        socket.setUseClientMode(false);
                        config.apply(socket);
                        socket.startHandshake();
                        HttpRequestParser.parse(socket.getInputStream());
                        socket.getOutputStream().write(Utf8.encode(
                                "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nok"));
                        socket.getOutputStream().flush();
                        socket.close();
                    } catch (Exception ignored) {
                        // The test looks at what the client saw.
                    } finally {
                        Utf8.closeQuietly(raw);
                    }
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
        return listening;
    }

    @Test(timeout = 60000)
    public void withoutAFingerprintASecondCertificateIsRefused() throws Exception {
        ServerSocket server = changingCertificates();
        PeerLink link = new PeerLink("127.0.0.1", 1, LinkPolicy.Mode.TLS_UNVERIFIED, server.getLocalPort(), null);
        try {
            Assert.assertEquals("ok",
                    link.postJson("/api/p2p/prepare", "{}", null, 5000, null).getBodyString());
            try {
                upload(link, new CountingSource(10), 10);
                Assert.fail("The second certificate was accepted");
            } catch (PeerLink.PeerMismatchException expected) {
                // As wanted.
            }
        } finally {
            link.close();
            Utf8.closeQuietly(server);
        }
    }

    private static TransferSession outgoing() {
        return new TransferSession("127.0.0.1", "Peer", false, new ArrayList<TransferItem>());
    }

    private static SendRoute route(String fingerprint, final int tlsPort) throws IOException {
        return SendRoute.choose(true, fingerprint, false, new SendRoute.TlsPortQuery() {
            @Override
            public int read() {
                return tlsPort;
            }
        });
    }

    @Test(timeout = 60000)
    public void checkedIsSaidOnlyAfterTheHandshake() throws Exception {
        Peer plain = peer(false);
        final Peer secure = peer(true);
        final TransferSession session = outgoing();
        final List<Integer> seen = new ArrayList<Integer>();
        PeerLink link = route(secure.fingerprint, secure.port())
                .open("127.0.0.1", plain.port(), secure.fingerprint, session, new Runnable() {
                    @Override
                    public void run() {
                        // Nothing of the request has been written yet
                        seen.add(secure.requests());
                    }
                });
        try {
            Assert.assertEquals(TransferSession.LINK_UNKNOWN, session.getLink());
            link.postJson("/api/p2p/prepare", "{}", null, 5000, null);
            Assert.assertEquals(TransferSession.LINK_PINNED, session.getLink());
            Assert.assertEquals(Integer.valueOf(0), seen.get(0));
        } finally {
            link.close();
        }
    }

    @Test(timeout = 60000)
    public void aFailedCheckOrHandshakeSaysNothing() throws Exception {
        Peer plain = peer(false);
        Peer secure = peer(true);
        for (int port : new int[] {secure.port(), plain.port()}) {
            String wrong = wrongFingerprint();
            TransferSession session = outgoing();
            PeerLink link = route(wrong, port).open("127.0.0.1", plain.port(), wrong, session, new Runnable() {
                @Override
                public void run() {
                    Assert.fail("Told of a connection that was never made");
                }
            });
            try {
                link.postJson("/api/p2p/prepare", "{}", null, 5000, null);
                Assert.fail("Sent");
            } catch (IOException expected) {
                Assert.assertEquals(TransferSession.LINK_UNKNOWN, session.getLink());
            } finally {
                link.close();
            }
        }
        Assert.assertEquals(0, plain.requests());
        Assert.assertEquals(0, secure.requests());
    }

    @Test(timeout = 60000)
    public void plainIsSaidAtOnce() throws Exception {
        TransferSession session = outgoing();
        PeerLink link = route(null, 0).open("127.0.0.1", 1, null, session, new Runnable() {
            @Override
            public void run() {
            }
        });
        link.close();
        Assert.assertEquals(TransferSession.LINK_PLAIN, session.getLink());
    }

    @Test
    public void allowPlainAppliesToThatCallOnly() throws Exception {
        SendRoute.TlsPortQuery has = new SendRoute.TlsPortQuery() {
            @Override
            public int read() {
                return 40000;
            }
        };
        Assert.assertEquals(LinkPolicy.Mode.PLAIN, SendRoute.choose(true, null, true, has).mode);
        Assert.assertEquals(LinkPolicy.Mode.TLS_UNVERIFIED, SendRoute.choose(true, null, false, has).mode);
    }

    @Test
    public void aDeviceThatCannotEncryptDoesNotAsk() throws Exception {
        SendRoute route = SendRoute.choose(false, null, false, new SendRoute.TlsPortQuery() {
            @Override
            public int read() {
                throw new AssertionError("Asked");
            }
        });
        Assert.assertEquals(LinkPolicy.Mode.PLAIN, route.mode);
    }

    @Test(timeout = 60000)
    public void aFailedQuestionNeverGivesAPlainRoute() throws Exception {
        ServerSocket gone = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        final int port = gone.getLocalPort();
        gone.close();
        for (boolean allowPlain : new boolean[] {false, true}) {
            try {
                SendRoute.choose(true, null, allowPlain, new SendRoute.TlsPortQuery() {
                    @Override
                    public int read() throws IOException {
                        return DirectHttpClient.readTlsPort("127.0.0.1", port);
                    }
                });
                Assert.fail("A route without an answer");
            } catch (IOException expected) {
                // The caller ends the send as unreachable.
            }
        }
    }
}

