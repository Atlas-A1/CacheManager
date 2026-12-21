<div align="center">

[⬅️ Main page](../README.md) · [📖 الدليل العربي](README_AR.md) · [📄 README.txt](../README.txt)

# Cache Manager

**Full English Guide**

A lightweight Android app to inspect per-app cache sizes and clear them in one batch using root (KernelSU).

</div>

---

**Cache Manager** is a lightweight Android app written in plain Java (no AndroidX, no Kotlin) and built with a direct script (`aapt2` + `javac` + `d8` + `apksigner`) instead of Gradle. It provides a complete Arabic/English interface and clears app caches using root (KernelSU).

Package name: `com.app.cachemanager`  
Current version: `1.7` (versionCode 8)  
Requires: Android 8.0 (API 26)+ and root access via **KernelSU** (no rootless mode).

### Features

- **Compact one-viewport dashboard**: header, search and sort share a single row; a horizontal cache card pairs the animated ring gauge with the storage bar (cache / used / available); clear, safe mode and app counters fit in one row so the essential info and the start of the app list are visible without scrolling.
- **Live counters**: all apps, system apps, user apps, disabled apps.
- **Glass-card app list** with icon, package name, cache size, percentage, a thin share bar, instant search, and sorting by cache or name (proper alphabetical order: letters first, then names starting with digits or symbols).
- **Clear all cache** or select specific apps (checkbox / long-press / select all / clear selected) with a floating bottom dock showing the selected count and size, plus instant card highlighting when selected.
- **Progress screen** while clearing that shows the app being cleaned, followed by a final report with freed space and elapsed time.
- **Live monitoring**: newly installed apps are added automatically with a "New" badge, notification and "Select new" banner; removed apps disappear instantly.
- **Safe mode** (on by default): skips 22 critical system packages (System UI, Settings, Phone, Bluetooth, media providers, package installer, permission controller…).
- **Settings screen**: language (Arabic RTL / English LTR), live monitoring, safe mode, and an About card showing the root status.
- **Fully bilingual**: UI, dialogs, messages, notifications and clear reports.
- **"Aurora Storage" dark theme**: midnight background with cyan/indigo aurora glows, glass cards, vector icons, and gold reserved for cache.

### Installation

1. Download `CacheManager.apk` from [Releases](https://github.com/Pinocchio714/CacheManager/releases/latest).
2. Open the file and install it (allow "Install unknown apps" if prompted).
3. On first scan, grant root permission in KernelSU (Always / Grant).
4. Optional: enable **Live monitoring** in Settings and allow notifications (Android 13+).

### What gets deleted?

Only the contents of each app's cache directories are removed:

```
/data/data/<pkg>/cache
/data/data/<pkg>/code_cache
/data/user_de/0/<pkg>/cache
/data/media/0/Android/data/<pkg>/cache
```

- App data, personal files, and settings are never deleted.
- Every package name is validated against a strict allow-list before any delete command runs, with an extra check inside the cleaner itself.
- Sizes are measured from the real cache directories with `du -sk` on every refresh.
- Root commands are executed through `/system/bin/su -M` (KernelSU).

### Building from source

This project does not use Gradle; `build.sh` runs `aapt2` + `javac` + `d8` + `apksigner`.

```bash
# 1) Provide android.jar (not bundled in the repository)
mkdir -p tools
cp /path/to/android.jar tools/android.jar   # or export ANDROID_JAR=/path/to/android.jar

# 2) Build and sign
chmod +x build.sh
./build.sh
```

- Output: `CacheManager.apk` in the project root.
- Also copied to `DIST` (defaults to `/storage/emulated/0/Download/my-projects`); override with `DIST=... ./build.sh`.
- If `keystore/cachemanager.keystore` is missing, the script generates a new signing key automatically (your private key is not uploaded to the repository).
- Requirements: Termux with `aapt2`, `openjdk-17`, `d8` (or Android Build Tools), `apksigner` and `zip`.

### Tests

Simple plain-JVM checks need neither Android nor Gradle, and cover four suites (104 checks):

```bash
./test.sh
# AppSortTest: 9 checks passed
# CleanRulesTest: 60 checks passed
# ScanParserTest: 23 checks passed
# FmtTest: 12 checks passed
```

They also run automatically in GitHub Actions together with a build-verification APK job.

### Project structure

```
.
├── app/
│   ├── AndroidManifest.xml
│   ├── res/
│   │   ├── values/          # Arabic strings (default), colors and styles
│   │   ├── values-en/       # English strings
│   │   ├── drawable/        # Icons and backgrounds
│   │   └── mipmap-anydpi-v26/
│   └── src/com/app/cachemanager/
│       ├── MainActivity.java      # Activity lifecycle, data loading, summary and monitoring
│       ├── DashboardBuilder.java  # Dashboard view tree (hero, banners, buttons and list)
│       ├── AppListController.java # List state, search, sort, selection and bottom bar
│       ├── SettingsPanel.java     # Settings screen (language, monitoring, safe mode, about)
│       ├── Loc.java               # Language switching and layout direction
│       ├── Prefs.java             # Preferences (language, safe mode, monitoring…)
│       ├── Scanner.java           # App list and cache sizes
│       ├── ScanParser.java        # Root output parsers (pure Java)
│       ├── CleanEngine.java       # Deletion runner (Android binding)
│       ├── CleanController.java   # Confirmation dialogs, progress overlay and final report
│       ├── CleanRules.java        # Package validation, safe mode and script builder (pure Java)
│       ├── RootShell.java         # Root command execution
│       ├── PackageTracker.java    # New/removed app tracking
│       ├── PackageNotifier.java   # Local notifications
│       ├── WatchService.java      # Foreground watch service
│       ├── PackageEventReceiver.java / BootReceiver.java
│       ├── AppAdapter.java / AppInfo.java / AppSort.java
│       ├── Fmt.java / StorageBar.java / Ui.java / IconLoader.java
│       ├── AuroraDrawable.java / GlassCardDrawable.java / RingGauge.java
│       └── LogoView.java / ShareBar.java
├── docs/
│   ├── README.md        # Language chooser
│   ├── README_AR.md     # Arabic guide
│   └── README_EN.md     # This English guide
├── .github/workflows/ci.yml # CI: tests + build verification
├── tests/               # JVM tests (AppSort, CleanRules, ScanParser, Fmt)
├── test.sh
├── build.sh
├── keystore/            # Not uploaded (local signing key)
├── tools/               # android.jar not uploaded
└── README.txt           # Detailed Arabic guide
```

### Changelog

- **1.7**: Expanded automated tests to 4 suites (81 checks) covering sorting, package validation, safe-mode filtering, delete script generation, root output parsers and formatting; extracted `CleanRules` and `ScanParser` as pure Java; added lifecycle guards so UI callbacks are dropped after the activity is destroyed and background execution is skipped once the executor is shut down; added predictive back on Android 13+ via `OnBackInvokedCallback` with a legacy fallback; and removed deprecation warnings from the build.
- **1.6**: Fixed immediate card highlighting when selecting via checkbox, improved progress accuracy (shows the app being cleaned and only increments after deletion completes), added internal package validation in the cleaner, extracted sorting into `AppSort` with plain-JVM tests, removed unused code and reduced APK size, and redesigned the main README as a concise landing page with separate Arabic and English guides.
- **1.5**: Compact main dashboard showing the essential info in one viewport (header, search and sort in one row; horizontal cache card; single-row counters; app list visible without scrolling), and fixed name sorting to be truly alphabetical: letters first (A–Z, then Arabic letters) ignoring diacritics and direction marks, with digit/symbol-prefixed names such as "3 Button Navigation Bar" placed after letters.
- **1.4**: New "Aurora Storage" design: midnight background with aurora glows and a fine dot grid, glass cards, an animated ring gauge, a new logo, icon buttons, a floating selection dock, a per-app share bar, vector icons, and improved contrast with full RTL/LTR support.
- **1.3**: The Arabic UI now uses the standard term «ذاكرة التخزين المؤقت» throughout instead of «الكاش», the app name is now «مدير ذاكرة التخزين المؤقت», and the layouts adapt to fit the full term. English strings are unchanged.
- **1.2**: Storage stats now match Android Settings (nominal total storage, decimal units, and used percentage).
- **1.1**: Added the settings screen, English language, and language chooser.

### License

MIT — see the [LICENSE](../LICENSE) file.

> Disclaimer: This app uses root permissions and deletes cache files only; use it at your own risk.

[⬆️ Back to top](#) · [⬅️ Main page](../README.md) · [📖 الدليل العربي](README_AR.md)
