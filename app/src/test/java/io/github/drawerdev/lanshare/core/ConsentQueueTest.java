// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Assert;
import org.junit.Test;

public class ConsentQueueTest {

    private static final long WAIT_MS = 5000L;

    /** Runs ask() on its own thread and keeps the result. */
    private static final class Asker extends Thread {
        private final ConsentQueue<String> queue;
        private final String client;
        private final String payload;
        private String contentKey;
        private ConsentQueue.PeerCheck check;
        private final CountDownLatch done = new CountDownLatch(1);
        volatile ConsentQueue.Result result;
        volatile boolean interruptFlagAfter;

        Asker(ConsentQueue<String> queue, String client, String payload) {
            this.queue = queue;
            this.client = client;
            this.payload = payload;
            setDaemon(true);
        }

        @Override
        public void run() {
            result = queue.ask(client, contentKey, payload, check);
            interruptFlagAfter = Thread.currentThread().isInterrupted();
            done.countDown();
        }

        boolean await(long ms) throws InterruptedException {
            return done.await(ms, TimeUnit.MILLISECONDS);
        }
    }

    /** Counts notifications and lets a test wait until the queue has the given size. */
    private static final class Counter implements ConsentQueue.Listener {
        final AtomicInteger calls = new AtomicInteger();
        private final ConsentQueue<String> queue;

        Counter(ConsentQueue<String> queue) {
            this.queue = queue;
        }

        @Override
        public void onConsentChanged() {
            calls.incrementAndGet();
            synchronized (this) {
                notifyAll();
            }
        }

        synchronized void awaitSize(int size) throws InterruptedException {
            long end = System.nanoTime() + WAIT_MS * 1000000L;
            while (queue.size() != size) {
                long left = (end - System.nanoTime()) / 1000000L;
                if (left <= 0) {
                    Assert.fail("queue size never became " + size + " (is " + queue.size() + ")");
                }
                wait(left);
            }
        }
    }

    private static ConsentQueue<String> queue(long waitMs, int perClient, int total) {
        ConsentQueue<String> q = new ConsentQueue<String>(waitMs, perClient, total);
        q.setListener(new ConsentQueue.Listener() {
            @Override
            public void onConsentChanged() {
            }
        });
        return q;
    }

    private static Asker start(ConsentQueue<String> q, String client, String payload) {
        Asker a = new Asker(q, client, payload);
        a.start();
        return a;
    }

    private static Asker start(ConsentQueue<String> q, String client, String key, String payload,
                               ConsentQueue.PeerCheck check) {
        Asker a = new Asker(q, client, payload);
        a.contentKey = key;
        a.check = check;
        a.start();
        return a;
    }

    /** A peer that leaves when told to. */
    private static final class Peer implements ConsentQueue.PeerCheck {
        volatile boolean gone;

        @Override
        public boolean isGone() {
            return gone;
        }
    }

    private static void waitForSize(ConsentQueue<String> q, int size) throws InterruptedException {
        long end = System.nanoTime() + WAIT_MS * 1000000L;
        while (q.size() != size) {
            if (System.nanoTime() > end) {
                Assert.fail("queue size never became " + size);
            }
            Thread.sleep(2);
        }
    }

    @Test(timeout = 10000)
    public void constantsAreShorterThanTheSendersTimeout() {
        Assert.assertEquals(50000L, ConsentQueue.TOTAL_WAIT_MS);
        Assert.assertTrue(ConsentQueue.TOTAL_WAIT_MS < 60000L);
        Assert.assertEquals(2, ConsentQueue.MAX_PER_CLIENT);
        Assert.assertEquals(5, ConsentQueue.MAX_TOTAL);
    }

    @Test(timeout = 10000)
    public void resultCodes() {
        Assert.assertEquals("approved", ConsentQueue.Result.APPROVED.code());
        Assert.assertEquals("declined", ConsentQueue.Result.DECLINED.code());
        Assert.assertEquals("timeout", ConsentQueue.Result.TIMED_OUT.code());
        Assert.assertEquals("busy", ConsentQueue.Result.BUSY.code());
    }

    @Test(timeout = 10000)
    public void noListenerDeclinesWithoutWaiting() {
        ConsentQueue<String> q = new ConsentQueue<String>(WAIT_MS, 2, 5);
        Assert.assertEquals(ConsentQueue.Result.DECLINED, q.ask("a", "x"));
        Assert.assertEquals(0, q.size());
    }

    @Test(timeout = 10000)
    public void approveReturnsApproved() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS, 2, 5);
        Asker a = start(q, "a", "one");
        waitForSize(q, 1);
        ConsentQueue.Entry<String> e = q.current();
        Assert.assertEquals("one", e.getPayload());
        Assert.assertTrue(q.answer(e, true));
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.APPROVED, a.result);
        Assert.assertEquals(0, q.size());
        Assert.assertNull(q.current());
    }

    @Test(timeout = 10000)
    public void declineReturnsDeclined() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS, 2, 5);
        Asker a = start(q, "a", "one");
        waitForSize(q, 1);
        Assert.assertTrue(q.answer(q.current(), false));
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.DECLINED, a.result);
    }

    @Test(timeout = 10000)
    public void questionsAreShownInArrivalOrderAndLaterOnesDoNotDeclineEarlierOnes() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS, 2, 5);
        Asker a = start(q, "a", "first");
        waitForSize(q, 1);
        Asker b = start(q, "b", "second");
        waitForSize(q, 2);
        Asker c = start(q, "c", "third");
        waitForSize(q, 3);

        Assert.assertEquals("first", q.current().getPayload());
        Assert.assertFalse(a.await(100));
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.APPROVED, a.result);

        Assert.assertEquals("second", q.current().getPayload());
        Assert.assertFalse(b.await(100));
        Assert.assertTrue(q.answer(q.current(), false));
        Assert.assertTrue(b.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.DECLINED, b.result);

        Assert.assertEquals("third", q.current().getPayload());
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(c.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.APPROVED, c.result);
    }

    @Test(timeout = 10000)
    public void anAnswerOnlyWorksOnTheHeadAndALateAnswerDoesNotHitTheNextQuestion() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS, 2, 5);
        Asker a = start(q, "a", "first");
        waitForSize(q, 1);
        ConsentQueue.Entry<String> first = q.current();
        Asker b = start(q, "b", "second");
        waitForSize(q, 2);

        Assert.assertTrue(q.answer(first, true));
        Assert.assertTrue(a.await(WAIT_MS));
        // A second tap on the same (old) question must not touch the next one.
        Assert.assertFalse(q.answer(first, true));
        Assert.assertFalse(q.answer(first, false));
        Assert.assertEquals("second", q.current().getPayload());
        Assert.assertFalse(b.await(100));
        Assert.assertEquals(1, q.size());

        Assert.assertFalse(q.answer(null, true));
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(b.await(WAIT_MS));
    }

    @Test(timeout = 10000)
    public void timesOut() throws Exception {
        ConsentQueue<String> q = queue(150, 2, 5);
        Asker a = start(q, "a", "one");
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.TIMED_OUT, a.result);
        Assert.assertEquals(0, q.size());
        Assert.assertNull(q.current());
    }

    @Test(timeout = 10000)
    public void waitingTimeCountsFromArrivalSoQueuedQuestionsAlsoTimeOut() throws Exception {
        ConsentQueue<String> q = queue(300, 2, 5);
        Asker a = start(q, "a", "first");
        waitForSize(q, 1);
        Asker b = start(q, "b", "second");
        waitForSize(q, 2);
        // Nobody answers: both end within about 300 ms of their own arrival, not one after another.
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertTrue(b.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.TIMED_OUT, a.result);
        Assert.assertEquals(ConsentQueue.Result.TIMED_OUT, b.result);
        Assert.assertEquals(0, q.size());
    }

    @Test(timeout = 10000)
    public void aLateAnswerAfterTheDeadlineDoesNotCount() throws Exception {
        ConsentQueue<String> q = queue(100, 2, 5);
        Asker a = start(q, "a", "one");
        waitForSize(q, 1);
        ConsentQueue.Entry<String> e = q.current();
        Thread.sleep(150);
        Assert.assertFalse(q.answer(e, true));
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.TIMED_OUT, a.result);
    }

    @Test(timeout = 10000)
    public void samePeerLimitGivesBusyAndKeepsEarlierOnes() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS, 2, 5);
        Asker a1 = start(q, "a", "a1");
        waitForSize(q, 1);
        Asker a2 = start(q, "a", "a2");
        waitForSize(q, 2);

        Assert.assertEquals(ConsentQueue.Result.BUSY, q.ask("a", "a3"));
        Assert.assertEquals(2, q.size());
        Assert.assertEquals("a1", q.current().getPayload());

        // Another peer is still accepted.
        Asker b = start(q, "b", "b1");
        waitForSize(q, 3);

        // Once a slot frees, the same peer can ask again.
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(a1.await(WAIT_MS));
        Asker a4 = start(q, "a", "a4");
        waitForSize(q, 3);

        // Clean up.
        while (q.current() != null) {
            q.answer(q.current(), false);
        }
        Assert.assertTrue(a2.await(WAIT_MS));
        Assert.assertTrue(b.await(WAIT_MS));
        Assert.assertTrue(a4.await(WAIT_MS));
    }

    @Test(timeout = 10000)
    public void totalLimitGivesBusyAndFreesUpAgain() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS, 5, 3);
        Asker[] askers = new Asker[3];
        for (int i = 0; i < 3; i++) {
            askers[i] = start(q, "c" + i, "p" + i);
            waitForSize(q, i + 1);
        }
        Assert.assertEquals(ConsentQueue.Result.BUSY, q.ask("c9", "late"));
        Assert.assertEquals(3, q.size());
        Assert.assertEquals("p0", q.current().getPayload());

        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(askers[0].await(WAIT_MS));
        Asker again = start(q, "c9", "again");
        waitForSize(q, 3);

        while (q.current() != null) {
            q.answer(q.current(), false);
        }
        for (int i = 1; i < 3; i++) {
            Assert.assertTrue(askers[i].await(WAIT_MS));
        }
        Assert.assertTrue(again.await(WAIT_MS));
    }

    @Test(timeout = 10000)
    public void interruptDeclinesAndLeavesTheQueue() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS, 2, 5);
        Asker a = start(q, "a", "one");
        waitForSize(q, 1);
        a.interrupt();
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.DECLINED, a.result);
        Assert.assertTrue("interrupt flag must be restored", a.interruptFlagAfter);
        Assert.assertEquals(0, q.size());
        Assert.assertNull(q.current());
    }

    @Test(timeout = 10000)
    public void listenerIsToldOnEveryChange() throws Exception {
        ConsentQueue<String> q = new ConsentQueue<String>(WAIT_MS, 2, 5);
        Counter counter = new Counter(q);
        q.setListener(counter);
        Asker a = start(q, "a", "one");
        counter.awaitSize(1);
        int afterAdd = counter.calls.get();
        Assert.assertTrue(afterAdd >= 1);
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(a.await(WAIT_MS));
        counter.awaitSize(0);
        Assert.assertTrue(counter.calls.get() > afterAdd);
    }

    @Test(timeout = 10000)
    public void aThrowingListenerDoesNotBreakTheWait() throws Exception {
        ConsentQueue<String> q = new ConsentQueue<String>(WAIT_MS, 2, 5);
        q.setListener(new ConsentQueue.Listener() {
            @Override
            public void onConsentChanged() {
                throw new IllegalStateException("boom");
            }
        });
        Asker a = start(q, "a", "one");
        waitForSize(q, 1);
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.APPROVED, a.result);
    }

    @Test(timeout = 10000)
    public void listenerIsCalledOutsideTheLock() throws Exception {
        final ConsentQueue<String> q = new ConsentQueue<String>(WAIT_MS, 2, 5);
        final AtomicInteger reads = new AtomicInteger();
        q.setListener(new ConsentQueue.Listener() {
            @Override
            public void onConsentChanged() {
                // Reading from another thread would deadlock if the lock were still held here.
                Thread t = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        q.size();
                        reads.incrementAndGet();
                    }
                });
                t.start();
                try {
                    t.join(2000);
                } catch (InterruptedException ignored) {
                }
            }
        });
        Asker a = start(q, "a", "one");
        waitForSize(q, 1);
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertTrue(reads.get() >= 2);
    }

    @Test(timeout = 20000)
    public void aGonePeerIsWithdrawnAndTheListenerIsTold() throws Exception {
        ConsentQueue<String> q = new ConsentQueue<String>(WAIT_MS * 3, 2, 5);
        Counter counter = new Counter(q);
        q.setListener(counter);
        Peer peer = new Peer();
        Asker a = start(q, "a", null, "one", peer);
        counter.awaitSize(1);
        int before = counter.calls.get();
        peer.gone = true;
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.WITHDRAWN, a.result);
        Assert.assertEquals("busy", a.result.code());
        Assert.assertEquals(0, q.size());
        Assert.assertTrue(counter.calls.get() > before);
    }

    @Test(timeout = 20000)
    public void aQueuedQuestionIsWithdrawnAndTheHeadStays() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS * 3, 2, 5);
        Asker a = start(q, "a", "first");
        waitForSize(q, 1);
        Peer peer = new Peer();
        Asker b = start(q, "b", null, "second", peer);
        waitForSize(q, 2);
        peer.gone = true;
        Assert.assertTrue(b.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.WITHDRAWN, b.result);
        Assert.assertEquals(1, q.size());
        Assert.assertEquals("first", q.current().getPayload());
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(a.await(WAIT_MS));
    }

    @Test(timeout = 20000)
    public void anAnswerToAWithdrawnQuestionDoesNotCount() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS * 3, 2, 5);
        Peer peer = new Peer();
        Asker a = start(q, "a", null, "one", peer);
        waitForSize(q, 1);
        ConsentQueue.Entry<String> e = q.current();
        peer.gone = true;
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertFalse(q.answer(e, true));
        Assert.assertEquals(ConsentQueue.Result.WITHDRAWN, a.result);
    }

    @Test(timeout = 20000)
    public void aPeerThatStaysWaitsUntilTheDeadline() throws Exception {
        ConsentQueue<String> q = queue(700, 2, 5);
        Asker a = start(q, "a", null, "one", new Peer());
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.TIMED_OUT, a.result);
        Assert.assertEquals(0, q.size());
    }

    @Test(timeout = 20000)
    public void anApprovalDuringTheCheckWins() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS * 3, 2, 5);
        final CountDownLatch inCheck = new CountDownLatch(1);
        final CountDownLatch answered = new CountDownLatch(1);
        Asker a = start(q, "a", null, "one", new ConsentQueue.PeerCheck() {
            @Override
            public boolean isGone() {
                inCheck.countDown();
                try {
                    answered.await(WAIT_MS, TimeUnit.MILLISECONDS);
                } catch (InterruptedException ignored) {
                }
                return true;
            }
        });
        Assert.assertTrue(inCheck.await(WAIT_MS, TimeUnit.MILLISECONDS));
        Assert.assertTrue(q.answer(q.current(), true));
        answered.countDown();
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.APPROVED, a.result);
    }

    @Test(timeout = 20000)
    public void theSameRequestReplacesTheOldOne() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS * 3, 2, 5);
        Asker old = start(q, "a", "k", "old", null);
        waitForSize(q, 1);
        Asker again = start(q, "a", "k", "new", null);
        Assert.assertTrue(old.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.WITHDRAWN, old.result);
        Assert.assertEquals(1, q.size());
        Assert.assertEquals("new", q.current().getPayload());
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(again.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.APPROVED, again.result);
    }

    @Test(timeout = 20000)
    public void replacingIsNotBusyAtTheLimitAndGoesToTheEnd() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS * 3, 2, 2);
        Asker a = start(q, "a", "k", "old", null);
        waitForSize(q, 1);
        Asker b = start(q, "b", "k", "other", null);
        waitForSize(q, 2);
        Asker again = start(q, "a", "k", "new", null);
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.WITHDRAWN, a.result);
        waitForSize(q, 2);
        Assert.assertEquals("other", q.current().getPayload());
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(b.await(WAIT_MS));
        Assert.assertEquals("new", q.current().getPayload());
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(again.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.APPROVED, again.result);
    }

    @Test(timeout = 20000)
    public void aDifferentContentOrClientDoesNotReplace() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS * 3, 3, 5);
        start(q, "a", "k", "one", null);
        waitForSize(q, 1);
        start(q, "a", "other", "two", null);
        waitForSize(q, 2);
        start(q, "b", "k", "three", null);
        waitForSize(q, 3);
        Assert.assertEquals("one", q.current().getPayload());
        while (q.current() != null) {
            q.answer(q.current(), false);
        }
    }

    @Test(timeout = 20000)
    public void aThrowingCheckIsIgnored() throws Exception {
        ConsentQueue<String> q = queue(WAIT_MS * 3, 2, 5);
        final CountDownLatch checked = new CountDownLatch(2);
        Asker a = start(q, "a", null, "one", new ConsentQueue.PeerCheck() {
            @Override
            public boolean isGone() {
                checked.countDown();
                throw new IllegalStateException("boom");
            }
        });
        Assert.assertTrue(checked.await(WAIT_MS, TimeUnit.MILLISECONDS));
        Assert.assertTrue(q.answer(q.current(), true));
        Assert.assertTrue(a.await(WAIT_MS));
        Assert.assertEquals(ConsentQueue.Result.APPROVED, a.result);
    }

    @Test
    public void remainingTimeIsNeverNegative() {
        ConsentQueue.Entry<String> open =
                new ConsentQueue.Entry<String>("a", "x", System.nanoTime() + 60000L * 1000000L);
        Assert.assertTrue(open.remainingMs() > 50000L && open.remainingMs() <= 60000L);
        ConsentQueue.Entry<String> over = new ConsentQueue.Entry<String>("a", "x", System.nanoTime() - 1000000L);
        Assert.assertEquals(0L, over.remainingMs());
    }
}
