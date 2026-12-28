package com.app.cachemanager;

import android.content.Context;
import android.content.pm.ApplicationInfo;

import java.io.File;
import java.util.List;

/**
 * Locates the optional native root helper (Rust) packaged under
 * {@code lib/<abi>/libcachehelper.so} and builds the commands that run it
 * through {@link RootShell}.  When the helper is missing or unusable, callers
 * fall back to the legacy shell scripts.
 */
final class NativeHelper {
    private static final String LIB_NAME = "libcachehelper.so";

    private NativeHelper() {
    }

    /** Returns the executable path of the helper, or {@code null} when unavailable. */
    static String path(Context ctx) {
        if (ctx == null) return null;
        try {
            ApplicationInfo ai = ctx.getApplicationInfo();
            if (ai == null || ai.nativeLibraryDir == null) return null;
            File f = new File(ai.nativeLibraryDir, LIB_NAME);
            if (!f.isFile() || !f.canExecute()) return null;
            return f.getAbsolutePath();
        } catch (Throwable t) {
            return null;
        }
    }

    /** Single-quotes a value for the root shell. */
    static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    /** Command that scans cache folders and prints {@code package<TAB>bytes} lines. */
    static String scanCommand(String helperPath) {
        return quote(helperPath) + " scan";
    }

    /**
     * Command that clears the cache folders of the given packages.  Only
     * package names accepted by {@link CleanRules#isValidPackage} are passed
     * through; the helper repeats the same validation before touching files.
     */
    static String cleanCommand(String helperPath, List<String> pkgs) {
        StringBuilder sb = new StringBuilder(quote(helperPath)).append(" clean");
        if (pkgs != null) {
            for (String pkg : pkgs) {
                if (!CleanRules.isValidPackage(pkg)) continue;
                sb.append(' ').append(quote(pkg));
            }
        }
        return sb.toString();
    }
}
