// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import io.github.drawerdev.lanshare.core.Utf8;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class DirectHttpClientTest {

    private ServerSocket listening;
    private final CountDownLatch received = new CountDownLatch(1);
    private final CountDownLatch sawEof = new CountDownLatch(1);

    @Before
    public void listen() throws IOException {
        listening = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
    }

    @After
    public void close() {
        Utf8.closeQuietly(listening);
    }

    /** Reads until the client closes, answering with the reply (if any) after the delay. */
    private void serve(final long delayMs, final String reply) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                Socket socket = null;
                try {
                    socket = listening.accept();
                    InputStream in = socket.getInputStream();
                    byte[] buffer = new byte[1024];
                    Assert.assertTrue(in.read(buffer) > 0);
                    received.countDown();
                    if (reply != null) {
                        Thread.sleep(delayMs);
                        socket.getOutputStream().write(Utf8.encode(reply));
                        socket.shutdownOutput();
                    }
                    while (in.read(buffer) >= 0) {
                        // Drain the rest of the request.
                    }
                    sawEof.countDown();
                } catch (Exception ignored) {
                } finally {
                    Utf8.closeQuietly(socket);
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private DirectHttpClient.HttpResponse post(int timeoutMs, DirectHttpClient.CancelSignal cancel)
            throws IOException {
        return DirectHttpClient.sendPostJson("127.0.0.1", listening.getLocalPort(), "/x", "{}", null,
                timeoutMs, cancel);
    }

    private static final DirectHttpClient.CancelSignal NEVER = new DirectHttpClient.CancelSignal() {
        @Override
        public boolean isCancelled() {
            return false;
        }
    };

    @Test(timeout = 30000)
    public void cancellingEndsTheWaitAndClosesTheConnection() throws Exception {
        serve(0, null);
        try {
            post(60000, new DirectHttpClient.CancelSignal() {
                @Override
                public boolean isCancelled() {
                    return received.getCount() == 0;
                }
            });
            Assert.fail("expected a cancellation");
        } catch (InterruptedIOException e) {
            Assert.assertEquals("Cancelled", e.getMessage());
        }
        Assert.assertTrue(sawEof.await(10, TimeUnit.SECONDS));
    }

    @Test(timeout = 30000)
    public void aLateResponseIsReadWhole() throws Exception {
        serve(1300, "HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\nhello");
        DirectHttpClient.HttpResponse response = post(20000, NEVER);
        Assert.assertEquals(200, response.statusCode);
        Assert.assertEquals("hello", response.getBodyString());
    }

    @Test(timeout = 30000, expected = SocketTimeoutException.class)
    public void theOverallTimeoutStillApplies() throws Exception {
        serve(0, null);
        post(1200, NEVER);
    }

    @Test(timeout = 30000)
    public void anImmediateEofFailsAsBefore() throws Exception {
        serve(0, "");
        try {
            post(20000, NEVER);
            Assert.fail("expected an error");
        } catch (IOException e) {
            Assert.assertEquals("Premature EOF reading HTTP response line", e.getMessage());
        }
    }
}
