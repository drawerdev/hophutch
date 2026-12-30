// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/** Builds the UDP discovery beacon payload. It carries no PIN and no token. */
public final class BeaconMessage {

    private BeaconMessage() {
    }

    public static String build(String id, String name, String ip, int port) {
        return "{\"app\":\"pockethop\",\"v\":1,\"id\":\"" + escapeJson(id)
                + "\",\"name\":\"" + escapeJson(name)
                + "\",\"ip\":\"" + ip
                + "\",\"port\":" + port + "}";
    }

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
