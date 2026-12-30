// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure Java helper for the /24 fallback scan: which hosts to probe and how to read the reply.
 */
public final class SubnetScanPlan {

    private static final int MAX_SUBNETS = 2;
    /** The "app" value of /api/info: the mark by which 1.0.0 and later find each other; never rename it. */
    public static final String APP_ID = "PocketHop";

    private SubnetScanPlan() {
    }

    /**
     * Returns every host ({@code .1} to {@code .254}) of the /24 of each private IPv4 in
     * {@code ownIps} (at most two subnets, in order), without the own addresses or duplicates.
     */
    public static List<String> hostsToProbe(List<String> ownIps) {
        List<String> result = new ArrayList<String>();
        if (ownIps == null) {
            return result;
        }
        Set<String> own = new HashSet<String>();
        for (String ip : ownIps) {
            if (ip != null) {
                own.add(ip);
            }
        }
        List<String> prefixes = new ArrayList<String>();
        for (String ip : ownIps) {
            if (ip == null || !PeerQrParser.isPrivateIpv4(ip)) {
                continue;
            }
            String prefix = ip.substring(0, ip.lastIndexOf('.') + 1);
            if (prefixes.contains(prefix) || prefixes.size() >= MAX_SUBNETS) {
                continue;
            }
            prefixes.add(prefix);
        }
        for (String prefix : prefixes) {
            for (int i = 1; i <= 254; i++) {
                String host = prefix + i;
                if (!own.contains(host)) {
                    result.add(host);
                }
            }
        }
        return result;
    }

    /** True if {@code ip} is this device: the loopback address or one of {@code ownIps}. */
    public static boolean isOwnAddress(String ip, List<String> ownIps) {
        if (ip == null) {
            return false;
        }
        return "127.0.0.1".equals(ip) || (ownIps != null && ownIps.contains(ip));
    }

    /**
     * Returns the alias from an {@code /api/info} body if it belongs to this app, else null.
     */
    public static String parseAppAlias(String json) {
        if (json == null) {
            return null;
        }
        try {
            JsonMini.JsonObject obj = JsonMini.parseObject(json);
            if (!APP_ID.equals(obj.getString("app"))) {
                return null;
            }
            String alias = obj.getString("alias");
            return PeerNames.display(alias);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Returns the encrypted port from an {@code /api/info} body if it belongs to this app and names
     * a valid one, else 0.
     */
    public static int parseTlsPort(String json) {
        if (parseAppAlias(json) == null) {
            return 0;
        }
        try {
            Object value = JsonMini.parseObject(json).get("tlsPort");
            if (!(value instanceof Number)) {
                return 0;
            }
            double port = ((Number) value).doubleValue();
            return port >= 1 && port <= 65535 && port == Math.floor(port) ? (int) port : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    /** True for the requests devices send while looking for others. They do not keep a waiting server on. */
    public static boolean isSearch(String path) {
        return "/api/info".equals(path) || "/api/localsend/v2/register".equals(path);
    }
}
