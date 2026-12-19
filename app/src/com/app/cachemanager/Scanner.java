package com.app.cachemanager;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.StatFs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads cache sizes, package flags and labels, and builds an immutable UI snapshot. */
final class Scanner {
    static final class Snapshot {
        List<AppInfo> apps;
        long totalCache;
        long totalBytes;
        long freeBytes;
        int total;
        int system;
        int user;
        int disabled;
        int newCount;
        long stampedAt;
        String error;
        boolean rootOk;
    }

    private Scanner() {
    }

    static Snapshot scan(Context ctx) {
        Snapshot s = new Snapshot();
        s.apps = new ArrayList<AppInfo>();
        RootShell.Result r = RootShell.get().runSync(buildScanScript(), 120000);
        if (!r.ok()) {
            s.rootOk = false;
            s.error = Loc.t(ctx, r.timedOut ? R.string.err_root_timeout : R.string.err_root_denied);
            return s;
        }
        List<String> parts = splitSections(r.output);
        Set<String> all = parsePkgList(parts.size() > 0 ? parts.get(0) : "");
        Set<String> sys = parsePkgList(parts.size() > 1 ? parts.get(1) : "");
        Set<String> dis = parsePkgList(parts.size() > 2 ? parts.get(2) : "");
        Map<String, Long> cacheMap = parseCaches(parts.size() > 3 ? parts.get(3) : "");
        all.remove("android");
        sys.remove("android");
        dis.remove("android");
        if (all.isEmpty()) {
            s.rootOk = false;
            s.error = Loc.t(ctx, R.string.err_list);
            return s;
        }
        PackageManager pm = ctx.getPackageManager();

        PackageTracker.Change ch = PackageTracker.apply(ctx, all);
        if (!ch.added.isEmpty() || !ch.removed.isEmpty() || ch.baselineOnly) {
            if (!ch.added.isEmpty()) PackageNotifier.notifyNewApps(ctx, ch.added);
            PackageTracker.broadcastChanged(ctx);
        }
        Map<String, Long> newMap = Prefs.getNewMap(ctx);

        List<AppInfo> apps = new ArrayList<AppInfo>(all.size());
        for (String pkg : all) {
            AppInfo a = new AppInfo();
            a.pkg = pkg;
            a.system = sys.contains(pkg);
            a.enabled = !dis.contains(pkg);
            a.isNew = newMap.containsKey(pkg);
            Long cache = cacheMap.get(pkg);
            if (cache != null) a.cache = cache;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                CharSequence lbl = pm.getApplicationLabel(ai);
                a.label = lbl == null ? pkg : lbl.toString().trim();
                if (a.label.isEmpty()) a.label = pkg;
            } catch (Throwable t) {
                a.label = pkg;
            }
            apps.add(a);
        }
        Collections.sort(apps, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo x, AppInfo y) {
                int c = Long.compare(y.cache, x.cache);
                return c != 0 ? c : x.label.compareToIgnoreCase(y.label);
            }
        });
        long totalCache = 0;
        int nSys = 0, nDis = 0, nNew = 0;
        for (AppInfo a : apps) {
            totalCache += a.cache;
            if (a.system) nSys++;
            if (!a.enabled) nDis++;
            if (a.isNew) nNew++;
        }
        s.apps = apps;
        s.totalCache = totalCache;
        s.total = apps.size();
        s.system = nSys;
        s.user = apps.size() - nSys;
        s.disabled = nDis;
        s.newCount = nNew;
        long systemSize = parseSystemSize(parts.size() > 4 ? parts.get(4) : "");
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getAbsolutePath());
            // Match Settings > Storage: nominal total size from diskstats, real free space.
            s.totalBytes = systemSize > 0 ? systemSize : st.getTotalBytes();
            s.freeBytes = st.getAvailableBytes();
        } catch (Throwable ignored) {
            if (systemSize > 0) s.totalBytes = systemSize;
        }
        s.stampedAt = System.currentTimeMillis();
        s.rootOk = true;
        return s;
    }

    /** Reads the nominal total storage size shown by Android Settings (System Size). */
    private static long parseSystemSize(String text) {
        if (text == null) return 0;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (!line.startsWith("System Size:")) continue;
            try {
                return Long.parseLong(line.substring("System Size:".length()).trim());
            } catch (Throwable ignored) {
                return 0;
            }
        }
        return 0;
    }

    private static String buildScanScript() {
        return "pm list packages; echo '@@SECT@@'; pm list packages -s; echo '@@SECT@@'; pm list packages -d; echo '@@SECT@@'; "
                + "du -sk /data/data/*/cache /data/data/*/code_cache /data/user_de/0/*/cache /data/media/0/Android/data/*/cache 2>/dev/null; "
                + "echo '@@SECT@@'; dumpsys diskstats 2>/dev/null | grep -E '^(System Size|Data-Free):'\n";
    }

    static Map<String, Long> parseCaches(String text) {
        Map<String, Long> kbMap = new java.util.HashMap<String, Long>();
        if (text == null) return new java.util.HashMap<String, Long>();
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            int tab = line.indexOf('\t');
            if (tab <= 0) {
                tab = line.indexOf(' ');
            }
            if (tab <= 0) continue;
            long kb;
            try {
                kb = Long.parseLong(line.substring(0, tab).trim());
            } catch (Throwable ignored) {
                continue;
            }
            String path = line.substring(tab + 1).trim();
            String pkg = null;
            if (path.startsWith("/data/data/")) {
                pkg = between(path, "/data/data/");
            } else if (path.startsWith("/data/user_de/0/")) {
                pkg = between(path, "/data/user_de/0/");
            } else if (path.startsWith("/data/media/0/Android/data/")) {
                pkg = between(path, "/data/media/0/Android/data/");
            }
            if (pkg == null || pkg.isEmpty()) continue;
            Long cur = kbMap.get(pkg);
            kbMap.put(pkg, (cur == null ? 0L : cur) + kb);
        }
        Map<String, Long> out = new java.util.HashMap<String, Long>();
        for (Map.Entry<String, Long> e : kbMap.entrySet()) {
            out.put(e.getKey(), e.getValue() * 1024L);
        }
        return out;
    }

    private static String between(String path, String prefix) {
        String rest = path.substring(prefix.length());
        int slash = rest.indexOf('/');
        return slash > 0 ? rest.substring(0, slash) : rest;
    }

    static List<String> splitSections(String output) {
        List<String> parts = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (String line : output.split("\n", -1)) {
            if (line.trim().equals("@@SECT@@")) {
                parts.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(line).append('\n');
            }
        }
        parts.add(cur.toString());
        return parts;
    }

    static Set<String> parsePkgList(String text) {
        Set<String> out = new HashSet<String>();
        if (text == null) return out;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("package:")) {
                String p = line.substring(8).trim();
                if (!p.isEmpty()) out.add(p);
            }
        }
        return out;
    }
}
