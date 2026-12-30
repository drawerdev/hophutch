// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;

/**
 * Abstraction port for local peer discovery and service advertisement.
 */
public interface DiscoveryPort {

    class DiscoveredPeer {
        public final String id;
        public final String name;
        public final String ip;
        public final int port;
        public final boolean isLocalSend;
        /** Certificate fingerprint read from the peer's QR code, or null. */
        public final String fingerprint;
        public long lastSeenMs;

        public DiscoveredPeer(String id, String name, String ip, int port, boolean isLocalSend) {
            this(id, name, ip, port, isLocalSend, null);
        }

        public DiscoveredPeer(String id, String name, String ip, int port, boolean isLocalSend,
                String fingerprint) {
            this.id = id;
            this.fingerprint = fingerprint;
            this.name = name;
            this.ip = ip;
            this.port = port;
            this.isLocalSend = isLocalSend;
            this.lastSeenMs = System.currentTimeMillis();
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            DiscoveredPeer that = (DiscoveredPeer) o;
            return id != null ? id.equals(that.id) : that.id == null;
        }

        @Override
        public int hashCode() {
            return id != null ? id.hashCode() : 0;
        }
    }

    interface DiscoveryCallback {
        void onPeerFound(DiscoveredPeer peer);
        void onPeerLost(String peerId);
    }

    void startDiscovery(Context context, DiscoveryCallback callback);

    void stopDiscovery();

    void registerService(Context context, int port, String deviceName);

    void unregisterService();
}
