// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import io.github.drawerdev.lanshare.compat.DiscoveryPort;
import io.github.drawerdev.lanshare.core.SubnetScanPlan;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fallback discovery: asks every address of the local /24 for {@code /api/info}.
 */
public final class SubnetScanner {

    private static final int THREADS = 32;
    private static final int TIMEOUT_MS = 1500;

    private static final long REPEAT_DELAY_MS = 20000L;

    private ExecutorService executor;

    public synchronized void start(final List<String> ownIps, final int port,
                                   final DiscoveryPort.DiscoveryCallback callback) {
        if (executor != null) {
            return;
        }
        final List<String> hosts = SubnetScanPlan.hostsToProbe(ownIps);
        if (hosts.isEmpty()) {
            return;
        }
        final ExecutorService ex = Executors.newFixedThreadPool(THREADS);
        executor = ex;
        final Thread loop = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    while (!ex.isShutdown()) {
                        scanOnce(ex, hosts, port, callback);
                        if (ex.isShutdown()) {
                            return;
                        }
                        Thread.sleep(REPEAT_DELAY_MS);
                    }
                } catch (InterruptedException e) {
                    // stopped
                } catch (Throwable t) {
                    // ignored
                } finally {
                    finish(ex);
                }
            }
        }, "PocketHop-SubnetScanner");
        loop.setDaemon(true);
        synchronized (this) {
            loopThread = loop;
        }
        loop.start();
    }

    public synchronized void stop() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        if (loopThread != null) {
            loopThread.interrupt();
            loopThread = null;
        }
    }

    private Thread loopThread;

    private void scanOnce(final ExecutorService ex, List<String> hosts, final int port,
                          final DiscoveryPort.DiscoveryCallback callback) throws InterruptedException {
        final CountDownLatch done = new CountDownLatch(hosts.size());
        for (final String ip : hosts) {
            try {
                ex.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            probe(ex, ip, port, callback);
                        } finally {
                            done.countDown();
                        }
                    }
                });
            } catch (Exception e) {
                return;
            }
        }
        done.await();
    }

    private synchronized void finish(ExecutorService ex) {
        if (executor == ex) {
            executor = null;
            loopThread = null;
        }
        ex.shutdownNow();
    }

    private void probe(ExecutorService ex, String ip, int port, DiscoveryPort.DiscoveryCallback callback) {
        try {
            if (ex.isShutdown()) {
                return;
            }
            DirectHttpClient.HttpResponse resp =
                    DirectHttpClient.sendGet(ip, port, "/api/info", null, TIMEOUT_MS);
            if (resp == null || resp.statusCode != 200) {
                return;
            }
            String alias = SubnetScanPlan.parsePocketHopAlias(resp.getBodyString());
            if (alias == null) {
                return;
            }
            synchronized (this) {
                if (executor != ex) {
                    return;
                }
            }
            callback.onPeerFound(new DiscoveryPort.DiscoveredPeer(ip + ":" + port, alias, ip, port, false));
        } catch (Throwable t) {
            // ignored: unreachable hosts are the normal case
        }
    }
}
