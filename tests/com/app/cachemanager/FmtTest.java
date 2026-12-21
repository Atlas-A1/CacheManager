package com.app.cachemanager;

/** Plain JVM checks for size/percentage formatting and RTL isolation. */
public final class FmtTest {
    private static final String LRI = "\u2066";
    private static final String PDI = "\u2069";
    private static int checks = 0;

    public static void main(String[] args) {
        formatsBytes();
        formatsPercentages();
        isolatesLtrRuns();
        System.out.println("FmtTest: " + checks + " checks passed");
    }

    private static void formatsBytes() {
        expect("bytes zero", Fmt.ltr("0 B"), Fmt.bytes(0));
        expect("bytes negative", Fmt.ltr("0 B"), Fmt.bytes(-5));
        expect("bytes raw", Fmt.ltr("999 B"), Fmt.bytes(999));
        expect("kilobytes", Fmt.ltr("1 KB"), Fmt.bytes(1000));
        expect("kilobytes rounded", Fmt.ltr("999 KB"), Fmt.bytes(999_000));
        expect("megabytes decimal", Fmt.ltr("1.5 MB"), Fmt.bytes(1_500_000));
        expect("megabytes whole above 100", Fmt.ltr("123 MB"), Fmt.bytes(123_000_000));
        expect("gigabytes", Fmt.ltr("2.50 GB"), Fmt.bytes(2_500_000_000L));
    }

    private static void formatsPercentages() {
        expect("percent one decimal", Fmt.ltr("12.3%"), Fmt.pct(12.34));
        expect("percent two decimals", Fmt.ltr("1.23%"), Fmt.pct2(1.2345));
    }

    private static void isolatesLtrRuns() {
        expect("ltr isolation", LRI + "abc" + PDI, Fmt.ltr("abc"));
        check("bytes output is isolated", Fmt.bytes(1000).startsWith(LRI) && Fmt.bytes(1000).endsWith(PDI));
    }

    private static void expect(String name, String expected, String actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError(name + ": expected '" + expected + "' but got '" + actual + "'");
        }
        checks++;
    }

    private static void check(String name, boolean ok) {
        if (!ok) throw new AssertionError(name);
        checks++;
    }
}
