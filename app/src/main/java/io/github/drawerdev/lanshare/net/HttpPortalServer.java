// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import android.content.Context;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import io.github.drawerdev.lanshare.compat.ApiCompat;
import io.github.drawerdev.lanshare.compat.DiscardableOutput;
import io.github.drawerdev.lanshare.compat.SavedOutput;
import io.github.drawerdev.lanshare.compat.StoragePort;
import io.github.drawerdev.lanshare.core.BodyCopier;
import io.github.drawerdev.lanshare.core.ConsentQueue;
import io.github.drawerdev.lanshare.core.FilenameSanitizer;
import io.github.drawerdev.lanshare.core.Fingerprint;
import io.github.drawerdev.lanshare.core.HttpBodyReader;
import io.github.drawerdev.lanshare.core.HttpRequestParser;
import io.github.drawerdev.lanshare.core.HttpStatus;
import io.github.drawerdev.lanshare.core.JsonMini;
import io.github.drawerdev.lanshare.core.MultipartStreamParser;
import io.github.drawerdev.lanshare.core.PeerNames;
import io.github.drawerdev.lanshare.core.PinGate;
import io.github.drawerdev.lanshare.core.PortalHtmlBuilder;
import io.github.drawerdev.lanshare.core.PrepareRequestParser;
import io.github.drawerdev.lanshare.core.SecureTokenGenerator;
import io.github.drawerdev.lanshare.core.SelfSignedCert;
import io.github.drawerdev.lanshare.core.SubnetScanPlan;
import io.github.drawerdev.lanshare.core.TextExchange;
import io.github.drawerdev.lanshare.core.TlsConfig;
import io.github.drawerdev.lanshare.core.TlsRules;
import io.github.drawerdev.lanshare.core.TlsSupport;
import io.github.drawerdev.lanshare.core.UploadGrants;
import io.github.drawerdev.lanshare.core.Utf8;
import io.github.drawerdev.lanshare.transfer.ConsentRequest;
import io.github.drawerdev.lanshare.transfer.IncomingTransfers;
import io.github.drawerdev.lanshare.transfer.TransferItem;
import io.github.drawerdev.lanshare.transfer.TransferSession;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;

/**
 * High-performance HTTP/1.1 file portal and transfer server based on raw ServerSocket.
 * Zero external libraries, compatible with Android API 9–36.
 */
public class HttpPortalServer {

    private static final int MAX_BODY_BYTES = 1024 * 1024;
    private static final int CORE_THREADS = 8;
    private static final int MAX_THREADS = 32;
    private static final long THREAD_KEEP_ALIVE_SECONDS = 60L;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final int HANDSHAKE_TIMEOUT_MS = 10000;

    /** Made once per process and never stored, so that the fingerprint lasts as long as the process. */
    private static SelfSignedCert processIdentity;

    public interface ServerListener {
        void onServerStarted(String ip, int port);
        void onServerStopped();
        void onClientActivity();
        ConsentQueue.Result onRequestConsent(ConsentRequest request, ConsentQueue.PeerCheck check);
        void onTransferProgress(TransferSession session);
    }

    private final Context context;
    private final ServerListener listener;
    private final PinGate pinGate;
    private final UploadGrants uploadGrants = new UploadGrants();
    private final IncomingTransfers incoming;
    private final List<TransferItem> sharedItems = new ArrayList<TransferItem>();

    private volatile boolean isRunning = false;
    private ServerSocket serverSocket;
    private ExecutorService threadPool;
    private Thread acceptThread;
    private ServerSocket tlsServerSocket;
    private Thread tlsAcceptThread;
    private volatile int tlsPort;
    private volatile String tlsFingerprint;

    private int boundPort = 8080;
    private String boundIp = "127.0.0.1";
    private boolean pinRequired = true;
    private String deviceAlias = PeerNames.DEFAULT_NAME;

    public HttpPortalServer(Context context, ServerListener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        this.pinGate = new PinGate(SecureTokenGenerator.generatePin4());
        this.incoming = new IncomingTransfers(new IncomingTransfers.Listener() {
            @Override
            public void onIncomingChanged(TransferSession session) {
                notifyProgress(session);
            }
        });
    }

    private void notifyProgress(TransferSession session) {
        if (listener != null) {
            listener.onTransferProgress(session);
        }
    }

    private OutputStream reportActivity(OutputStream out) {
        return new ActivityOutput(out, new Runnable() {
            @Override
            public void run() {
                if (listener != null) {
                    listener.onClientActivity();
                }
            }
        });
    }

    public void cancelIncoming(TransferSession session) {
        revokeAll(incoming.cancel(session));
    }

    private void revokeAll(List<String> tokens) {
        for (int i = 0; i < tokens.size(); i++) {
            uploadGrants.revoke(tokens.get(i));
        }
    }

    public boolean hasActiveIncoming() {
        return incoming.hasActive();
    }

    public void expireStalledIncoming(long idleMs) {
        // A file arriving after the screen said "not received" must not be saved unseen
        revokeAll(incoming.expireStalled(idleMs));
    }

    public synchronized void start(int port) throws IOException {
        if (isRunning) {
            return;
        }

        this.boundIp = LocalIpResolver.getPrimaryIp(context);
        this.boundPort = port;
        this.serverSocket = new ServerSocket();
        this.serverSocket.setReuseAddress(true);
        this.serverSocket.bind(new InetSocketAddress("0.0.0.0", port));
        this.isRunning = true;

        this.threadPool = new ThreadPoolExecutor(CORE_THREADS, MAX_THREADS, THREAD_KEEP_ALIVE_SECONDS,
                TimeUnit.SECONDS, new SynchronousQueue<Runnable>());

        // Before the plain port answers anyone, so that /api/info never omits a tlsPort that is coming
        startTls();
        acceptThread = startAcceptor(serverSocket, false, "LanShare-HttpAcceptor");

        if (listener != null) {
            listener.onServerStarted(boundIp, boundPort);
        }
    }

    /** Opens the encrypted port where the device can. On any failure the plain port works alone. */
    private void startTls() {
        if (!TlsSupport.isUsable(Build.VERSION.SDK_INT, Build.VERSION.RELEASE)) {
            return;
        }
        SSLServerSocket socket = null;
        try {
            SelfSignedCert identity = processIdentity();
            TlsConfig config = TlsConfig.server(identity);
            socket = (SSLServerSocket) config.context.getServerSocketFactory().createServerSocket();
            config.apply(socket);
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress("0.0.0.0", 0));
            tlsFingerprint = Fingerprint.of(identity.certificate);
            tlsPort = socket.getLocalPort();
            tlsServerSocket = socket;
            tlsAcceptThread = startAcceptor(socket, true, "LanShare-TlsAcceptor");
        } catch (Throwable t) {
            Utf8.closeQuietly(socket);
            tlsServerSocket = null;
            tlsPort = 0;
            tlsFingerprint = null;
        }
    }

    private static synchronized SelfSignedCert processIdentity() throws GeneralSecurityException {
        if (processIdentity == null) {
            processIdentity = SelfSignedCert.create();
        }
        return processIdentity;
    }

    private Thread startAcceptor(final ServerSocket server, final boolean secure, String name) {
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (isRunning && !server.isClosed()) {
                    try {
                        final Socket socket = server.accept();
                        try {
                            // 30s socket read timeout; shorter until a TLS handshake is over
                            socket.setSoTimeout(secure ? HANDSHAKE_TIMEOUT_MS : READ_TIMEOUT_MS);
                            threadPool.execute(new Runnable() {
                                @Override
                                public void run() {
                                    handleClient(socket, secure);
                                }
                            });
                        } catch (RejectedExecutionException busy) {
                            if (secure) {
                                // Answering would mean a handshake on this thread
                                Utf8.closeQuietly(socket);
                            } else {
                                rejectBusy(socket);
                            }
                        } catch (Throwable t) {
                            Utf8.closeQuietly(socket);
                            throw t;
                        }
                    } catch (Throwable t) {
                        if (!isRunning) {
                            break;
                        }
                    }
                }
            }
        }, name);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static void rejectBusy(Socket socket) {
        try {
            sendError(socket.getOutputStream(), 503, "Server busy");
        } catch (Throwable ignored) {
        }
        Utf8.closeQuietly(socket);
    }

    public synchronized void stop() {
        if (!isRunning) {
            return;
        }
        isRunning = false;

        Utf8.closeQuietly(serverSocket);
        serverSocket = null;
        Utf8.closeQuietly(tlsServerSocket);
        tlsServerSocket = null;
        tlsPort = 0;
        tlsFingerprint = null;

        if (tlsAcceptThread != null) {
            tlsAcceptThread.interrupt();
            tlsAcceptThread = null;
        }

        if (acceptThread != null) {
            acceptThread.interrupt();
            acceptThread = null;
        }

        if (threadPool != null) {
            threadPool.shutdownNow();
            threadPool = null;
        }

        pinGate.clearTokens();
        uploadGrants.clear();
        incoming.cancelAll();

        if (listener != null) {
            listener.onServerStopped();
        }
    }

    public boolean isRunning() {
        return isRunning;
    }

    public int getBoundPort() {
        return boundPort;
    }

    public String getBoundIp() {
        return boundIp;
    }

    /** The encrypted port, or 0 when there is none. */
    public int getTlsPort() {
        return tlsPort;
    }

    /** Fingerprint of the encrypted port's certificate, or null when there is none. */
    public String getTlsFingerprint() {
        return tlsFingerprint;
    }

    public String getCurrentPin() {
        return pinGate.getPin();
    }

    public void regeneratePin() {
        pinGate.changePin(SecureTokenGenerator.generatePin4());
        this.uploadGrants.clear();
    }

    public boolean isPinRequired() {
        return pinRequired;
    }

    public void setPinRequired(boolean required) {
        this.pinRequired = required;
    }

    public String getDeviceAlias() {
        return deviceAlias;
    }

    public void setDeviceAlias(String alias) {
        this.deviceAlias = (alias != null && alias.length() > 0) ? alias : PeerNames.DEFAULT_NAME;
    }

    public synchronized void setSharedItems(List<TransferItem> items) {
        sharedItems.clear();
        if (items != null) {
            sharedItems.addAll(items);
        }
    }

    public synchronized List<TransferItem> getSharedItems() {
        return new ArrayList<TransferItem>(sharedItems);
    }

    /** Newest text shared from the app (a byte[] text/plain item), or "". Received text is never added here. */
    private synchronized String getSharedText() {
        for (int i = sharedItems.size() - 1; i >= 0; i--) {
            TransferItem item = sharedItems.get(i);
            Object content = item.getUriOrFile();
            if (content instanceof byte[] && "text/plain".equals(item.getMimeType())) {
                byte[] bytes = (byte[]) content;
                return Utf8.decode(bytes, 0, bytes.length);
            }
        }
        return "";
    }

    /** Asks the user. With no listener nobody can answer, so the request is declined. */
    private ConsentQueue.Result askConsent(ConsentRequest request, ConsentQueue.PeerCheck check) {
        if (listener == null) {
            return ConsentQueue.Result.DECLINED;
        }
        ConsentQueue.Result result = listener.onRequestConsent(request, check);
        // No new value on the wire; only a replaced request that is still connected reads this.
        return result == ConsentQueue.Result.WITHDRAWN ? ConsentQueue.Result.BUSY : result;
    }

    private void handleClient(Socket socket, boolean secure) {
        String clientIp = socket.getInetAddress() != null ? socket.getInetAddress().getHostAddress() : "unknown";
        InputStream in = null;
        OutputStream out = null;

        try {
            if (secure) {
                // Here, not on the accept thread. A failure closes the socket without an answer.
                ((SSLSocket) socket).startHandshake();
                socket.setSoTimeout(READ_TIMEOUT_MS);
            }
            PeerConnection peer = new PeerConnection(socket);
            in = peer.getInputStream();
            out = peer.getOutputStream();

            HttpRequestParser.HttpRequest req = HttpRequestParser.parse(in);
            if (req == null) {
                return;
            }

            // DNS Rebinding validation: allow localhost, 127.0.0.1, boundIp, and all local candidate IPs
            if (!isHostAllowed(req, secure ? tlsPort : boundPort)) {
                sendError(out, 403, "Forbidden: Invalid Host header");
                return;
            }

            String path = req.getPath();
            String method = req.getMethod();

            if (listener != null && !SubnetScanPlan.isSearch(path)) {
                listener.onClientActivity();
            }

            if (secure) {
                serveSecure(req, clientIp, in, out, peer);
                return;
            }

            // 1. Static Web Portal
            if ("GET".equals(method) && ("/".equals(path) || "/index.html".equals(path))) {
                handleGetPortal(req, out);
                return;
            }

            // 2. Info API
            if ("GET".equals(method) && "/api/info".equals(path)) {
                handleGetInfo(req, clientIp, out);
                return;
            }

            // 3. PIN Authentication API
            if ("POST".equals(method) && "/api/auth".equals(path)) {
                handlePostAuth(req, clientIp, in, out);
                return;
            }

            // Transfer endpoints: gated by the receiver's consent / upload grants, not by the PIN.
            if ("POST".equals(method) && ("/api/prepare".equals(path) || "/api/p2p/prepare".equals(path))) {
                handlePostPrepare(req, clientIp, in, out, peer, false);
                return;
            }

            if ("POST".equals(method) && "/api/upload-raw".equals(path)) {
                handlePostUploadRaw(req, clientIp, in, out, false);
                return;
            }

            // Multipart upload (browser): needs a grant from /api/prepare, regardless of the PIN.
            if ("POST".equals(method) && "/api/upload".equals(path)) {
                handlePostUploadMultipart(req, clientIp, in, out);
                return;
            }

            if ("POST".equals(method) && "/api/localsend/v2/register".equals(path)) {
                handleLocalSendRegister(req, in, out);
                return;
            }

            if ("POST".equals(method) && "/api/localsend/v2/prepare-upload".equals(path)) {
                handleLocalSendPrepareUpload(req, clientIp, in, out, peer);
                return;
            }

            if ("POST".equals(method) && "/api/localsend/v2/upload".equals(path)) {
                handleLocalSendUpload(req, clientIp, in, out);
                return;
            }

            // Auth Check for Protected Endpoints
            if (pinRequired) {
                PinGate.Result pinResult = checkPin(req, clientIp);
                if (pinResult.status != PinGate.Status.OK) {
                    sendPinRefusal(out, pinResult);
                    return;
                }
            }

            // 4. Shared Files List
            if ("GET".equals(method) && ("/api/files".equals(path) || "/api/shared-files".equals(path))) {
                handleGetSharedFiles(out);
                return;
            }

            // 5. Download Single File
            if ("GET".equals(method) && (path.startsWith("/api/download/") || "/api/download".equals(path))) {
                handleDownloadFile(req, path, reportActivity(out));
                return;
            }

            // 6. Download All as ZIP
            if ("GET".equals(method) && ("/api/zip".equals(path) || "/api/download-zip".equals(path))) {
                handleDownloadZip(reportActivity(out));
                return;
            }

            // 10. Clipboard / Text Exchange
            if ("GET".equals(method) && ("/api/text".equals(path) || "/api/clipboard".equals(path))) {
                handleGetClipboard(out);
                return;
            }

            if ("POST".equals(method) && ("/api/text".equals(path) || "/api/clipboard".equals(path))) {
                handlePostClipboard(req, clientIp, in, out, peer);
                return;
            }

            sendError(out, 404, "Not Found");
        } catch (Throwable t) {
            try {
                if (out != null) {
                    if (t instanceof HttpBodyReader.TooLargeException) {
                        sendError(out, 413, "Payload Too Large");
                        return;
                    }
                    sendError(out, 500, "Internal Server Error: " + t.getMessage());
                }
            } catch (Throwable ignored) {
            }
        } finally {
            Utf8.closeQuietly(out);
            Utf8.closeQuietly(in);
            Utf8.closeQuietly(socket);
        }
    }

    /**
     * The encrypted port: three routes only. After an upload that keeps the connection, waits on it
     * for the next upload; anything else closes it.
     */
    private void serveSecure(HttpRequestParser.HttpRequest req, String clientIp, InputStream in, OutputStream out,
            PeerConnection peer) throws IOException {
        String method = req.getMethod();
        String path = req.getPath();
        if (!TlsRules.isServed(method, path)) {
            sendError(out, 404, "Not Found");
            return;
        }
        if ("/api/info".equals(path)) {
            handleGetInfo(req, clientIp, out);
            return;
        }
        if (!TlsRules.isUpload(method, path)) {
            handlePostPrepare(req, clientIp, in, out, peer, true);
            return;
        }
        while (handlePostUploadRaw(req, clientIp, in, out, true)) {
            try {
                req = HttpRequestParser.parse(in);
            } catch (IOException idle) {
                return; // Nothing more within the timeout, or the connection broke: close without a word
            }
            // Only another upload: PeerConnection cannot watch a sender on a used connection
            if (req == null || !isRunning || !TlsRules.isUpload(req.getMethod(), req.getPath())) {
                return;
            }
            if (!isHostAllowed(req, tlsPort)) {
                sendError(out, 403, "Forbidden: Invalid Host header");
                return;
            }
            if (listener != null) {
                listener.onClientActivity();
            }
        }
    }

    /** Judges the request's cookie, token and PIN once; call at most once per request. */
    private PinGate.Result checkPin(HttpRequestParser.HttpRequest req, String clientIp) {
        if (!pinRequired) {
            return new PinGate.Result(PinGate.Status.OK, 0, null);
        }
        return pinGate.check(clientIp, req.getCookie("ap_sid"), req.getQueryParam("token"),
                req.getQueryParam("pin"));
    }

    private void sendPinRefusal(OutputStream out, PinGate.Result result) throws IOException {
        if (result.status == PinGate.Status.LOCKED) {
            int remaining = result.retryAfterSeconds;
            sendJsonResponse(out, 429, "{\"error\":\"Too many failed attempts. Locked out for " + remaining
                    + " seconds.\",\"retryAfter\":" + remaining + "}");
        } else if (result.status == PinGate.Status.WRONG) {
            boolean locked = result.retryAfterSeconds > 0;
            sendJsonResponse(out, 401, "{\"success\":false,\"error\":\"Invalid PIN\",\"lockedOut\":" + locked
                    + (locked ? ",\"retryAfter\":" + result.retryAfterSeconds : "") + "}");
        } else {
            sendJsonResponse(out, 401, "{\"success\":false,\"error\":\"Authentication required\",\"lockedOut\":false}");
        }
    }

    private void handleGetPortal(HttpRequestParser.HttpRequest req, OutputStream out) throws IOException {
        String lang = "en";
        String acceptLang = req.getHeader("accept-language");
        if (acceptLang != null && acceptLang.toLowerCase(Locale.US).contains("ja")) {
            lang = "ja";
        }

        String html = PortalHtmlBuilder.build(lang, pinRequired, deviceAlias);
        byte[] htmlBytes = Utf8.encode(html);

        StringBuilder sb = new StringBuilder(128);
        sb.append("HTTP/1.1 200 OK\r\n");
        sb.append("Content-Type: text/html; charset=utf-8\r\n");
        sb.append("Content-Length: ").append(htmlBytes.length).append("\r\n");
        sb.append("Cache-Control: no-cache, no-store\r\n");
        sb.append("Connection: close\r\n\r\n");

        out.write(Utf8.encode(sb.toString()));
        out.write(htmlBytes);
        out.flush();
    }

    private void handleGetInfo(HttpRequestParser.HttpRequest req, String clientIp, OutputStream out) throws IOException {
        JsonMini.JsonObject info = JsonMini.object()
                .putVal("app", SubnetScanPlan.APP_ID)
                .putVal("version", "1.0")
                .putVal("alias", deviceAlias)
                .putVal("pinRequired", pinRequired)
                .putVal("authenticated", checkPin(req, clientIp).status == PinGate.Status.OK)
                .putVal("sharedFilesCount", sharedItems.size())
                .putVal("availableBytes", ApiCompat.getStoragePort().getAvailableBytes(context));
        int encryptedPort = tlsPort;
        if (encryptedPort > 0) {
            info.putVal("tlsPort", encryptedPort);
        }

        sendJsonResponse(out, 200, JsonMini.toJson(info));
    }

    private void handlePostAuth(HttpRequestParser.HttpRequest req, String clientIp, InputStream in, OutputStream out) throws IOException {
        String body = readBodyString(req, in);
        String pin = "";
        try {
            JsonMini.JsonObject obj = JsonMini.parseObject(body);
            pin = obj.getString("pin", "");
        } catch (Throwable t) {
            // Check form urlencoded fallback
            int idx = body.indexOf("pin=");
            if (idx >= 0) {
                pin = body.substring(idx + 4);
                int amp = pin.indexOf('&');
                if (amp >= 0) pin = pin.substring(0, amp);
                pin = Utf8.urlDecode(pin);
            }
        }

        PinGate.Result result = pinGate.login(clientIp, pin);
        if (result.status == PinGate.Status.OK) {
            String token = result.token;

            String respJson = "{\"success\":true,\"token\":\"" + token + "\"}";
            byte[] respBytes = Utf8.encode(respJson);

            StringBuilder sb = new StringBuilder(256);
            sb.append("HTTP/1.1 200 OK\r\n");
            sb.append("Content-Type: application/json; charset=utf-8\r\n");
            sb.append("Content-Length: ").append(respBytes.length).append("\r\n");
            sb.append("Set-Cookie: ap_sid=").append(token).append("; Path=/; HttpOnly\r\n");
            sb.append("Connection: close\r\n\r\n");

            out.write(Utf8.encode(sb.toString()));
            out.write(respBytes);
            out.flush();
        } else {
            sendPinRefusal(out, result);
        }
    }

    private void handleGetSharedFiles(OutputStream out) throws IOException {
        JsonMini.JsonArray arr = JsonMini.array();
        synchronized (this) {
            for (int i = 0; i < sharedItems.size(); i++) {
                TransferItem item = sharedItems.get(i);
                arr.add(JsonMini.object()
                        .putVal("id", item.getId())
                        .putVal("name", item.getName())
                        .putVal("size", item.getSize())
                        .putVal("mimeType", item.getMimeType()));
            }
        }
        JsonMini.JsonObject root = JsonMini.object()
                .putVal("files", arr)
                .putVal("sharedText", getSharedText());

        sendJsonResponse(out, 200, JsonMini.toJson(root));
    }

    private void handleDownloadFile(HttpRequestParser.HttpRequest req, String path, OutputStream out) throws IOException {
        String id = req.getQueryParam("id");
        if (id == null && path.startsWith("/api/download/")) {
            id = path.substring("/api/download/".length());
        }

        TransferItem target = null;
        synchronized (this) {
            for (int i = 0; i < sharedItems.size(); i++) {
                if (sharedItems.get(i).getId().equals(id)) {
                    target = sharedItems.get(i);
                    break;
                }
            }
        }

        if (target == null) {
            sendError(out, 404, "File not found");
            return;
        }

        String rangeHeader = req.getHeader("range");
        // Opened before the response begins: a listed file may no longer be there
        InputStream in;
        try {
            in = ApiCompat.getStoragePort().openInputStream(context, target.getUriOrFile());
        } catch (Throwable t) {
            sendError(out, 404, "File not found");
            return;
        }
        try {
            RangeFileSender.sendFile(in, target.getUriOrFile(), target.getName(), target.getSize(),
                    target.getMimeType(), rangeHeader, out, null);
        } catch (RangeFileSender.BodyException cut) {
            // The response has begun: only closing the connection tells the browser it failed
        } catch (FileNotFoundException gone) {
            sendError(out, 404, "File not found");
        }
    }

    private void handleDownloadZip(OutputStream out) throws IOException {
        List<TransferItem> itemsToZip = getSharedItems();
        if (itemsToZip.isEmpty()) {
            sendError(out, 404, "No shared files to download");
            return;
        }

        StringBuilder sb = new StringBuilder(256);
        sb.append("HTTP/1.1 200 OK\r\n");
        sb.append("Content-Type: application/zip\r\n");
        sb.append("Content-Disposition: attachment; filename=\"HopHutch_Share.zip\"\r\n");
        sb.append("Connection: close\r\n\r\n");
        out.write(Utf8.encode(sb.toString()));
        out.flush();

        ZipOutputStream zipOut = new ZipOutputStream(out);
        zipOut.setMethod(ZipOutputStream.DEFLATED);
        zipOut.setLevel(Deflater.NO_COMPRESSION);

        byte[] buffer = new byte[32768];
        StoragePort storage = ApiCompat.getStoragePort();

        for (int i = 0; i < itemsToZip.size(); i++) {
            TransferItem item = itemsToZip.get(i);
            InputStream is = null;
            try {
                is = storage.openInputStream(context, item.getUriOrFile());
                ZipEntry entry = new ZipEntry(item.getName());
                entry.setTime(System.currentTimeMillis());
                zipOut.putNextEntry(entry);

                int read;
                while ((read = is.read(buffer)) >= 0) {
                    zipOut.write(buffer, 0, read);
                }
                zipOut.closeEntry();
            } catch (Throwable ignored) {
            } finally {
                Utf8.closeQuietly(is);
            }
        }
        zipOut.finish();
        zipOut.flush();
    }

    private void handlePostPrepare(HttpRequestParser.HttpRequest req, String clientIp, InputStream in, OutputStream out,
            PeerConnection peer, boolean secure) throws IOException {
        String body = readBodyString(req, in);
        PrepareRequestParser.Result parsed;
        try {
            parsed = PrepareRequestParser.parseNative(body);
        } catch (JsonMini.JsonSyntaxException e) {
            sendError(out, 400, "Bad request");
            return;
        } catch (IllegalArgumentException e) {
            sendError(out, 400, "Bad request");
            return;
        }
        String senderAlias = parsed.alias;

        List<TransferItem> incomingItems = new ArrayList<TransferItem>();
        List<String> approvedNames = new ArrayList<String>();
        long totalBytes = 0;

        for (int i = 0; i < parsed.files.size(); i++) {
            PrepareRequestParser.FileEntry f = parsed.files.get(i);
            totalBytes += f.size;
            incomingItems.add(new TransferItem(f.name, f.size, f.mimeType, null));
            approvedNames.add(f.name);
        }

        if (!ApiCompat.getStoragePort().checkStorageSpace(context, totalBytes)) {
            sendJsonResponse(out, 507, "{\"accepted\":false,\"reason\":\"Insufficient storage space\"}");
            return;
        }

        TransferSession session = new TransferSession(clientIp, senderAlias, true, incomingItems);
        session.setEncrypted(secure);

        ConsentQueue.Result result = askConsent(ConsentRequest.forFiles(session), peer);

        if (result == ConsentQueue.Result.APPROVED) {
            if (failIfSenderLeft(peer, session)) {
                return;
            }
            session.setState(TransferSession.STATE_APPROVED);
            String sessionToken = uploadGrants.issue(clientIp, approvedNames, secure);
            incoming.register(sessionToken, session);
            notifyProgress(session);
            sendJsonResponse(out, 200, "{\"accepted\":true,\"sessionId\":\"" + session.getSessionId() + "\",\"token\":\"" + sessionToken + "\"}");
        } else {
            session.setState(TransferSession.STATE_REJECTED);
            String reason;
            if (result == ConsentQueue.Result.TIMED_OUT) {
                reason = "No answer in time";
            } else if (result == ConsentQueue.Result.BUSY) {
                reason = "Receiver is busy with other requests";
            } else {
                reason = "Transfer rejected by user";
            }
            sendJsonResponse(out, 200, JsonMini.toJson(JsonMini.object()
                    .putVal("accepted", false)
                    .putVal("result", result.code())
                    .putVal("reason", reason)));
        }
    }

    /** Checked before any grant is issued, so that nobody is left holding one. */
    private boolean failIfSenderLeft(PeerConnection peer, TransferSession session) {
        if (!peer.confirmGone()) {
            return false;
        }
        session.fail(TransferSession.STATE_ERROR, TransferSession.FAIL_LOST, "Sender disconnected");
        notifyProgress(session);
        return true;
    }

    private void handlePostUploadMultipart(HttpRequestParser.HttpRequest req, String clientIp, InputStream in, OutputStream out) throws IOException {
        if (uploadGrants.check(req.getQueryParam("token"), clientIp) == null) {
            sendError(out, 403, "Upload not approved");
            return;
        }
        String contentType = req.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.US).contains("multipart/form-data")) {
            sendError(out, 400, "Content-Type must be multipart/form-data");
            return;
        }

        String boundary = MultipartStreamParser.extractHeaderParam("Content-Type: " + contentType, "Content-Type", "boundary");
        if (boundary == null || boundary.length() == 0) {
            sendError(out, 400, "Missing boundary in multipart/form-data");
            return;
        }

        final String token = req.getQueryParam("token");
        final String ip = clientIp;
        final StoragePort storage = ApiCompat.getStoragePort();
        final List<String> savedFiles = new ArrayList<String>();
        final List<String> skippedFiles = new ArrayList<String>();
        final CountingOutput[] currentStream = new CountingOutput[1];
        final String[] currentSaved = new String[1];
        final Object[] currentRef = new Object[1];
        final IncomingTransfers.Receipt[] currentReceipt = new IncomingTransfers.Receipt[1];
        MultipartStreamParser parser = new MultipartStreamParser();

        try {
            parser.parse(in, boundary, new MultipartStreamParser.PartCallback() {
                @Override
                public OutputStream onPartStart(String name, String filename, String partMime) throws IOException {
                    closeCurrentStream(currentStream);
                    failCurrentReceipt(currentReceipt);
                    currentSaved[0] = null;
                    currentRef[0] = null;
                    if (filename != null && filename.length() > 0) {
                        String sanitized = FilenameSanitizer.sanitize(filename);
                        if (!uploadGrants.consume(token, ip, sanitized)) {
                            sanitized = FilenameSanitizer.sanitize(unescapeBrowserFilename(filename));
                            if (!uploadGrants.consume(token, ip, sanitized)) {
                                skippedFiles.add(filename);
                                return null; // Not approved: discard the part
                            }
                        }
                        IncomingTransfers.Receipt receipt = incoming.begin(token, sanitized);
                        if (receipt == null || receipt.isCancelled()) {
                            skippedFiles.add(filename);
                            return null;
                        }
                        currentReceipt[0] = receipt;
                        savedFiles.add(sanitized);
                        OutputStream fos = storage.openOutputStream(context, sanitized, partMime, -1L);
                        currentRef[0] = savedRefOf(fos);
                        currentStream[0] = new CountingOutput(fos, receipt);
                        currentSaved[0] = sanitized;
                        return currentStream[0];
                    }
                    return null; // Discard non-file form fields
                }

                @Override
                public void onPartEnd(String name, String filename, long bytesWritten) throws IOException {
                    if (!publishCurrentStream(currentStream)) {
                        savedFiles.remove(currentSaved[0]);
                        skippedFiles.add(filename);
                        currentSaved[0] = null;
                        failCurrentReceipt(currentReceipt);
                        return;
                    }
                    if (currentSaved[0] != null) {
                        TransferItem item = null;
                        if (currentReceipt[0] != null) {
                            item = currentReceipt[0].getItem();
                            currentReceipt[0].done(currentRef[0]);
                            currentReceipt[0] = null;
                        }
                        scanSaved(currentRef[0], item);
                        currentSaved[0] = null;
                    }
                }
            });
        } catch (Throwable e) {
            // Truncated or broken stream: the part in progress must not be published
            discardCurrentStream(currentStream);
            if (currentSaved[0] != null) {
                savedFiles.remove(currentSaved[0]);
                currentSaved[0] = null;
            }
            throw e;
        } finally {
            closeCurrentStream(currentStream);
            failCurrentReceipt(currentReceipt);
        }

        if (savedFiles.isEmpty() && !skippedFiles.isEmpty()) {
            sendError(out, 403, "Upload not approved");
            return;
        }
        JsonMini.JsonArray arr = JsonMini.array();
        for (int i = 0; i < savedFiles.size(); i++) {
            arr.add(savedFiles.get(i));
        }
        JsonMini.JsonArray skipped = JsonMini.array();
        for (int i = 0; i < skippedFiles.size(); i++) {
            skipped.add(skippedFiles.get(i));
        }
        sendJsonResponse(out, 200, "{\"success\":true,\"files\":" + JsonMini.toJson(arr)
                + ",\"skipped\":" + JsonMini.toJson(skipped) + "}");
    }

    /** Browsers escape quotes and line breaks in multipart file names; the prepare JSON has the raw name. */
    private static String unescapeBrowserFilename(String s) {
        return s.replaceAll("(?i)%22", "\"").replaceAll("(?i)%0D|%0A", "");
    }

    private static void discardCurrentStream(OutputStream[] streamHolder) {
        if (streamHolder != null && streamHolder[0] != null) {
            DiscardableOutput.Util.discardQuietly(streamHolder[0]);
            streamHolder[0] = null;
        }
    }

    private static void failCurrentReceipt(IncomingTransfers.Receipt[] holder) {
        if (holder[0] != null) {
            holder[0].failed();
            holder[0] = null;
        }
    }

    private static Object savedRefOf(OutputStream out) {
        return out instanceof SavedOutput ? ((SavedOutput) out).getSavedRef() : null;
    }

    /** Returns false when the transfer was cancelled and the file was discarded instead. */
    private static boolean publishCurrentStream(CountingOutput[] streamHolder) {
        CountingOutput stream = streamHolder[0];
        streamHolder[0] = null;
        if (stream == null) {
            return true;
        }
        try {
            stream.flush();
        } catch (Throwable ignored) {
        }
        try {
            return stream.publish();
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static void closeCurrentStream(OutputStream[] streamHolder) {
        if (streamHolder != null && streamHolder[0] != null) {
            try {
                streamHolder[0].flush();
            } catch (Throwable ignored) {
            }
            try {
                streamHolder[0].close();
            } catch (Throwable ignored) {
            }
            streamHolder[0] = null;
        }
    }

    /**
     * Returns true when the connection stays open for another upload, which only the encrypted port
     * does: the sender asked for it, the whole body was read and the answer was 200.
     */
    private boolean handlePostUploadRaw(HttpRequestParser.HttpRequest req, String clientIp, InputStream in,
            OutputStream out, boolean secure) throws IOException {
        String filename = req.getQueryParam("name");
        if (filename == null || filename.length() == 0) {
            filename = "upload_" + System.currentTimeMillis();
        }
        String sanitized = FilenameSanitizer.sanitize(filename);
        if (!uploadGrants.consume(req.getQueryParam("token"), clientIp, sanitized, secure)) {
            sendError(out, 403, "Upload not approved");
            return false;
        }
        IncomingTransfers.Receipt receipt = incoming.begin(req.getQueryParam("token"), sanitized);
        if (receipt == null || receipt.isCancelled()) {
            sendError(out, 403, "Upload not approved");
            return false;
        }
        long length = req.getContentLength();
        String mime = req.getContentType();
        boolean keepAlive = secure && TlsRules.wantsKeepAlive(req.getHeader("connection"), length);
        // An empty file on a kept connection has no end of stream to wait for
        InputStream body = length == 0 ? new ByteArrayInputStream(new byte[0]) : in;

        if (storeBody(sanitized, mime, length, body, receipt)) {
            sendJsonResponse(out, 200, "{\"success\":true,\"name\":\"" + sanitized + "\"}", keepAlive);
            return keepAlive;
        }
        try {
            sendError(out, 400, "Upload incomplete");
        } catch (IOException ignored) {
        }
        return false;
    }

    /**
     * Stores the request body as a file. Returns true when it arrived completely and was published;
     * otherwise (short body, cancelled, I/O error) the partial file is discarded and false is returned or the exception is thrown.
     */
    private boolean storeBody(String filename, String mime, long length, InputStream in,
                              IncomingTransfers.Receipt receipt) throws IOException {
        CountingOutput fos = null;
        boolean saved = false;
        try {
            OutputStream file = ApiCompat.getStoragePort().openOutputStream(context, filename, mime, length);
            Object savedRef = savedRefOf(file);
            fos = new CountingOutput(file, receipt);
            if (!BodyCopier.copy(in, fos, length)) {
                return false;
            }
            fos.flush();
            CountingOutput done = fos;
            fos = null;
            if (!done.publish()) {
                return false;
            }
            saved = true;
            receipt.done(savedRef);
            scanSaved(savedRef, receipt.getItem());
            return true;
        } finally {
            DiscardableOutput.Util.discardQuietly(fos);
            if (!saved) {
                receipt.failed();
            }
        }
    }

    /** Makes a saved file visible to other apps and remembers how to open it. */
    private void scanSaved(Object savedRef, final TransferItem item) {
        try {
            if (savedRef instanceof Uri) {
                if (item != null) {
                    item.setOpenUri((Uri) savedRef);
                }
            } else if (savedRef instanceof File) {
                MediaScannerConnection.scanFile(
                        context,
                        new String[]{((File) savedRef).getAbsolutePath()},
                        null,
                        new MediaScannerConnection.OnScanCompletedListener() {
                            @Override
                            public void onScanCompleted(String path, Uri uri) {
                                if (item != null && uri != null) {
                                    item.setOpenUri(uri);
                                }
                            }
                        });
            }
        } catch (Throwable ignored) {
        }
        if (listener != null) {
            listener.onClientActivity();
        }
    }

    private boolean isHostAllowed(HttpRequestParser.HttpRequest req, int serverPort) {
        String host = req.getHeader("host");
        if (host == null || host.length() == 0) {
            return false;
        }

        String hostName = host.trim();
        int port = -1;
        int colon = hostName.lastIndexOf(':');
        if (colon >= 0 && !hostName.endsWith("]")) {
            try {
                port = Integer.parseInt(hostName.substring(colon + 1));
                hostName = hostName.substring(0, colon);
            } catch (NumberFormatException ignored) {
            }
        }

        if (port != -1 && port != serverPort) {
            return false;
        }

        if (hostName.startsWith("[") && hostName.endsWith("]")) {
            hostName = hostName.substring(1, hostName.length() - 1);
        }

        if ("localhost".equalsIgnoreCase(hostName)
                || "127.0.0.1".equals(hostName)
                || "::1".equals(hostName)
                || "0.0.0.0".equals(hostName)) {
            return true;
        }

        if (boundIp != null && boundIp.equalsIgnoreCase(hostName)) {
            return true;
        }

        List<String> candidateIps = LocalIpResolver.getAllCandidateIps(context);
        for (int i = 0; i < candidateIps.size(); i++) {
            if (candidateIps.get(i).equalsIgnoreCase(hostName)) {
                return true;
            }
        }

        return false;
    }

    private void handleGetClipboard(OutputStream out) throws IOException {
        String text = TextExchange.textForClients(pinRequired, new DeviceClipboard(), getSharedText());
        sendJsonResponse(out, 200, JsonMini.toJson(JsonMini.object().putVal("text", text)));
    }

    private void handlePostClipboard(HttpRequestParser.HttpRequest req, final String clientIp, InputStream in, OutputStream out,
            final PeerConnection peer) throws IOException {
        String body = readBodyString(req, in);
        TextExchange.Asker asker = new TextExchange.Asker() {
            @Override
            public ConsentQueue.Result ask(String alias, String text) {
                return askConsent(ConsentRequest.forText(clientIp, alias, text), peer);
            }
        };
        TextExchange.Reply reply = TextExchange.receive(body, asker);
        sendJsonResponse(out, reply.status, reply.json);
    }

    /** Reads the device clipboard for GET /api/text. */
    private final class DeviceClipboard implements TextExchange.Clipboard {
        @Override
        public String read() {
            return ApiCompat.getClipboardPort().getText(context);
        }
    }

    private void handleLocalSendRegister(HttpRequestParser.HttpRequest req, InputStream in, OutputStream out) throws IOException {
        // Closing with the body unread resets the connection before the answer arrives
        readBodyString(req, in);
        JsonMini.JsonObject resp = JsonMini.object()
                .putVal("alias", deviceAlias)
                .putVal("version", "2.0")
                .putVal("deviceModel", "Android")
                .putVal("deviceType", "mobile");
        sendJsonResponse(out, 200, JsonMini.toJson(resp));
    }

    private void handleLocalSendPrepareUpload(HttpRequestParser.HttpRequest req, String clientIp, InputStream in, OutputStream out,
            PeerConnection peer) throws IOException {
        String body = readBodyString(req, in);
        PrepareRequestParser.Result parsed;
        try {
            parsed = PrepareRequestParser.parseLocalSend(body);
        } catch (JsonMini.JsonSyntaxException e) {
            sendError(out, 400, "Bad request");
            return;
        } catch (IllegalArgumentException e) {
            sendError(out, 400, "Bad request");
            return;
        }
        String senderAlias = parsed.alias;

        List<TransferItem> incomingItems = new ArrayList<TransferItem>();
        List<String> fileIds = new ArrayList<String>();
        List<String> fileNames = new ArrayList<String>();
        long totalBytes = 0;

        for (int i = 0; i < parsed.files.size(); i++) {
            PrepareRequestParser.FileEntry f = parsed.files.get(i);
            totalBytes += f.size;
            incomingItems.add(new TransferItem(f.name, f.size, f.mimeType, null));
            fileIds.add(f.id);
            fileNames.add(f.name);
        }

        if (!ApiCompat.getStoragePort().checkStorageSpace(context, totalBytes)) {
            sendJsonResponse(out, 507, "{\"error\":\"Insufficient storage space\"}");
            return;
        }

        TransferSession session = new TransferSession(clientIp, senderAlias, true, incomingItems);
        ConsentQueue.Result result = askConsent(ConsentRequest.forFiles(session), peer);
        if (result != ConsentQueue.Result.APPROVED) {
            session.setState(TransferSession.STATE_REJECTED);
            if (result == ConsentQueue.Result.BUSY) {
                sendJsonResponse(out, 409, "{\"error\":\"Receiver is busy with other requests\"}");
            } else {
                sendJsonResponse(out, 403, "{\"error\":\"Transfer rejected by user\"}");
            }
            return;
        }
        if (failIfSenderLeft(peer, session)) {
            return;
        }
        session.setState(TransferSession.STATE_APPROVED);

        JsonMini.JsonObject filesResponse = JsonMini.object();
        for (int i = 0; i < fileIds.size(); i++) {
            String fileToken = uploadGrants.issue(clientIp, fileNames.get(i));
            incoming.register(fileToken, session);
            filesResponse.putVal(fileIds.get(i), fileToken);
        }
        notifyProgress(session);

        JsonMini.JsonObject resp = JsonMini.object()
                .putVal("sessionId", session.getSessionId())
                .putVal("files", filesResponse);

        sendJsonResponse(out, 200, JsonMini.toJson(resp));
    }

    private void handleLocalSendUpload(HttpRequestParser.HttpRequest req, String clientIp, InputStream in, OutputStream out) throws IOException {
        UploadGrants.Grant grant = uploadGrants.check(req.getQueryParam("token"), clientIp);
        if (grant == null) {
            sendError(out, 403, "Upload not approved");
            return;
        }
        String filename = grant.getSingleFileName();
        if (filename == null) {
            sendError(out, 403, "Upload not approved");
            return;
        }
        if (!uploadGrants.consume(req.getQueryParam("token"), clientIp, filename)) {
            sendError(out, 403, "Upload not approved");
            return;
        }
        IncomingTransfers.Receipt receipt = incoming.begin(req.getQueryParam("token"), filename);
        if (receipt == null || receipt.isCancelled()) {
            sendError(out, 403, "Upload not approved");
            return;
        }
        long length = req.getContentLength();

        if (storeBody(filename, "application/octet-stream", length, in, receipt)) {
            sendJsonResponse(out, 200, "{\"success\":true}");
        } else {
            try {
                sendError(out, 400, "Upload incomplete");
            } catch (IOException ignored) {
            }
        }
    }

    private static String readBodyString(HttpRequestParser.HttpRequest req, InputStream in) throws IOException {
        byte[] body = HttpBodyReader.read(in, req.getContentLength(), MAX_BODY_BYTES);
        if (body.length == 0) {
            return "";
        }
        return Utf8.decode(body, 0, body.length);
    }

    private static void sendJsonResponse(OutputStream out, int statusCode, String json) throws IOException {
        sendJsonResponse(out, statusCode, json, false);
    }

    private static void sendJsonResponse(OutputStream out, int statusCode, String json, boolean keepAlive)
            throws IOException {
        byte[] bytes = Utf8.encode(json);
        StringBuilder sb = new StringBuilder(128);
        sb.append("HTTP/1.1 ").append(statusCode).append(" ").append(HttpStatus.reasonPhrase(statusCode)).append("\r\n");
        sb.append("Content-Type: application/json; charset=utf-8\r\n");
        sb.append("Content-Length: ").append(bytes.length).append("\r\n");
        // Old IE reuses GET results otherwise
        sb.append("Cache-Control: no-cache, no-store\r\n");
        sb.append(keepAlive ? "Connection: keep-alive\r\n\r\n" : "Connection: close\r\n\r\n");

        out.write(Utf8.encode(sb.toString()));
        out.write(bytes);
        out.flush();
    }

    private static void sendError(OutputStream out, int statusCode, String message) throws IOException {
        String json = "{\"error\":\"" + escapeJson(message) + "\"}";
        byte[] bytes = Utf8.encode(json);
        StringBuilder sb = new StringBuilder(128);
        sb.append("HTTP/1.1 ").append(statusCode).append(" ").append(HttpStatus.reasonPhrase(statusCode)).append("\r\n");
        sb.append("Content-Type: application/json; charset=utf-8\r\n");
        sb.append("Content-Length: ").append(bytes.length).append("\r\n");
        sb.append("Connection: close\r\n\r\n");

        out.write(Utf8.encode(sb.toString()));
        out.write(bytes);
        out.flush();
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
