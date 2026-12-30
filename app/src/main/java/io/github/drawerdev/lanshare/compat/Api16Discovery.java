// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import io.github.drawerdev.lanshare.core.PeerNames;
import android.annotation.TargetApi;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import java.net.InetAddress;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

/**
 * DiscoveryPort implementation for Android API 16+ using NsdManager (Network Service Discovery).
 *
 * NsdManager (up to Android 13) accepts only one resolve at a time, so found services are queued
 * and resolved one by one. Our own registered service is excluded from the results.
 */
@TargetApi(16)
public class Api16Discovery implements DiscoveryPort {

    // Old name on purpose: how 1.0.0 and later find each other; never rename it
    private static final String SERVICE_TYPE = "_pockethop._tcp.";

    private static final int RESOLVE_RETRY_MAX = 3;
    private static final long RESOLVE_RETRY_DELAY_MS = 500L;
    private static final int FAILURE_ALREADY_ACTIVE = 3;

    private NsdManager nsdManager;
    private NsdManager.DiscoveryListener discoveryListener;
    private NsdManager.RegistrationListener registrationListener;
    private boolean isDiscovering = false;
    private boolean isRegistered = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final LinkedList<NsdServiceInfo> resolveQueue = new LinkedList<NsdServiceInfo>();
    private NsdServiceInfo resolvingInfo;
    private boolean resolving = false;
    private int resolveAttempts = 0;
    private int generation = 0;
    private Context appContext;
    private DiscoveryCallback currentCallback;
    private WifiManager.MulticastLock multicastLock;
    private boolean discoveryRequested = false;
    private boolean registrationRequested = false;
    private String ownName;
    private int ownPort = -1;

    @Override
    public synchronized void startDiscovery(final Context context, final DiscoveryCallback callback) {
        if (isDiscovering) {
            return;
        }
        try {
            nsdManager = (NsdManager) context.getSystemService(Context.NSD_SERVICE);
            if (nsdManager == null) {
                return;
            }
            appContext = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            currentCallback = callback;
            discoveryRequested = true;
            acquireMulticastLock();
            clearResolveState();

            discoveryListener = new NsdManager.DiscoveryListener() {
                @Override
                public void onStartDiscoveryFailed(String serviceType, int errorCode) {
                    isDiscovering = false;
                }

                @Override
                public void onStopDiscoveryFailed(String serviceType, int errorCode) {
                }

                @Override
                public void onDiscoveryStarted(String serviceType) {
                    isDiscovering = true;
                }

                @Override
                public void onDiscoveryStopped(String serviceType) {
                    isDiscovering = false;
                }

                @Override
                public void onServiceFound(final NsdServiceInfo serviceInfo) {
                    if (serviceInfo == null || !SERVICE_TYPE.startsWith(serviceInfo.getServiceType())) {
                        return;
                    }
                    enqueueResolve(serviceInfo);
                }

                @Override
                public void onServiceLost(NsdServiceInfo serviceInfo) {
                    if (serviceInfo != null) {
                        removeFromQueue(serviceInfo.getServiceName());
                        callback.onPeerLost(serviceInfo.getServiceName());
                    }
                }
            };

            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener);
            isDiscovering = true;
        } catch (Throwable ignored) {
            isDiscovering = false;
        }
    }

    @Override
    public synchronized void stopDiscovery() {
        discoveryRequested = false;
        clearResolveState();
        if (isDiscovering && nsdManager != null && discoveryListener != null) {
            try {
                nsdManager.stopServiceDiscovery(discoveryListener);
            } catch (Throwable ignored) {
            } finally {
                isDiscovering = false;
                discoveryListener = null;
            }
        }
        releaseMulticastLockIfIdle();
    }

    @Override
    public synchronized void registerService(Context context, int port, String deviceName) {
        if (isRegistered) {
            unregisterService();
        }
        try {
            if (nsdManager == null) {
                nsdManager = (NsdManager) context.getSystemService(Context.NSD_SERVICE);
            }
            if (nsdManager == null) {
                return;
            }
            if (appContext == null) {
                appContext = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            }
            registrationRequested = true;
            acquireMulticastLock();

            NsdServiceInfo serviceInfo = new NsdServiceInfo();
            String requestedName = deviceName != null && deviceName.length() > 0 ? deviceName : PeerNames.DEFAULT_NAME;
            serviceInfo.setServiceName(requestedName);
            serviceInfo.setServiceType(SERVICE_TYPE);
            serviceInfo.setPort(port);
            ownName = requestedName;
            ownPort = port;

            registrationListener = new NsdManager.RegistrationListener() {
                @Override
                public void onRegistrationFailed(NsdServiceInfo serviceInfo, int errorCode) {
                    isRegistered = false;
                }

                @Override
                public void onUnregistrationFailed(NsdServiceInfo serviceInfo, int errorCode) {
                }

                @Override
                public void onServiceRegistered(NsdServiceInfo serviceInfo) {
                    synchronized (Api16Discovery.this) {
                        isRegistered = true;
                        if (serviceInfo != null && serviceInfo.getServiceName() != null) {
                            ownName = serviceInfo.getServiceName();
                        }
                    }
                }

                @Override
                public void onServiceUnregistered(NsdServiceInfo serviceInfo) {
                    isRegistered = false;
                }
            };

            nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener);
        } catch (Throwable ignored) {
            isRegistered = false;
        }
    }

    @Override
    public synchronized void unregisterService() {
        if (isRegistered && nsdManager != null && registrationListener != null) {
            try {
                nsdManager.unregisterService(registrationListener);
            } catch (Throwable ignored) {
            } finally {
                isRegistered = false;
                registrationListener = null;
            }
        }
        registrationRequested = false;
        releaseMulticastLockIfIdle();
    }

    // ---- multicast lock (Wi-Fi drops multicast without it) ----

    private synchronized void acquireMulticastLock() {
        try {
            if (multicastLock == null && appContext != null) {
                WifiManager wm = (WifiManager) appContext.getSystemService(Context.WIFI_SERVICE);
                if (wm != null) {
                    multicastLock = wm.createMulticastLock("LanShare:Nsd");
                    multicastLock.setReferenceCounted(false);
                }
            }
            if (multicastLock != null && !multicastLock.isHeld()) {
                multicastLock.acquire();
            }
        } catch (Throwable ignored) {
        }
    }

    private synchronized void releaseMulticastLockIfIdle() {
        if (discoveryRequested || registrationRequested) {
            return;
        }
        try {
            if (multicastLock != null && multicastLock.isHeld()) {
                multicastLock.release();
            }
        } catch (Throwable ignored) {
        }
    }

    // ---- resolve queue (one resolve at a time) ----

    private synchronized void clearResolveState() {
        generation++;
        resolveQueue.clear();
        resolvingInfo = null;
        resolving = false;
        resolveAttempts = 0;
        handler.removeCallbacksAndMessages(null);
    }

    private synchronized void removeFromQueue(String name) {
        if (name == null) {
            return;
        }
        Iterator<NsdServiceInfo> it = resolveQueue.iterator();
        while (it.hasNext()) {
            if (name.equals(it.next().getServiceName())) {
                it.remove();
            }
        }
    }

    private synchronized void enqueueResolve(NsdServiceInfo info) {
        String name = info.getServiceName();
        if (name == null || name.equals(ownName)) {
            return;
        }
        if (resolvingInfo != null && name.equals(resolvingInfo.getServiceName())) {
            return;
        }
        for (NsdServiceInfo q : resolveQueue) {
            if (name.equals(q.getServiceName())) {
                return;
            }
        }
        resolveQueue.add(info);
        resolveNext();
    }

    private synchronized void resolveNext() {
        if (resolving) {
            return;
        }
        NsdServiceInfo next = resolveQueue.poll();
        if (next == null) {
            return;
        }
        resolving = true;
        resolvingInfo = next;
        resolveAttempts = 0;
        startResolve(next);
    }

    private synchronized void finishResolve(int gen) {
        if (gen != generation) {
            return;
        }
        resolving = false;
        resolvingInfo = null;
        resolveAttempts = 0;
        resolveNext();
    }

    private synchronized void startResolve(final NsdServiceInfo info) {
        final int gen = generation;
        if (nsdManager == null) {
            finishResolve(gen);
            return;
        }
        try {
            nsdManager.resolveService(info, new NsdManager.ResolveListener() {
                @Override
                public void onResolveFailed(NsdServiceInfo si, int errorCode) {
                    synchronized (Api16Discovery.this) {
                        if (gen != generation) {
                            return;
                        }
                        if (errorCode == FAILURE_ALREADY_ACTIVE && resolveAttempts < RESOLVE_RETRY_MAX) {
                            resolveAttempts++;
                            handler.postDelayed(new Runnable() {
                                @Override
                                public void run() {
                                    synchronized (Api16Discovery.this) {
                                        if (gen == generation && resolving && resolvingInfo == info) {
                                            startResolve(info);
                                        }
                                    }
                                }
                            }, RESOLVE_RETRY_DELAY_MS);
                            return;
                        }
                        finishResolve(gen);
                    }
                }

                @Override
                public void onServiceResolved(NsdServiceInfo resolved) {
                    DiscoveryCallback cb;
                    synchronized (Api16Discovery.this) {
                        if (gen != generation) {
                            return;
                        }
                        cb = currentCallback;
                    }
                    try {
                        if (resolved != null && cb != null) {
                            InetAddress host = resolved.getHost();
                            if (host != null) {
                                String ip = host.getHostAddress();
                                int port = resolved.getPort();
                                if (!isSelf(ip, port)) {
                                    String name = resolved.getServiceName();
                                    cb.onPeerFound(new DiscoveredPeer(ip + ":" + port, name, ip, port, false));
                                }
                            }
                        }
                    } finally {
                        finishResolve(gen);
                    }
                }
            });
        } catch (Throwable ignored) {
            finishResolve(gen);
        }
    }

    private synchronized boolean isSelf(String ip, int port) {
        if (ip == null || port != ownPort || appContext == null) {
            return false;
        }
        int pct = ip.indexOf('%');
        String bare = pct >= 0 ? ip.substring(0, pct) : ip;
        try {
            List<String> mine = ApiCompat.getNetworkIpPort().getAllCandidateIps(appContext);
            if (mine != null) {
                for (String m : mine) {
                    if (m != null && m.equals(bare)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
