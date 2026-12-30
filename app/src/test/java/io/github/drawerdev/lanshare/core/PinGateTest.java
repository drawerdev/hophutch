// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Assert;
import org.junit.Test;

public class PinGateTest {

    private static final String IP = "10.0.0.2";

    private static PinGate.Result urlTry(PinGate g, String ip, String pin) {
        return g.check(ip, null, null, pin);
    }

    @Test
    public void fiveWrongPinsByUrlLockTheAddress() {
        PinGate g = new PinGate("1234");
        for (int i = 0; i < 4; i++) {
            Assert.assertEquals(PinGate.Status.WRONG, urlTry(g, IP, "0000").status);
        }
        PinGate.Result fifth = urlTry(g, IP, "0000");
        Assert.assertEquals(PinGate.Status.WRONG, fifth.status);
        Assert.assertTrue(fifth.retryAfterSeconds > 0);
        Assert.assertEquals(PinGate.Status.LOCKED, urlTry(g, IP, "0000").status);
    }

    @Test
    public void correctPinIsLockedToo() {
        PinGate g = lock(new PinGate("1234"), IP);
        PinGate.Result r = urlTry(g, IP, "1234");
        Assert.assertEquals(PinGate.Status.LOCKED, r.status);
        Assert.assertTrue(r.retryAfterSeconds >= 1 && r.retryAfterSeconds <= 60);
        Assert.assertEquals(PinGate.Status.LOCKED, g.login(IP, "1234").status);
        Assert.assertNull(g.login(IP, "1234").token);
    }

    @Test
    public void checkAndLoginShareOneBudgetOfFive() {
        PinGate g = new PinGate("1234");
        Assert.assertEquals(PinGate.Status.WRONG, urlTry(g, IP, "1").status);
        Assert.assertEquals(PinGate.Status.WRONG, g.login(IP, "2").status);
        Assert.assertEquals(PinGate.Status.WRONG, urlTry(g, IP, "3").status);
        Assert.assertEquals(PinGate.Status.WRONG, g.login(IP, "4").status);
        Assert.assertEquals(PinGate.Status.WRONG, urlTry(g, IP, "5").status);
        Assert.assertEquals(PinGate.Status.LOCKED, g.login(IP, "6").status);
        Assert.assertEquals(PinGate.Status.LOCKED, urlTry(g, IP, "7").status);
    }

    @Test
    public void otherAddressIsNotAffected() {
        PinGate g = lock(new PinGate("1234"), IP);
        Assert.assertEquals(PinGate.Status.OK, urlTry(g, "10.0.0.3", "1234").status);
        Assert.assertEquals(PinGate.Status.OK, g.login("10.0.0.4", "1234").status);
    }

    @Test
    public void successResetsTheCount() {
        PinGate g = new PinGate("1234");
        for (int i = 0; i < 4; i++) {
            urlTry(g, IP, "0000");
        }
        Assert.assertEquals(PinGate.Status.OK, urlTry(g, IP, "1234").status);
        for (int i = 0; i < 4; i++) {
            Assert.assertEquals(PinGate.Status.WRONG, urlTry(g, IP, "0000").status);
        }
        Assert.assertEquals(PinGate.Status.OK, g.login(IP, "1234").status);
        for (int i = 0; i < 4; i++) {
            Assert.assertEquals(PinGate.Status.WRONG, g.login(IP, "0000").status);
        }
        Assert.assertEquals(PinGate.Status.OK, g.login(IP, "1234").status);
    }

    @Test
    public void nullAndEmptyAreNotCounted() {
        PinGate g = new PinGate("1234");
        for (int i = 0; i < 20; i++) {
            Assert.assertEquals(PinGate.Status.NEED_PIN, urlTry(g, IP, null).status);
            Assert.assertEquals(PinGate.Status.NEED_PIN, urlTry(g, IP, "").status);
            Assert.assertEquals(PinGate.Status.NEED_PIN, g.login(IP, null).status);
            Assert.assertEquals(PinGate.Status.NEED_PIN, g.login(IP, "").status);
        }
        Assert.assertEquals(PinGate.Status.OK, urlTry(g, IP, "1234").status);
    }

    @Test
    public void emptyPinWhileLockedStaysNeedPinForCheckButLockedForLogin() {
        PinGate g = lock(new PinGate("1234"), IP);
        Assert.assertEquals(PinGate.Status.NEED_PIN, urlTry(g, IP, "").status);
        Assert.assertEquals(PinGate.Status.LOCKED, g.login(IP, "").status);
    }

    @Test
    public void validTokensPassEvenWhenLockedAndAreNotCounted() {
        PinGate g = new PinGate("1234");
        String token = g.login(IP, "1234").token;
        Assert.assertNotNull(token);
        for (int i = 0; i < 20; i++) {
            Assert.assertEquals(PinGate.Status.OK, g.check(IP, token, null, "9999").status);
            Assert.assertEquals(PinGate.Status.OK, g.check(IP, null, token, "9999").status);
        }
        lock(g, IP);
        Assert.assertEquals(PinGate.Status.OK, g.check(IP, token, null, null).status);
        Assert.assertEquals(PinGate.Status.OK, g.check(IP, null, token, "9999").status);
        Assert.assertEquals(PinGate.Status.LOCKED, g.check(IP, "bad", null, "1234").status);
    }

    @Test
    public void badCookieWithWrongPinCountsOnce() {
        PinGate g = new PinGate("1234");
        Assert.assertEquals(PinGate.Status.WRONG, g.check(IP, "nope", "nope2", "0000").status);
        for (int i = 0; i < 3; i++) {
            Assert.assertEquals(PinGate.Status.WRONG, urlTry(g, IP, "0000").status);
        }
        // one + three = four so far; the fifth locks
        Assert.assertTrue(urlTry(g, IP, "0000").retryAfterSeconds > 0);
    }

    @Test
    public void changePinDropsTokensAndKeepsTheLock() {
        PinGate g = new PinGate("1234");
        String token = g.login(IP, "1234").token;
        lock(g, "10.0.0.9");
        g.changePin("5678");
        Assert.assertEquals("5678", g.getPin());
        Assert.assertEquals(PinGate.Status.WRONG, g.check(IP, token, null, "1234").status);
        Assert.assertEquals(PinGate.Status.OK, g.check(IP, null, null, "5678").status);
        Assert.assertEquals(PinGate.Status.LOCKED, urlTry(g, "10.0.0.9", "5678").status);
    }

    @Test
    public void clearTokensDropsTokens() {
        PinGate g = new PinGate("1234");
        String token = g.login(IP, "1234").token;
        Assert.assertEquals(PinGate.Status.OK, g.check(IP, token, null, null).status);
        g.clearTokens();
        Assert.assertEquals(PinGate.Status.NEED_PIN, g.check(IP, token, null, null).status);
        Assert.assertEquals(PinGate.Status.OK, urlTry(g, IP, "1234").status);
    }

    @Test
    public void parallelGuessesGetExactlyFiveWrongs() throws Exception {
        final PinGate g = new PinGate("1234");
        final int threads = 32;
        final int each = 8;
        final CountDownLatch ready = new CountDownLatch(threads);
        final CountDownLatch go = new CountDownLatch(1);
        final CountDownLatch done = new CountDownLatch(threads);
        final AtomicInteger wrong = new AtomicInteger();
        final AtomicInteger locked = new AtomicInteger();
        final AtomicInteger other = new AtomicInteger();
        for (int t = 0; t < threads; t++) {
            final boolean useLogin = (t % 2 == 0);
            new Thread(new Runnable() {
                @Override
                public void run() {
                    ready.countDown();
                    try {
                        go.await();
                        for (int i = 0; i < each; i++) {
                            PinGate.Result r = useLogin ? g.login(IP, "0000") : urlTry(g, IP, "0000");
                            if (r.status == PinGate.Status.WRONG) {
                                wrong.incrementAndGet();
                            } else if (r.status == PinGate.Status.LOCKED) {
                                locked.incrementAndGet();
                            } else {
                                other.incrementAndGet();
                            }
                        }
                    } catch (InterruptedException ignored) {
                    }
                    done.countDown();
                }
            }).start();
        }
        ready.await();
        go.countDown();
        done.await();
        Assert.assertEquals(5, wrong.get());
        Assert.assertEquals(threads * each - 5, locked.get());
        Assert.assertEquals(0, other.get());
    }

    @Test
    public void parallelCorrectPinsNeverPassAfterTheLock() throws Exception {
        final PinGate g = lock(new PinGate("1234"), IP);
        final int threads = 32;
        final int each = 8;
        final CountDownLatch go = new CountDownLatch(1);
        final CountDownLatch done = new CountDownLatch(threads);
        final AtomicInteger locked = new AtomicInteger();
        for (int t = 0; t < threads; t++) {
            final boolean useLogin = (t % 2 == 0);
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        go.await();
                        for (int i = 0; i < each; i++) {
                            PinGate.Result r = useLogin ? g.login(IP, "1234") : urlTry(g, IP, "1234");
                            if (r.status == PinGate.Status.LOCKED) {
                                locked.incrementAndGet();
                            }
                        }
                    } catch (InterruptedException ignored) {
                    }
                    done.countDown();
                }
            }).start();
        }
        go.countDown();
        done.await();
        Assert.assertEquals(threads * each, locked.get());
    }

    private static PinGate lock(PinGate g, String ip) {
        for (int i = 0; i < 5; i++) {
            urlTry(g, ip, "0000");
        }
        return g;
    }
}
