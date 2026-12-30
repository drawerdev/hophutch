// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import android.content.Context;
import io.github.drawerdev.lanshare.compat.ApiCompat;
import java.net.InetAddress;
import java.util.List;

/**
 * Resolves local IP addresses and broadcast addresses across Android API versions.
 */
public final class LocalIpResolver {

    private LocalIpResolver() {
    }

    /**
     * Resolves the primary local LAN IPv4 address.
     *
     * @param context application context
     * @return IPv4 address string (e.g. "192.168.1.100")
     */
    public static String getPrimaryIp(Context context) {
        return ApiCompat.getNetworkIpPort().getPrimaryIp(context);
    }

    /**
     * Resolves all usable candidate local IPv4 addresses.
     *
     * @param context application context
     * @return list of candidate IPv4 strings
     */
    public static List<String> getAllCandidateIps(Context context) {
        return ApiCompat.getNetworkIpPort().getAllCandidateIps(context);
    }

    /**
     * The candidate addresses that belong to this device's own hotspot.
     *
     * @param context application context
     * @return list of IPv4 strings, possibly empty
     */
    public static List<String> getTetherAddresses(Context context) {
        return ApiCompat.getNetworkIpPort().getTetherAddresses(context);
    }

    /**
     * Resolves all subnet broadcast addresses for discovery beacons.
     *
     * @param context application context
     * @return list of broadcast InetAddress instances
     */
    public static List<InetAddress> getBroadcastAddresses(Context context) {
        return ApiCompat.getNetworkIpPort().getBroadcastAddresses(context);
    }

    /**
     * Checks if an IP string is a valid non-loopback IPv4 LAN address.
     *
     * @param ip IP string
     * @return true if valid LAN IPv4
     */
    public static boolean isLanAddress(String ip) {
        if (ip == null || ip.length() == 0 || "127.0.0.1".equals(ip) || "0.0.0.0".equals(ip)) {
            return false;
        }
        return ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.");
    }
}
