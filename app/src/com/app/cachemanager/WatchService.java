package com.app.cachemanager;

import android.app.Notification;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Foreground service that keeps the package registry live while enabled. */
public class WatchService extends Service {
    private static final long POLL_MS = 60_000L;

    private Handler handler;
    private ExecutorService exec;
    private BroadcastReceiver receiver;

    private final Runnable debounced = new Runnable() {
        @Override
        public void run() {
            refresh();
        }
    };

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            refresh();
            if (handler != null) handler.postDelayed(this, POLL_MS);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        exec = Executors.newSingleThreadExecutor();
        PackageNotifier.createChannels(this);
        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (handler != null) {
                    handler.removeCallbacks(debounced);
                    handler.postDelayed(debounced, 1200);
                }
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        try {
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_EXPORTED);
            else registerReceiver(receiver, f);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Prefs.isWatchEnabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            startForeground(PackageNotifier.ID_WATCH, PackageNotifier.buildWatch(this));
        } catch (Throwable ignored) {
        }
        if (handler != null) {
            handler.removeCallbacks(poll);
            handler.post(poll);
        }
        return START_STICKY;
    }

    private void refresh() {
        if (exec == null || exec.isShutdown()) return;
        try {
            exec.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        PackageTracker.refreshFromSystem(getApplicationContext());
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onDestroy() {
        if (handler != null) handler.removeCallbacksAndMessages(null);
        if (receiver != null) {
            try {
                unregisterReceiver(receiver);
            } catch (Throwable ignored) {
            }
        }
        if (exec != null) exec.shutdownNow();
        try {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
