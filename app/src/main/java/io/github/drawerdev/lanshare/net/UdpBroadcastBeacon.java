// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import android.content.Context;
import io.github.drawerdev.lanshare.compat.DiscoveryPort;
import io.github.drawerdev.lanshare.core.BeaconMessage;
import io.github.drawerdev.lanshare.core.PeerNames;
import io.github.drawerdev.lanshare.core.Utf8;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.List;

/**
 * Directional UDP broadcast discovery beacon for LAN peer discovery across AP isolation.
 */
public class UdpBroadcastBeacon {

    public static final int DEFAULT_BEACON_PORT = 53318;
    private static final int BUFFER_SIZE = 1024;

    private final Context context;
    private final int beaconPort;
    private final String selfId;

    private volatile boolean isListening = false;
    private volatile boolean isBroadcasting = false;

    private DatagramSocket listenSocket;
    private Thread listenThread;
    private Thread broadcastThread;

    private String registeredName = PeerNames.DEFAULT_NAME;
    private int registeredPort = 8080;

    public UdpBroadcastBeacon(Context context, String selfId) {
        this(context, selfId, DEFAULT_BEACON_PORT);
    }

    public UdpBroadcastBeacon(Context context, String selfId, int beaconPort) {
        this.context = context.getApplicationContext();
        this.selfId = selfId;
        this.beaconPort = beaconPort;
    }

    public synchronized void startListening(final DiscoveryPort.DiscoveryCallback callback) {
        if (isListening) {
            return;
        }
        isListening = true;

        listenThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    listenSocket = new DatagramSocket(beaconPort);
                    listenSocket.setBroadcast(true);
                    byte[] buffer = new byte[BUFFER_SIZE];

                    while (isListening && !listenSocket.isClosed()) {
                        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                        listenSocket.receive(packet);

                        if (packet.getLength() > 0) {
                            String message = Utf8.decode(packet.getData(), 0, packet.getLength());
                            parseAndNotifyPeer(message, packet.getAddress(), callback);
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    isListening = false;
                    closeSocketQuietly(listenSocket);
                }
            }
        }, "LanShare-UdpBeaconListener");
        listenThread.setDaemon(true);
        listenThread.start();
    }

    public synchronized void stopListening() {
        isListening = false;
        closeSocketQuietly(listenSocket);
        if (listenThread != null) {
            listenThread.interrupt();
            listenThread = null;
        }
    }

    public synchronized void startBeaconing(String name, int port) {
        this.registeredName = name != null ? name : PeerNames.DEFAULT_NAME;
        this.registeredPort = port;

        if (isBroadcasting) {
            return;
        }
        isBroadcasting = true;

        broadcastThread = new Thread(new Runnable() {
            @Override
            public void run() {
                DatagramSocket sendSocket = null;
                try {
                    sendSocket = new DatagramSocket();
                    sendSocket.setBroadcast(true);

                    while (isBroadcasting) {
                        sendBeaconPacket(sendSocket);
                        try {
                            Thread.sleep(6000);
                        } catch (InterruptedException e) {
                            break;
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    isBroadcasting = false;
                    closeSocketQuietly(sendSocket);
                }
            }
        }, "LanShare-UdpBeaconSender");
        broadcastThread.setDaemon(true);
        broadcastThread.start();
    }

    public synchronized void stopBeaconing() {
        isBroadcasting = false;
        if (broadcastThread != null) {
            broadcastThread.interrupt();
            broadcastThread = null;
        }
    }

    private void sendBeaconPacket(DatagramSocket socket) {
        try {
            String primaryIp = LocalIpResolver.getPrimaryIp(context);
            String payload = BeaconMessage.build(selfId, registeredName, primaryIp, registeredPort);

            byte[] data = Utf8.encode(payload);
            List<InetAddress> broadcasts = LocalIpResolver.getBroadcastAddresses(context);

            for (int i = 0; i < broadcasts.size(); i++) {
                InetAddress bcast = broadcasts.get(i);
                try {
                    DatagramPacket packet = new DatagramPacket(data, data.length, bcast, beaconPort);
                    socket.send(packet);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void parseAndNotifyPeer(String json, InetAddress senderAddr, DiscoveryPort.DiscoveryCallback callback) {
        // Old name on purpose: how 1.0.0 and later find each other; never rename it
        if (json == null || !json.contains("\"pockethop\"")) {
            return;
        }
        try {
            String peerId = extractJsonString(json, "id");
            if (peerId == null || peerId.equals(selfId)) {
                return;
            }
            String name = extractJsonString(json, "name");
            String ip = extractJsonString(json, "ip");
            if (ip == null || ip.length() == 0 || "127.0.0.1".equals(ip)) {
                ip = senderAddr != null ? senderAddr.getHostAddress() : "";
            }
            int port = extractJsonInt(json, "port", 8080);

            if (ip != null && ip.length() > 0 && port > 0) {
                String fullId = ip + ":" + port;
                String displayName = name != null && name.length() > 0 ? name : PeerNames.DEFAULT_NAME;
                callback.onPeerFound(new DiscoveryPort.DiscoveredPeer(fullId, displayName, ip, port, false));
            }
        } catch (Throwable ignored) {
        }
    }

    private static String extractJsonString(String json, String key) {
        String pattern = "\"" + key + "\":\"";
        int start = json.indexOf(pattern);
        if (start < 0) {
            return null;
        }
        start += pattern.length();
        int end = json.indexOf("\"", start);
        if (end < 0) {
            return null;
        }
        return json.substring(start, end);
    }

    private static int extractJsonInt(String json, String key, int defaultValue) {
        String pattern = "\"" + key + "\":";
        int start = json.indexOf(pattern);
        if (start < 0) {
            return defaultValue;
        }
        start += pattern.length();
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '-')) {
            end++;
        }
        try {
            return Integer.parseInt(json.substring(start, end));
        } catch (Throwable t) {
            return defaultValue;
        }
    }

    private static void closeSocketQuietly(DatagramSocket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (Throwable ignored) {
            }
        }
    }
}
