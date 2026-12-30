// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.Closeable;
import java.io.UnsupportedEncodingException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;

/**
 * UTF-8 encoding, decoding, and resource closing utilities compatible with Java 6 / Android API 9.
 */
public final class Utf8 {

    public static final String NAME = "UTF-8";

    private Utf8() {
    }

    /**
     * Encodes a string into UTF-8 bytes.
     *
     * @param str input string (null returns empty byte array)
     * @return UTF-8 encoded bytes
     */
    public static byte[] encode(String str) {
        if (str == null || str.length() == 0) {
            return new byte[0];
        }
        try {
            return str.getBytes(NAME);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 charset missing", e);
        }
    }

    /**
     * Decodes an entire UTF-8 byte array into a string.
     *
     * @param bytes input byte array (null returns empty string)
     * @return decoded string
     */
    public static String decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return "";
        }
        return decode(bytes, 0, bytes.length);
    }

    /**
     * Decodes a range of a UTF-8 byte array into a string.
     *
     * @param bytes  input byte array
     * @param offset starting offset
     * @param length number of bytes
     * @return decoded string
     */
    public static String decode(byte[] bytes, int offset, int length) {
        if (bytes == null || length <= 0 || offset < 0 || offset >= bytes.length) {
            return "";
        }
        int clampedLength = Math.min(length, bytes.length - offset);
        try {
            return new String(bytes, offset, clampedLength, NAME);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 charset missing", e);
        }
    }

    /**
     * Decodes an application/x-www-form-urlencoded string using UTF-8.
     *
     * @param input URL encoded string
     * @return decoded string, or input string if decoding fails
     */
    public static String urlDecode(String input) {
        if (input == null || input.length() == 0) {
            return "";
        }
        try {
            return URLDecoder.decode(input, NAME);
        } catch (UnsupportedEncodingException e) {
            return input;
        } catch (IllegalArgumentException e) {
            return input;
        }
    }

    /**
     * Encodes a string into application/x-www-form-urlencoded using UTF-8.
     *
     * @param input string to encode
     * @return URL encoded string
     */
    public static String urlEncode(String input) {
        if (input == null || input.length() == 0) {
            return "";
        }
        try {
            return URLEncoder.encode(input, NAME);
        } catch (UnsupportedEncodingException e) {
            return input;
        }
    }

    /**
     * Closes a Closeable safely, suppressing any exceptions.
     *
     * @param closeable target closeable (null safe)
     */
    public static void closeQuietly(Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Closes a Socket safely on Android API 9 where Socket did not implement Closeable.
     *
     * @param socket target socket (null safe)
     */
    public static void closeQuietly(Socket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Closes a ServerSocket safely on Android API 9 where ServerSocket did not implement Closeable.
     *
     * @param serverSocket target server socket (null safe)
     */
    public static void closeQuietly(ServerSocket serverSocket) {
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (Throwable ignored) {
            }
        }
    }
}
