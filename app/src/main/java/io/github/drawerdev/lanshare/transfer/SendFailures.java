// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import io.github.drawerdev.lanshare.core.LinkPolicy;
import io.github.drawerdev.lanshare.net.DirectHttpClient;
import io.github.drawerdev.lanshare.net.PeerLink;
import java.io.IOException;
import java.net.SocketTimeoutException;

/** Maps what went wrong while sending to a TransferSession.FAIL_ value. */
public final class SendFailures {

    private SendFailures() {
    }

    /** PocketHop prepare reply that did not accept the transfer. */
    public static int failureForPrepare(int statusCode, String result) {
        if (statusCode == 507) {
            return TransferSession.FAIL_NO_SPACE;
        }
        if (statusCode == 200) {
            if ("declined".equals(result)) {
                return TransferSession.FAIL_DECLINED;
            }
            if ("timeout".equals(result)) {
                return TransferSession.FAIL_NO_ANSWER;
            }
            if ("busy".equals(result)) {
                return TransferSession.FAIL_BUSY;
            }
        }
        return TransferSession.FAIL_OTHER;
    }

    public static int failureForLocalSendPrepare(int statusCode) {
        if (statusCode == 403) {
            return TransferSession.FAIL_DECLINED;
        }
        if (statusCode == 409) {
            return TransferSession.FAIL_BUSY;
        }
        return statusCode == 507 ? TransferSession.FAIL_NO_SPACE : TransferSession.FAIL_OTHER;
    }

    /** Uploads finished but not every file was accepted. */
    public static int failureForUpload(int completed, int lastStatusCode) {
        if (completed > 0) {
            return TransferSession.FAIL_PARTIAL;
        }
        return lastStatusCode == 507 ? TransferSession.FAIL_NO_SPACE : TransferSession.FAIL_OTHER;
    }

    public static int failureForException(Throwable t, boolean uploading, int completed) {
        if (uploading && completed > 0) {
            return TransferSession.FAIL_PARTIAL;
        }
        if (t instanceof DirectHttpClient.ConnectFailedException) {
            return TransferSession.FAIL_UNREACHABLE;
        }
        if (uploading) {
            return TransferSession.FAIL_LOST;
        }
        if (t instanceof SocketTimeoutException) {
            return TransferSession.FAIL_NO_ANSWER;
        }
        return TransferSession.FAIL_OTHER;
    }

    /**
     * Like {@link #failureForException(Throwable, boolean, int)}, knowing how the peer was to be
     * connected. A wrong certificate counts at any time; a connection or handshake that fails
     * counts only before the transfer was accepted, later it is an ordinary loss.
     */
    public static int failureForException(Throwable t, boolean uploading, int completed, LinkPolicy.Mode mode) {
        if (mode == LinkPolicy.Mode.TLS_PINNED || mode == LinkPolicy.Mode.TLS_UNVERIFIED) {
            boolean mismatch = t instanceof PeerLink.PeerMismatchException;
            boolean noLink = !uploading && (t instanceof PeerLink.SecureConnectException
                    || t instanceof DirectHttpClient.ConnectFailedException);
            if (mismatch || noLink) {
                return mode == LinkPolicy.Mode.TLS_PINNED
                        ? TransferSession.FAIL_PEER_UNVERIFIED : TransferSession.FAIL_NO_ENCRYPTION;
            }
        }
        return failureForException(t, uploading, completed);
    }

    /** REJECTED when the other side (or its silence) refused, ERROR otherwise. */
    public static int stateFor(int failure) {
        return failure == TransferSession.FAIL_DECLINED || failure == TransferSession.FAIL_NO_ANSWER
                || failure == TransferSession.FAIL_BUSY
                ? TransferSession.STATE_REJECTED : TransferSession.STATE_ERROR;
    }
}
