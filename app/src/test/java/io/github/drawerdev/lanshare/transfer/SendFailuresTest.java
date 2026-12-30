// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import io.github.drawerdev.lanshare.core.LinkPolicy;
import io.github.drawerdev.lanshare.net.DirectHttpClient;
import io.github.drawerdev.lanshare.net.PeerLink;
import java.io.IOException;
import java.net.SocketTimeoutException;
import org.junit.Assert;
import org.junit.Test;

public class SendFailuresTest {

    @Test
    public void prepareReplies() {
        Assert.assertEquals(TransferSession.FAIL_DECLINED, SendFailures.failureForPrepare(200, "declined"));
        Assert.assertEquals(TransferSession.FAIL_NO_ANSWER, SendFailures.failureForPrepare(200, "timeout"));
        Assert.assertEquals(TransferSession.FAIL_BUSY, SendFailures.failureForPrepare(200, "busy"));
        Assert.assertEquals(TransferSession.FAIL_NO_SPACE, SendFailures.failureForPrepare(507, ""));
        Assert.assertEquals(TransferSession.FAIL_OTHER, SendFailures.failureForPrepare(500, ""));
        Assert.assertEquals(TransferSession.FAIL_DECLINED, SendFailures.failureForLocalSendPrepare(403));
        Assert.assertEquals(TransferSession.FAIL_BUSY, SendFailures.failureForLocalSendPrepare(409));
    }

    @Test
    public void encryptedFailures() {
        Throwable mismatch = new PeerLink.PeerMismatchException(null);
        Throwable noHandshake = new PeerLink.SecureConnectException(new IOException("h"));
        Throwable noConnection = new DirectHttpClient.ConnectFailedException(new IOException("c"));
        for (Throwable t : new Throwable[] {mismatch, noHandshake, noConnection}) {
            Assert.assertEquals(TransferSession.FAIL_PEER_UNVERIFIED,
                    SendFailures.failureForException(t, false, 0, LinkPolicy.Mode.TLS_PINNED));
            Assert.assertEquals(TransferSession.FAIL_NO_ENCRYPTION,
                    SendFailures.failureForException(t, false, 0, LinkPolicy.Mode.TLS_UNVERIFIED));
        }
        // A wrong certificate counts even after some files arrived
        Assert.assertEquals(TransferSession.FAIL_PEER_UNVERIFIED,
                SendFailures.failureForException(mismatch, true, 1, LinkPolicy.Mode.TLS_PINNED));
        Assert.assertEquals(TransferSession.FAIL_NO_ENCRYPTION,
                SendFailures.failureForException(mismatch, true, 0, LinkPolicy.Mode.TLS_UNVERIFIED));
        // After the transfer was accepted, losing the connection is an ordinary loss
        Assert.assertEquals(TransferSession.FAIL_LOST,
                SendFailures.failureForException(noHandshake, true, 0, LinkPolicy.Mode.TLS_PINNED));
        Assert.assertEquals(TransferSession.FAIL_PARTIAL,
                SendFailures.failureForException(noConnection, true, 1, LinkPolicy.Mode.TLS_UNVERIFIED));
        Assert.assertEquals(TransferSession.FAIL_UNREACHABLE,
                SendFailures.failureForException(noConnection, false, 0, LinkPolicy.Mode.PLAIN));
        Assert.assertEquals(TransferSession.STATE_ERROR,
                SendFailures.stateFor(TransferSession.FAIL_PEER_UNVERIFIED));
        Assert.assertEquals(TransferSession.STATE_ERROR,
                SendFailures.stateFor(TransferSession.FAIL_NO_ENCRYPTION));
    }

    @Test
    public void exceptionsAndUploads() {
        IOException connect = new DirectHttpClient.ConnectFailedException(new SocketTimeoutException("c"));
        Assert.assertEquals(TransferSession.FAIL_UNREACHABLE,
                SendFailures.failureForException(connect, false, 0));
        Assert.assertEquals(TransferSession.FAIL_NO_ANSWER,
                SendFailures.failureForException(new SocketTimeoutException(), false, 0));
        Assert.assertEquals(TransferSession.FAIL_LOST,
                SendFailures.failureForException(new IOException(), true, 0));
        Assert.assertEquals(TransferSession.FAIL_PARTIAL,
                SendFailures.failureForException(new IOException(), true, 1));
        Assert.assertEquals(TransferSession.FAIL_PARTIAL, SendFailures.failureForUpload(1, 500));
        Assert.assertEquals(TransferSession.FAIL_NO_SPACE, SendFailures.failureForUpload(0, 507));
        Assert.assertEquals(TransferSession.STATE_REJECTED, SendFailures.stateFor(TransferSession.FAIL_BUSY));
        Assert.assertEquals(TransferSession.STATE_ERROR, SendFailures.stateFor(TransferSession.FAIL_LOST));
    }
}
