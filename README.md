<div align="center">

# مدير ذاكرة التخزين المؤقت — Cache Manager

تطبيق أندرويد خفيف لعرض أحجام ذاكرة التخزين المؤقت للتطبيقات وحذفها دفعة واحدة عبر روت **KernelSU**، بواجهة Java وعامل أصلي صغير بـ Rust لعمليات الروت، دون Gradle أو AndroidX.  
A lightweight root (KernelSU) Android app to inspect and clear per-app cache sizes in one batch, with a Java UI and a small native Rust root helper, and no Gradle or AndroidX.

[![Version](https://img.shields.io/badge/version-1.8-FBBF24?style=flat-square)](https://github.com/Atlas-A1/CacheManager/releases/latest)
[![CI](https://github.com/Atlas-A1/CacheManager/actions/workflows/ci.yml/badge.svg)](https://github.com/Atlas-A1/CacheManager/actions/workflows/ci.yml)
[![Android](https://img.shields.io/badge/Android-8.0%2B-34D399?style=flat-square)](https://developer.android.com)
[![Root](https://img.shields.io/badge/Root-KernelSU-818CF8?style=flat-square)](https://kernelsu.org)
[![Java](https://img.shields.io/badge/Java-11-22D3EE?style=flat-square)](https://github.com/Atlas-A1/CacheManager)
[![Rust](https://img.shields.io/badge/Rust-native%20helper-FF6B35?style=flat-square)](https://www.rust-lang.org)
[![License](https://img.shields.io/badge/License-MIT-8FA0B8?style=flat-square)](LICENSE)

[![Download APK](https://img.shields.io/badge/⬇️_تحميل_APK-1f6feb?style=for-the-badge)](https://github.com/Atlas-A1/CacheManager/releases/latest)
[![الدليل العربي](https://img.shields.io/badge/📖_الدليل_العربي-2ea043?style=for-the-badge)](docs/README_AR.md)
[![English Guide](https://img.shields.io/badge/📘_English_Guide-34D399?style=for-the-badge)](docs/README_EN.md)
[![Telegram Channel](https://img.shields.io/badge/Telegram_Channel-26A5E4?style=for-the-badge&logo=telegram&logoColor=white)](https://t.me/Atlas_A1)

**📖 الدليل العربي الكامل: [docs/README_AR.md](docs/README_AR.md)**  
**📘 Full English guide: [docs/README_EN.md](docs/README_EN.md)**  
**📄 النسخة العربية النصية: [README.txt](README.txt)**  
**📢 قناة تيليجرام الرسمية: [@Atlas_A1](https://t.me/Atlas_A1)**

</div>

---

### At a glance

- **Aurora Storage UI**: sleek dark theme, Arabic RTL and English LTR, compact single-viewport dashboard, animated gauge ring, and glass cards.
- **Full control**: clear all cached data or select specific apps, with instant search and sorting by size or name. While selecting, the list splits into two halves: the main list on the start side and a pinned side pane with the selected apps on the opposite side (mirrored for Arabic/English).
- **Extra safety**: Safe mode skips 22 sensitive system packages, with strict package-name validation before any deletion.
- **Fast native root helper**: a small Rust helper (`cachehelper`) scans cache folders in parallel and clears them safely without following symlinks, with automatic fallback to the shell scripts.
- **Lightweight & simple**: Java UI + Rust helper, no external libraries, no Gradle, APK around 270 KB.
- **Live monitoring**: detect newly installed and removed apps with notifications and a "New" badge.
- **Reliable & tested**: 113 JVM checks + 5 Rust tests via `./test.sh` and automated runs in GitHub Actions.

### Screenshots

| Dashboard (Arabic) | Dashboard (English) |
| :---: | :---: |
| <a href="docs/screenshots/dashboard-ar.png"><img src="docs/screenshots/dashboard-ar.png" width="280" alt="Arabic dashboard"></a> | <a href="docs/screenshots/dashboard-en.png"><img src="docs/screenshots/dashboard-en.png" width="280" alt="English dashboard"></a> |
| **Settings (Arabic)** | **Settings (English)** |
| <a href="docs/screenshots/settings-ar.png"><img src="docs/screenshots/settings-ar.png" width="280" alt="Arabic settings"></a> | <a href="docs/screenshots/settings-en.png"><img src="docs/screenshots/settings-en.png" width="280" alt="English settings"></a> |
| **Split view — Selected (Arabic)** | **Split view — Selected (English)** |
| <a href="docs/screenshots/split-ar.jpg"><img src="docs/screenshots/split-ar.jpg" width="280" alt="Arabic split view: apps on the right, selected pane on the left"></a> | <a href="docs/screenshots/split-en.jpg"><img src="docs/screenshots/split-en.jpg" width="280" alt="English split view: apps on the left, selected pane on the right"></a> |

### Download & Install

1. Download `CacheManager.apk` from the [latest release](https://github.com/Atlas-A1/CacheManager/releases/latest).
2. Install the app and grant root access in KernelSU on first launch.
3. Requires Android 8.0 (API 26)+ with KernelSU root.

> **Want the full details?** Features, cleanup paths, building from source, project structure, and changelog are all in the **[Arabic guide](docs/README_AR.md)** or the **[English guide](docs/README_EN.md)**.

**Current version:** `1.8` (versionCode 9) · **Package name:** `com.app.cachemanager` · **License:** MIT
