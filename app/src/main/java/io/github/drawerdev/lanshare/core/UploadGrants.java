// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Write permissions handed out after the user approved an incoming transfer.
 * A grant is bound to the client IP it was issued to and to the approved file names
 * (a multiset: each name can be used once per occurrence). It is used up name by name
 * and expires after {@link #IDLE_TIMEOUT_MS} without a successful use. It is also bound to the
 * kind of port it was issued on, encrypted or not. The methods without that flag mean the
 * unencrypted port. Thread-safe, Android-free.
 */
public final class UploadGrants {

    /** Time source in milliseconds; must be monotonic. */
    public interface Clock {
        long nowMillis();
    }

    public static final long IDLE_TIMEOUT_MS = 10 * 60 * 1000L;

    public static final class Grant {
        private final Object lock;        // the owning UploadGrants lock
        private final String clientIp;
        private final boolean encrypted;
        private final List<String> names; // guarded by lock
        private long lastUsed;            // guarded by lock

        Grant(Object lock, String clientIp, boolean encrypted, List<String> names, long now) {
            this.lock = lock;
            this.clientIp = clientIp;
            this.encrypted = encrypted;
            this.names = names;
            this.lastUsed = now;
        }

        public String getClientIp() {
            return clientIp;
        }

        /** The only remaining name when exactly one is left, else null. */
        public String getSingleFileName() {
            synchronized (lock) {
                return names.size() == 1 ? names.get(0) : null;
            }
        }
    }

    private final Map<String, Grant> grants = new HashMap<String, Grant>();
    private final Clock clock;

    public UploadGrants() {
        this(new Clock() {
            @Override
            public long nowMillis() {
                return System.nanoTime() / 1000000L;
            }
        });
    }

    public UploadGrants(Clock clock) {
        this.clock = clock;
    }

    /** Issues a grant for a single file name. */
    public String issue(String clientIp, String fileName) {
        return issue(clientIp, fileName, false);
    }

    public String issue(String clientIp, String fileName, boolean encrypted) {
        List<String> one = new ArrayList<String>();
        one.add(fileName);
        return issue(clientIp, one, encrypted);
    }

    /** Issues a new random token for the given approved (sanitized) names. */
    public String issue(String clientIp, List<String> fileNames) {
        return issue(clientIp, fileNames, false);
    }

    public String issue(String clientIp, List<String> fileNames, boolean encrypted) {
        return issue(SecureTokenGenerator.generateSessionToken(), clientIp, fileNames, encrypted);
    }

    /** Registers the given token (useful for tests). */
    public String issue(String token, String clientIp, List<String> fileNames) {
        return issue(token, clientIp, fileNames, false);
    }

    public String issue(String token, String clientIp, List<String> fileNames, boolean encrypted) {
        synchronized (grants) {
            long now = clock.nowMillis();
            purgeExpired(now);
            grants.put(token, new Grant(grants, clientIp, encrypted, new ArrayList<String>(fileNames), now));
        }
        return token;
    }

    /**
     * Returns the grant when the token exists, belongs to this IP and kind of port, is not expired
     * and still has names left; else null. Does not use anything up.
     */
    public Grant check(String token, String clientIp) {
        return check(token, clientIp, false);
    }

    public Grant check(String token, String clientIp, boolean encrypted) {
        synchronized (grants) {
            return lookup(token, clientIp, encrypted);
        }
    }

    /** Uses up one occurrence of fileName. Same checks as {@link #check}. */
    public boolean consume(String token, String clientIp, String fileName) {
        return consume(token, clientIp, fileName, false);
    }

    public boolean consume(String token, String clientIp, String fileName, boolean encrypted) {
        if (fileName == null) {
            return false;
        }
        synchronized (grants) {
            Grant g = lookup(token, clientIp, encrypted);
            if (g == null) {
                return false;
            }
            if (!g.names.remove(fileName)) {
                return false;
            }
            g.lastUsed = clock.nowMillis();
            if (g.names.isEmpty()) {
                grants.remove(token);
            }
            return true;
        }
    }

    public void revoke(String token) {
        if (token == null) {
            return;
        }
        synchronized (grants) {
            grants.remove(token);
        }
    }

    public void clear() {
        synchronized (grants) {
            grants.clear();
        }
    }

    // Caller holds the grants lock.
    private Grant lookup(String token, String clientIp, boolean encrypted) {
        if (token == null || clientIp == null) {
            return null;
        }
        Grant g = grants.get(token);
        if (g == null) {
            return null;
        }
        if (isExpired(g, clock.nowMillis())) {
            grants.remove(token);
            return null;
        }
        if (!clientIp.equals(g.clientIp) || encrypted != g.encrypted || g.names.isEmpty()) {
            return null;
        }
        return g;
    }

    private static boolean isExpired(Grant g, long now) {
        return now - g.lastUsed > IDLE_TIMEOUT_MS;
    }

    // Caller holds the grants lock.
    private void purgeExpired(long now) {
        Iterator<Grant> it = grants.values().iterator();
        while (it.hasNext()) {
            if (isExpired(it.next(), now)) {
                it.remove();
            }
        }
    }
}
