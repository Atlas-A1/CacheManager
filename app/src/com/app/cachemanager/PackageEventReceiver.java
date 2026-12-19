package com.app.cachemanager;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Manifest receiver: keeps the package registry in sync even when the app UI/service is not running. */
public class PackageEventReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context context, Intent intent) {
        if (context == null || intent == null || intent.getAction() == null) return;
        final Context app = context.getApplicationContext();
        final String action = intent.getAction();
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    PackageTracker.refreshFromSystem(app);
                    if (Intent.ACTION_PACKAGE_CHANGED.equals(action) || Intent.ACTION_PACKAGE_REPLACED.equals(action)) {
                        PackageTracker.broadcastChanged(app);
                    }
                } catch (Throwable ignored) {
                } finally {
                    try {
                        pr.finish();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }, "pkg-event").start();
    }
}
