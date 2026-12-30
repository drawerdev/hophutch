// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure Java reader for mDNS (DNS, RFC 1035 / 6762) messages. Extracts this app's service
 * instances ("_pockethop._tcp.local") with their alias, SRV port and A-record address.
 * A malformed packet never throws; it yields an empty result.
 */
public final class MdnsPacketParser {

    private static final int TYPE_A = 1;
    private static final int TYPE_PTR = 12;
    private static final int TYPE_SRV = 33;
    private static final int MAX_JUMPS = 64;
    private static final int MAX_NAME_LEN = 255;
    private static final String SEP = "\u0001";
    // Old name on purpose: how 1.0.0 and later find each other; never rename it
    private static final String[] SERVICE = {"_pockethop", "_tcp", "local"};

    private MdnsPacketParser() {
    }

    /** One service instance found in a packet. */
    public static final class Peer {
        public final String alias;
        /** SRV port, or -1 when the packet has no SRV for it. */
        public final int port;
        /** IPv4 text from an A record, or null. */
        public final String ip;

        Peer(String alias, int port, String ip) {
            this.alias = alias;
            this.port = port;
            this.ip = ip;
        }
    }

    public static final class Result {
        private final boolean response;
        private final List<Peer> peers;

        Result(boolean response, List<Peer> peers) {
            this.response = response;
            this.peers = peers;
        }

        public boolean isResponse() {
            return response;
        }

        public List<Peer> getPeers() {
            return peers;
        }
    }

    private static final class Bad extends Exception {
        private static final long serialVersionUID = 1L;
    }

    private static final class Rec {
        List<String> name;
        int type;
        int rdStart;
        int rdLen;
    }

    public static Result parse(byte[] data, int length) {
        if (data == null || length < 4 || length > data.length) {
            return new Result(false, Collections.<Peer>emptyList());
        }
        boolean response = (data[2] & 0x80) != 0;
        try {
            return new Result(response, parseRecords(data, length, response));
        } catch (Bad e) {
            return new Result(response, Collections.<Peer>emptyList());
        } catch (RuntimeException e) {
            return new Result(response, Collections.<Peer>emptyList());
        }
    }

    private static List<Peer> parseRecords(byte[] d, int len, boolean response) throws Bad {
        List<Peer> out = new ArrayList<Peer>();
        if (len < 12) {
            throw new Bad();
        }
        int qd = u16(d, 4, len);
        int total = u16(d, 6, len) + u16(d, 8, len) + u16(d, 10, len);
        int[] pos = {12};
        for (int i = 0; i < qd; i++) {
            readName(d, len, pos);
            need(pos[0] + 4, len);
            pos[0] += 4;
        }
        // instance key -> alias; keyed case-insensitively, first seen wins
        Map<String, String> instances = new LinkedHashMap<String, String>();
        Map<String, Integer> ports = new HashMap<String, Integer>();
        Map<String, String> targets = new HashMap<String, String>();
        Map<String, String> addrs = new HashMap<String, String>();
        for (int i = 0; i < total; i++) {
            Rec r = new Rec();
            r.name = readName(d, len, pos);
            need(pos[0] + 10, len);
            r.type = u16(d, pos[0], len);
            // class (pos+2) ignored, including the cache-flush bit; TTL at pos+4
            r.rdLen = u16(d, pos[0] + 8, len);
            r.rdStart = pos[0] + 10;
            need(r.rdStart + r.rdLen, len);
            pos[0] = r.rdStart + r.rdLen;

            if (r.type == TYPE_PTR && isService(r.name, 0)) {
                int[] p = {r.rdStart};
                List<String> inst = readName(d, len, p);
                if (isService(inst, 1)) {
                    instances.put(key(inst), inst.get(0));
                }
            } else if (r.type == TYPE_SRV && r.rdLen >= 7) {
                if (isService(r.name, 1)) {
                    String k = key(r.name);
                    if (!instances.containsKey(k)) {
                        instances.put(k, r.name.get(0));
                    }
                    int[] p = {r.rdStart + 6};
                    List<String> target = readName(d, len, p);
                    if (!ports.containsKey(k)) {
                        ports.put(k, Integer.valueOf(u16(d, r.rdStart + 4, len)));
                        targets.put(k, key(target));
                    }
                }
            } else if (r.type == TYPE_A && r.rdLen == 4) {
                String k = key(r.name);
                if (!addrs.containsKey(k)) {
                    addrs.put(k, (d[r.rdStart] & 0xFF) + "." + (d[r.rdStart + 1] & 0xFF) + "."
                            + (d[r.rdStart + 2] & 0xFF) + "." + (d[r.rdStart + 3] & 0xFF));
                }
            }
        }
        for (Map.Entry<String, String> e : instances.entrySet()) {
            Integer port = ports.get(e.getKey());
            String t = targets.get(e.getKey());
            out.add(new Peer(e.getValue(), port != null ? port.intValue() : -1,
                    t != null ? addrs.get(t) : null));
        }
        return out;
    }

    /** True when name = (skip labels) + _pockethop._tcp.local, case-insensitive. */
    private static boolean isService(List<String> name, int skip) {
        if (name.size() != skip + SERVICE.length) {
            return false;
        }
        for (int i = 0; i < SERVICE.length; i++) {
            if (!SERVICE[i].equalsIgnoreCase(name.get(skip + i))) {
                return false;
            }
        }
        return true;
    }

    private static String key(List<String> labels) {
        StringBuilder sb = new StringBuilder();
        for (String l : labels) {
            sb.append(l.toLowerCase(java.util.Locale.ENGLISH)).append(SEP);
        }
        return sb.toString();
    }

    private static void need(int end, int len) throws Bad {
        if (end > len || end < 0) {
            throw new Bad();
        }
    }

    private static int u16(byte[] d, int p, int len) throws Bad {
        need(p + 2, len);
        return ((d[p] & 0xFF) << 8) | (d[p + 1] & 0xFF);
    }

    /** Reads a (possibly compressed) name at pos[0]; advances pos[0] past its in-place bytes. */
    private static List<String> readName(byte[] d, int len, int[] pos) throws Bad {
        List<String> labels = new ArrayList<String>();
        int p = pos[0];
        int end = -1;
        int jumps = 0;
        int nameLen = 0;
        while (true) {
            need(p + 1, len);
            int b = d[p] & 0xFF;
            if (b == 0) {
                p++;
                break;
            }
            int top = b & 0xC0;
            if (top == 0xC0) {
                need(p + 2, len);
                int target = ((b & 0x3F) << 8) | (d[p + 1] & 0xFF);
                if (end < 0) {
                    end = p + 2;
                }
                if (++jumps > MAX_JUMPS || target >= len) {
                    throw new Bad();
                }
                p = target;
            } else if (top != 0) {
                throw new Bad();
            } else {
                need(p + 1 + b, len);
                nameLen += b + 1;
                if (nameLen > MAX_NAME_LEN) {
                    throw new Bad();
                }
                labels.add(Utf8.decode(d, p + 1, b));
                p += 1 + b;
            }
        }
        pos[0] = end >= 0 ? end : p;
        return labels;
    }
}
