// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.HashSet;
import java.util.Set;

/**
 * Holds the PIN, the valid session tokens and the lockout tracker. Looking at the lock,
 * comparing the PIN and counting a failure happen under one monitor, so parallel requests
 * cannot get more guesses than the lockout allows.
 */
public final class PinGate {

    public enum Status { OK, NEED_PIN, WRONG, LOCKED }

    /** Immutable outcome of a check or a login. */
    public static final class Result {
        public final Status status;
        /** Seconds left of the lockout; 0 when the address is not locked. */
        public final int retryAfterSeconds;
        /** New session token; only set for a successful login. */
        public final String token;

        public Result(Status status, int retryAfterSeconds, String token) {
            this.status = status;
            this.retryAfterSeconds = retryAfterSeconds;
            this.token = token;
        }
    }

    private final PinLockoutTracker tracker = new PinLockoutTracker();
    private final Set<String> tokens = new HashSet<String>();
    private String pin;

    public PinGate(String pin) {
        this.pin = pin;
    }

    public synchronized String getPin() {
        return pin;
    }

    /** Replaces the PIN and drops every token. Failure counts and lockouts stay. */
    public synchronized void changePin(String newPin) {
        this.pin = newPin;
        tokens.clear();
    }

    public synchronized void clearTokens() {
        tokens.clear();
    }

    /** A valid token passes (even when locked, and without touching the counts); else the PIN is judged. */
    public synchronized Result check(String ip, String cookieToken, String queryToken, String pinGiven) {
        if ((cookieToken != null && tokens.contains(cookieToken))
                || (queryToken != null && tokens.contains(queryToken))) {
            return new Result(Status.OK, 0, null);
        }
        if (pinGiven == null || pinGiven.length() == 0) {
            return new Result(Status.NEED_PIN, 0, null);
        }
        return judge(ip, pinGiven);
    }

    /** Looks at the lock first. On success a new session token is issued. */
    public synchronized Result login(String ip, String pinGiven) {
        int remaining = tracker.getRemainingLockoutSeconds(ip);
        if (remaining > 0) {
            return new Result(Status.LOCKED, remaining, null);
        }
        if (pinGiven == null || pinGiven.length() == 0) {
            return new Result(Status.NEED_PIN, 0, null);
        }
        Result r = judge(ip, pinGiven);
        if (r.status != Status.OK) {
            return r;
        }
        String token = SecureTokenGenerator.generateSessionToken();
        tokens.add(token);
        return new Result(Status.OK, 0, token);
    }

    private Result judge(String ip, String pinGiven) {
        int remaining = tracker.getRemainingLockoutSeconds(ip);
        if (remaining > 0) {
            return new Result(Status.LOCKED, remaining, null);
        }
        if (pin != null && pin.equals(pinGiven)) {
            tracker.recordSuccess(ip);
            return new Result(Status.OK, 0, null);
        }
        tracker.recordFailure(ip);
        return new Result(Status.WRONG, tracker.getRemainingLockoutSeconds(ip), null);
    }
}
