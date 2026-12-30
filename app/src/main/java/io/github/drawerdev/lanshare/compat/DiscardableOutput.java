// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import java.io.IOException;
import java.io.OutputStream;

/**
 * An output stream whose partial data can be thrown away instead of published.
 */
public interface DiscardableOutput {

    /** Closes the stream and deletes the partial data. Never throws. */
    void discard();

    /** Discards the stream if it supports it, otherwise just closes it. Never throws. */
    final class Util {
        private Util() {
        }

        public static void discardQuietly(OutputStream out) {
            if (out == null) {
                return;
            }
            if (out instanceof DiscardableOutput) {
                try {
                    ((DiscardableOutput) out).discard();
                } catch (Throwable ignored) {
                }
                return;
            }
            try {
                out.close();
            } catch (IOException ignored) {
            }
        }
    }
}
