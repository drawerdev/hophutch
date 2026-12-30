// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import io.github.drawerdev.lanshare.core.UploadGrants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Progress of the incoming transfers the user approved. Thread-safe, no Android imports.
 */
public final class IncomingTransfers {

    /** Called outside the lock. */
    public interface Listener {
        void onIncomingChanged(TransferSession session);
    }

    private static final class Transfer {
        final TransferSession session;
        final List<String> tokens = new ArrayList<String>();
        long lastActivity;
        int receiving;

        Transfer(TransferSession session) {
            this.session = session;
        }
    }

    /** One file being received. */
    public final class Receipt {
        private final Transfer transfer;
        private final int index; // -1: refused
        private boolean closed;

        private Receipt(Transfer transfer, int index) {
            this.transfer = transfer;
            this.index = index;
        }

        /** The item being received, or null when refused. */
        public TransferItem getItem() {
            return index < 0 ? null : transfer.session.getItems().get(index);
        }

        public boolean isCancelled() {
            return index < 0 || transfer.session.isFinished();
        }

        public void progress(long bytes) {
            synchronized (lock) {
                if (closed || isCancelled()) {
                    return;
                }
                transfer.session.setItemProgress(index, bytes);
                transfer.lastActivity = clock.nowMillis();
            }
            notifyChanged(transfer.session);
        }

        public void done(Object savedRef) {
            finish(TransferItem.STATUS_COMPLETED, savedRef);
        }

        public void failed() {
            finish(TransferItem.STATUS_FAILED, null);
        }

        private void finish(int status, Object savedRef) {
            synchronized (lock) {
                if (closed || index < 0) {
                    return;
                }
                closed = true;
                TransferItem item = getItem();
                item.setSavedRef(savedRef);
                item.setStatus(status);
                if (status == TransferItem.STATUS_COMPLETED && item.getSize() > 0) {
                    transfer.session.setItemProgress(index, item.getSize());
                }
                transfer.receiving--;
                transfer.lastActivity = clock.nowMillis();
                finishIfAllDone(transfer);
            }
            notifyChanged(transfer.session);
        }
    }

    private final Object lock = new Object();
    private final List<Transfer> transfers = new ArrayList<Transfer>();
    private final Map<String, Transfer> byToken = new HashMap<String, Transfer>();
    private final Listener listener;
    private final UploadGrants.Clock clock;

    public IncomingTransfers(Listener listener) {
        this(listener, new UploadGrants.Clock() {
            @Override
            public long nowMillis() {
                return System.nanoTime() / 1000000L;
            }
        });
    }

    public IncomingTransfers(Listener listener, UploadGrants.Clock clock) {
        this.listener = listener;
        this.clock = clock;
    }

    /** Binds a token to the session; a session may have several tokens. */
    public void register(String token, TransferSession session) {
        synchronized (lock) {
            Transfer t = find(session);
            if (t == null) {
                t = new Transfer(session);
                transfers.add(t);
            }
            t.tokens.add(token);
            t.lastActivity = clock.nowMillis();
            byToken.put(token, t);
        }
    }

    /**
     * Starts receiving the first pending item with this (sanitized) name. Returns null for an
     * unknown token or name, and a cancelled receipt when the session is already over.
     */
    public Receipt begin(String token, String name) {
        Transfer t;
        Receipt receipt = null;
        synchronized (lock) {
            t = byToken.get(token);
            if (t == null) {
                return null;
            }
            if (t.session.isFinished()) {
                return new Receipt(t, -1);
            }
            List<TransferItem> items = t.session.getItems();
            for (int i = 0; i < items.size() && receipt == null; i++) {
                TransferItem item = items.get(i);
                if (item.getStatus() == TransferItem.STATUS_PENDING && item.getName().equals(name)) {
                    item.setStatus(TransferItem.STATUS_TRANSFERRING);
                    t.session.setCurrentItemIndex(i);
                    t.session.setState(TransferSession.STATE_TRANSFERRING);
                    t.receiving++;
                    t.lastActivity = clock.nowMillis();
                    receipt = new Receipt(t, i);
                }
            }
        }
        if (receipt != null) {
            notifyChanged(t.session);
        }
        return receipt;
    }

    /**
     * Ends sessions that have nothing in flight and were quiet for idleMs.
     * Returns the tokens that were bound to them.
     */
    public List<String> expireStalled(long idleMs) {
        List<String> tokens = new ArrayList<String>();
        List<TransferSession> changed = new ArrayList<TransferSession>();
        synchronized (lock) {
            long now = clock.nowMillis();
            for (Transfer t : new ArrayList<Transfer>(transfers)) {
                if (t.session.isFinished()) {
                    forget(t);
                } else if (t.receiving == 0 && now - t.lastActivity >= idleMs) {
                    for (TransferItem item : t.session.getItems()) {
                        if (!item.isFinished()) {
                            item.setStatus(TransferItem.STATUS_FAILED);
                        }
                    }
                    tokens.addAll(t.tokens);
                    finishIfAllDone(t);
                    changed.add(t.session);
                }
            }
        }
        for (TransferSession s : changed) {
            notifyChanged(s);
        }
        return tokens;
    }

    public boolean hasActive() {
        synchronized (lock) {
            for (Transfer t : transfers) {
                if (!t.session.isFinished()) {
                    return true;
                }
            }
            return false;
        }
    }

    public void cancelAll() {
        List<TransferSession> changed = new ArrayList<TransferSession>();
        synchronized (lock) {
            for (Transfer t : transfers) {
                t.session.cancel();
                changed.add(t.session);
            }
            transfers.clear();
            byToken.clear();
        }
        for (TransferSession s : changed) {
            notifyChanged(s);
        }
    }

    /** Cancels the session and returns the tokens that were bound to it. */
    public List<String> cancel(TransferSession session) {
        List<String> tokens = new ArrayList<String>();
        synchronized (lock) {
            session.cancel();
            Transfer t = find(session);
            if (t != null) {
                tokens.addAll(t.tokens);
                forget(t);
            }
        }
        notifyChanged(session);
        return tokens;
    }

    // The methods below are called with the lock held.

    private Transfer find(TransferSession session) {
        for (Transfer t : transfers) {
            if (t.session == session) {
                return t;
            }
        }
        return null;
    }

    private void forget(Transfer t) {
        transfers.remove(t);
        for (String token : t.tokens) {
            byToken.remove(token);
        }
    }

    private void finishIfAllDone(Transfer t) {
        for (TransferItem item : t.session.getItems()) {
            if (!item.isFinished()) {
                return;
            }
        }
        int total = t.session.getItemCount();
        int ok = t.session.getCompletedCount();
        if (ok == total) {
            t.session.setState(TransferSession.STATE_COMPLETED);
        } else {
            t.session.fail(TransferSession.STATE_ERROR,
                    ok > 0 ? TransferSession.FAIL_PARTIAL : TransferSession.FAIL_LOST,
                    (total - ok) + " of " + total + " files failed");
        }
        forget(t);
    }

    private void notifyChanged(TransferSession session) {
        if (listener != null) {
            listener.onIncomingChanged(session);
        }
    }
}
