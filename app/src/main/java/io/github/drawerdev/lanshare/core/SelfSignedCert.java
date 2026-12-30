// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;

/** A fresh EC P-256 key pair and a self-signed X.509 v3 certificate, built as DER by hand. */
public final class SelfSignedCert {

    /** ecdsa-with-SHA256, 1.2.840.10045.4.3.2 */
    private static final byte[] OID_ECDSA_SHA256 = {
            0x06, 0x08, 0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x04, 0x03, 0x02};
    /** commonName, 2.5.4.3 */
    private static final byte[] OID_CN = {0x06, 0x03, 0x55, 0x04, 0x03};

    private static final int INTEGER = 0x02;
    private static final int BIT_STRING = 0x03;
    private static final int UTF8_STRING = 0x0c;
    private static final int UTC_TIME = 0x17;
    private static final int SEQUENCE = 0x30;
    private static final int SET = 0x31;
    private static final int CONTEXT_0 = 0xa0;

    public final PrivateKey privateKey;
    public final X509Certificate certificate;

    private SelfSignedCert(PrivateKey privateKey, X509Certificate certificate) {
        this.privateKey = privateKey;
        this.certificate = certificate;
    }

    public static SelfSignedCert create() throws GeneralSecurityException {
        // Set only where the default generator is not to be used; throws if fixing it failed there.
        SecureRandom random = LegacyRandomFix.SHARED.random();
        if (random == null) {
            random = new SecureRandom();
        }
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        try {
            generator.initialize(new ECGenParameterSpec("secp256r1"), random);
        } catch (GeneralSecurityException e) {
            generator.initialize(new ECGenParameterSpec("prime256v1"), random);
        }
        KeyPair pair = generator.generateKeyPair();

        byte[] algorithm = der(SEQUENCE, OID_ECDSA_SHA256);
        byte[] name = der(SEQUENCE, der(SET, der(SEQUENCE,
                concat(OID_CN, der(UTF8_STRING, Utf8.encode("PocketHop"))))));
        // UTCTime two-digit years below 50 mean 20xx.
        byte[] validity = der(SEQUENCE, concat(
                der(UTC_TIME, Utf8.encode("000101000000Z")),
                der(UTC_TIME, Utf8.encode("491231235959Z"))));
        BigInteger serial = new BigInteger(127, random).add(BigInteger.ONE);

        byte[] tbs = der(SEQUENCE, concat(
                der(CONTEXT_0, der(INTEGER, new byte[] {2})),
                der(INTEGER, serial.toByteArray()),
                algorithm,
                name,
                validity,
                name,
                pair.getPublic().getEncoded()));

        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(pair.getPrivate(), random);
        signer.update(tbs);
        byte[] signature = signer.sign();

        byte[] encoded = der(SEQUENCE, concat(tbs, algorithm,
                der(BIT_STRING, concat(new byte[] {0}, signature))));
        X509Certificate certificate = (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(encoded));
        return new SelfSignedCert(pair.getPrivate(), certificate);
    }

    private static byte[] der(int tag, byte[] content) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(content.length + 4);
        out.write(tag);
        int length = content.length;
        if (length < 0x80) {
            out.write(length);
        } else if (length < 0x100) {
            out.write(0x81);
            out.write(length);
        } else {
            out.write(0x82);
            out.write(length >> 8);
            out.write(length & 0xff);
        }
        out.write(content, 0, content.length);
        return out.toByteArray();
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.write(part, 0, part.length);
        }
        return out.toByteArray();
    }
}
