package com.app.cachemanager;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.StatFs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
        RootShell shell = RootShell.get();
        Map<String, Long> helperCaches = null;
        String helper = NativeHelper.path(ctx);
        if (helper != null) {
            RootShell.Result hr = shell.runSync(NativeHelper.scanCommand(helper), 120000);
            if (hr.ok() && hr.output.contains("@@SCAN_END@@")) {
                helperCaches = ScanParser.parseHelperCaches(hr.output);
            }
        }
        RootShell.Result r = shell.runSync(helperCaches != null ? buildMetaScript() : buildScanScript(), 120000);
        if (!r.ok()) {
            s.rootOk = false;
            s.error = Loc.t(ctx, r.timedOut ? R.string.err_root_timeout : R.string.err_root_denied);
            return s;
        }
        List<String> parts = ScanParser.splitSections(r.output);
        Set<String> all = ScanParser.parsePkgList(parts.size() > 0 ? parts.get(0) : "");
        Set<String> sys = ScanParser.parsePkgList(parts.size() > 1 ? parts.get(1) : "");
        Set<String> dis = ScanParser.parsePkgList(parts.size() > 2 ? parts.get(2) : "");
        Map<String, Long> cacheMap = helperCaches != null
                ? helperCaches
                : ScanParser.parseCaches(parts.size() > 3 ? parts.get(3) : "");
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
        long systemSize = ScanParser.parseSystemSize(parts.size() > 4 ? parts.get(4) : "");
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

    /** Legacy scan used when the native helper is unavailable. */
    private static String buildScanScript() {
        return "pm list packages; echo '@@SECT@@'; pm list packages -s; echo '@@SECT@@'; pm list packages -d; echo '@@SECT@@'; "
                + "du -sk /data/data/*/cache /data/data/*/code_cache /data/user_de/0/*/cache /data/media/0/Android/data/*/cache 2>/dev/null; "
                + "echo '@@SECT@@'; dumpsys diskstats 2>/dev/null | grep -E '^(System Size|Data-Free):'\n";
    }

    /** Package lists and disk stats without {@code du}; sizes come from the native helper. */
    private static String buildMetaScript() {
        return "pm list packages; echo '@@SECT@@'; pm list packages -s; echo '@@SECT@@'; pm list packages -d; echo '@@SECT@@'; "
                + "echo '@@SECT@@'; dumpsys diskstats 2>/dev/null | grep -E '^(System Size|Data-Free):'\n";
    }
}
