// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The incoming transfers that are listed together on the transfer screen, oldest first.
 * A cancelled transfer that moved no file is left out. Totals count finished transfers only.
 */
public final class ReceivedGroup {

    private final List<TransferSession> sessions;

    private ReceivedGroup(List<TransferSession> sessions) {
        this.sessions = sessions;
    }

    /** Takes the visible sessions, newest first. */
    public static ReceivedGroup of(List<TransferSession> newestFirst) {
        List<TransferSession> list = new ArrayList<TransferSession>();
        for (int i = newestFirst.size() - 1; i >= 0; i--) {
            TransferSession s = newestFirst.get(i);
            if (s.isIncoming() && !(s.getState() == TransferSession.STATE_CANCELLED && s.getCompletedCount() == 0)) {
                list.add(s);
            }
        }
        return new ReceivedGroup(list);
    }

    public List<TransferSession> getSessions() {
        return Collections.unmodifiableList(sessions);
    }

    public int size() {
        return sessions.size();
    }

    public List<TransferSession> without(TransferSession session) {
        List<TransferSession> others = new ArrayList<TransferSession>(sessions);
        others.remove(session);
        return others;
    }

    public int getItemCount() {
        int n = 0;
        for (int i = 0; i < sessions.size(); i++) {
            if (sessions.get(i).isFinished()) {
                n += sessions.get(i).getItemCount();
            }
        }
        return n;
    }

    public int getCompletedCount() {
        int n = 0;
        for (int i = 0; i < sessions.size(); i++) {
            if (sessions.get(i).isFinished()) {
                n += sessions.get(i).getCompletedCount();
            }
        }
        return n;
    }

    /** The newest finished transfer, or null. */
    public TransferSession newestFinished() {
        for (int i = sessions.size() - 1; i >= 0; i--) {
            if (sessions.get(i).isFinished()) {
                return sessions.get(i);
            }
        }
        return null;
    }
}
