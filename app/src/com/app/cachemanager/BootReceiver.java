package com.app.cachemanager;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        if (!Prefs.isWatchEnabled(context)) return;
        try {
            context.startForegroundService(new Intent(context, WatchService.class));
        } catch (Throwable ignored) {
        }
    }
}
