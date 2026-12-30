// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.SecureRandom;

/**
 * CSPRNG PIN and session token generator.
 * Attempts reading from /dev/urandom first (on Linux / Android) with fallback to java.security.SecureRandom.
 * Thread-safe and compatible with Android API 9+.
 */
public final class SecureTokenGenerator {

    private static final Object LOCK = new Object();
    private static final SecureRandom FALLBACK_PRNG = new SecureRandom();
    private static FileInputStream urandomStream = null;
    private static boolean urandomChecked = false;

    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    private SecureTokenGenerator() {
    }

    /**
     * Generates random bytes into the provided buffer.
     *
     * @param buffer byte buffer to fill with random data
     */
    public static void nextBytes(byte[] buffer) {
        if (buffer == null || buffer.length == 0) {
            return;
        }

        synchronized (LOCK) {
            if (!urandomChecked) {
                urandomChecked = true;
                try {
                    File devUrandom = new File("/dev/urandom");
                    if (devUrandom.exists() && devUrandom.canRead()) {
                        urandomStream = new FileInputStream(devUrandom);
                    }
                } catch (Throwable ignored) {
                    urandomStream = null;
                }
            }

            if (urandomStream != null) {
                try {
                    int offset = 0;
                    while (offset < buffer.length) {
                        int read = urandomStream.read(buffer, offset, buffer.length - offset);
                        if (read < 0) {
                            throw new IOException("Premature EOF from /dev/urandom");
                        }
                        offset += read;
                    }
                    return;
                } catch (Throwable ignored) {
                    Utf8.closeQuietly(urandomStream);
                    urandomStream = null;
                }
            }

            FALLBACK_PRNG.nextBytes(buffer);
        }
    }

    /**
     * Generates a 4-digit PIN string (0000..9999).
     *
     * @return 4-digit numeric PIN
     */
    public static String generatePin4() {
        return generatePin(4);
    }

    /**
     * Generates a 6-digit PIN string (000000..999999).
     *
     * @return 6-digit numeric PIN
     */
    public static String generatePin6() {
        return generatePin(6);
    }

    /**
     * Generates an N-digit PIN string.
     *
     * @param digits number of digits (typically 4 or 6)
     * @return numeric PIN string
     */
    public static String generatePin(int digits) {
        if (digits <= 0) {
            throw new IllegalArgumentException("Digits must be positive");
        }
        byte[] bytes = new byte[digits];
        nextBytes(bytes);
        char[] result = new char[digits];
        for (int i = 0; i < digits; i++) {
            int val = (bytes[i] & 0xFF) % 10;
            result[i] = (char) ('0' + val);
        }
        return new String(result);
    }

    /**
     * Generates a 128-bit (16 bytes, 32 hex chars) session token.
     *
     * @return 32-character lowercase hexadecimal session token
     */
    public static String generateSessionToken() {
        byte[] tokenBytes = new byte[16];
        nextBytes(tokenBytes);
        char[] hex = new char[32];
        for (int i = 0; i < 16; i++) {
            int b = tokenBytes[i] & 0xFF;
            hex[i * 2] = HEX_CHARS[b >>> 4];
            hex[i * 2 + 1] = HEX_CHARS[b & 0x0F];
        }
        return new String(hex);
    }
}
