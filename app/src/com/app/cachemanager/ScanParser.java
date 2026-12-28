package com.app.cachemanager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure parsers for root shell output (package lists, {@code du} output, diskstats and sections).
 *
 * <p>Kept free of Android dependencies so the parsing rules can be tested on a plain JVM.</p>
 */
final class ScanParser {
    private ScanParser() {
    }

    /** Reads the nominal total storage size shown by Android Settings (System Size). */
    static long parseSystemSize(String text) {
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

    static Map<String, Long> parseCaches(String text) {
        Map<String, Long> kbMap = new HashMap<String, Long>();
        if (text == null) return new HashMap<String, Long>();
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
        Map<String, Long> out = new HashMap<String, Long>();
        for (Map.Entry<String, Long> e : kbMap.entrySet()) {
            out.put(e.getKey(), e.getValue() * 1024L);
        }
        return out;
    }

    /**
     * Parses native helper output: lines of {@code package<TAB>bytes} followed
     * by the {@code @@SCAN_END@@} sentinel.  Invalid lines are ignored.
     */
    static Map<String, Long> parseHelperCaches(String text) {
        Map<String, Long> out = new HashMap<String, Long>();
        if (text == null) return out;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if ("@@SCAN_END@@".equals(line)) break;
            int tab = line.indexOf('\t');
            if (tab <= 0) continue;
            String pkg = line.substring(0, tab).trim();
            if (!CleanRules.isValidPackage(pkg)) continue;
            long bytes;
            try {
                bytes = Long.parseLong(line.substring(tab + 1).trim());
            } catch (Throwable ignored) {
                continue;
            }
            if (bytes < 0) continue;
            Long cur = out.get(pkg);
            out.put(pkg, (cur == null ? 0L : cur) + bytes);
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
        if (output == null) {
            parts.add("");
            return parts;
        }
        // A single trailing newline is the line terminator of the last line, not an extra line.
        String text = output.endsWith("\n") ? output.substring(0, output.length() - 1) : output;
        for (String line : text.split("\n", -1)) {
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
