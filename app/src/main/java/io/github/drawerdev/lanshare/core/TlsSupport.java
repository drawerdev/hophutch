// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/** Which devices use encryption between apps. Android-free: the caller passes the version. */
public final class TlsSupport {

    /** Lowest Android version (API level) that encrypts. */
    public static final int MIN_SDK = 16;

    /** From this version on the random number generator needs no fix. */
    private static final int SOUND_RANDOM_SDK = 19;

    private TlsSupport() {
    }

    /**
     * On Android 4.1 to 4.3 the first call also fixes the random number generator, so it must come
     * before any other TLS use.
     *
     * @param sdkInt  the API level
     * @param release the version name, such as "4.1.2", or null
     */
    public static boolean isUsable(int sdkInt, String release) {
        return isUsable(sdkInt, release, LegacyRandomFix.SHARED);
    }

    static boolean isUsable(int sdkInt, String release, LegacyRandomFix fix) {
        if (sdkInt < MIN_SDK) {
            return false;
        }
        // 4.1.1 shipped with OpenSSL's Heartbleed flaw, which affects both ends of a connection.
        // Without a version name, API 16 cannot be told apart from it.
        if (release == null ? sdkInt == MIN_SDK : "4.1.1".equals(release.trim())) {
            return false;
        }
        if (sdkInt < SOUND_RANDOM_SDK && !fix.apply()) {
            return false;
        }
        return TlsConfig.isSupported();
    }
}
