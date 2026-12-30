// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Manages state, approval gate, progress, and cancellation for an incoming or outgoing transfer session.
 */
public class TransferSession {

    public static final int STATE_WAITING_APPROVAL = 0;
    public static final int STATE_APPROVED = 1;
    public static final int STATE_REJECTED = 2;
    public static final int STATE_TRANSFERRING = 3;
    public static final int STATE_COMPLETED = 4;
    public static final int STATE_CANCELLED = 5;
    public static final int STATE_ERROR = 6;

    public static final int FAIL_NONE = 0;
    public static final int FAIL_DECLINED = 1;
    public static final int FAIL_NO_ANSWER = 2;
    public static final int FAIL_BUSY = 3;
    public static final int FAIL_NO_SPACE = 4;
    public static final int FAIL_UNREACHABLE = 5;
    public static final int FAIL_LOST = 6;
    public static final int FAIL_PARTIAL = 7;
    public static final int FAIL_OTHER = 8;
    /** The QR code promised this peer's certificate, and it could not be checked. */
    public static final int FAIL_PEER_UNVERIFIED = 9;
    /** The peer offers encryption, but no encrypted connection could be made. */
    public static final int FAIL_NO_ENCRYPTION = 10;

    /** How the transfer is connected. */
    public static final int LINK_UNKNOWN = 0;
    public static final int LINK_PINNED = 1;
    public static final int LINK_ENCRYPTED = 2;
    public static final int LINK_PLAIN = 3;

    private final String sessionId;
    private final String remoteAddress;
    private final String remoteAlias;
    private final boolean isIncoming;
    private final List<TransferItem> items;
    private final long totalBytes;

    private volatile int state = STATE_WAITING_APPROVAL;
    private volatile long bytesTransferred = 0;
    private volatile double currentSpeedBps = 0.0;
    private volatile int currentItemIndex = 0;
    private volatile String errorMessage = null;
    private volatile int failure = FAIL_NONE;
    private volatile int link;
    private long waitStartNanos = 0;
    private long waitTotalMs = -1;

    private long startTimeMs = 0;
    private long endTimeMs = 0;
    private long lastSpeedSampleTimeMs = 0;
    private long lastSpeedSampleBytes = 0;

    public TransferSession(String remoteAddress, String remoteAlias, boolean isIncoming, List<TransferItem> items) {
        this(UUID.randomUUID().toString(), remoteAddress, remoteAlias, isIncoming, items);
    }

    public TransferSession(String sessionId, String remoteAddress, String remoteAlias, boolean isIncoming, List<TransferItem> items) {
        this.sessionId = sessionId != null ? sessionId : UUID.randomUUID().toString();
        this.remoteAddress = remoteAddress != null ? remoteAddress : "unknown";
        this.remoteAlias = remoteAlias != null && remoteAlias.length() > 0 ? remoteAlias : "Unknown Device";
        this.isIncoming = isIncoming;
        // What arrives is plain unless the encrypted port says otherwise
        this.link = isIncoming ? LINK_PLAIN : LINK_UNKNOWN;
        this.items = items != null ? new ArrayList<TransferItem>(items) : new ArrayList<TransferItem>();

        long sum = 0;
        for (int i = 0; i < this.items.size(); i++) {
            sum += this.items.get(i).getSize();
        }
        this.totalBytes = sum;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getRemoteAddress() {
        return remoteAddress;
    }

    public String getRemoteAlias() {
        return remoteAlias;
    }

    public boolean isIncoming() {
        return isIncoming;
    }

    /** One of the LINK_ values. */
    public int getLink() {
        return link;
    }

    public void setLink(int link) {
        this.link = link;
    }

    /** Whether the transfer goes over an encrypted connection. */
    public boolean isEncrypted() {
        return link == LINK_ENCRYPTED || link == LINK_PINNED;
    }

    public void setEncrypted(boolean encrypted) {
        this.link = encrypted ? LINK_ENCRYPTED : LINK_PLAIN;
    }

    public List<TransferItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public int getItemCount() {
        return items.size();
    }

    public long getTotalBytes() {
        return totalBytes;
    }

    public int getState() {
        return state;
    }

    /** A finished session never changes state again. Returns true if the state changed. */
    public synchronized boolean setState(int state) {
        if (isFinished() || this.state == state) {
            return false;
        }
        this.state = state;
        if (state == STATE_TRANSFERRING && startTimeMs == 0) {
            startTimeMs = System.currentTimeMillis();
            lastSpeedSampleTimeMs = startTimeMs;
            lastSpeedSampleBytes = bytesTransferred;
        } else if (state == STATE_COMPLETED || state == STATE_CANCELLED || state == STATE_ERROR) {
            endTimeMs = System.currentTimeMillis();
            currentSpeedBps = 0.0;
        } else if (state == STATE_REJECTED) {
            endTimeMs = System.currentTimeMillis();
        }
        return true;
    }

    /** Sets the state, the reason and the message at once; ignored when already finished. */
    public synchronized boolean fail(int state, int failure, String message) {
        if (isFinished()) {
            return false;
        }
        this.failure = failure;
        this.errorMessage = message;
        return setState(state);
    }

    public int getFailure() {
        return failure;
    }

    public synchronized int getCompletedCount() {
        int n = 0;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getStatus() == TransferItem.STATUS_COMPLETED) {
                n++;
            }
        }
        return n;
    }

    /** Seconds left at the current speed, rounded up; -1 when unknown. */
    public long getSecondsLeft() {
        double speed = currentSpeedBps;
        if (speed <= 0 || totalBytes <= 0) {
            return -1;
        }
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getSize() < 0) {
                return -1;
            }
        }
        long remaining = Math.max(0L, totalBytes - bytesTransferred);
        return (long) Math.ceil(remaining / speed);
    }

    /** Remembers when the wait for the receiver's answer started. */
    public synchronized void startWaiting(long totalMs) {
        waitStartNanos = System.nanoTime();
        waitTotalMs = totalMs;
    }

    /** Length of the whole wait in seconds, -1 before it started. */
    public synchronized int getWaitTotalSeconds() {
        return waitTotalMs < 0 ? -1 : (int) (waitTotalMs / 1000L);
    }

    public synchronized int getWaitSecondsLeft() {
        if (waitTotalMs < 0) {
            return -1;
        }
        long left = waitTotalMs * 1000000L - (System.nanoTime() - waitStartNanos);
        return left <= 0 ? 0 : (int) ((left + 999999999L) / 1000000000L);
    }

    public long getBytesTransferred() {
        return bytesTransferred;
    }

    public void updateProgress(long currentItemBytes) {
        setItemProgress(currentItemIndex, currentItemBytes);
    }

    public synchronized void setItemProgress(int index, long bytes) {
        if (index >= 0 && index < items.size()) {
            items.get(index).setBytesTransferred(bytes);
        }

        long sum = 0;
        for (int i = 0; i < items.size(); i++) {
            sum += items.get(i).getBytesTransferred();
        }
        this.bytesTransferred = sum;

        long now = System.currentTimeMillis();
        long timeDelta = now - lastSpeedSampleTimeMs;
        if (timeDelta >= 500) {
            long bytesDelta = this.bytesTransferred - lastSpeedSampleBytes;
            double instantSpeed = (bytesDelta * 1000.0) / timeDelta;
            // Exponential moving average (0.7 current + 0.3 new)
            if (currentSpeedBps > 0) {
                currentSpeedBps = (currentSpeedBps * 0.7) + (instantSpeed * 0.3);
            } else {
                currentSpeedBps = instantSpeed;
            }
            lastSpeedSampleTimeMs = now;
            lastSpeedSampleBytes = this.bytesTransferred;
        }
    }

    public double getCurrentSpeedBps() {
        return currentSpeedBps;
    }

    public int getCurrentItemIndex() {
        return currentItemIndex;
    }

    public void setCurrentItemIndex(int currentItemIndex) {
        this.currentItemIndex = currentItemIndex;
    }

    public TransferItem getCurrentItem() {
        if (currentItemIndex >= 0 && currentItemIndex < items.size()) {
            return items.get(currentItemIndex);
        }
        return null;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public int getOverallProgressPercent() {
        if (totalBytes <= 0) {
            return state == STATE_COMPLETED ? 100 : 0;
        }
        long p = (bytesTransferred * 100L) / totalBytes;
        return (int) Math.min(100L, Math.max(0L, p));
    }

    public synchronized void cancel() {
        if (!setState(STATE_CANCELLED)) {
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            TransferItem item = items.get(i);
            if (!item.isFinished()
                    && (i == currentItemIndex || item.getStatus() == TransferItem.STATUS_TRANSFERRING)) {
                item.setStatus(TransferItem.STATUS_CANCELLED);
            }
        }
    }

    public boolean isFinished() {
        return state == STATE_COMPLETED || state == STATE_REJECTED || state == STATE_CANCELLED || state == STATE_ERROR;
    }
}
