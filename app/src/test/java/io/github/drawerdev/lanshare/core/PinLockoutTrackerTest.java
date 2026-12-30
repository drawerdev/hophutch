// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

public class PinLockoutTrackerTest {

    @Test
    public void testConsecutiveFailuresTriggerLockout() {
        PinLockoutTracker tracker = new PinLockoutTracker();
        String ip = "192.168.1.10";

        for (int i = 1; i <= 4; i++) {
            boolean locked = tracker.recordFailure(ip);
            Assert.assertFalse(locked);
            Assert.assertFalse(tracker.isLockedOut(ip));
            Assert.assertEquals(i, tracker.getFailureCount(ip));
        }

        // 5th failure triggers lockout
        boolean locked = tracker.recordFailure(ip);
        Assert.assertTrue(locked);
        Assert.assertTrue(tracker.isLockedOut(ip));
        Assert.assertTrue(tracker.getRemainingLockoutSeconds(ip) > 0);
        Assert.assertTrue(tracker.getRemainingLockoutSeconds(ip) <= 60);

        // Success clears lockout
        tracker.recordSuccess(ip);
        Assert.assertFalse(tracker.isLockedOut(ip));
        Assert.assertEquals(0, tracker.getFailureCount(ip));
    }

    @Test
    public void testIndependentIps() {
        PinLockoutTracker tracker = new PinLockoutTracker();
        String ip1 = "192.168.1.1";
        String ip2 = "192.168.1.2";

        for (int i = 0; i < 5; i++) {
            tracker.recordFailure(ip1);
        }

        Assert.assertTrue(tracker.isLockedOut(ip1));
        Assert.assertFalse(tracker.isLockedOut(ip2));
    }

    @Test
    public void testRotationSignal() {
        PinLockoutTracker tracker = new PinLockoutTracker();
        Assert.assertFalse(tracker.isRotationRequired());

        for (int i = 1; i <= 9; i++) {
            tracker.recordFailure("10.0.0." + i);
            Assert.assertFalse(tracker.isRotationRequired());
        }

        // 10th failure triggers rotation
        tracker.recordFailure("10.0.0.10");
        Assert.assertTrue(tracker.isRotationRequired());

        tracker.resetRotationFlag();
        Assert.assertFalse(tracker.isRotationRequired());
    }
}
