// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import android.content.Context;
import android.net.wifi.WifiManager;
import io.github.drawerdev.lanshare.compat.DiscoveryPort;
import io.github.drawerdev.lanshare.core.MdnsPacketParser;
import io.github.drawerdev.lanshare.core.PeerNames;
import io.github.drawerdev.lanshare.core.Utf8;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;

/**
 * Pure Java lightweight UDP MulticastSocket (224.0.0.251:5353) mDNS advertiser and querier.
 * Zero external libraries (replaces JmDNS on API 9–15).
 */
public class LiteMdnsDiscovery {

    private static final String MDNS_GROUP = "224.0.0.251";
    private static final int MDNS_PORT = 5353;
    // Old name on purpose: how 1.0.0 and later find each other; never rename it
    private static final String SERVICE_NAME = "_pockethop._tcp.local.";

    private final Context context;
    private final String selfId;

    private volatile boolean isRunning = false;
    private MulticastSocket socket;
    private WifiManager.MulticastLock multicastLock;
    private Thread listenerThread;
    private Thread querierThread;

    private String registeredAlias = PeerNames.DEFAULT_NAME;
    private int registeredPort = 8080;
    private boolean isRegistered = false;

    public LiteMdnsDiscovery(Context context, String selfId) {
        this.context = context.getApplicationContext();
        this.selfId = selfId;
    }

    public synchronized void start(final DiscoveryPort.DiscoveryCallback callback) {
        if (isRunning) {
            return;
        }
        isRunning = true;

        acquireMulticastLock();

        listenerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    InetAddress group = InetAddress.getByName(MDNS_GROUP);
                    socket = new MulticastSocket(MDNS_PORT);
                    try {
                        socket.setTimeToLive(255);
                    } catch (Throwable ignored) {
                    }
                    socket.joinGroup(group);

                    byte[] buffer = new byte[2048];
                    while (isRunning && !socket.isClosed()) {
                        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                        socket.receive(packet);

                        if (packet.getLength() > 12) {
                            handlePacket(packet.getData(), packet.getLength(), packet.getAddress(), callback);
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    isRunning = false;
                    closeSocketQuietly();
                    releaseMulticastLock();
                }
            }
        }, "LanShare-LiteMdnsListener");
        listenerThread.setDaemon(true);
        listenerThread.start();

        querierThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (isRunning) {
                    sendQuery();
                    try {
                        Thread.sleep(10000);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        }, "LanShare-LiteMdnsQuerier");
        querierThread.setDaemon(true);
        querierThread.start();
    }

    public synchronized void stop() {
        isRunning = false;
        closeSocketQuietly();
        if (listenerThread != null) {
            listenerThread.interrupt();
            listenerThread = null;
        }
        if (querierThread != null) {
            querierThread.interrupt();
            querierThread = null;
        }
        releaseMulticastLock();
    }

    public synchronized void registerService(String alias, int port) {
        this.registeredAlias = alias != null && alias.length() > 0 ? alias : PeerNames.DEFAULT_NAME;
        this.registeredPort = port;
        this.isRegistered = true;
        sendAnnouncement();
    }

    public synchronized void unregisterService() {
        this.isRegistered = false;
    }

    private void sendQuery() {
        try {
            if (socket == null || socket.isClosed()) {
                return;
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DataOutputStream dos = new DataOutputStream(baos);

            // DNS Header: ID=0, Flags=0x0000 (standard query), QDCOUNT=1, ANCOUNT=0, NSCOUNT=0, ARCOUNT=0
            dos.writeShort(0);
            dos.writeShort(0);
            dos.writeShort(1);
            dos.writeShort(0);
            dos.writeShort(0);
            dos.writeShort(0);

            // Question: _pockethop._tcp.local.
            writeDnsName(dos, SERVICE_NAME);
            dos.writeShort(12); // PTR
            dos.writeShort(1);  // IN class

            byte[] queryBytes = baos.toByteArray();
            InetAddress group = InetAddress.getByName(MDNS_GROUP);
            DatagramPacket packet = new DatagramPacket(queryBytes, queryBytes.length, group, MDNS_PORT);
            socket.send(packet);
        } catch (Throwable ignored) {
        }
    }

    private void sendAnnouncement() {
        if (!isRegistered) {
            return;
        }
        try {
            if (socket == null || socket.isClosed()) {
                return;
            }
            String primaryIp = LocalIpResolver.getPrimaryIp(context);
            if (!LocalIpResolver.isLanAddress(primaryIp)) {
                return;
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DataOutputStream dos = new DataOutputStream(baos);

            // DNS Header: ID=0, Flags=0x8400 (Authoritative Response), QDCOUNT=0, ANCOUNT=1, NSCOUNT=0, ARCOUNT=2
            dos.writeShort(0);
            dos.writeShort(0x8400);
            dos.writeShort(0);
            dos.writeShort(1);
            dos.writeShort(0);
            dos.writeShort(2);

            String instanceName = registeredAlias + "." + SERVICE_NAME;

            // Answer 1: PTR
            writeDnsName(dos, SERVICE_NAME);
            dos.writeShort(12); // PTR
            dos.writeShort(0x8001); // IN class + cache-flush
            dos.writeInt(120); // TTL 120s

            ByteArrayOutputStream ptrData = new ByteArrayOutputStream();
            DataOutputStream ptrDos = new DataOutputStream(ptrData);
            writeDnsName(ptrDos, instanceName);
            byte[] ptrBytes = ptrData.toByteArray();
            dos.writeShort(ptrBytes.length);
            dos.write(ptrBytes);

            // Additional 1: SRV
            writeDnsName(dos, instanceName);
            dos.writeShort(33); // SRV
            dos.writeShort(0x8001);
            dos.writeInt(120);
            ByteArrayOutputStream srvData = new ByteArrayOutputStream();
            DataOutputStream srvDos = new DataOutputStream(srvData);
            srvDos.writeShort(0); // priority
            srvDos.writeShort(0); // weight
            srvDos.writeShort(registeredPort); // port
            writeDnsName(srvDos, registeredAlias + ".local.");
            byte[] srvBytes = srvData.toByteArray();
            dos.writeShort(srvBytes.length);
            dos.write(srvBytes);

            // Additional 2: A record
            writeDnsName(dos, registeredAlias + ".local.");
            dos.writeShort(1); // A
            dos.writeShort(0x8001);
            dos.writeInt(120);
            dos.writeShort(4); // RDLENGTH 4 bytes
            InetAddress ipAddr = InetAddress.getByName(primaryIp);
            dos.write(ipAddr.getAddress());

            byte[] responseBytes = baos.toByteArray();
            InetAddress group = InetAddress.getByName(MDNS_GROUP);
            DatagramPacket packet = new DatagramPacket(responseBytes, responseBytes.length, group, MDNS_PORT);
            socket.send(packet);
        } catch (Throwable ignored) {
        }
    }

    private void handlePacket(byte[] data, int length, InetAddress senderAddr, DiscoveryPort.DiscoveryCallback callback) {
        try {
            MdnsPacketParser.Result result = MdnsPacketParser.parse(data, length);
            if (!result.isResponse()) {
                // Incoming Query: reply with our announcement if registered
                String packetStr = Utf8.decode(data, 0, length);
                if (isRegistered && packetStr.contains("_pockethop")) {
                    sendAnnouncement();
                }
                return;
            }
            if (result.getPeers().isEmpty()) {
                return;
            }
            String senderIp = senderAddr != null ? senderAddr.getHostAddress() : "";
            String primaryIp = LocalIpResolver.getPrimaryIp(context);
            if (senderIp.equals(primaryIp) || "127.0.0.1".equals(senderIp)) {
                return;
            }
            for (MdnsPacketParser.Peer p : result.getPeers()) {
                String ip = p.ip != null ? p.ip : senderIp;
                if (ip.equals(primaryIp) || "127.0.0.1".equals(ip)) {
                    continue;
                }
                int port = p.port > 0 ? p.port : 8080;
                callback.onPeerFound(new DiscoveryPort.DiscoveredPeer(ip + ":" + port, p.alias, ip, port, false));
            }
        } catch (Throwable ignored) {
        }
    }

    private static void writeDnsName(DataOutputStream dos, String name) throws Exception {
        String[] labels = name.split("\\.");
        for (int i = 0; i < labels.length; i++) {
            if (labels[i].length() > 0) {
                byte[] labelBytes = Utf8.encode(labels[i]);
                dos.writeByte(labelBytes.length);
                dos.write(labelBytes);
            }
        }
        dos.writeByte(0); // Root label null terminator
    }

    private void acquireMulticastLock() {
        try {
            WifiManager wm = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                multicastLock = wm.createMulticastLock("LanShare:LiteMdns");
                multicastLock.setReferenceCounted(true);
                multicastLock.acquire();
            }
        } catch (Throwable ignored) {
        }
    }

    private void releaseMulticastLock() {
        try {
            if (multicastLock != null && multicastLock.isHeld()) {
                multicastLock.release();
            }
        } catch (Throwable ignored) {
        } finally {
            multicastLock = null;
        }
    }

    private void closeSocketQuietly() {
        if (socket != null) {
            try {
                socket.leaveGroup(InetAddress.getByName(MDNS_GROUP));
            } catch (Throwable ignored) {
            }
            try {
                socket.close();
            } catch (Throwable ignored) {
            } finally {
                socket = null;
            }
        }
    }
}
