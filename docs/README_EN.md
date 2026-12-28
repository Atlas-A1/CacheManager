<div align="center">

[⬅️ Main page](../README.md) · [📖 الدليل العربي](README_AR.md) · [📄 README.txt](../README.txt)

# Cache Manager

**Full English Guide**

A lightweight Android app to inspect per-app cache sizes and clear them in one batch using root (KernelSU).

</div>

---

**Cache Manager** is a lightweight Android app with a plain Java UI/services layer and a small native Rust root helper (`cachehelper`), built with a direct script (`aapt2` + `javac` + `d8` + `cargo` + `apksigner`) instead of Gradle (no AndroidX, no Kotlin). It provides a complete Arabic/English interface and clears app caches using root (KernelSU).

Package name: `com.app.cachemanager`  
Current version: `1.8` (versionCode 9)  
Requires: Android 8.0 (API 26)+ and root access via **KernelSU** (no rootless mode).

### Features

- **Compact one-viewport dashboard**: header, search and sort share a single row; a horizontal cache card pairs the animated ring gauge with the storage bar (cache / used / available); clear, safe mode and app counters fit in one row so the essential info and the start of the app list are visible without scrolling.
- **Live counters**: all apps, system apps, user apps, disabled apps.
- **Glass-card app list** with icon, package name, cache size, percentage, a thin share bar, instant search, and sorting by cache or name (proper alphabetical order: letters first, then names starting with digits or symbols).
- **Clear all cache** or select specific apps (checkbox / long-press / select all / clear selected) with a floating bottom dock showing the selected count and size, plus instant card highlighting when selected.
- **Selected-apps side pane**: once the first app is selected, the list splits in half; the main list stays on the start side (right in Arabic / left in English) and a "Selected" pane appears on the opposite side, staying pinned at the top while you scroll the long list. Tapping an app in the side pane deselects it.
- **Progress screen** while clearing that shows the app being cleaned, followed by a final report with freed space and elapsed time.
- **Live monitoring**: newly installed apps are added automatically with a "New" badge, notification and "Select new" banner; removed apps disappear instantly.
- **Safe mode** (on by default): skips 22 critical system packages (System UI, Settings, Phone, Bluetooth, media providers, package installer, permission controller…).
- **Settings screen**: language (Arabic RTL / English LTR), live monitoring, safe mode, and an About card showing the root status.
- **Fully bilingual**: UI, dialogs, messages, notifications and clear reports.
- **"Aurora Storage" dark theme**: midnight background with cyan/indigo aurora glows, glass cards, vector icons, and gold reserved for cache.

### Screenshots

| Dashboard (Arabic) | Dashboard (English) | Split view — Selected (Arabic) | Split view — Selected (English) |
| :---: | :---: | :---: | :---: |
| <a href="screenshots/dashboard-ar.png"><img src="screenshots/dashboard-ar.png" width="190" alt="Arabic dashboard"></a> | <a href="screenshots/dashboard-en.png"><img src="screenshots/dashboard-en.png" width="190" alt="English dashboard"></a> | <a href="screenshots/split-ar.jpg"><img src="screenshots/split-ar.jpg" width="190" alt="Arabic split view"></a> | <a href="screenshots/split-en.jpg"><img src="screenshots/split-en.jpg" width="190" alt="English split view"></a> |

### Installation

1. Download `CacheManager.apk` from [Releases](https://github.com/Atlas-A1/CacheManager/releases/latest).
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
- Sizes are measured from the real cache directories on every refresh by the native Rust helper (`cachehelper scan`, multi-threaded), with a fallback to `du -sk` when the helper is unavailable.
- Clearing runs through `cachehelper clean` (deletes the contents of the four cache folders only, never following symlinks), with a fallback to the legacy `find -delete` script.
- Root commands are executed through `/system/bin/su -M` (KernelSU).

### Building from source

This project does not use Gradle; `build.sh` runs `aapt2` + `javac` + `d8` + `cargo` + `apksigner`.

```bash
# 1) Install Rust (once)
pkg install rust

# 2) Provide android.jar (not bundled in the repository)
mkdir -p tools
cp /path/to/android.jar tools/android.jar   # or export ANDROID_JAR=/path/to/android.jar

# 3) Build and sign
chmod +x build.sh
./build.sh
```

- Output: `CacheManager.apk` in the project root, containing `lib/arm64-v8a/libcachehelper.so` (the Rust helper).
- Also copied to `DIST` (defaults to `/storage/emulated/0/Download/my-projects`); override with `DIST=... ./build.sh`.
- If `keystore/cachemanager.keystore` is missing, the script generates a new signing key automatically (your private key is not uploaded to the repository).
- Requirements: Termux with `aapt2`, `openjdk-17` (or 21), `d8`, `apksigner`, `zip`, and `rust` (rustc + cargo).
- Local builds on the phone produce `arm64-v8a` only by default. Building all Android ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) is done by passing `RUST_TARGETS` with the matching Android NDK clang linkers, which GitHub Actions does automatically.

### Tests

Simple plain-JVM checks need neither Android nor Gradle, and cover four suites (113 checks), plus 5 Rust unit tests for the native helper:

```bash
./test.sh
# AppSortTest: 9 checks passed
# CleanRulesTest: 60 checks passed
# ScanParserTest: 32 checks passed
# FmtTest: 12 checks passed
# cargo test: 5 passed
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
│       ├── SplitPane.java         # Selected-apps side pane and direction-aware split layout
│       ├── SettingsPanel.java     # Settings screen (language, monitoring, safe mode, about)
│       ├── Loc.java               # Language switching and layout direction
│       ├── Prefs.java             # Preferences (language, safe mode, monitoring…)
│       ├── Scanner.java           # App list and cache sizes
│       ├── ScanParser.java        # Root output parsers (pure Java)
│       ├── CleanEngine.java       # Deletion runner (Android binding)
│       ├── CleanController.java   # Confirmation dialogs, progress overlay and final report
│       ├── CleanRules.java        # Package validation, safe mode and script builder (pure Java)
│       ├── NativeHelper.java      # Locates the Rust helper and builds its commands (fallback aware)
│       ├── RootShell.java         # Root command execution
│       ├── PackageTracker.java    # New/removed app tracking
│       ├── PackageNotifier.java   # Local notifications
│       ├── WatchService.java      # Foreground watch service
│       ├── PackageEventReceiver.java / BootReceiver.java
│       ├── AppAdapter.java / AppInfo.java / AppSort.java
│       ├── Fmt.java / StorageBar.java / Ui.java / IconLoader.java
│       ├── AuroraDrawable.java / GlassCardDrawable.java / RingGauge.java
│       └── LogoView.java / ShareBar.java
├── native/
│   └── cachehelper/     # Native root helper (Rust, no external dependencies)
│       ├── Cargo.toml
│       └── src/
│           ├── lib.rs   # Parallel scan, safe clearing, package validation
│           └── main.rs  # CLI: scan / clean
├── docs/
│   ├── README.md        # Language chooser
│   ├── README_AR.md     # Arabic guide
│   └── README_EN.md     # This English guide
├── .github/workflows/ci.yml # CI: tests + build verification (all ABIs)
├── tests/               # JVM tests (AppSort, CleanRules, ScanParser, Fmt)
├── test.sh              # JVM tests + cargo test
├── build.sh
├── keystore/            # Not uploaded (local signing key)
├── tools/               # android.jar not uploaded
└── README.txt           # Detailed Arabic guide
```

### Changelog

- **1.8**: Added a native Rust root helper (`cachehelper`): multi-threaded cache-size scanning instead of serial `du`, and safe clearing of the four cache folders without following symlinks instead of the large `find -delete` script, while keeping the legacy path as an automatic fallback when the helper is missing or fails. Package names are validated on both the Java and Rust sides; integrated through `NativeHelper`, `Scanner` and `CleanEngine`; added Rust unit tests; CI now builds all four Android ABIs. The app list now splits in half when selecting: the main list stays on the start side and a pinned "Selected" pane appears on the opposite side (right/left according to the UI language), with compact rows for both halves and tap-to-deselect from the side pane.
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
