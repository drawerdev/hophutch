// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import android.content.Context;
import android.net.wifi.WifiManager;
import io.github.drawerdev.lanshare.compat.ApiCompat;
import io.github.drawerdev.lanshare.compat.DiscoveryPort;
import io.github.drawerdev.lanshare.core.PeerNames;
import io.github.drawerdev.lanshare.core.Utf8;
import io.github.drawerdev.lanshare.transfer.SendFailures;
import io.github.drawerdev.lanshare.transfer.TransferItem;
import io.github.drawerdev.lanshare.transfer.TransferSession;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.util.List;
import java.util.UUID;

/**
 * Opt-in (default OFF) LocalSend v2 UDP 224.0.0.167:53317 multicast discovery and HTTP transfer adapter.
 */
public class LocalSendV2Compat {

    public static final String LOCALSEND_MULTICAST_IP = "224.0.0.167";
    public static final int LOCALSEND_PORT = 53317;

    private final Context context;
    private final String fingerprint;

    private volatile boolean isRunning = false;
    private MulticastSocket socket;
    private WifiManager.MulticastLock multicastLock;
    private Thread listenerThread;
    private Thread announcementThread;

    private String deviceAlias = PeerNames.DEFAULT_NAME;
    private int httpPort = 8080;

    public LocalSendV2Compat(Context context) {
        this.context = context.getApplicationContext();
        this.fingerprint = UUID.randomUUID().toString().replace("-", "");
    }

    public synchronized void start(final DiscoveryPort.DiscoveryCallback callback, String alias, int port) {
        if (isRunning) {
            return;
        }
        this.deviceAlias = alias != null && alias.length() > 0 ? alias : PeerNames.DEFAULT_NAME;
        this.httpPort = port;
        this.isRunning = true;

        acquireMulticastLock();

        listenerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    InetAddress group = InetAddress.getByName(LOCALSEND_MULTICAST_IP);
                    socket = new MulticastSocket(LOCALSEND_PORT);
                    socket.joinGroup(group);

                    byte[] buffer = new byte[2048];
                    while (isRunning && !socket.isClosed()) {
                        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                        socket.receive(packet);

                        if (packet.getLength() > 0) {
                            String message = Utf8.decode(packet.getData(), 0, packet.getLength());
                            handleIncomingAnnouncement(message, packet.getAddress(), callback);
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    isRunning = false;
                    closeSocketQuietly();
                    releaseMulticastLock();
                }
            }
        }, "LanShare-LocalSendV2Listener");
        listenerThread.setDaemon(true);
        listenerThread.start();

        announcementThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (isRunning) {
                    sendAnnouncement();
                    try {
                        Thread.sleep(15000);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        }, "LanShare-LocalSendV2Announcer");
        announcementThread.setDaemon(true);
        announcementThread.start();
    }

    public synchronized void stop() {
        isRunning = false;
        closeSocketQuietly();
        if (listenerThread != null) {
            listenerThread.interrupt();
            listenerThread = null;
        }
        if (announcementThread != null) {
            announcementThread.interrupt();
            announcementThread = null;
        }
        releaseMulticastLock();
    }

    public boolean isRunning() {
        return isRunning;
    }

    private void sendAnnouncement() {
        try {
            if (socket == null || socket.isClosed()) {
                return;
            }
            String primaryIp = LocalIpResolver.getPrimaryIp(context);
            if (!LocalIpResolver.isLanAddress(primaryIp)) {
                return;
            }

            String payload = "{\"alias\":\"" + escapeJson(deviceAlias)
                    + "\",\"version\":\"2.0\",\"deviceModel\":\"Android\",\"deviceType\":\"mobile\""
                    + ",\"fingerprint\":\"" + fingerprint + "\",\"port\":" + httpPort
                    + ",\"protocol\":\"http\",\"download\":true,\"announcement\":true}";

            byte[] data = Utf8.encode(payload);
            InetAddress group = InetAddress.getByName(LOCALSEND_MULTICAST_IP);
            DatagramPacket packet = new DatagramPacket(data, data.length, group, LOCALSEND_PORT);
            socket.send(packet);
        } catch (Throwable ignored) {
        }
    }

    private void handleIncomingAnnouncement(String json, InetAddress senderAddr, DiscoveryPort.DiscoveryCallback callback) {
        if (json == null || json.indexOf("\"fingerprint\"") < 0) {
            return;
        }
        try {
            String fp = extractJsonString(json, "fingerprint");
            if (fingerprint.equals(fp)) {
                return; // Ignore own announcement
            }

            String alias = extractJsonString(json, "alias");
            if (alias == null || alias.length() == 0) {
                alias = "LocalSend Device";
            }
            int port = extractJsonInt(json, "port", LOCALSEND_PORT);
            String ip = senderAddr != null ? senderAddr.getHostAddress() : "";

            if (ip != null && ip.length() > 0 && port > 0) {
                String peerId = "ls:" + ip + ":" + port;
                callback.onPeerFound(new DiscoveryPort.DiscoveredPeer(peerId, alias, ip, port, true));
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Sends files to a discovered LocalSend v2 peer over HTTP.
     *
     * @param session  transfer session
     * @param listener progress callback
     * @return true if successful
     */
    public boolean sendToPeer(TransferSession session, DirectHttpClient.StreamProgressListener listener) {
        if (session == null || session.getItems().isEmpty()) {
            return false;
        }
        boolean uploading = false;
        int lastStatus = 0;
        try {
            String targetIp = session.getRemoteAddress();
            int targetPort = 53317; // standard LocalSend port or extracted from peer
            int colon = targetIp.indexOf(':');
            if (colon > 0) {
                targetPort = Integer.parseInt(targetIp.substring(colon + 1));
                targetIp = targetIp.substring(0, colon);
            }

            // 1. Prepare-upload request
            StringBuilder reqJson = new StringBuilder(512);
            reqJson.append("{\"info\":{\"alias\":\"").append(escapeJson(deviceAlias))
                    .append("\",\"version\":\"2.0\",\"deviceModel\":\"Android\",\"deviceType\":\"mobile\"},\"files\":{");

            List<TransferItem> items = session.getItems();
            for (int i = 0; i < items.size(); i++) {
                TransferItem item = items.get(i);
                if (i > 0) reqJson.append(",");
                reqJson.append("\"").append(item.getId()).append("\":{")
                        .append("\"id\":\"").append(item.getId()).append("\",")
                        .append("\"fileName\":\"").append(escapeJson(item.getName())).append("\",")
                        .append("\"size\":").append(item.getSize()).append(",")
                        .append("\"fileType\":\"").append(escapeJson(item.getMimeType())).append("\",")
                        .append("\"sha256\":null,\"preview\":null}");
            }
            reqJson.append("}}");

            DirectHttpClient.HttpResponse resp = DirectHttpClient.sendPostJson(
                    targetIp, targetPort, "/api/localsend/v2/prepare-upload", reqJson.toString(), null, 60000,
                    listener instanceof DirectHttpClient.CancelSignal ? (DirectHttpClient.CancelSignal) listener : null);

            if (session.isFinished()) {
                return false;
            }
            if (resp.statusCode != 200) {
                int failure = SendFailures.failureForLocalSendPrepare(resp.statusCode);
                session.fail(SendFailures.stateFor(failure), failure,
                        "Remote peer rejected transfer (HTTP " + resp.statusCode + ")");
                return false;
            }

            String respBody = resp.getBodyString();
            String sessionId = extractJsonString(respBody, "sessionId");

            session.setState(TransferSession.STATE_TRANSFERRING);
            uploading = true;

            // 2. Upload each file
            for (int i = 0; i < items.size(); i++) {
                if (session.isFinished()) {
                    break;
                }
                session.setCurrentItemIndex(i);
                TransferItem item = items.get(i);
                item.setStatus(TransferItem.STATUS_TRANSFERRING);

                String fileToken = extractJsonString(respBody, item.getId());
                if (fileToken == null) {
                    fileToken = "";
                }

                String uploadPath = "/api/localsend/v2/upload?sessionId=" + (sessionId != null ? sessionId : "")
                        + "&fileId=" + item.getId() + "&token=" + fileToken;

                InputStream in = null;
                try {
                    in = ApiCompat.getStoragePort().openInputStream(context, item.getUriOrFile());
                    DirectHttpClient.HttpResponse uploadResp = DirectHttpClient.sendPostStream(
                            targetIp, targetPort, uploadPath, in, item.getSize(), item.getMimeType(), null, 60000, listener);

                    lastStatus = uploadResp.statusCode;
                    if (uploadResp.statusCode == 200) {
                        session.setItemProgress(i, item.getSize());
                        item.setStatus(TransferItem.STATUS_COMPLETED);
                    } else {
                        item.setStatus(TransferItem.STATUS_FAILED);
                        item.setError("Upload failed: HTTP " + uploadResp.statusCode);
                    }
                } catch (java.io.IOException e) {
                    if (session.getState() == TransferSession.STATE_CANCELLED) {
                        item.setStatus(TransferItem.STATUS_CANCELLED);
                        break;
                    }
                    throw e;
                } finally {
                    Utf8.closeQuietly(in);
                }
            }

            if (session.getState() != TransferSession.STATE_CANCELLED) {
                int failed = 0;
                for (int i = 0; i < items.size(); i++) {
                    if (items.get(i).getStatus() != TransferItem.STATUS_COMPLETED) {
                        failed++;
                    }
                }
                if (failed > 0) {
                    session.fail(TransferSession.STATE_ERROR,
                            SendFailures.failureForUpload(items.size() - failed, lastStatus),
                            failed + " of " + items.size() + " files failed");
                } else {
                    session.setState(TransferSession.STATE_COMPLETED);
                }
            }
            return true;
        } catch (Throwable t) {
            int failure = SendFailures.failureForException(t, uploading, session.getCompletedCount());
            session.fail(SendFailures.stateFor(failure), failure, t.getMessage());
            return false;
        }
    }

    private void acquireMulticastLock() {
        try {
            WifiManager wm = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                multicastLock = wm.createMulticastLock("LanShare:LocalSendLock");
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
                socket.leaveGroup(InetAddress.getByName(LOCALSEND_MULTICAST_IP));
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

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String extractJsonString(String json, String key) {
        if (json == null) return null;
        String pattern = "\"" + key + "\":\"";
        int start = json.indexOf(pattern);
        if (start < 0) return null;
        start += pattern.length();
        int end = json.indexOf("\"", start);
        if (end < 0) return null;
        return json.substring(start, end);
    }

    private static int extractJsonInt(String json, String key, int defaultValue) {
        if (json == null) return defaultValue;
        String pattern = "\"" + key + "\":";
        int start = json.indexOf(pattern);
        if (start < 0) return defaultValue;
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
}
