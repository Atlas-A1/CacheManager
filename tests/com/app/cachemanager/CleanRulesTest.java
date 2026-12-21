package com.app.cachemanager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Plain JVM checks for package validation, safe-mode filtering and delete script generation. */
public final class CleanRulesTest {
    private static int checks = 0;

    public static void main(String[] args) {
        validatesPackageNames();
        filtersUnsafeAndSafeModePackages();
        buildsSafeOrderedScript();
        parsesProgressMarkers();
        safeSetIsCompleteAndImmutable();
        System.out.println("CleanRulesTest: " + checks + " checks passed");
    }

    private static void validatesPackageNames() {
        String[] valid = {"com.example.app", "a.b", "com.example_1.app2", "com.123.app"};
        for (String p : valid) check("valid package: " + p, CleanRules.isValidPackage(p));
        String[] invalid = {null, "", "android", "single", "com..app", ".com.app", "com.app.",
                "com.app;rm", "com/app", "com.app\n", "com app", "com.app/../x"};
        for (String p : invalid) check("invalid package: " + p, !CleanRules.isValidPackage(p));
    }

    private static void filtersUnsafeAndSafeModePackages() {
        List<String> input = Arrays.asList(
                "com.android.systemui",
                "com.example.a",
                "android",
                "bad pkg",
                null,
                "com.android.settings"
        );
        int[] skipped = {0};
        List<String> safe = CleanRules.filterSafe(input, true, skipped);
        expectList("safe mode keeps only normal apps", safe, "com.example.a");
        check("safe mode skipped count", skipped[0] == 5);

        skipped[0] = 0;
        List<String> unsafe = CleanRules.filterSafe(input, false, skipped);
        expectList("safe mode off keeps system apps but rejects invalid names", unsafe,
                "com.android.systemui", "com.example.a", "com.android.settings");
        check("safe mode off skipped count", skipped[0] == 3);

        skipped[0] = 99;
        List<String> empty = CleanRules.filterSafe(null, true, skipped);
        check("null input yields empty list", empty.isEmpty());
        check("null input skipped count is zero", skipped[0] == 0);
    }

    private static void buildsSafeOrderedScript() {
        List<String> input = Arrays.asList(
                "com.example.a",
                "bad pkg",
                null,
                "android",
                "com.example.b",
                "com.example.a; rm -rf /"
        );
        String script = CleanRules.buildScript(input);
        check("only valid packages get start markers", count(script, "@@S:") == 2);
        check("only valid packages get done markers", count(script, "@@P:") == 2);
        check("first valid package included", script.contains("@@S:1:com.example.a"));
        check("second valid package numbered correctly", script.contains("@@S:2:com.example.b"));
        check("injected command rejected", !script.contains("rm -rf"));
        check("android package rejected", !script.contains(":android"));
        check("all four cache locations covered",
                script.contains("/data/data/com.example.a/cache")
                        && script.contains("/data/data/com.example.a/code_cache")
                        && script.contains("/data/user_de/0/com.example.a/cache")
                        && script.contains("/data/media/0/Android/data/com.example.a/cache"));

        int startA = script.indexOf("@@S:1:com.example.a");
        int deleteA = script.indexOf("for d in /data/data/com.example.a/cache");
        int doneA = script.indexOf("@@P:1:com.example.a");
        int startB = script.indexOf("@@S:2:com.example.b");
        check("start marker precedes deletion", startA >= 0 && startA < deleteA);
        check("done marker follows deletion", deleteA < doneA);
        check("packages are cleaned sequentially", doneA < startB);
        check("script ends with clean marker", script.endsWith("echo '@@CLEAN_END@@'\n"));

        String empty = CleanRules.buildScript(Collections.<String>emptyList());
        check("empty list has no package markers", count(empty, "@@S:") == 0 && count(empty, "@@P:") == 0);
        check("empty list still has clean marker", empty.endsWith("echo '@@CLEAN_END@@'\n"));
    }

    private static void parsesProgressMarkers() {
        CleanRules.Progress start = CleanRules.parseProgress("@@S:1:com.example.a");
        check("start marker parsed", start != null);
        check("start index", start.index == 1);
        check("start package", "com.example.a".equals(start.pkg));
        check("start is not completion", !start.completed);

        CleanRules.Progress done = CleanRules.parseProgress("@@P:3:com.example.b");
        check("done marker parsed", done != null);
        check("done index", done.index == 3);
        check("done package", "com.example.b".equals(done.pkg));
        check("done is completion", done.completed);

        CleanRules.Progress padded = CleanRules.parseProgress("@@S:2:  com.example.c  ");
        check("package trimmed", padded != null && "com.example.c".equals(padded.pkg));

        String[] ignored = {null, "", "noise", "@@CLEAN_END@@", "@@S:", "@@S:abc:com.a",
                "@@S:0:com.a", "@@P:-1:com.a", "@@S:1", "@@P:1:", "@@S:1:bad pkg",
                "@@S:1:android", "@@P:2:com.a;rm", "@@X:1:com.a"};
        for (String line : ignored) {
            check("ignored progress line: " + line, CleanRules.parseProgress(line) == null);
        }
    }

    private static void safeSetIsCompleteAndImmutable() {
        check("safe set has 22 packages", CleanRules.SAFE_SET.size() == 22);
        boolean immutable = false;
        try {
            CleanRules.SAFE_SET.add("com.example.x");
        } catch (UnsupportedOperationException e) {
            immutable = true;
        }
        check("safe set is immutable", immutable);
    }

    private static void expectList(String name, List<String> actual, String... expected) {
        List<String> exp = new ArrayList<String>(Arrays.asList(expected));
        if (!exp.equals(actual)) {
            throw new AssertionError(name + ": expected " + exp + " but got " + actual);
        }
        checks++;
    }

    private static int count(String text, String needle) {
        int n = 0;
        int i = 0;
        while ((i = text.indexOf(needle, i)) >= 0) {
            n++;
            i += needle.length();
        }
        return n;
    }

    private static void check(String name, boolean ok) {
        if (!ok) throw new AssertionError(name);
        checks++;
    }
}
