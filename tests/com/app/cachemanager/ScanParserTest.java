package com.app.cachemanager;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Plain JVM checks for root output parsers. */
public final class ScanParserTest {
    private static int checks = 0;

    public static void main(String[] args) {
        splitsSections();
        parsesPackageLists();
        parsesAndSumsCacheSizes();
        parsesHelperCaches();
        parsesSystemSize();
        System.out.println("ScanParserTest: " + checks + " checks passed");
    }

    private static void splitsSections() {
        List<String> parts = ScanParser.splitSections("a\n@@SECT@@\nb\n@@SECT@@\nc");
        check("section count", parts.size() == 3);
        check("section 0", "a\n".equals(parts.get(0)));
        check("section 1", "b\n".equals(parts.get(1)));
        check("section 2", "c\n".equals(parts.get(2)));

        List<String> single = ScanParser.splitSections("only\n");
        check("single section count", single.size() == 1);
        check("single section content", "only\n".equals(single.get(0)));
    }

    private static void parsesPackageLists() {
        Set<String> pkgs = ScanParser.parsePkgList(
                "package:com.a\npackage:com.b\nnoise line\npackage:   \n  package:com.c  \npackage:com.a\n");
        check("package list size", pkgs.size() == 3);
        check("contains com.a", pkgs.contains("com.a"));
        check("contains com.b", pkgs.contains("com.b"));
        check("contains trimmed com.c", pkgs.contains("com.c"));
        check("null package list is empty", ScanParser.parsePkgList(null).isEmpty());
    }

    private static void parsesAndSumsCacheSizes() {
        String text = ""
                + "1024\t/data/data/com.a/cache\n"
                + "2048 /data/data/com.a/code_cache\n"
                + "512\t/data/user_de/0/com.a/cache\n"
                + "100\t/data/media/0/Android/data/com.b/cache\n"
                + "50\t/data/data/com.c/cache/extra\n"
                + "77\t/other/path/com.d/cache\n"
                + "bad\t/data/data/com.e/cache\n"
                + "12\t/data/data/com.f\n";
        Map<String, Long> caches = ScanParser.parseCaches(text);
        check("cache map size", caches.size() == 4);
        check("com.a sums all cache locations", Long.valueOf(3584L * 1024L).equals(caches.get("com.a")));
        check("com.b external cache", Long.valueOf(100L * 1024L).equals(caches.get("com.b")));
        check("nested path extracts package", Long.valueOf(50L * 1024L).equals(caches.get("com.c")));
        check("unrelated path ignored", !caches.containsKey("com.d"));
        check("non-numeric line ignored", !caches.containsKey("com.e"));
        check("cache path without trailing slash handled", Long.valueOf(12L * 1024L).equals(caches.get("com.f")));
        check("null cache text is empty", ScanParser.parseCaches(null).isEmpty());
    }

    private static void parsesHelperCaches() {
        String text = ""
                + "com.a\t524288\n"
                + "com.a\t1024\n"
                + "bad/pkg\t4096\n"
                + "android\t999\n"
                + "com.b\tnotanumber\n"
                + "com.c\t-5\n"
                + "notab 123\n"
                + "@@SCAN_END@@\n"
                + "com.d\t777\n";
        Map<String, Long> caches = ScanParser.parseHelperCaches(text);
        check("helper map size", caches.size() == 1);
        check("helper sums same package", Long.valueOf(525312L).equals(caches.get("com.a")));
        check("helper ignores invalid package", !caches.containsKey("bad/pkg"));
        check("helper ignores android", !caches.containsKey("android"));
        check("helper ignores non-numeric size", !caches.containsKey("com.b"));
        check("helper ignores negative size", !caches.containsKey("com.c"));
        check("helper stops at sentinel", !caches.containsKey("com.d"));
        check("helper null text is empty", ScanParser.parseHelperCaches(null).isEmpty());
        check("helper empty text is empty", ScanParser.parseHelperCaches("").isEmpty());
    }

    private static void parsesSystemSize() {
        check("system size parsed", ScanParser.parseSystemSize(
                "Data-Free: 123\nSystem Size: 274877906944\n") == 274877906944L);
        check("missing system size is zero", ScanParser.parseSystemSize("Data-Free: 123\n") == 0);
        check("invalid system size is zero", ScanParser.parseSystemSize("System Size: nope\n") == 0);
        check("null system size is zero", ScanParser.parseSystemSize(null) == 0);
    }

    private static void check(String name, boolean ok) {
        if (!ok) throw new AssertionError(name);
        checks++;
    }
}
