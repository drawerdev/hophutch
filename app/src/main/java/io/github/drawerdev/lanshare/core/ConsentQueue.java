// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.ArrayList;
import java.util.List;

/**
 * First-come queue of approval questions, shown to the user one at a time.
 * Pure Java, no Android dependency.
 */
public final class ConsentQueue<T> {

    /**
     * Total wait counted from arrival, queueing time included. It is shorter than the 60 s
     * read timeout of the sending side, so the sender gets our answer instead of timing out.
     */
    public static final long TOTAL_WAIT_MS = 50 * 1000L;
    public static final int MAX_PER_CLIENT = 2;
    /** Counts the question on screen as well. */
    public static final int MAX_TOTAL = 5;

    public enum Result {
        APPROVED("approved"),
        DECLINED("declined"),
        TIMED_OUT("timeout"),
        BUSY("busy"),
        /** The asking peer went away, or sent the same request again. */
        WITHDRAWN("busy");

        private final String code;

        Result(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }
    }

    /** Called (outside the lock) whenever the head or the count changes. */
    public interface Listener {
        void onConsentChanged();
    }

    /** Tells whether the peer waiting for the answer has gone. Called outside the lock. */
    public interface PeerCheck {
        boolean isGone();
    }

    static final long CHECK_INTERVAL_MS = 250L;

    public static final class Entry<T> {
        private final String clientKey;
        private String contentKey;
        private final T payload;
        private final long deadlineNanos;
        private Result result;

        Entry(String clientKey, T payload, long deadlineNanos) {
            this.clientKey = clientKey;
            this.payload = payload;
            this.deadlineNanos = deadlineNanos;
        }

        public T getPayload() {
            return payload;
        }

        /** Time left until the deadline, never negative. */
        public long remainingMs() {
            return Math.max(0L, (deadlineNanos - System.nanoTime()) / 1000000L);
        }
    }

    private final long totalWaitMs;
    private final int maxPerClient;
    private final int maxTotal;
    private final Object lock = new Object();
    private final List<Entry<T>> entries = new ArrayList<Entry<T>>();
    private volatile Listener listener;

    public ConsentQueue() {
        this(TOTAL_WAIT_MS, MAX_PER_CLIENT, MAX_TOTAL);
    }

    public ConsentQueue(long totalWaitMs, int maxPerClient, int maxTotal) {
        this.totalWaitMs = totalWaitMs;
        this.maxPerClient = maxPerClient;
        this.maxTotal = maxTotal;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Blocks the calling thread until answered, timed out or interrupted. */
    public Result ask(String clientKey, T payload) {
        return ask(clientKey, null, payload, null);
    }

    /**
     * Like {@link #ask(String, Object)}. A non-null contentKey replaces the same client's unanswered
     * question with that key; a non-null check withdraws the question once the peer is gone.
     */
    public Result ask(String clientKey, String contentKey, T payload, PeerCheck check) {
        if (listener == null) {
            return Result.DECLINED;
        }
        Entry<T> entry;
        boolean interrupted = false;
        synchronized (lock) {
            // Before counting, so that a retry never turns into BUSY because of its own old copy.
            if (contentKey != null) {
                for (int i = entries.size() - 1; i >= 0; i--) {
                    Entry<T> old = entries.get(i);
                    if (old.result == null && contentKey.equals(old.contentKey)
                            && sameClient(old.clientKey, clientKey)) {
                        old.result = Result.WITHDRAWN;
                        entries.remove(i);
                        lock.notifyAll();
                    }
                }
            }
            if (entries.size() >= maxTotal) {
                return Result.BUSY;
            }
            int same = 0;
            for (int i = 0; i < entries.size(); i++) {
                if (sameClient(entries.get(i).clientKey, clientKey)) {
                    same++;
                }
            }
            if (same >= maxPerClient) {
                return Result.BUSY;
            }
            entry = new Entry<T>(clientKey, payload, System.nanoTime() + totalWaitMs * 1000000L);
            entry.contentKey = contentKey;
            entries.add(entry);
        }
        notifyChanged();
        try {
            while (true) {
                synchronized (lock) {
                    if (entry.result == null) {
                        long remaining = entry.deadlineNanos - System.nanoTime();
                        if (remaining <= 0) {
                            entry.result = Result.TIMED_OUT;
                        } else {
                            if (check != null) {
                                remaining = Math.min(remaining, CHECK_INTERVAL_MS * 1000000L);
                            }
                            try {
                                lock.wait(remaining / 1000000L, (int) (remaining % 1000000L));
                            } catch (InterruptedException e) {
                                if (entry.result == null) {
                                    entry.result = Result.DECLINED;
                                }
                                interrupted = true;
                            }
                        }
                    }
                    if (entry.result != null) {
                        return entry.result;
                    }
                }
                // Outside the lock: the check does socket I/O.
                if (check != null && isGone(check)) {
                    synchronized (lock) {
                        if (entry.result == null) {
                            entry.result = Result.WITHDRAWN;
                            entries.remove(entry);
                            lock.notifyAll();
                        }
                    }
                }
            }
        } finally {
            synchronized (lock) {
                entries.remove(entry);
            }
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
            notifyChanged();
        }
    }

    public Entry<T> current() {
        synchronized (lock) {
            return entries.isEmpty() ? null : entries.get(0);
        }
    }

    public int size() {
        synchronized (lock) {
            return entries.size();
        }
    }

    /** Takes effect only on the current head that is still unanswered and before its deadline. */
    public boolean answer(Entry<T> entry, boolean approve) {
        if (entry == null) {
            return false;
        }
        synchronized (lock) {
            if (entries.isEmpty() || entries.get(0) != entry || entry.result != null
                    || System.nanoTime() - entry.deadlineNanos >= 0) {
                return false;
            }
            entry.result = approve ? Result.APPROVED : Result.DECLINED;
            entries.remove(0);
            lock.notifyAll();
        }
        notifyChanged();
        return true;
    }

    private static boolean isGone(PeerCheck check) {
        try {
            return check.isGone();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean sameClient(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private void notifyChanged() {
        Listener l = listener;
        if (l == null) {
            return;
        }
        try {
            l.onConsentChanged();
        } catch (Throwable ignored) {
        }
    }
}
