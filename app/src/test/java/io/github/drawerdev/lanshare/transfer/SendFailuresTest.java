// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import io.github.drawerdev.lanshare.net.DirectHttpClient;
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
