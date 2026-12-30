// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.cert.X509Certificate;

/** First 16 bytes of the SHA-256 of a certificate's DER, as 22 characters of URL-safe Base64. */
public final class Fingerprint {

    public static final int LENGTH = 22;
    private static final String ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";

    private Fingerprint() {
    }

    public static String of(X509Certificate certificate) throws GeneralSecurityException {
        return ofDer(certificate.getEncoded());
    }

    static String ofDer(byte[] der) throws NoSuchAlgorithmException {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(der);
        StringBuilder out = new StringBuilder(LENGTH);
        int bits = 0;
        int count = 0;
        for (int i = 0; i < 16; i++) {
            bits = (bits << 8) | (hash[i] & 0xff);
            count += 8;
            while (count >= 6) {
                count -= 6;
                out.append(ALPHABET.charAt((bits >> count) & 0x3f));
            }
        }
        out.append(ALPHABET.charAt((bits << (6 - count)) & 0x3f));
        return out.toString();
    }

    /** Throws unless the text has exactly the shape that of() produces. */
    public static void requireValid(String text) {
        if (text == null || text.length() != LENGTH) {
            throw new IllegalArgumentException("Bad fingerprint length");
        }
        for (int i = 0; i < LENGTH; i++) {
            if (ALPHABET.indexOf(text.charAt(i)) < 0) {
                throw new IllegalArgumentException("Bad fingerprint character");
            }
        }
        // 128 bits leave four unused bits in the last character; they must be zero.
        if ((ALPHABET.indexOf(text.charAt(LENGTH - 1)) & 0x0f) != 0) {
            throw new IllegalArgumentException("Bad fingerprint ending");
        }
    }

    public static boolean matches(String expected, String actual) {
        requireValid(expected);
        requireValid(actual);
        return MessageDigest.isEqual(Utf8.encode(expected), Utf8.encode(actual));
    }
}
