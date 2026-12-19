package com.app.cachemanager;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.List;

final class PackageNotifier {
    static final String CHANNEL_WATCH = "watch";
    static final String CHANNEL_NEW = "new_apps";
    static final int ID_WATCH = 1001;
    static final int ID_NEW_BASE = 2000;

    private PackageNotifier() {
    }

    static void createChannels(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel w = new NotificationChannel(CHANNEL_WATCH,
                Loc.t(ctx, R.string.channel_watch_name), NotificationManager.IMPORTANCE_LOW);
        w.setShowBadge(false);
        w.setDescription(Loc.t(ctx, R.string.channel_watch_desc));
        NotificationChannel n = new NotificationChannel(CHANNEL_NEW,
                Loc.t(ctx, R.string.channel_new_name), NotificationManager.IMPORTANCE_DEFAULT);
        n.setDescription(Loc.t(ctx, R.string.channel_new_desc));
        nm.createNotificationChannel(w);
        nm.createNotificationChannel(n);
    }

    static Notification buildWatch(Context ctx) {
        Intent open = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(ctx, CHANNEL_WATCH)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(Loc.t(ctx, R.string.notif_watch_title))
                .setContentText(Loc.t(ctx, R.string.notif_watch_text))
                .setOngoing(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setContentIntent(pi)
                .build();
    }

    static void notifyNewApps(Context ctx, List<String> pkgs) {
        if (pkgs == null || pkgs.isEmpty()) return;
        if (!Prefs.isWatchEnabled(ctx)) return;
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 33
                && ctx.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        PackageManager pm = ctx.getPackageManager();
        for (String pkg : pkgs) {
            if ("android".equals(pkg)) continue;
            String label = pkg;
            try {
                label = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
            } catch (Throwable ignored) {
            }
            Intent open = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi = PendingIntent.getActivity(ctx, pkg.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(ctx, CHANNEL_NEW)
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle(Loc.t(ctx, R.string.notif_new_title, label))
                    .setContentText(Loc.t(ctx, R.string.notif_new_text))
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build();
            try {
                int id = ID_NEW_BASE + ((pkg.hashCode() & 0x7FFFFFFF) % 5000);
                nm.notify(id, n);
            } catch (Throwable ignored) {
            }
        }
    }
}
