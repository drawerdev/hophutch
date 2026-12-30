// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.os.PowerManager;
import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.compat.Api35ServiceTimeout;
import io.github.drawerdev.lanshare.compat.ApiCompat;
import io.github.drawerdev.lanshare.compat.ForegroundPort;
import io.github.drawerdev.lanshare.compat.WifiLockPort;

/**
 * Foreground service keeping network transfers alive with WakeLock and WifiLock.
 * Handles Android 14 (API 34) dataSync requirement and Android 15 (API 35) onTimeout cleanly.
 */
public class TransferForegroundService extends Service {

    public static final String ACTION_START = "io.github.drawerdev.lanshare.action.START_SERVICE";
    public static final String ACTION_STOP = "io.github.drawerdev.lanshare.action.STOP_SERVICE";
    public static final String ACTION_UPDATE_PROGRESS = "io.github.drawerdev.lanshare.action.UPDATE_PROGRESS";


    private static final int NOTIFICATION_ID = 1001;

    private PowerManager.WakeLock wakeLock;
    private WifiLockPort wifiLockPort;
    private ForegroundPort foregroundPort;

    public static void start(Context context) {
        try {
            Intent intent = new Intent(context, TransferForegroundService.class);
            intent.setAction(ACTION_START);
            context.startService(intent);
        } catch (Throwable ignored) {
        }
    }

    public static void stop(Context context) {
        try {
            Intent intent = new Intent(context, TransferForegroundService.class);
            intent.setAction(ACTION_STOP);
            context.startService(intent);
        } catch (Throwable ignored) {
        }
    }

    /** Shows the engine's current state in the notification. */
    public static void update(Context context) {
        try {
            Intent intent = new Intent(context, TransferForegroundService.class);
            intent.setAction(ACTION_UPDATE_PROGRESS);
            context.startService(intent);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        foregroundPort = ApiCompat.getForegroundPort();
        wifiLockPort = ApiCompat.getWifiLockPort();

        acquireWakeLocks();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null && !TransferEngine.getInstance(this).needsForeground()) {
            // Restarted by the system after the process died: the server is gone
            releaseWakeLocks();
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        TransferEngine.Notice notice = TransferEngine.getInstance(this).currentNotice();
        if (intent == null || ACTION_START.equals(intent.getAction())) {
            // A STOP just before may have released the locks while the service stayed alive.
            acquireWakeLocks();
            foregroundPort.startForeground(this, NOTIFICATION_ID, getString(R.string.app_name),
                    notice.text, notice.percent, notice.percent >= 0 ? 100 : 0);
        } else if (ACTION_STOP.equals(intent.getAction())) {
            releaseWakeLocks();
            foregroundPort.stopForeground(this);
            stopSelf(startId);
            return START_NOT_STICKY;
        } else if (ACTION_UPDATE_PROGRESS.equals(intent.getAction())) {
            foregroundPort.updateNotification(this, NOTIFICATION_ID, getString(R.string.app_name),
                    notice.text, notice.percent, notice.percent >= 0 ? 100 : 0);
        }
        return START_STICKY;
    }

    /**
     * Android 15 (API 35+) foreground service timeout callback.
     * Overridden safely on API 9+ as primitive int parameters do not trigger Dalvik VerifyError.
     */
    public void onTimeout(final int startId, final int fgsType) {
        Api35ServiceTimeout.handleTimeout(this, startId, fgsType, new Api35ServiceTimeout.TimeoutHandler() {
            @Override
            public void onServiceTimeout(int sId, int type) {
                releaseWakeLocks();
                if (foregroundPort != null) {
                    foregroundPort.stopForeground(TransferForegroundService.this);
                }
            }
        });
    }

    @Override
    public void onDestroy() {
        releaseWakeLocks();
        if (foregroundPort != null) {
            foregroundPort.stopForeground(this);
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private synchronized void acquireWakeLocks() {
        try {
            if (wakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PocketHop:TransferWakeLock");
                    wakeLock.setReferenceCounted(false);
                    wakeLock.acquire();
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            if (wifiLockPort != null) {
                wifiLockPort.acquire(this);
            }
        } catch (Throwable ignored) {
        }
    }

    private synchronized void releaseWakeLocks() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Throwable ignored) {
        } finally {
            wakeLock = null;
        }

        try {
            if (wifiLockPort != null) {
                wifiLockPort.release();
            }
        } catch (Throwable ignored) {
        }
    }
}
