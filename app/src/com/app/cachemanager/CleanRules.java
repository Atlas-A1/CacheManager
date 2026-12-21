package com.app.cachemanager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure package-name validation, safe-mode filtering and shell script generation.
 *
 * <p>Kept free of Android dependencies so the cleaning rules can be tested on a plain JVM.</p>
 */
final class CleanRules {
    private static final Pattern PKG = Pattern.compile("^[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+$");

    /** Packages skipped by the "safe mode" toggle: critical system components. */
    static final Set<String> SAFE_SET = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
            "com.android.systemui",
            "com.android.phone",
            "com.android.bluetooth",
            "com.android.settings",
            "com.android.providers.settings",
            "com.android.providers.media",
            "com.google.android.providers.media.module",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.shell",
            "com.android.providers.contacts",
            "com.android.providers.telephony",
            "com.android.server.telecom",
            "com.android.mtp",
            "com.android.keychain",
            "com.android.providers.blockednumber",
            "com.android.providers.userdictionary",
            "com.android.localtransport",
            "com.android.providers.downloads",
            "com.android.externalstorage"
    )));

    private CleanRules() {
    }

    static boolean isValidPackage(String pkg) {
        return pkg != null && !"android".equals(pkg) && PKG.matcher(pkg).matches();
    }

    static List<String> validPackages(List<String> pkgs) {
        List<String> out = new ArrayList<String>();
        if (pkgs != null) {
            for (String pkg : pkgs) {
                if (isValidPackage(pkg)) out.add(pkg);
            }
        }
        return out;
    }

    /**
     * Filters package names for cleaning. Invalid names (including {@code null}) and, when
     * {@code safeMode} is enabled, critical system packages are skipped and counted in
     * {@code skippedOut[0]}.
     */
    static List<String> filterSafe(List<String> pkgs, boolean safeMode, int[] skippedOut) {
        List<String> out = new ArrayList<String>();
        int skipped = 0;
        if (pkgs != null) {
            for (String pkg : pkgs) {
                if (!isValidPackage(pkg)) {
                    skipped++;
                    continue;
                }
                if (safeMode && SAFE_SET.contains(pkg)) {
                    skipped++;
                    continue;
                }
                out.add(pkg);
            }
        }
        if (skippedOut != null && skippedOut.length > 0) skippedOut[0] = skipped;
        return out;
    }

    static String buildScript(List<String> pkgs) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        if (pkgs != null) {
            for (String pkg : pkgs) {
                if (!isValidPackage(pkg)) continue;
                n++;
                // Signal the package being cleaned first, then report completion only after deletion.
                sb.append("echo \"@@S:").append(n).append(':').append(pkg).append("\"\n");
                sb.append("for d in /data/data/").append(pkg).append("/cache /data/data/").append(pkg).append("/code_cache")
                        .append(" /data/user_de/0/").append(pkg).append("/cache")
                        .append(" /data/media/0/Android/data/").append(pkg).append("/cache; do ")
                        .append("if [ -d \"$d\" ]; then find \"$d\" -mindepth 1 -delete >/dev/null; fi; done\n");
                sb.append("echo \"@@P:").append(n).append(':').append(pkg).append("\"\n");
            }
        }
        sb.append("echo '@@CLEAN_END@@'\n");
        return sb.toString();
    }
}
