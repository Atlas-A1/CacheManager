package com.app.cachemanager;

import android.content.Context;
import android.content.Intent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Keeps the persisted snapshot of installed packages in sync and reports installs / uninstalls. */
final class PackageTracker {
    static final String ACTION_PACKAGES_CHANGED = "com.app.cachemanager.PACKAGES_CHANGED";

    static final class Change {
        final List<String> added = new ArrayList<String>();
        final List<String> removed = new ArrayList<String>();
        boolean baselineOnly;
    }

    private PackageTracker() {
    }

    /** Compares the given package set with the stored snapshot and updates the "new" badges. */
    static synchronized Change apply(Context ctx, Collection<String> current) {
        Change ch = new Change();
        Set<String> known = Prefs.getKnown(ctx);
        boolean baseline = Prefs.hasBaseline(ctx);
        if (baseline) {
            Set<String> cur = new LinkedHashSet<String>(current);
            for (String p : cur) if (!known.contains(p)) ch.added.add(p);
            for (String p : known) if (!cur.contains(p)) ch.removed.add(p);
        } else {
            ch.baselineOnly = true;
        }
        Prefs.setKnown(ctx, current);
        if (!ch.added.isEmpty() || !ch.removed.isEmpty()) {
            Prefs.addNew(ctx, ch.added, ch.removed);
        }
        return ch;
    }

    static void broadcastChanged(Context ctx) {
        try {
            Intent i = new Intent(ACTION_PACKAGES_CHANGED);
            i.setPackage(ctx.getPackageName());
            ctx.sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }

    static List<String> listPackageNames() {
        List<String> out = new ArrayList<String>();
        try {
            Process p = new ProcessBuilder("/system/bin/pm", "list", "packages").redirectErrorStream(true).start();
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("package:")) out.add(line.substring(8).trim());
            }
            br.close();
            p.waitFor();
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** Polls `pm list packages`, diffs, marks new apps, notifies and broadcasts when something changed. */
    static Change refreshFromSystem(Context ctx) {
        Change ch = new Change();
        List<String> names = listPackageNames();
        if (names.isEmpty()) return ch;
        ch = apply(ctx, names);
        if (!ch.added.isEmpty()) PackageNotifier.notifyNewApps(ctx, ch.added);
        if (!ch.added.isEmpty() || !ch.removed.isEmpty() || ch.baselineOnly) broadcastChanged(ctx);
        return ch;
    }
}
