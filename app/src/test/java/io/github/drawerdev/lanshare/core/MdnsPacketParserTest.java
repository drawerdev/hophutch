// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import org.junit.Test;

public class MdnsPacketParserTest {

    private static void w16(ByteArrayOutputStream o, int v) {
        o.write((v >> 8) & 0xFF);
        o.write(v & 0xFF);
    }

    private static void w32(ByteArrayOutputStream o, int v) {
        w16(o, (v >>> 16) & 0xFFFF);
        w16(o, v & 0xFFFF);
    }

    private static void name(ByteArrayOutputStream o, String... labels) {
        for (String l : labels) {
            byte[] b = Utf8.encode(l);
            o.write(b.length);
            o.write(b, 0, b.length);
        }
        o.write(0);
    }

    private static void header(ByteArrayOutputStream o, int flags, int qd, int an, int ns, int ar) {
        w16(o, 0);
        w16(o, flags);
        w16(o, qd);
        w16(o, an);
        w16(o, ns);
        w16(o, ar);
    }

    private static byte[] bytes(ByteArrayOutputStream o) {
        return o.toByteArray();
    }

    /** Same layout as LiteMdnsDiscovery.sendAnnouncement (no compression). */
    private static byte[] announcement(String alias, int port, int[] ip) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        header(o, 0x8400, 0, 1, 0, 2);
        name(o, "_pockethop", "_tcp", "local");
        w16(o, 12);
        w16(o, 0x8001);
        w32(o, 120);
        ByteArrayOutputStream ptr = new ByteArrayOutputStream();
        name(ptr, alias, "_pockethop", "_tcp", "local");
        w16(o, ptr.size());
        o.write(bytes(ptr), 0, ptr.size());

        name(o, alias, "_pockethop", "_tcp", "local");
        w16(o, 33);
        w16(o, 0x8001);
        w32(o, 120);
        ByteArrayOutputStream srv = new ByteArrayOutputStream();
        w16(srv, 0);
        w16(srv, 0);
        w16(srv, port);
        name(srv, alias, "local");
        w16(o, srv.size());
        o.write(bytes(srv), 0, srv.size());

        name(o, alias, "local");
        w16(o, 1);
        w16(o, 0x8001);
        w32(o, 120);
        w16(o, 4);
        for (int b : ip) {
            o.write(b);
        }
        return bytes(o);
    }

    private static MdnsPacketParser.Result parse(byte[] b) {
        return MdnsPacketParser.parse(b, b.length);
    }

    @Test
    public void uncompressedAnnouncement() {
        MdnsPacketParser.Result r = parse(announcement("Pixel 7", 53317, new int[]{192, 168, 1, 23}));
        assertTrue(r.isResponse());
        assertEquals(1, r.getPeers().size());
        MdnsPacketParser.Peer p = r.getPeers().get(0);
        assertEquals("Pixel 7", p.alias);
        assertEquals(53317, p.port);
        assertEquals("192.168.1.23", p.ip);
    }

    @Test
    public void compressedResponseLikeMdnsResponder() {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        header(o, 0x8400, 0, 1, 0, 3);
        int svcOffset = o.size();
        name(o, "_pockethop", "_tcp", "local");
        w16(o, 12);
        w16(o, 0x8001);
        w32(o, 4500);
        // PTR rdata: label "SO-02J" + pointer to service name
        w16(o, 1 + 6 + 2);
        int instOffset = o.size();
        o.write(6);
        byte[] a = Utf8.encode("SO-02J");
        o.write(a, 0, a.length);
        o.write(0xC0 | (svcOffset >> 8));
        o.write(svcOffset & 0xFF);

        // SRV: name = pointer to instance
        o.write(0xC0 | (instOffset >> 8));
        o.write(instOffset & 0xFF);
        w16(o, 33);
        w16(o, 0x8001);
        w32(o, 120);
        ByteArrayOutputStream srv = new ByteArrayOutputStream();
        w16(srv, 0);
        w16(srv, 0);
        w16(srv, 8080);
        int hostOffsetInPacket = o.size() + 2 + 6; // rdlength + prio/weight/port
        name(srv, "Android", "local");
        w16(o, srv.size());
        o.write(bytes(srv), 0, srv.size());

        // TXT
        o.write(0xC0 | (instOffset >> 8));
        o.write(instOffset & 0xFF);
        w16(o, 16);
        w16(o, 0x8001);
        w32(o, 4500);
        w16(o, 1);
        o.write(0);

        // A: name = pointer to the SRV target
        o.write(0xC0 | (hostOffsetInPacket >> 8));
        o.write(hostOffsetInPacket & 0xFF);
        w16(o, 1);
        w16(o, 0x8001);
        w32(o, 120);
        w16(o, 4);
        o.write(10);
        o.write(0);
        o.write(0);
        o.write(5);

        MdnsPacketParser.Result r = parse(bytes(o));
        assertTrue(r.isResponse());
        assertEquals(1, r.getPeers().size());
        MdnsPacketParser.Peer p = r.getPeers().get(0);
        assertEquals("SO-02J", p.alias);
        assertEquals(8080, p.port);
        assertEquals("10.0.0.5", p.ip);
    }

    @Test
    public void japaneseAlias() {
        String alias = "スマホ.太郎";
        MdnsPacketParser.Result r = parse(announcement(alias, 9000, new int[]{172, 16, 0, 2}));
        assertEquals(1, r.getPeers().size());
        assertEquals(alias, r.getPeers().get(0).alias);
        assertEquals(9000, r.getPeers().get(0).port);
    }

    @Test
    public void srvOnlyAndMissingParts() {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        header(o, 0x8400, 0, 0, 0, 1);
        name(o, "abc", "_PocketHop", "_tcp", "local");
        w16(o, 33);
        w16(o, 1);
        w32(o, 120);
        ByteArrayOutputStream srv = new ByteArrayOutputStream();
        w16(srv, 0);
        w16(srv, 0);
        w16(srv, 1234);
        name(srv, "abc", "local");
        w16(o, srv.size());
        o.write(bytes(srv), 0, srv.size());
        MdnsPacketParser.Result r = parse(bytes(o));
        assertEquals(1, r.getPeers().size());
        assertEquals("abc", r.getPeers().get(0).alias);
        assertEquals(1234, r.getPeers().get(0).port);
        assertNull(r.getPeers().get(0).ip);
    }

    @Test
    public void brokenPacketsGiveEmpty() {
        assertTrue(MdnsPacketParser.parse(new byte[]{0, 0}, 2).getPeers().isEmpty());
        assertTrue(MdnsPacketParser.parse(null, 0).getPeers().isEmpty());

        byte[] ok = announcement("Pixel", 1, new int[]{1, 2, 3, 4});
        assertTrue(MdnsPacketParser.parse(ok, ok.length - 3).getPeers().isEmpty());
        assertTrue(MdnsPacketParser.parse(ok, 20).getPeers().isEmpty());

        // pointer loop: answer name points at itself
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        header(o, 0x8400, 0, 1, 0, 0);
        o.write(0xC0);
        o.write(12);
        w16(o, 12);
        w16(o, 1);
        w32(o, 1);
        w16(o, 0);
        assertTrue(parse(bytes(o)).getPeers().isEmpty());

        // pointer out of range
        o = new ByteArrayOutputStream();
        header(o, 0x8400, 0, 1, 0, 0);
        o.write(0xC3);
        o.write(0xFF);
        w16(o, 12);
        w16(o, 1);
        w32(o, 1);
        w16(o, 0);
        assertTrue(parse(bytes(o)).getPeers().isEmpty());
    }

    @Test
    public void queryIsNotResponse() {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        header(o, 0, 1, 0, 0, 0);
        name(o, "_pockethop", "_tcp", "local");
        w16(o, 12);
        w16(o, 1);
        MdnsPacketParser.Result r = parse(bytes(o));
        assertFalse(r.isResponse());
        assertTrue(r.getPeers().isEmpty());
    }
}
