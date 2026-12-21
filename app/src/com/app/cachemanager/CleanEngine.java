package com.app.cachemanager;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Safe batch cache cleaner: deletes only the contents of cache directories via root. */
final class CleanEngine {
    interface ProgressListener {
        void onStart(int total);

        void onProgress(int done, int total, String pkg);
    }

    interface DoneListener {
        void onDone(Outcome o);
    }

    static final class Outcome {
        int total;
        int completed;
        long elapsedMs;
        boolean ok;
        boolean timedOut;
        int errorRes;
    }

    private static final Pattern PKG = Pattern.compile("^[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+$");

    /** Packages skipped by the "safe mode" toggle: critical system components. */
    static final Set<String> SAFE_SET = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
            "com.android.systemui",
            "com.android.phone",
            "com.android.bluetooth",
            "com.android.settings",
            "com.android.providers.settings",
            "com.android.providers.media",
            "com.google.android.providers.media.module",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.shell",
            "com.android.providers.contacts",
            "com.android.providers.telephony",
            "com.android.server.telecom",
            "com.android.mtp",
            "com.android.keychain",
            "com.android.providers.blockednumber",
            "com.android.providers.userdictionary",
            "com.android.localtransport",
            "com.android.providers.downloads",
            "com.android.externalstorage"
    )));

    private CleanEngine() {
    }

    private static boolean isValidPackage(String pkg) {
        return pkg != null && !"android".equals(pkg) && PKG.matcher(pkg).matches();
    }

    private static List<String> validPackages(List<String> pkgs) {
        List<String> out = new ArrayList<String>();
        if (pkgs != null) {
            for (String pkg : pkgs) {
                if (isValidPackage(pkg)) out.add(pkg);
            }
        }
        return out;
    }

    static List<String> filterSafe(Context ctx, List<AppInfo> targets, boolean safeMode, int[] skippedOut) {
        List<String> out = new ArrayList<String>();
        int skipped = 0;
        for (AppInfo a : targets) {
            if (a == null || !isValidPackage(a.pkg)) {
                skipped++;
                continue;
            }
            if (safeMode && SAFE_SET.contains(a.pkg)) {
                skipped++;
                continue;
            }
            out.add(a.pkg);
        }
        if (skippedOut != null && skippedOut.length > 0) skippedOut[0] = skipped;
        return out;
    }

    static String buildScript(List<String> pkgs) {
        StringBuilder sb = new StringBuilder();
        sb.append("_n=0\n");
        if (pkgs != null) {
            for (String pkg : pkgs) {
                if (!isValidPackage(pkg)) continue;
                // Signal the package being cleaned first, then report completion only after deletion.
                sb.append("_n=$((_n+1)); echo \"@@S:$_n:").append(pkg).append("\"\n");
                sb.append("for d in /data/data/").append(pkg).append("/cache /data/data/").append(pkg).append("/code_cache")
                        .append(" /data/user_de/0/").append(pkg).append("/cache")
                        .append(" /data/media/0/Android/data/").append(pkg).append("/cache; do ")
                        .append("if [ -d \"$d\" ]; then find \"$d\" -mindepth 1 -delete >/dev/null; fi; done\n");
                sb.append("echo \"@@P:$_n:").append(pkg).append("\"\n");
            }
        }
        sb.append("echo '@@CLEAN_END@@'\n");
        return sb.toString();
    }

    static void clearAsync(List<String> pkgs, final ProgressListener pl, final DoneListener done) {
        final List<String> targets = validPackages(pkgs);
        if (targets.isEmpty()) {
            Outcome o = new Outcome();
            o.ok = true;
            done.onDone(o);
            return;
        }
        final int total = targets.size();
        String script = buildScript(targets);
        final long t0 = System.currentTimeMillis();
        if (pl != null) pl.onStart(total);
        final int[] count = {0};
        RootShell.get().submit(script, Math.max(120000L, total * 8000L), new RootShell.LineCallback() {
            @Override
            public void onLine(String line) {
                if (line.startsWith("@@S:") || line.startsWith("@@P:")) {
                    int i = 0;
                    String pkg = "";
                    try {
                        int c1 = line.indexOf(':', 4);
                        i = Integer.parseInt(line.substring(4, c1));
                        pkg = line.substring(c1 + 1).trim();
                    } catch (Throwable ignored) {
                    }
                    if (line.startsWith("@@P:")) {
                        count[0] = i;
                    }
                    if (pl != null) pl.onProgress(Math.min(count[0], total), total, pkg);
                }
            }
        }, new RootShell.DoneCallback() {
            @Override
            public void onDone(RootShell.Result r) {
                if (!r.ok()) {
                    android.util.Log.w("CleanEngine", "rc=" + r.exit + " timeout=" + r.timedOut + " out=" + (r.output.length() > 500 ? r.output.substring(0, 500) : r.output));
                }
                Outcome o = new Outcome();
                o.total = total;
                o.completed = Math.min(count[0], total);
                o.elapsedMs = System.currentTimeMillis() - t0;
                o.ok = r.ok();
                o.timedOut = r.timedOut;
                if (!o.ok) {
                    o.errorRes = r.timedOut ? R.string.err_timeout : (r.unavailable ? R.string.err_root_unavailable : R.string.err_clean_failed);
                }
                done.onDone(o);
            }
        });
    }
}
