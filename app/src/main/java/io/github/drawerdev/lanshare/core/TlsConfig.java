// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;

/** TLS 1.2 and 1.3 only, with the same cipher suite list on both sides. No fallback. */
public final class TlsConfig {

    private static final String[] PROTOCOLS = {"TLSv1.3", "TLSv1.2"};
    private static final String[] CIPHERS = {
            "TLS_AES_128_GCM_SHA256",
            "TLS_AES_256_GCM_SHA384",
            "TLS_CHACHA20_POLY1305_SHA256",
            "TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256",
            "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384",
            "TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256",
            "TLS_ECDHE_ECDSA_WITH_AES_128_CBC_SHA",
            "TLS_ECDHE_ECDSA_WITH_AES_256_CBC_SHA"};

    public final SSLContext context;
    private final String[] protocols;
    private final String[] ciphers;

    private TlsConfig(SSLContext context) throws TlsUnsupportedException {
        this.context = context;
        this.protocols = choose(context.getSupportedSSLParameters().getProtocols(), PROTOCOLS);
        this.ciphers = choose(context.getSupportedSSLParameters().getCipherSuites(), CIPHERS);
    }

    /** The wanted names that are also supported, in the wanted order. Never empty. */
    static String[] choose(String[] supported, String[] wanted) throws TlsUnsupportedException {
        List<String> have = Arrays.asList(supported);
        List<String> out = new ArrayList<String>();
        for (String name : wanted) {
            if (have.contains(name)) {
                out.add(name);
            }
        }
        if (out.isEmpty()) {
            throw new TlsUnsupportedException("None of " + Arrays.toString(wanted)
                    + " in " + Arrays.toString(supported));
        }
        return out.toArray(new String[out.size()]);
    }

    public static TlsConfig client(PinnedTrustManager trust) throws GeneralSecurityException {
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, new TrustManager[] {trust}, LegacyRandomFix.SHARED.random());
        return new TlsConfig(context);
    }

    public static TlsConfig server(SelfSignedCert identity) throws GeneralSecurityException {
        SSLContext context = SSLContext.getInstance("TLS");
        // The trust manager refuses every client certificate, and none is asked for.
        context.init(new KeyManager[] {new SingleKeyManager(identity)},
                new TrustManager[] {new PinnedTrustManager(null)}, LegacyRandomFix.SHARED.random());
        return new TlsConfig(context);
    }

    /** Whether this device can do TLS 1.2 or later at all. */
    public static boolean isSupported() {
        try {
            client(new PinnedTrustManager(null));
            return true;
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    public void apply(SSLSocket socket) throws TlsUnsupportedException {
        socket.setEnabledProtocols(choose(socket.getSupportedProtocols(), protocols));
        socket.setEnabledCipherSuites(choose(socket.getSupportedCipherSuites(), ciphers));
    }

    public void apply(SSLServerSocket socket) throws TlsUnsupportedException {
        socket.setEnabledProtocols(choose(socket.getSupportedProtocols(), protocols));
        socket.setEnabledCipherSuites(choose(socket.getSupportedCipherSuites(), ciphers));
    }
}
