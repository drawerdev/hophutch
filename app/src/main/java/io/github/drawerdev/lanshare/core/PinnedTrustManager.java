// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.security.GeneralSecurityException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import javax.net.ssl.X509TrustManager;

/**
 * Accepts a server only if its certificate has the expected fingerprint.
 * With no expected fingerprint (null) any certificate passes and isVerified() stays false.
 */
public final class PinnedTrustManager implements X509TrustManager {

    private final String expected;
    private volatile boolean verified;
    private volatile boolean rejected;

    public PinnedTrustManager(String expected) {
        if (expected != null) {
            Fingerprint.requireValid(expected);
        }
        this.expected = expected;
    }

    /** True only after a certificate matched the expected fingerprint. */
    public boolean isVerified() {
        return verified;
    }

    /** True after a certificate was refused because its fingerprint differed. */
    public boolean isRejected() {
        return rejected;
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType)
            throws CertificateException {
        verified = false;
        if (chain == null || chain.length == 0 || chain[0] == null) {
            throw new CertificateException("No server certificate");
        }
        if (expected == null) {
            return;
        }
        String actual;
        try {
            actual = Fingerprint.of(chain[0]);
        } catch (GeneralSecurityException e) {
            throw new CertificateException("Cannot take the fingerprint: " + e);
        }
        if (!Fingerprint.matches(expected, actual)) {
            rejected = true;
            throw new CertificateException("Fingerprint mismatch");
        }
        verified = true;
    }

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType)
            throws CertificateException {
        throw new CertificateException("Client certificates are not accepted");
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
        return new X509Certificate[0];
    }
}
