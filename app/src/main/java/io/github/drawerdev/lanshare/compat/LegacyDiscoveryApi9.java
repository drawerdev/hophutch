// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import io.github.drawerdev.lanshare.net.LiteMdnsDiscovery;
import io.github.drawerdev.lanshare.net.UdpBroadcastBeacon;
import java.util.UUID;

/**
 * DiscoveryPort implementation for API 9–15 combining pure Java LiteMdnsDiscovery and UdpBroadcastBeacon.
 */
public class LegacyDiscoveryApi9 implements DiscoveryPort {

    private final String selfId;
    private LiteMdnsDiscovery mdnsDiscovery;
    private UdpBroadcastBeacon udpBeacon;

    public LegacyDiscoveryApi9() {
        this.selfId = UUID.randomUUID().toString();
    }

    @Override
    public synchronized void startDiscovery(Context context, DiscoveryCallback callback) {
        if (mdnsDiscovery == null) {
            mdnsDiscovery = new LiteMdnsDiscovery(context, selfId);
        }
        if (udpBeacon == null) {
            udpBeacon = new UdpBroadcastBeacon(context, selfId);
        }
        mdnsDiscovery.start(callback);
        udpBeacon.startListening(callback);
    }

    @Override
    public synchronized void stopDiscovery() {
        if (mdnsDiscovery != null) {
            mdnsDiscovery.stop();
        }
        if (udpBeacon != null) {
            udpBeacon.stopListening();
        }
    }

    @Override
    public synchronized void registerService(Context context, int port, String deviceName) {
        if (mdnsDiscovery == null) {
            mdnsDiscovery = new LiteMdnsDiscovery(context, selfId);
        }
        if (udpBeacon == null) {
            udpBeacon = new UdpBroadcastBeacon(context, selfId);
        }
        mdnsDiscovery.registerService(deviceName, port);
        udpBeacon.startBeaconing(deviceName, port);
    }

    @Override
    public synchronized void unregisterService() {
        if (mdnsDiscovery != null) {
            mdnsDiscovery.unregisterService();
        }
        if (udpBeacon != null) {
            udpBeacon.stopBeaconing();
        }
    }
}
