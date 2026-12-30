// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.security.GeneralSecurityException;

/** This device has no TLS 1.2 or later, or none of the wanted cipher suites. */
public final class TlsUnsupportedException extends GeneralSecurityException {
    private static final long serialVersionUID = 1L;

    public TlsUnsupportedException(String message) {
        super(message);
    }
}
