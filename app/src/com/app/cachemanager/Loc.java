package com.app.cachemanager;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/** Resolves the in-app language preference and builds localized contexts. */
final class Loc {
    static final String AR = "ar";
    static final String EN = "en";

    private Loc() {
    }

    static String get(Context c) {
        return Prefs.getLanguage(c);
    }

    static boolean isEnglish(Context c) {
        return EN.equals(Prefs.getLanguage(c));
    }

    static Locale locale(Context c) {
        return EN.equals(Prefs.getLanguage(c)) ? Locale.ENGLISH : Locale.forLanguageTag(AR);
    }

    /** Returns a context whose resources and layout direction follow the in-app language. */
    static Context wrap(Context base) {
        Locale l = locale(base);
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(l);
        cfg.setLayoutDirection(l);
        return base.createConfigurationContext(cfg);
    }

    /** Localized string lookup for components whose own context follows the system locale (services, receivers). */
    static String t(Context c, int resId, Object... args) {
        Context w = wrap(c);
        return args == null || args.length == 0 ? w.getString(resId) : w.getString(resId, args);
    }
}
