// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.compat.ApiCompat;
import io.github.drawerdev.lanshare.compat.DiscoveryPort;
import io.github.drawerdev.lanshare.core.SubnetScanPlan;
import io.github.drawerdev.lanshare.core.ConsentQueue;
import io.github.drawerdev.lanshare.core.JsonMini;
import io.github.drawerdev.lanshare.core.LinkPolicy;
import io.github.drawerdev.lanshare.core.TlsSupport;
import io.github.drawerdev.lanshare.core.PeerNames;
import io.github.drawerdev.lanshare.core.Utf8;
import io.github.drawerdev.lanshare.net.DirectHttpClient;
import io.github.drawerdev.lanshare.net.HttpPortalServer;
import io.github.drawerdev.lanshare.net.LocalIpResolver;
import io.github.drawerdev.lanshare.net.LocalSendV2Compat;
import io.github.drawerdev.lanshare.net.PeerLink;
import io.github.drawerdev.lanshare.net.SubnetScanner;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Central transfer orchestration engine managing HttpPortalServer, Discovery,
 * active sessions, shared items, idle auto-stop timer, and peer transfers.
 */
public class TransferEngine {

    public interface ServerStateListener {
        void onServerStarted(String ip, int port);
        void onServerStopped();
    }

    public interface PeerDiscoveryListener {
        void onPeersUpdated(List<DiscoveryPort.DiscoveredPeer> peers);
    }

    /** Called on the UI thread whenever the head or the number of waiting requests changes. */
    public interface ConsentListener {
        void onConsentChanged();
    }

    public interface TransferProgressListener {
        void onProgress(TransferSession session);
    }

    public interface SharedFilesListener {
        void onSharedFilesChanged(List<TransferItem> items);
    }

    private static final int MAX_VISIBLE_SESSIONS = 30;
    private static final long PROGRESS_INTERVAL_MS = 200L;
    private static final long NOTIFICATION_INTERVAL_MS = 1000L;
    private static final long NOTICE_REPEAT_MS = 1500L;
    private static final long STALL_CHECK_MS = 5000L;
    private static final long STALL_TIMEOUT_MS = 60000L;
    private static final long LOCALSEND_WAIT_MS = 60000L;

    private static final int NOTICE_NONE = 0;
    private static final int NOTICE_SERVER = 1;
    private static final int NOTICE_SENDING = 2;
    private static final int NOTICE_RECEIVING = 3;
    private static final int NOTICE_WAITING = 4;

    private static volatile TransferEngine instance;

    public static TransferEngine getInstance(Context context) {
        if (instance == null) {
            synchronized (TransferEngine.class) {
                if (instance == null) {
                    instance = new TransferEngine(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private final Context context;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService workerExecutor = Executors.newCachedThreadPool();

    private final HttpPortalServer httpServer;
    private final DiscoveryPort discoveryPort;
    private final LocalSendV2Compat localSendCompat;

    private final List<TransferItem> sharedItems = new ArrayList<TransferItem>();
    private boolean offering; // guarded by this
    private final List<DiscoveryPort.DiscoveredPeer> discoveredPeers = new ArrayList<DiscoveryPort.DiscoveredPeer>();
    // Newest first. Guarded by itself, as are sendPeers and runningSends.
    private final List<TransferSession> visibleSessions = new ArrayList<TransferSession>();
    private final Map<TransferSession, DiscoveryPort.DiscoveredPeer> sendPeers =
            new HashMap<TransferSession, DiscoveryPort.DiscoveredPeer>();
    private final List<TransferSession> runningSends = new ArrayList<TransferSession>();
    // Last delivered {state, time} per session. Guarded by itself.
    private final Map<TransferSession, long[]> lastProgress = new HashMap<TransferSession, long[]>();

    // Foreground notification, guarded by this
    private int noticeKind = NOTICE_NONE;
    private String noticeText;
    private long noticeTimeMs;
    private boolean stallCheckScheduled = false; // UI thread only

    private ServerStateListener serverStateListener;
    private PeerDiscoveryListener peerDiscoveryListener;
    private ConsentListener consentListener;
    private TransferProgressListener transferProgressListener;
    private SharedFilesListener sharedFilesListener;

    private final ConsentQueue<ConsentRequest> consentQueue = new ConsentQueue<ConsentRequest>();
    private final ConsentNotifier consentNotifier;
    private volatile boolean consentUiInFront = false;
    private ConsentQueue.Entry<ConsentRequest> notifiedConsent;

    private final SubnetScanner subnetScanner = new SubnetScanner();
    private int serverPort = 8080;
    private boolean localSendEnabled = false;
    private long idleTimeoutMs = 10 * 60 * 1000L; // 10 minutes default (0 = disabled)
    private volatile long lastActivityTimeMs = System.currentTimeMillis();
    private Thread idleCheckThread;

    public TransferEngine(final Context context) {
        this.context = context.getApplicationContext();
        this.discoveryPort = ApiCompat.getDiscoveryPort();
        this.localSendCompat = new LocalSendV2Compat(context);
        this.consentNotifier = new ConsentNotifier(this.context);
        this.consentQueue.setListener(new ConsentQueue.Listener() {
            @Override
            public void onConsentChanged() {
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        refreshConsent();
                    }
                });
            }
        });

        this.httpServer = new HttpPortalServer(context, new HttpPortalServer.ServerListener() {
            @Override
            public void onServerStarted(final String ip, final int port) {
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (serverStateListener != null) {
                            serverStateListener.onServerStarted(ip, port);
                        }
                    }
                });
            }

            @Override
            public void onServerStopped() {
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (serverStateListener != null) {
                            serverStateListener.onServerStopped();
                        }
                    }
                });
            }

            @Override
            public void onClientActivity() {
                lastActivityTimeMs = System.currentTimeMillis();
            }

            @Override
            public ConsentQueue.Result onRequestConsent(ConsentRequest request, ConsentQueue.PeerCheck check) {
                lastActivityTimeMs = System.currentTimeMillis();
                ConsentQueue.Result result = consentQueue.ask(request.getRemoteAddress(),
                        request.getContentKey(), request, check);
                if (result == ConsentQueue.Result.APPROVED) {
                    addVisibleSession(request.getSession());
                    if (request.isText()) {
                        // Already complete: nothing else would report it to the screen
                        notifyProgress(request.getSession());
                    }
                }
                return result;
            }

            @Override
            public void onTransferProgress(TransferSession session) {
                notifyProgress(session);
            }
        });
    }

    /** Returns false when the server could not be started. */
    public synchronized boolean start(int port) {
        if (!httpServer.isRunning()) {
            this.serverPort = port;
        }
        try {
            httpServer.start(port);
            discoveryPort.registerService(context, serverPort, httpServer.getDeviceAlias());
            startDiscovery();
            startIdleCheck();
            noticeKind = NOTICE_NONE; // send START again
            updateForeground();
            return true;
        } catch (Throwable t) {
            stop();
            return false;
        }
    }

    /** The port in use while running, otherwise the last one asked for. */
    public int getServerPort() {
        return httpServer.isRunning() ? httpServer.getBoundPort() : serverPort;
    }

    public synchronized void stop() {
        httpServer.stop();
        discoveryPort.unregisterService();
        stopDiscovery();
        stopIdleCheck();
        if (hasActiveTransfer()) {
            updateForeground(); // a send goes on: keep the service
        } else {
            noticeKind = NOTICE_NONE;
            TransferForegroundService.stop(context);
        }
    }

    public boolean isRunning() {
        return httpServer.isRunning();
    }

    public String getPrimaryIp() {
        return LocalIpResolver.getPrimaryIp(context);
    }

    public boolean isVpnActive() {
        return ApiCompat.getNetworkIpPort().isVpnActive(context);
    }

    public List<String> getAllCandidateIps() {
        return LocalIpResolver.getAllCandidateIps(context);
    }

    public List<String> getTetherAddresses() {
        return LocalIpResolver.getTetherAddresses(context);
    }

    /** The networks changed: announce again with the addresses of now. The server goes on. */
    public void announceAgain() {
        if (isRunning()) {
            discoveryPort.registerService(context, serverPort, httpServer.getDeviceAlias());
        }
    }

    /** Fingerprint of this device's encrypted port, or null when it has none. */
    public String getTlsFingerprint() {
        return httpServer.getTlsFingerprint();
    }

    public String getPin() {
        return httpServer.getCurrentPin();
    }

    public void regeneratePin() {
        httpServer.regeneratePin();
        if (isRunning()) {
            discoveryPort.registerService(context, serverPort, httpServer.getDeviceAlias());
        }
    }

    public boolean isPinRequired() {
        return httpServer.isPinRequired();
    }

    public void setPinRequired(boolean required) {
        httpServer.setPinRequired(required);
    }

    public String getDeviceAlias() {
        return httpServer.getDeviceAlias();
    }

    public void setDeviceAlias(String alias) {
        httpServer.setDeviceAlias(alias);
        if (isRunning()) {
            discoveryPort.registerService(context, serverPort, alias);
        }
    }

    public boolean isLocalSendEnabled() {
        return localSendEnabled;
    }

    public synchronized void setLocalSendEnabled(boolean enabled) {
        this.localSendEnabled = enabled;
        if (isRunning()) {
            if (enabled) {
                localSendCompat.start(createDiscoveryCallback(), httpServer.getDeviceAlias(), serverPort);
            } else {
                localSendCompat.stop();
            }
        }
    }

    public long getIdleTimeoutMinutes() {
        return idleTimeoutMs / 60000L;
    }

    public void setIdleTimeoutMinutes(int minutes) {
        this.idleTimeoutMs = minutes * 60000L;
    }

    // Shared Items Management
    public synchronized List<TransferItem> getSharedItems() {
        return new ArrayList<TransferItem>(sharedItems);
    }

    public synchronized void addSharedItem(TransferItem item) {
        if (item != null) {
            if (item.getSize() < 0) {
                long measured = measureItemSize(item);
                if (measured >= 0) {
                    item.setSize(measured);
                }
            }
            TransferItem.addOrReplace(sharedItems, item);
            publishSharedItems();
            notifySharedItemsChanged();
        }
    }

    public synchronized void removeSharedItem(String id) {
        if (id == null) return;
        Iterator<TransferItem> it = sharedItems.iterator();
        while (it.hasNext()) {
            if (id.equals(it.next().getId())) {
                it.remove();
                break;
            }
        }
        publishSharedItems();
        notifySharedItemsChanged();
    }

    public synchronized void clearSharedItems() {
        sharedItems.clear();
        publishSharedItems();
        notifySharedItemsChanged();
    }

    /** The chosen items can be fetched from the browser only while offering. */
    public synchronized void setOffering(boolean value) {
        offering = value;
        publishSharedItems();
    }

    private synchronized void publishSharedItems() {
        httpServer.setSharedItems(offering ? sharedItems : new ArrayList<TransferItem>());
    }

    private void notifySharedItemsChanged() {
        final List<TransferItem> snapshot = getSharedItems();
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (sharedFilesListener != null) {
                    sharedFilesListener.onSharedFilesChanged(snapshot);
                }
            }
        });
    }

    // Discovery
    public synchronized void startDiscovery() {
        discoveryPort.startDiscovery(context, createDiscoveryCallback());
        if (localSendEnabled) {
            localSendCompat.start(createDiscoveryCallback(), httpServer.getDeviceAlias(), serverPort);
        }
        subnetScanner.start(getAllCandidateIps(), serverPort > 0 ? serverPort : 8080, createDiscoveryCallback());
    }

    public synchronized void stopDiscovery() {
        discoveryPort.stopDiscovery();
        subnetScanner.stop();
        localSendCompat.stop();
        synchronized (discoveredPeers) {
            discoveredPeers.clear();
        }
        notifyPeersUpdated();
    }

    private DiscoveryPort.DiscoveryCallback createDiscoveryCallback() {
        return new DiscoveryPort.DiscoveryCallback() {
            @Override
            public void onPeerFound(DiscoveryPort.DiscoveredPeer newPeer) {
                // Some ways of searching also find this device
                if (newPeer == null || SubnetScanPlan.isOwnAddress(newPeer.ip, getAllCandidateIps())) {
                    return;
                }
                DiscoveryPort.DiscoveredPeer peer = newPeer;
                synchronized (discoveredPeers) {
                    int idx = discoveredPeers.indexOf(peer);
                    if (idx >= 0) {
                        DiscoveryPort.DiscoveredPeer old = discoveredPeers.get(idx);
                        peer = named(peer, PeerNames.choose(old.name, peer.name));
                        discoveredPeers.set(idx, peer);
                    } else {
                        discoveredPeers.add(named(peer, peer.name));
                    }
                }
                notifyPeersUpdated();
            }

            @Override
            public void onPeerLost(String peerId) {
                synchronized (discoveredPeers) {
                    Iterator<DiscoveryPort.DiscoveredPeer> it = discoveredPeers.iterator();
                    while (it.hasNext()) {
                        DiscoveryPort.DiscoveredPeer p = it.next();
                        // The lost name is the raw one; the list holds the shown one
                        if (p.id.equals(peerId) || p.name.equals(PeerNames.display(peerId))) {
                            it.remove();
                            break;
                        }
                    }
                }
                notifyPeersUpdated();
            }
        };
    }

    private static DiscoveryPort.DiscoveredPeer named(DiscoveryPort.DiscoveredPeer peer, String name) {
        String shown = PeerNames.display(name);
        if (shown.equals(peer.name)) {
            return peer;
        }
        return new DiscoveryPort.DiscoveredPeer(peer.id, shown, peer.ip, peer.port, peer.isLocalSend);
    }

    private void notifyPeersUpdated() {
        final List<DiscoveryPort.DiscoveredPeer> snapshot;
        synchronized (discoveredPeers) {
            snapshot = new ArrayList<DiscoveryPort.DiscoveredPeer>(discoveredPeers);
        }
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (peerDiscoveryListener != null) {
                    peerDiscoveryListener.onPeersUpdated(snapshot);
                }
            }
        });
    }

    public List<DiscoveryPort.DiscoveredPeer> getDiscoveredPeers() {
        synchronized (discoveredPeers) {
            return new ArrayList<DiscoveryPort.DiscoveredPeer>(discoveredPeers);
        }
    }

    // Sending Files to Discovered Peer

    /** Returns the new session, or null when there is nothing to send. */
    public TransferSession sendFilesToPeer(DiscoveryPort.DiscoveredPeer peer, List<TransferItem> items) {
        return sendFilesToPeer(peer, items, false);
    }

    /**
     * @param allowPlain the user chose to send this once without encryption; a peer known from its
     *                   QR code is not affected
     */
    public TransferSession sendFilesToPeer(final DiscoveryPort.DiscoveredPeer peer, final List<TransferItem> items,
            final boolean allowPlain) {
        if (peer == null || items == null || items.isEmpty()) {
            return null;
        }

        // Copies, so a cancelled send still running cannot disturb the progress of a new one
        List<TransferItem> copies = new ArrayList<TransferItem>();
        for (int i = 0; i < items.size(); i++) {
            copies.add(items.get(i).copyForSending());
        }
        final TransferSession session = new TransferSession(peer.ip + ":" + peer.port, peer.name, false, copies);
        synchronized (visibleSessions) {
            sendPeers.put(session, peer);
            runningSends.add(session);
        }
        addVisibleSession(session);
        lastActivityTimeMs = System.currentTimeMillis();
        updateForeground();

        workerExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    executeSendToPeer(peer, session, allowPlain);
                } finally {
                    synchronized (visibleSessions) {
                        runningSends.remove(session);
                    }
                    notifyProgress(session);
                }
            }
        });
        return session;
    }

    private void executeSendToPeer(final DiscoveryPort.DiscoveredPeer peer, final TransferSession session,
            boolean allowPlain) {
        // Pre-measure any items with unknown size (e.g. Content URIs) so Content-Length is never 0 or -1
        for (int i = 0; i < session.getItems().size(); i++) {
            TransferItem item = session.getItems().get(i);
            if (item.getSize() < 0) {
                long measured = measureItemSize(item);
                if (measured >= 0) {
                    item.setSize(measured);
                }
            }
        }
        if (session.isFinished()) {
            return;
        }

        if (peer.isLocalSend) {
            session.setLink(TransferSession.LINK_PLAIN);
            session.startWaiting(LOCALSEND_WAIT_MS);
            notifyProgress(session);
            localSendCompat.sendToPeer(session, new SendProgressListener(session));
            return;
        }

        // HopHutch P2P protocol
        boolean uploading = false;
        LinkPolicy.Mode mode = null;
        PeerLink link = null;
        try {
            session.startWaiting(ConsentQueue.TOTAL_WAIT_MS);
            session.setState(TransferSession.STATE_WAITING_APPROVAL);
            notifyProgress(session);

            // 1. Prepare request
            JsonMini.JsonArray filesArr = JsonMini.array();
            for (int i = 0; i < session.getItems().size(); i++) {
                TransferItem item = session.getItems().get(i);
                filesArr.add(JsonMini.object()
                        .putVal("name", item.getName())
                        .putVal("size", item.getSize())
                        .putVal("mimeType", item.getMimeType()));
            }

            JsonMini.JsonObject prepObj = JsonMini.object()
                    .putVal("alias", httpServer.getDeviceAlias())
                    .putVal("files", filesArr);

            // Comes before any PeerLink: on old versions it also fixes the random number generator
            boolean selfSupported = TlsSupport.isUsable(Build.VERSION.SDK_INT, Build.VERSION.RELEASE);
            SendRoute route;
            try {
                route = SendRoute.choose(selfSupported, peer.fingerprint, allowPlain, new SendRoute.TlsPortQuery() {
                    @Override
                    public int read() throws IOException {
                        return DirectHttpClient.readTlsPort(peer.ip, peer.port);
                    }
                });
            } catch (IOException e) {
                // No answer is not "no encryption": nothing is sent
                session.fail(TransferSession.STATE_ERROR, TransferSession.FAIL_UNREACHABLE, e.getMessage());
                return;
            }
            if (session.isFinished()) {
                return; // cancelled while asking
            }
            mode = route.mode;
            if (mode == LinkPolicy.Mode.REFUSE) {
                session.fail(TransferSession.STATE_ERROR, TransferSession.FAIL_PEER_UNVERIFIED,
                        "The peer does not offer encryption");
                return;
            }
            link = route.open(peer.ip, peer.port, peer.fingerprint, session, new Runnable() {
                @Override
                public void run() {
                    notifyProgress(session);
                }
            });

            DirectHttpClient.HttpResponse prepResp = link.postJson("/api/p2p/prepare", JsonMini.toJson(prepObj),
                    null, 60000, new SendProgressListener(session));

            if (session.isFinished()) {
                return; // cancelled while waiting
            }

            if (prepResp.statusCode != 200) {
                int failure = SendFailures.failureForPrepare(prepResp.statusCode, "");
                session.fail(SendFailures.stateFor(failure), failure,
                        "Remote peer rejected transfer (HTTP " + prepResp.statusCode + ")");
                return;
            }

            JsonMini.JsonObject prepResult = JsonMini.parseObject(prepResp.getBodyString());
            if (!prepResult.getBoolean("accepted", false)) {
                String why = prepResult.getString("result", "");
                String message;
                if ("declined".equals(why)) {
                    message = context.getString(R.string.peer_declined);
                } else if ("timeout".equals(why)) {
                    message = context.getString(R.string.peer_no_answer);
                } else if ("busy".equals(why)) {
                    message = context.getString(R.string.peer_busy);
                } else {
                    message = prepResult.getString("reason", "Rejected");
                }
                session.fail(TransferSession.STATE_REJECTED,
                        SendFailures.failureForPrepare(prepResp.statusCode, why), message);
                return;
            }

            String token = prepResult.getString("token", "");
            session.setState(TransferSession.STATE_TRANSFERRING);
            notifyProgress(session);
            uploading = true;

            // 2. Stream each file
            int lastStatus = 0;
            List<TransferItem> items = session.getItems();
            for (int i = 0; i < items.size(); i++) {
                if (session.isFinished()) {
                    break;
                }
                session.setCurrentItemIndex(i);
                final TransferItem item = items.get(i);
                item.setStatus(TransferItem.STATUS_TRANSFERRING);

                String path = "/api/upload-raw?name=" + Utf8.urlEncode(item.getName())
                        + "&size=" + item.getSize() + "&token=" + token;

                InputStream in = null;
                try {
                    in = ApiCompat.getStoragePort().openInputStream(context, item.getUriOrFile());
                    DirectHttpClient.HttpResponse uploadResp = link.postStream(path, in, item.getSize(),
                            item.getMimeType(), null, 60000, new SendProgressListener(session));

                    lastStatus = uploadResp.statusCode;
                    if (uploadResp.statusCode == 200) {
                        session.setItemProgress(i, item.getSize());
                        item.setStatus(TransferItem.STATUS_COMPLETED);
                    } else {
                        item.setStatus(TransferItem.STATUS_FAILED);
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

            int completed = session.getCompletedCount();
            if (completed < items.size()) {
                session.fail(TransferSession.STATE_ERROR,
                        SendFailures.failureForUpload(completed, lastStatus),
                        (items.size() - completed) + " of " + items.size() + " files failed");
            } else {
                session.setState(TransferSession.STATE_COMPLETED);
            }
        } catch (Throwable t) {
            int failure = SendFailures.failureForException(t, uploading, session.getCompletedCount(), mode);
            session.fail(SendFailures.stateFor(failure), failure, t.getMessage());
        } finally {
            Utf8.closeQuietly(link);
        }
    }

    /** Progress callback for uploads; also lets the HTTP client stop when the session is cancelled. */
    private final class SendProgressListener implements DirectHttpClient.StreamProgressListener, DirectHttpClient.CancelSignal {
        private final TransferSession session;

        SendProgressListener(TransferSession session) {
            this.session = session;
        }

        @Override
        public void onBytesSent(long bytesSent, long totalBytes) {
            session.updateProgress(bytesSent);
            notifyProgress(session);
        }

        @Override
        public boolean isCancelled() {
            return session.getState() == TransferSession.STATE_CANCELLED;
        }
    }

    /** At most one delivery per session every 200 ms; state changes and the end always get through. */
    private void notifyProgress(final TransferSession session) {
        lastActivityTimeMs = System.currentTimeMillis();
        // A change of the connection shown is delivered like a change of state
        int state = session.getState() * 10 + session.getLink();
        long now = System.nanoTime() / 1000000L;
        synchronized (lastProgress) {
            long[] last = lastProgress.get(session);
            if (last != null && last[0] == state && !session.isFinished() && now - last[1] < PROGRESS_INTERVAL_MS) {
                return;
            }
            if (session.isFinished()) {
                lastProgress.remove(session);
            } else {
                lastProgress.put(session, new long[]{state, now});
            }
        }
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (transferProgressListener != null) {
                    transferProgressListener.onProgress(session);
                }
                scheduleStallCheck();
                updateForeground();
            }
        });
    }

    // Visible sessions

    /** Newest first. */
    public List<TransferSession> getVisibleSessions() {
        synchronized (visibleSessions) {
            return new ArrayList<TransferSession>(visibleSessions);
        }
    }

    private void addVisibleSession(TransferSession session) {
        synchronized (visibleSessions) {
            visibleSessions.add(0, session);
            for (int i = visibleSessions.size() - 1;
                    i >= 0 && visibleSessions.size() > MAX_VISIBLE_SESSIONS; i--) {
                if (visibleSessions.get(i).isFinished()) {
                    sendPeers.remove(visibleSessions.remove(i));
                }
            }
        }
    }

    public void dismissSession(TransferSession session) {
        synchronized (visibleSessions) {
            visibleSessions.remove(session);
            sendPeers.remove(session);
        }
    }

    public void cancelSession(TransferSession session) {
        if (session == null) {
            return;
        }
        if (session.isIncoming()) {
            httpServer.cancelIncoming(session);
        } else {
            session.cancel();
        }
        notifyProgress(session);
    }

    /** The peer an outgoing session was sent to, or null. */
    public DiscoveryPort.DiscoveredPeer getPeer(TransferSession session) {
        synchronized (visibleSessions) {
            return sendPeers.get(session);
        }
    }

    public boolean hasActiveTransfer() {
        synchronized (visibleSessions) {
            for (int i = 0; i < runningSends.size(); i++) {
                if (!runningSends.get(i).isFinished()) {
                    return true;
                }
            }
        }
        return httpServer.hasActiveIncoming();
    }

    public int getConsentSecondsLeft(ConsentQueue.Entry<ConsentRequest> entry) {
        return entry == null ? 0 : (int) ((entry.remainingMs() + 999L) / 1000L);
    }

    // UI thread
    private void scheduleStallCheck() {
        if (stallCheckScheduled || !httpServer.hasActiveIncoming()) {
            return;
        }
        stallCheckScheduled = true;
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                stallCheckScheduled = false;
                httpServer.expireStalledIncoming(STALL_TIMEOUT_MS);
                scheduleStallCheck();
                updateForeground();
            }
        }, STALL_CHECK_MS);
    }

    // Foreground service

    /** Needed only while the server runs or something is being transferred. */
    private synchronized void updateForeground() {
        if (!needsForeground()) {
            if (noticeKind != NOTICE_NONE) {
                noticeKind = NOTICE_NONE;
                TransferForegroundService.stop(context);
            }
            return;
        }
        Notice notice = currentNotice();
        long now = System.nanoTime() / 1000000L;
        if (noticeKind == NOTICE_NONE) {
            TransferForegroundService.start(context);
        } else if (notice.kind == noticeKind
                && (notice.text.equals(noticeText) || now - noticeTimeMs < NOTIFICATION_INTERVAL_MS)) {
            return;
        } else {
            TransferForegroundService.update(context);
        }
        if (notice.kind != noticeKind) {
            // Android drops updates that come too close together; the last one must not be lost
            mainHandler.removeCallbacks(noticeRepeat);
            mainHandler.postDelayed(noticeRepeat, NOTICE_REPEAT_MS);
        }
        noticeKind = notice.kind;
        noticeText = notice.text;
        noticeTimeMs = now;
    }

    private final Runnable noticeRepeat = new Runnable() {
        @Override
        public void run() {
            if (needsForeground()) {
                TransferForegroundService.update(context);
            }
        }
    };

    private int currentNoticeKind() {
        boolean waiting = false;
        synchronized (visibleSessions) {
            for (int i = 0; i < runningSends.size(); i++) {
                TransferSession s = runningSends.get(i);
                if (s.getState() == TransferSession.STATE_WAITING_APPROVAL) {
                    waiting = true;
                } else if (!s.isFinished()) {
                    return NOTICE_SENDING;
                }
            }
        }
        if (httpServer.hasActiveIncoming()) {
            return NOTICE_RECEIVING;
        }
        return waiting ? NOTICE_WAITING : NOTICE_SERVER;
    }

    /** False after the process was restarted without anything to do. */
    boolean needsForeground() {
        return isRunning() || hasActiveTransfer();
    }

    /** What the notification of the foreground service should say. */
    static final class Notice {
        final int kind;
        final String text;
        /** Percent, or -1 when nothing is being transferred. */
        final int percent;

        Notice(int kind, String text, int percent) {
            this.kind = kind;
            this.text = text;
            this.percent = percent;
        }
    }

    Notice currentNotice() {
        int kind = currentNoticeKind();
        if (kind == NOTICE_SERVER) {
            return new Notice(kind, context.getString(R.string.notif_server_running,
                    "http://" + getPrimaryIp() + ":" + getServerPort()), -1);
        }
        if (kind == NOTICE_WAITING) {
            return new Notice(kind, context.getString(R.string.waiting_title), -1);
        }
        long done = 0;
        long total = 0;
        List<TransferSession> sessions = getVisibleSessions();
        for (int i = 0; i < sessions.size(); i++) {
            TransferSession s = sessions.get(i);
            if (!s.isFinished() && s.isIncoming() == (kind == NOTICE_RECEIVING)) {
                done += s.getBytesTransferred();
                total += s.getTotalBytes();
            }
        }
        int percent = total > 0 ? (int) Math.min(100L, Math.max(0L, done * 100L / total)) : 0;
        return new Notice(kind, context.getString(
                kind == NOTICE_SENDING ? R.string.notif_sending : R.string.notif_receiving, percent), percent);
    }

    // Idle Check
    private synchronized void startIdleCheck() {
        if (idleCheckThread != null) {
            return;
        }
        lastActivityTimeMs = System.currentTimeMillis();
        idleCheckThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (isRunning()) {
                    try {
                        Thread.sleep(30000); // Check every 30s
                    } catch (InterruptedException e) {
                        break;
                    }
                    if (isIdleTooLong()) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                // Something may have started since the check
                                if (isIdleTooLong()) {
                                    stop();
                                }
                            }
                        });
                    }
                }
            }
        }, "LanShare-IdleChecker");
        idleCheckThread.setDaemon(true);
        idleCheckThread.start();
    }

    private boolean isIdleTooLong() {
        return idleTimeoutMs > 0 && isRunning()
                && System.currentTimeMillis() - lastActivityTimeMs >= idleTimeoutMs
                && !hasActiveTransfer() && consentQueue.size() == 0;
    }

    private synchronized void stopIdleCheck() {
        if (idleCheckThread != null) {
            idleCheckThread.interrupt();
            idleCheckThread = null;
        }
    }

    // Listener Setters
    public void setServerStateListener(ServerStateListener listener) {
        this.serverStateListener = listener;
    }

    public void setPeerDiscoveryListener(PeerDiscoveryListener listener) {
        this.peerDiscoveryListener = listener;
    }

    public void setConsentListener(ConsentListener listener) {
        this.consentListener = listener;
    }

    // Each clear method removes the listener only if it is still the one given.
    public void clearServerStateListener(ServerStateListener listener) {
        if (this.serverStateListener == listener) {
            this.serverStateListener = null;
        }
    }

    public void clearPeerDiscoveryListener(PeerDiscoveryListener listener) {
        if (this.peerDiscoveryListener == listener) {
            this.peerDiscoveryListener = null;
        }
    }

    public void clearTransferProgressListener(TransferProgressListener listener) {
        if (this.transferProgressListener == listener) {
            this.transferProgressListener = null;
        }
    }

    public void clearSharedFilesListener(SharedFilesListener listener) {
        if (this.sharedFilesListener == listener) {
            this.sharedFilesListener = null;
        }
    }

    /** Removes the listener only if it is still the one given (a newer screen may have replaced it). */
    public void clearConsentListener(ConsentListener listener) {
        if (this.consentListener == listener) {
            this.consentListener = null;
        }
    }

    /** The question to show now (oldest first), or null. */
    public ConsentQueue.Entry<ConsentRequest> getCurrentConsent() {
        return consentQueue.current();
    }

    /** Number of questions waiting, the one on screen included. */
    public int getConsentCount() {
        return consentQueue.size();
    }

    /** Answers the given entry; false if it is no longer the current unanswered one. */
    public boolean answerConsent(ConsentQueue.Entry<ConsentRequest> entry, boolean approve) {
        return consentQueue.answer(entry, approve);
    }

    /** Tells whether the approval screen is in front (UI thread). The notification follows it. */
    public void setConsentUiInFront(boolean inFront) {
        this.consentUiInFront = inFront;
        refreshConsent();
    }

    /** UI thread: informs the screen, and shows or clears the notification. */
    private void refreshConsent() {
        ConsentListener l = consentListener;
        if (l != null) {
            l.onConsentChanged();
        }
        ConsentQueue.Entry<ConsentRequest> current = consentQueue.current();
        if (current == null || consentUiInFront) {
            if (notifiedConsent != null) {
                notifiedConsent = null;
                consentNotifier.cancel();
            }
            return;
        }
        // The same entry is not posted again: that would ring the sound each time.
        if (current != notifiedConsent) {
            notifiedConsent = current;
            consentNotifier.show(current.getPayload());
        }
    }

    public void setTransferProgressListener(TransferProgressListener listener) {
        this.transferProgressListener = listener;
    }

    public void setSharedFilesListener(SharedFilesListener listener) {
        this.sharedFilesListener = listener;
    }

    private long measureItemSize(TransferItem item) {
        Object uriOrFile = item.getUriOrFile();
        if (uriOrFile instanceof byte[]) {
            return ((byte[]) uriOrFile).length;
        }
        if (uriOrFile instanceof java.io.File) {
            return ((java.io.File) uriOrFile).length();
        }
        InputStream in = null;
        try {
            in = ApiCompat.getStoragePort().openInputStream(context, uriOrFile);
            byte[] buf = new byte[16384];
            long total = 0;
            int read;
            while ((read = in.read(buf)) != -1) {
                total += read;
            }
            return total;
        } catch (Throwable ignored) {
            return -1L;
        } finally {
            Utf8.closeQuietly(in);
        }
    }
}
