package com.app.cachemanager;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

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

    /** Packages skipped by the "safe mode" toggle: critical system components. */
    static final Set<String> SAFE_SET = CleanRules.SAFE_SET;

    private CleanEngine() {
    }

    static List<String> filterSafe(Context ctx, List<AppInfo> targets, boolean safeMode, int[] skippedOut) {
        List<String> names = new ArrayList<String>();
        if (targets != null) {
            for (AppInfo a : targets) names.add(a == null ? null : a.pkg);
        }
        return CleanRules.filterSafe(names, safeMode, skippedOut);
    }

    static String buildScript(List<String> pkgs) {
        return CleanRules.buildScript(pkgs);
    }

    static void clearAsync(List<String> pkgs, final ProgressListener pl, final DoneListener done) {
        final List<String> targets = CleanRules.validPackages(pkgs);
        if (targets.isEmpty()) {
            Outcome o = new Outcome();
            o.ok = true;
            done.onDone(o);
            return;
        }
        final int total = targets.size();
        String script = CleanRules.buildScript(targets);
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
