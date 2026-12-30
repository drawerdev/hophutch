// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.Collection;

/**
 * Tells the addresses of this device's own hotspot (tethering) from those of a network it has joined.
 * Interface names are given in lower case.
 */
public final class TetherAddress {

    /** VPN, mobile data and other interfaces that nobody on the LAN can reach. */
    private static final String[] EXCLUDED = {
        "tun", "ppp", "rmnet", "dummy", "p2p", "ccmni", "pdp", "wwan", "v4-", "clat"
    };

    /** Unknown names count as LAN, so that no wrong advice is shown. */
    private static final String[] TETHER = {"wlan", "wl", "softap", "swlan", "ap", "rndis", "usb", "bt-pan"};

    private TetherAddress() {
    }

    public static boolean isExcludedInterface(String name) {
        return startsWithAny(name, EXCLUDED);
    }

    /**
     * API 9-22. The name alone is not enough: the joined Wi-Fi can be wlan too.
     *
     * @param stationIp address on the joined Wi-Fi, "0.0.0.0" when there is none
     */
    public static boolean isTether(String name, String ip, String stationIp) {
        return isSiteLocal(ip) && !ip.equals(stationIp) && startsWithAny(name, TETHER);
    }

    /**
     * API 23+.
     *
     * @param connected addresses of the networks that have internet access
     */
    public static boolean isTether(String ip, Collection<String> connected) {
        return isSiteLocal(ip) && !connected.contains(ip);
    }

    /** 10/8, 172.16/12 or 192.168/16. */
    public static boolean isSiteLocal(String ip) {
        if (ip == null) {
            return false;
        }
        if (ip.startsWith("10.") || ip.startsWith("192.168.")) {
            return true;
        }
        for (int second = 16; second <= 31; second++) {
            if (ip.startsWith("172." + second + ".")) {
                return true;
            }
        }
        return false;
    }

    /** WifiInfo.getIpAddress() keeps the first byte of the address in the lowest bits. */
    public static String intToIp(int address) {
        return (address & 0xff) + "." + ((address >>> 8) & 0xff) + "." + ((address >>> 16) & 0xff)
                + "." + (address >>> 24);
    }

    private static boolean startsWithAny(String name, String[] prefixes) {
        if (name == null) {
            return false;
        }
        for (int i = 0; i < prefixes.length; i++) {
            if (name.startsWith(prefixes[i])) {
                return true;
            }
        }
        return false;
    }
}
