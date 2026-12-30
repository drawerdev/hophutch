// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Tracks failed PIN attempts per remote IP address to prevent brute-force attacks.
 * Rules:
 * - 5 consecutive failures from a remote IP triggers a 60-second lockout.
 * - 10 total cumulative failures across session signals token rotation.
 * Thread-safe and compatible with Android API 9+.
 */
public final class PinLockoutTracker {

    public static final int LOCKOUT_FAILURE_THRESHOLD = 5;
    public static final long LOCKOUT_DURATION_MS = 60000L; // 60 seconds
    public static final int ROTATION_FAILURE_THRESHOLD = 10;

    private static final class IpRecord {
        int failureCount = 0;
        long lockedUntilMs = 0L;
        long lastAttemptMs = 0L;
    }

    private final Object lock = new Object();
    private final Map<String, IpRecord> records = new HashMap<String, IpRecord>();
    private int totalFailuresSinceRotation = 0;
    private boolean rotationRequired = false;

    public PinLockoutTracker() {
    }

    /**
     * Checks if a remote IP is currently locked out.
     *
     * @param ip remote IP address
     * @return true if the IP is currently locked out
     */
    public boolean isLockedOut(String ip) {
        if (ip == null) {
            return false;
        }
        synchronized (lock) {
            cleanupExpiredLockedOut(System.currentTimeMillis());
            IpRecord record = records.get(ip);
            if (record == null) {
                return false;
            }
            return System.currentTimeMillis() < record.lockedUntilMs;
        }
    }

    /**
     * Returns remaining lockout seconds for an IP address.
     *
     * @param ip remote IP address
     * @return remaining seconds (0 if not locked out)
     */
    public int getRemainingLockoutSeconds(String ip) {
        if (ip == null) {
            return 0;
        }
        synchronized (lock) {
            IpRecord record = records.get(ip);
            if (record == null) {
                return 0;
            }
            long now = System.currentTimeMillis();
            if (now >= record.lockedUntilMs) {
                return 0;
            }
            return (int) Math.max(1, (record.lockedUntilMs - now + 999) / 1000);
        }
    }

    /**
     * Records a failed PIN attempt from an IP address.
     *
     * @param ip remote IP address
     * @return true if this failure caused the IP to enter lockout
     */
    public boolean recordFailure(String ip) {
        if (ip == null) {
            return false;
        }
        synchronized (lock) {
            long now = System.currentTimeMillis();
            cleanupExpiredLockedOut(now);

            IpRecord record = records.get(ip);
            if (record == null) {
                record = new IpRecord();
                records.put(ip, record);
            }

            record.failureCount++;
            record.lastAttemptMs = now;
            totalFailuresSinceRotation++;

            if (totalFailuresSinceRotation >= ROTATION_FAILURE_THRESHOLD) {
                rotationRequired = true;
            }

            if (record.failureCount >= LOCKOUT_FAILURE_THRESHOLD) {
                record.lockedUntilMs = now + LOCKOUT_DURATION_MS;
                return true;
            }
            return false;
        }
    }

    /**
     * Records a successful PIN entry from an IP address, clearing its failure count and lockout.
     *
     * @param ip remote IP address
     */
    public void recordSuccess(String ip) {
        if (ip == null) {
            return;
        }
        synchronized (lock) {
            records.remove(ip);
        }
    }

    /**
     * Checks if excessive failed attempts have signaled that the PIN and session token should be rotated.
     *
     * @return true if token rotation is recommended
     */
    public boolean isRotationRequired() {
        synchronized (lock) {
            return rotationRequired;
        }
    }

    /**
     * Resets the token rotation signal (e.g. after a new PIN/token has been generated).
     */
    public void resetRotationFlag() {
        synchronized (lock) {
            rotationRequired = false;
            totalFailuresSinceRotation = 0;
        }
    }

    /**
     * Returns the failure count for an IP address.
     *
     * @param ip remote IP address
     * @return number of consecutive failures
     */
    public int getFailureCount(String ip) {
        if (ip == null) {
            return 0;
        }
        synchronized (lock) {
            IpRecord record = records.get(ip);
            return (record != null) ? record.failureCount : 0;
        }
    }

    /**
     * Clears all tracking records.
     */
    public void clear() {
        synchronized (lock) {
            records.clear();
            totalFailuresSinceRotation = 0;
            rotationRequired = false;
        }
    }

    private void cleanupExpiredLockedOut(long now) {
        // Prune entries older than 10 minutes to avoid memory accumulation
        long staleThreshold = now - (10 * 60 * 1000L);
        Iterator<Map.Entry<String, IpRecord>> it = records.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, IpRecord> entry = it.next();
            IpRecord rec = entry.getValue();
            if (now >= rec.lockedUntilMs && rec.lastAttemptMs < staleThreshold) {
                it.remove();
            }
        }
    }
}
