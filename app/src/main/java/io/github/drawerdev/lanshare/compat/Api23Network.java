// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import io.github.drawerdev.lanshare.core.TetherAddress;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;

/**
 * NetworkIpPort implementation for API 23+ using ConnectivityManager.getActiveNetwork and LinkProperties.
 */
@TargetApi(23)
public class Api23Network implements NetworkIpPort {

    private final LegacyNetworkApi9 fallback = new LegacyNetworkApi9();

    @Override
    public String getPrimaryIp(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network[] networks = cm.getAllNetworks();
                if (networks != null) {
                    String wifi = findIp(cm, networks, NetworkCapabilities.TRANSPORT_WIFI);
                    if (wifi != null) {
                        return wifi;
                    }
                    String eth = findIp(cm, networks, NetworkCapabilities.TRANSPORT_ETHERNET);
                    if (eth != null) {
                        return eth;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return withoutMobileData(context).get(0);
    }

    /** The interface list, less the addresses of mobile data. Never empty. */
    private List<String> withoutMobileData(Context context) {
        List<String> list = new ArrayList<String>(fallback.getAllCandidateIps(context));
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network[] networks = cm.getAllNetworks();
                for (int n = 0; n < networks.length; n++) {
                    NetworkCapabilities caps = cm.getNetworkCapabilities(networks[n]);
                    if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                            && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                        list.removeAll(ipv4Of(cm, networks[n]));
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (list.isEmpty()) {
            list.add("127.0.0.1");
        }
        return list;
    }

    /** First address of a network of this kind that has internet access, so not this device's hotspot. */
    private static String findIp(ConnectivityManager cm, Network[] networks, int transport) {
        for (int n = 0; n < networks.length; n++) {
            NetworkCapabilities caps = cm.getNetworkCapabilities(networks[n]);
            if (caps == null || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                    || !caps.hasTransport(transport)
                    || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                continue;
            }
            List<String> ips = ipv4Of(cm, networks[n]);
            if (!ips.isEmpty()) {
                return ips.get(0);
            }
        }
        return null;
    }

    private static List<String> ipv4Of(ConnectivityManager cm, Network network) {
        List<String> result = new ArrayList<String>();
        LinkProperties lp = cm.getLinkProperties(network);
        if (lp == null) {
            return result;
        }
        List<LinkAddress> linkAddresses = lp.getLinkAddresses();
        for (int i = 0; i < linkAddresses.size(); i++) {
            InetAddress addr = linkAddresses.get(i).getAddress();
            if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                String host = addr.getHostAddress();
                if (host != null && !"0.0.0.0".equals(host)) {
                    result.add(host);
                }
            }
        }
        return result;
    }

    @Override
    public List<String> getAllCandidateIps(Context context) {
        List<String> list = withoutMobileData(context);
        String primary = getPrimaryIp(context);
        if (primary != null && !"127.0.0.1".equals(primary)) {
            list.remove(primary);
            list.add(0, primary);
        }
        return list;
    }

    @Override
    public List<String> getTetherAddresses(Context context) {
        List<String> result = new ArrayList<String>();
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            // A hotspot may be listed as a network too, but one without internet access
            Network[] networks = cm.getAllNetworks();
            List<String> connected = new ArrayList<String>();
            for (int n = 0; n < networks.length; n++) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(networks[n]);
                if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    connected.addAll(ipv4Of(cm, networks[n]));
                }
            }
            List<String> candidates = withoutMobileData(context);
            for (int i = 0; i < candidates.size(); i++) {
                if (TetherAddress.isTether(candidates.get(i), connected)) {
                    result.add(candidates.get(i));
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
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                if (active != null) {
                    NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                    return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    @Override
    public List<InetAddress> getBroadcastAddresses(Context context) {
        return fallback.getBroadcastAddresses(context);
    }
}
