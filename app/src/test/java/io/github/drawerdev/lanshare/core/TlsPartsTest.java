// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TlsPartsTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void certificateIsReadableSelfSignedAndNewEachTime() throws Exception {
        SelfSignedCert one = SelfSignedCert.create();
        SelfSignedCert two = SelfSignedCert.create();
        X509Certificate read = (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(one.certificate.getEncoded()));
        read.verify(read.getPublicKey());
        read.checkValidity();
        assertEquals(3, read.getVersion());
        assertEquals("CN=PocketHop", read.getSubjectX500Principal().getName());
        assertEquals("CN=PocketHop", read.getIssuerX500Principal().getName());
        assertEquals("SHA256withECDSA", read.getSigAlgName());
        assertEquals("EC", read.getPublicKey().getAlgorithm());
        assertEquals(1, read.getSerialNumber().signum());
        assertEquals(946684800000L, read.getNotBefore().getTime());
        assertEquals(2524607999000L, read.getNotAfter().getTime());
        assertNotEquals(one.certificate.getPublicKey(), two.certificate.getPublicKey());
        assertNotEquals(Fingerprint.of(one.certificate), Fingerprint.of(two.certificate));
    }

    @Test
    public void fingerprintShapeAndComparison() throws Exception {
        // SHA-256 of the empty input starts e3b0c442 98fc1c14 9afbf4c8 996fb924.
        String print = Fingerprint.ofDer(new byte[0]);
        assertEquals("47DEQpj8HBSa-_TImW-5JA", print);
        assertEquals(22, print.length());
        assertTrue(Fingerprint.matches(print, print));
        assertFalse(Fingerprint.matches(print, "57DEQpj8HBSa-_TImW-5JA"));
        String[] bad = {null, "", print.substring(1), print + "A", print.substring(0, 21) + "=",
                print.substring(0, 21) + "B"};
        for (String text : bad) {
            try {
                Fingerprint.matches(print, text);
                fail("accepted " + text);
            } catch (IllegalArgumentException expected) {
                // Refused.
            }
            try {
                Fingerprint.matches(text, print);
                fail("accepted " + text);
            } catch (IllegalArgumentException expected) {
                // Refused.
            }
        }
    }

    @Test
    public void trustManagerRefuses() throws Exception {
        X509Certificate[] chain = {SelfSignedCert.create().certificate};
        String right = Fingerprint.of(chain[0]);
        String wrong = Fingerprint.of(SelfSignedCert.create().certificate);
        for (PinnedTrustManager trust : new PinnedTrustManager[] {
                new PinnedTrustManager(null), new PinnedTrustManager(right)}) {
            for (X509Certificate[] empty : new X509Certificate[][] {null, {}}) {
                try {
                    trust.checkServerTrusted(empty, "EC");
                    fail("accepted an empty chain");
                } catch (CertificateException expected) {
                    assertFalse(trust.isVerified());
                }
            }
            try {
                trust.checkClientTrusted(chain, "EC");
                fail("accepted a client");
            } catch (CertificateException expected) {
                assertFalse(trust.isVerified());
            }
        }
        PinnedTrustManager pinned = new PinnedTrustManager(wrong);
        try {
            pinned.checkServerTrusted(chain, "EC");
            fail("accepted a wrong fingerprint");
        } catch (CertificateException expected) {
            assertTrue(pinned.isRejected());
            assertFalse(pinned.isVerified());
        }
        try {
            new PinnedTrustManager("");
            fail("an empty fingerprint must not mean unverified");
        } catch (IllegalArgumentException expected) {
            // Refused.
        }
    }

    @Test(expected = TlsUnsupportedException.class)
    public void oldVersionsAloneAreUnsupported() throws Exception {
        TlsConfig.choose(new String[] {"TLSv1", "TLSv1.1"}, new String[] {"TLSv1.3", "TLSv1.2"});
    }

    @Test
    public void onlyTls12And13AreEnabledOnBothSides() throws Exception {
        TlsConfig client = TlsConfig.client(new PinnedTrustManager(null));
        SSLSocket socket = (SSLSocket) client.context.getSocketFactory().createSocket();
        TlsConfig server = TlsConfig.server(SelfSignedCert.create());
        SSLServerSocket listening =
                (SSLServerSocket) server.context.getServerSocketFactory().createServerSocket();
        try {
            client.apply(socket);
            server.apply(listening);
            assertOnlyNew(socket.getEnabledProtocols());
            assertOnlyNew(listening.getEnabledProtocols());
        } finally {
            socket.close();
            listening.close();
        }
    }

    private static void assertOnlyNew(String[] protocols) {
        assertTrue(protocols.length > 0);
        for (String protocol : protocols) {
            assertTrue(protocol, "TLSv1.2".equals(protocol) || "TLSv1.3".equals(protocol));
        }
    }

    /** A fix whose native step succeeds or fails as told, on a file standing for the device. */
    private LegacyRandomFix fix(final boolean works, final int[] runs) throws IOException {
        return new LegacyRandomFix(file(64), new LegacyRandomFix.Seeder() {
            @Override
            public void seed(byte[] material) throws Exception {
                runs[0]++;
                assertTrue(material.length > 64);
                if (!works) {
                    throw new ClassNotFoundException("NativeCrypto");
                }
            }
        });
    }

    private File file(int length) throws IOException {
        File file = folder.newFile();
        FileOutputStream out = new FileOutputStream(file);
        try {
            byte[] bytes = new byte[length];
            for (int i = 0; i < length; i++) {
                bytes[i] = (byte) (i + 1);
            }
            out.write(bytes);
        } finally {
            out.close();
        }
        return file;
    }

    @Test
    public void usableByVersion() throws Exception {
        int[] runs = {0};
        LegacyRandomFix works = fix(true, runs);
        assertEquals(16, TlsSupport.MIN_SDK);
        assertFalse(TlsSupport.isUsable(9, "2.3.3", works));
        assertFalse(TlsSupport.isUsable(15, "4.0.4", works));
        assertFalse(TlsSupport.isUsable(16, "4.1.1", works));
        assertFalse(TlsSupport.isUsable(16, " 4.1.1 ", works));
        assertFalse(TlsSupport.isUsable(16, null, works));
        assertTrue(TlsSupport.isUsable(19, "4.4", works));
        assertTrue(TlsSupport.isUsable(36, "16", works));
        assertTrue(TlsSupport.isUsable(36, null, works));
        assertEquals("nothing to fix for any of these", 0, runs[0]);
        assertTrue(TlsSupport.isUsable(16, "4.1", works));
        assertTrue(TlsSupport.isUsable(16, "4.1.2", works));
        assertTrue(TlsSupport.isUsable(17, "4.2.2", works));
        assertTrue(TlsSupport.isUsable(17, null, works));
        assertTrue(TlsSupport.isUsable(18, "4.3.1", works));
        assertEquals("once per process", 1, runs[0]);
    }

    @Test
    public void aFailedFixMeansNoTlsAndNoDefaultRandom() throws Exception {
        int[] runs = {0};
        LegacyRandomFix fails = fix(false, runs);
        assertFalse(TlsSupport.isUsable(16, "4.1.2", fails));
        assertFalse(TlsSupport.isUsable(17, "4.2.2", fails));
        assertFalse(TlsSupport.isUsable(18, "4.3.1", fails));
        assertEquals(1, runs[0]);
        assertTrue(TlsSupport.isUsable(19, "4.4", fails));
        try {
            fails.random();
            fail("gave a generator");
        } catch (GeneralSecurityException expected) {
            // TlsConfig and SelfSignedCert stop here.
        }
    }

    @Test
    public void aMissingDeviceFailsTheFix() throws Exception {
        LegacyRandomFix fix = new LegacyRandomFix(new File(folder.getRoot(), "none"),
                new LegacyRandomFix.Seeder() {
                    @Override
                    public void seed(byte[] material) {
                        fail("seeded without the device");
                    }
                });
        assertFalse(fix.apply());
    }

    @Test
    public void theDeviceRandomReturnsWhatTheDeviceGives() throws Exception {
        SecureRandom random = new UrandomSecureRandom(file(8));
        random.setSeed(new byte[] {9, 9, 9});
        byte[] five = new byte[5];
        random.nextBytes(five);
        assertArrayEquals(new byte[] {1, 2, 3, 4, 5}, five);
        assertArrayEquals(new byte[] {1, 2, 3, 4, 5, 6, 7, 8}, random.generateSeed(8));
    }

    @Test(expected = IllegalStateException.class)
    public void aDeviceThatEndsEarlyThrows() throws Exception {
        new UrandomSecureRandom(file(8)).nextBytes(new byte[9]);
    }

    @Test(expected = IOException.class)
    public void readingPastTheEndOfTheDeviceThrows() throws Exception {
        UrandomSecureRandom.read(file(8), 9);
    }
}
