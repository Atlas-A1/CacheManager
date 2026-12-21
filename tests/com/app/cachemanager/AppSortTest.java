package com.app.cachemanager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Plain JVM checks for the app-label ordering rules (no Android runtime needed). */
public final class AppSortTest {
    private static int checks = 0;

    public static void main(String[] args) {
        lettersSortBeforeDigits();
        nameKeyStripsInvisibleAndDiacriticCharacters();
        arabicLabelsSortAlphabetically();
        equalLabelsFallBackToPackageName();
        emptyLabelsGoLast();
        System.out.println("AppSortTest: " + checks + " checks passed");
    }

    private static void lettersSortBeforeDigits() {
        List<AppInfo> apps = new ArrayList<AppInfo>(Arrays.asList(
                app("3 Button Navigation Bar", "com.android.test.three"),
                app("Zebra", "com.example.zebra"),
                app("10 Calculator", "com.example.ten"),
                app("Accessibility", "com.example.access")
        ));
        expectOrder("letters before digits", apps, "Accessibility", "Zebra", "10 Calculator", "3 Button Navigation Bar");
        check("digit rank", AppSort.nameRank(AppSort.nameKey("3 Button")) == 1);
        check("letter rank", AppSort.nameRank(AppSort.nameKey("Zebra")) == 0);
    }

    private static void nameKeyStripsInvisibleAndDiacriticCharacters() {
        String decorated = " تَطْبِيق\u200F\u200E\u202A\uFEFF ";
        check("nameKey normalization", "تطبيق".equals(AppSort.nameKey(decorated)));
        check("tatweel stripped", "تطبيق".equals(AppSort.nameKey("تــطبيق")));
        check("bidi isolated text stripped", "abc".equals(AppSort.nameKey("\u2066a b c\u2069")));
    }

    private static void arabicLabelsSortAlphabetically() {
        List<AppInfo> apps = new ArrayList<AppInfo>(Arrays.asList(
                app("دعم", "com.example.d"),
                app("بحث", "com.example.b"),
                app("خريطة", "com.example.kh"),
                app("تطبيق", "com.example.t"),
                app("حساب", "com.example.h"),
                app("جوال", "com.example.j")
        ));
        expectOrder("arabic alphabetical order", apps, "بحث", "تطبيق", "جوال", "حساب", "خريطة", "دعم");
    }

    private static void equalLabelsFallBackToPackageName() {
        List<AppInfo> apps = new ArrayList<AppInfo>(Arrays.asList(
                app("Alpha", "com.example.b"),
                app("alpha", "com.example.a")
        ));
        expectOrder("package fallback", apps, "alpha", "Alpha");
    }

    private static void emptyLabelsGoLast() {
        List<AppInfo> apps = new ArrayList<AppInfo>(Arrays.asList(
                app("", "com.example.empty"),
                app("Beta", "com.example.beta")
        ));
        expectOrder("empty labels last", apps, "Beta", "");
    }

    private static AppInfo app(String label, String pkg) {
        AppInfo a = new AppInfo();
        a.label = label;
        a.pkg = pkg;
        return a;
    }

    private static void expectOrder(String name, List<AppInfo> apps, String... expected) {
        Collections.sort(apps, AppSort.byName());
        for (int i = 0; i < expected.length; i++) {
            String actual = apps.get(i).label;
            if (!expected[i].equals(actual)) {
                throw new AssertionError(name + ": at index " + i + " expected '" + expected[i] + "' but got '" + actual + "'");
            }
        }
        checks++;
    }

    private static void check(String name, boolean ok) {
        if (!ok) throw new AssertionError(name);
        checks++;
    }
}
