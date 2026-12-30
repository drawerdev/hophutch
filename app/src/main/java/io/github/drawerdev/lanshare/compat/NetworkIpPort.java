// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import java.net.InetAddress;
import java.util.List;

/**
 * Abstraction port for resolving local network IP addresses and subnet broadcast addresses.
 */
public interface NetworkIpPort {

    /**
     * Resolves the primary best-scoring LAN IPv4 address for local server binding and display.
     *
     * @param context application context
     * @return IPv4 address string (e.g. "192.168.1.50") or "127.0.0.1" fallback
     */
    String getPrimaryIp(Context context);

    /**
     * Resolves all usable candidate local IPv4 addresses (e.g. Wi-Fi, Ethernet, Hotspot).
     *
     * @param context application context
     * @return list of IPv4 strings
     */
    List<String> getAllCandidateIps(Context context);

    /**
     * The candidate addresses that belong to this device's own hotspot (tethering).
     *
     * @param context application context
     * @return list of IPv4 strings, empty when there is none or it cannot be told
     */
    List<String> getTetherAddresses(Context context);

    /**
     * Resolves all subnet broadcast addresses for directional UDP beaconing.
     *
     * @param context application context
     * @return list of broadcast InetAddress instances
     */
    List<InetAddress> getBroadcastAddresses(Context context);

    /**
     * Whether a VPN appears to be active (it may block incoming LAN connections).
     *
     * @param context application context
     * @return true if a VPN is detected
     */
    boolean isVpnActive(Context context);
}
