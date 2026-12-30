// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.content.Context;
import android.net.wifi.WifiManager;
import io.github.drawerdev.lanshare.core.TetherAddress;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;

/**
 * NetworkIpPort implementation for API 9–22 (and fallback on API 23+) using NetworkInterface enumeration.
 */
public class LegacyNetworkApi9 implements NetworkIpPort {

    private static class ScoredAddress {
        final String ip;
        final int score;
        final String name;

        ScoredAddress(String ip, int score, String name) {
            this.name = name;
            this.ip = ip;
            this.score = score;
        }
    }

    @Override
    public String getPrimaryIp(Context context) {
        List<ScoredAddress> scored = getScoredAddresses();
        if (!scored.isEmpty()) {
            return scored.get(0).ip;
        }
        return "127.0.0.1";
    }

    @Override
    public List<String> getAllCandidateIps(Context context) {
        List<ScoredAddress> scored = getScoredAddresses();
        List<String> result = new ArrayList<String>(scored.size());
        for (int i = 0; i < scored.size(); i++) {
            result.add(scored.get(i).ip);
        }
        if (result.isEmpty()) {
            result.add("127.0.0.1");
        }
        return result;
    }

    @Override
    public List<String> getTetherAddresses(Context context) {
        List<String> result = new ArrayList<String>();
        try {
            WifiManager wifi = (WifiManager) context.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            String station = TetherAddress.intToIp(wifi.getConnectionInfo().getIpAddress());
            List<ScoredAddress> scored = getScoredAddresses();
            for (int i = 0; i < scored.size(); i++) {
                ScoredAddress a = scored.get(i);
                if (TetherAddress.isTether(a.name, a.ip, station)) {
                    result.add(a.ip);
                }
            }
        } catch (Throwable ignored) {
            result.clear();
        }
        return result;
    }

    @Override
    public boolean isVpnActive(Context context) {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) {
                return false;
            }
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (iface == null || !iface.isUp() || iface.isLoopback()) {
                    continue;
                }
                String name = iface.getName() != null ? iface.getName().toLowerCase() : "";
                if (!name.startsWith("tun") && !name.startsWith("ppp")) {
                    continue;
                }
                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses != null && addresses.hasMoreElements()) {
                    if (addresses.nextElement() instanceof Inet4Address) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    @Override
    public List<InetAddress> getBroadcastAddresses(Context context) {
        List<InetAddress> broadcasts = new ArrayList<InetAddress>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) {
                return broadcasts;
            }
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (iface == null || !iface.isUp() || iface.isLoopback()) {
                    continue;
                }
                String name = iface.getName() != null ? iface.getName().toLowerCase() : "";
                if (TetherAddress.isExcludedInterface(name)) {
                    continue;
                }
                List<InterfaceAddress> interfaceAddresses = iface.getInterfaceAddresses();
                if (interfaceAddresses != null) {
                    for (int i = 0; i < interfaceAddresses.size(); i++) {
                        InterfaceAddress ia = interfaceAddresses.get(i);
                        if (ia != null) {
                            InetAddress bcast = ia.getBroadcast();
                            if (bcast instanceof Inet4Address && !broadcasts.contains(bcast)) {
                                broadcasts.add(bcast);
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (broadcasts.isEmpty()) {
            try {
                broadcasts.add(InetAddress.getByName("255.255.255.255"));
            } catch (Throwable ignored) {
            }
        }
        return broadcasts;
    }

    private static List<ScoredAddress> getScoredAddresses() {
        List<ScoredAddress> list = new ArrayList<ScoredAddress>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) {
                return list;
            }
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (iface == null || !iface.isUp() || iface.isLoopback()) {
                    continue;
                }
                String name = iface.getName() != null ? iface.getName().toLowerCase() : "";
                if (TetherAddress.isExcludedInterface(name)) {
                    continue;
                }
                int ifaceWeight = scoreInterfaceName(name);
                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                if (addresses != null) {
                    while (addresses.hasMoreElements()) {
                        InetAddress addr = addresses.nextElement();
                        if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                            String hostAddress = addr.getHostAddress();
                            if (hostAddress != null && !"0.0.0.0".equals(hostAddress)) {
                                int totalScore = ifaceWeight;
                                if (addr.isSiteLocalAddress()) {
                                    totalScore += 20;
                                }
                                list.add(new ScoredAddress(hostAddress, totalScore, name));
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        Collections.sort(list, new Comparator<ScoredAddress>() {
            @Override
            public int compare(ScoredAddress a, ScoredAddress b) {
                return b.score - a.score;
            }
        });
        return list;
    }

    private static int scoreInterfaceName(String name) {
        if (name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("en")) {
            return 100;
        } else if (name.contains("ap") || name.contains("softap") || name.contains("hotspot")) {
            return 80;
        } else if (name.contains("rndis") || name.contains("usb")) {
            return 60;
        }
        return 20;
    }
}
