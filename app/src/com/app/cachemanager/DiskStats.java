package com.app.cachemanager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Parses the per-package sizes from `dumpsys diskstats`. */
final class DiskStats {
    static final class Entry {
        long app;
        long data;
        long cache;
    }

    final Map<String, Entry> map = new HashMap<String, Entry>();
    long totalCache = 0;

    static DiskStats parse(String text) {
        DiskStats ds = new DiskStats();
        if (text == null) return ds;
        String namesLine = null, appLine = null, dataLine = null, cacheLine = null;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("Package Names:")) namesLine = line;
            else if (line.startsWith("App Sizes:")) appLine = line;
            else if (line.startsWith("App Data Sizes:")) dataLine = line;
            else if (line.startsWith("Cache Sizes:")) cacheLine = line;
        }
        if (namesLine == null || cacheLine == null) return ds;
        List<String> names = parseNames(namesLine);
        long[] app = parseNums(appLine);
        long[] data = parseNums(dataLine);
        long[] cache = parseNums(cacheLine);
        int n = names.size();
        for (int i = 0; i < n; i++) {
            Entry e = new Entry();
            e.app = i < app.length ? app[i] : 0;
            e.data = i < data.length ? data[i] : 0;
            e.cache = i < cache.length ? cache[i] : 0;
            ds.map.put(names.get(i), e);
            ds.totalCache += e.cache;
        }
        return ds;
    }

    private static List<String> parseNames(String line) {
        List<String> out = new ArrayList<String>();
        int a = line.indexOf('[');
        int b = line.lastIndexOf(']');
        if (a < 0 || b <= a) return out;
        String body = line.substring(a + 1, b);
        for (String part : body.split(",")) {
            String p = part.trim();
            if (p.startsWith("\"")) p = p.substring(1);
            if (p.endsWith("\"")) p = p.substring(0, p.length() - 1);
            if (!p.isEmpty()) out.add(p);
        }
        return out;
    }

    private static long[] parseNums(String line) {
        if (line == null) return new long[0];
        int a = line.indexOf('[');
        int b = line.lastIndexOf(']');
        if (a < 0 || b <= a) return new long[0];
        String body = line.substring(a + 1, b).trim();
        if (body.isEmpty()) return new long[0];
        String[] parts = body.split(",");
        long[] out = new long[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Long.parseLong(parts[i].trim());
            } catch (Exception e) {
                out[i] = 0;
            }
        }
        return out;
    }
}
