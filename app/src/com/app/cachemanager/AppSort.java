package com.app.cachemanager;

import java.text.Collator;
import java.util.Comparator;
import java.util.Locale;

/**
 * Locale-aware ordering for app labels.
 *
 * <p>Kept free of Android dependencies so the ordering rules can be exercised by plain JVM tests.</p>
 */
final class AppSort {
    private AppSort() {
    }

    static Comparator<AppInfo> byName() {
        final Collator collator = Collator.getInstance(Locale.ENGLISH);
        collator.setStrength(Collator.PRIMARY);
        collator.setDecomposition(Collator.CANONICAL_DECOMPOSITION);
        return new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo x, AppInfo y) {
                String xl = x.label == null ? "" : x.label;
                String yl = y.label == null ? "" : y.label;
                String a = nameKey(xl);
                String b = nameKey(yl);
                int ra = nameRank(a);
                int rb = nameRank(b);
                if (ra != rb) return ra < rb ? -1 : 1;
                int c = collator.compare(a, b);
                if (c != 0) return c;
                c = xl.compareToIgnoreCase(yl);
                if (c != 0) return c;
                String xp = x.pkg == null ? "" : x.pkg;
                String yp = y.pkg == null ? "" : y.pkg;
                return xp.compareToIgnoreCase(yp);
            }
        };
    }

    /** Strips whitespace, Arabic diacritics, tatweel and invisible bidi marks before collation. */
    static String nameKey(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isWhitespace(cp) || cp == 0x0640 || cp == 0x200B || cp == 0x200C || cp == 0x200D
                    || cp == 0x200E || cp == 0x200F || cp == 0xFEFF
                    || (cp >= 0x202A && cp <= 0x202E) || (cp >= 0x2066 && cp <= 0x2069)) {
                continue;
            }
            int type = Character.getType(cp);
            if (type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
                    || type == Character.COMBINING_SPACING_MARK) {
                continue;
            }
            sb.appendCodePoint(cp);
        }
        return sb.toString();
    }

    /** Letter-starting labels sort before digit/symbol-starting labels; empty labels go last. */
    static int nameRank(String key) {
        if (key == null || key.isEmpty()) return 2;
        return Character.isLetter(key.codePointAt(0)) ? 0 : 1;
    }
}
