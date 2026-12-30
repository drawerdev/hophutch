// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.Provider;
import java.security.SecureRandom;
import java.security.SecureRandomSpi;

/**
 * A SecureRandom that returns what it reads from a device file such as /dev/urandom. If the file
 * cannot give every byte asked for, it throws; there is no other source behind it.
 */
final class UrandomSecureRandom extends SecureRandom {

    private static final long serialVersionUID = 1L;

    UrandomSecureRandom(File device) {
        super(new DeviceSpi(device), new Provider("PocketHopDevice", 1.0, "Reads " + device) {
            private static final long serialVersionUID = 1L;
        });
    }

    /** Exactly length bytes from the file. */
    static byte[] read(File device, int length) throws IOException {
        byte[] bytes = new byte[length];
        DataInputStream in = new DataInputStream(new FileInputStream(device));
        try {
            in.readFully(bytes);
        } finally {
            Utf8.closeQuietly(in);
        }
        return bytes;
    }

    private static final class DeviceSpi extends SecureRandomSpi {
        private static final long serialVersionUID = 1L;

        private final File device;

        DeviceSpi(File device) {
            this.device = device;
        }

        @Override
        protected void engineSetSeed(byte[] seed) {
            // The device needs no seed, and nothing given here may replace what it returns.
        }

        @Override
        protected void engineNextBytes(byte[] bytes) {
            byte[] read = engineGenerateSeed(bytes.length);
            System.arraycopy(read, 0, bytes, 0, bytes.length);
        }

        @Override
        protected byte[] engineGenerateSeed(int length) {
            try {
                return read(device, length);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read " + device + ": " + e);
            }
        }
    }
}
