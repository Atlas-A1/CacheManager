package com.app.cachemanager;

import java.util.Locale;

final class Fmt {
    private static final String LRI = "\u2066";
    private static final String PDI = "\u2069";

    private Fmt() {
    }

    /** Isolates a left-to-right run so it renders correctly inside Arabic RTL text. */
    static String ltr(String s) {
        return LRI + s + PDI;
    }

    static String bytes(long b) {
        if (b < 0) b = 0;
        // Decimal (SI) units, matching Android Settings > Storage.
        double gb = 1000000000.0;
        double mb = 1000000.0;
        double kb = 1000.0;
        if (b >= gb) return ltr(String.format(Locale.US, "%.2f GB", b / gb));
        if (b >= 100 * mb) return ltr(String.format(Locale.US, "%.0f MB", b / mb));
        if (b >= mb) return ltr(String.format(Locale.US, "%.1f MB", b / mb));
        if (b >= kb) return ltr(String.format(Locale.US, "%.0f KB", b / kb));
        return ltr(b + " B");
    }

    static String pct(double v) {
        return ltr(String.format(Locale.US, "%.1f%%", v));
    }

    static String pct2(double v) {
        return ltr(String.format(Locale.US, "%.2f%%", v));
    }
}
