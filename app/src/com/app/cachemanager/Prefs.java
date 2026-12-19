package com.app.cachemanager;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class Prefs {
    private static final String NAME = "cache_manager";
    private static final String K_KNOWN = "known_packages";
    private static final String K_BASELINE = "baseline_done";
    private static final String K_NEW = "new_packages";
    private static final String K_WATCH = "watch_enabled";
    private static final String K_SAFE = "safe_mode";
    private static final String K_LANG = "language";
    private static final long NEW_TTL_MS = 3L * 24 * 3600 * 1000;

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        Context app = c.getApplicationContext();
        return (app != null ? app : c).getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    static synchronized boolean hasBaseline(Context c) {
        return sp(c).getBoolean(K_BASELINE, false);
    }

    static synchronized Set<String> getKnown(Context c) {
        Set<String> s = sp(c).getStringSet(K_KNOWN, null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }

    static synchronized void setKnown(Context c, Collection<String> pkgs) {
        sp(c).edit().putStringSet(K_KNOWN, new HashSet<String>(pkgs)).putBoolean(K_BASELINE, true).commit();
    }

    static synchronized Map<String, Long> getNewMap(Context c) {
        long now = System.currentTimeMillis();
        Map<String, Long> map = new HashMap<String, Long>();
        boolean changed = false;
        Set<String> raw = sp(c).getStringSet(K_NEW, Collections.<String>emptySet());
        for (String e : raw) {
            int i = e.lastIndexOf('|');
            if (i <= 0) {
                changed = true;
                continue;
            }
            String pkg = e.substring(0, i);
            long ts;
            try {
                ts = Long.parseLong(e.substring(i + 1));
            } catch (Exception ex) {
                changed = true;
                continue;
            }
            if (now - ts > NEW_TTL_MS) {
                changed = true;
                continue;
            }
            map.put(pkg, ts);
        }
        if (changed) saveNew(c, map);
        return map;
    }

    private static void saveNew(Context c, Map<String, Long> map) {
        Set<String> set = new HashSet<String>();
        for (Map.Entry<String, Long> en : map.entrySet()) set.add(en.getKey() + "|" + en.getValue());
        sp(c).edit().putStringSet(K_NEW, set).commit();
    }

    static synchronized void addNew(Context c, Collection<String> added, Collection<String> removed) {
        Map<String, Long> map = getNewMap(c);
        long now = System.currentTimeMillis();
        for (String p : added) map.put(p, now);
        for (String p : removed) map.remove(p);
        saveNew(c, map);
    }

    static synchronized void dismissNew(Context c) {
        sp(c).edit().putStringSet(K_NEW, new HashSet<String>()).commit();
    }

    static synchronized void dismissNewOne(Context c, String pkg) {
        Map<String, Long> map = getNewMap(c);
        if (map.remove(pkg) != null) saveNew(c, map);
    }

    static synchronized boolean isWatchEnabled(Context c) {
        return sp(c).getBoolean(K_WATCH, false);
    }

    static synchronized void setWatchEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean(K_WATCH, v).commit();
    }

    static synchronized boolean isSafeMode(Context c) {
        return sp(c).getBoolean(K_SAFE, true);
    }

    static synchronized void setSafeMode(Context c, boolean v) {
        sp(c).edit().putBoolean(K_SAFE, v).commit();
    }

    /** Returns "ar" or "en"; defaults to Arabic. */
    static synchronized String getLanguage(Context c) {
        String v = sp(c).getString(K_LANG, "ar");
        return "en".equals(v) ? "en" : "ar";
    }

    static synchronized void setLanguage(Context c, String lang) {
        sp(c).edit().putString(K_LANG, "en".equals(lang) ? "en" : "ar").commit();
    }
}
