<div align="center">

[⬅️ العودة إلى الصفحة الرئيسية · Back to main page](../README.md)

# مدير ذاكرة التخزين المؤقت — Cache Manager

تطبيق أندرويد خفيف لعرض أحجام ذاكرة التخزين المؤقت للتطبيقات وحذفها دفعة واحدة باستخدام الروت (KernelSU)  
A lightweight Android app to inspect per-app cache sizes and clear them in one batch using root (KernelSU)

### اختر اللغة · Choose your language

[![العربية](https://img.shields.io/badge/العربية-اضغط_هنا-1f6feb?style=for-the-badge)](#العربية)
[![English](https://img.shields.io/badge/English-Click_here-2ea043?style=for-the-badge)](#english)

</div>

---

## العربية

تطبيق **مدير ذاكرة التخزين المؤقت** مكتوب بلغة Java بدون AndroidX أو Kotlin، ويُبنى بسكربت مباشر (`aapt2` + `javac` + `d8` + `apksigner`) دون Gradle، لواجهة عربية وإنجليزية كاملة.

اسم الحزمة: `com.app.cachemanager`  
الإصدار الحالي: `1.6` (versionCode 7)  
يتطلب: أندرويد 8.0 (API 26) أو أحدث + صلاحية روت عبر **KernelSU** (لا يوجد وضع بدون روت).

### المميزات

- **لوحة معلومات مدمجة في مجال رؤية واحد**: الشريط العلوي والبحث والترتيب في سطر واحد، وبطاقة ذاكرة أفقية بحلقة قياس دائرية متحركة تعرض الإجمالي والنسبة مع شريط التخزين (ذاكرة التخزين المؤقت / مستخدم / متاح)، ثم زر الحذف والوضع الآمن وعدّادات التطبيقات في صف واحد، بحيث تظهر المعلومات الأساسية وبداية قائمة التطبيقات دون تمرير.
- **عدّادات فورية**: كل التطبيقات، تطبيقات النظام، تطبيقات المستخدم، التطبيقات المعطّلة.
- **قائمة ببطاقات زجاجية لكل تطبيق** مع الأيقونة، اسم الحزمة، حجم ذاكرة التخزين المؤقت، النسبة، شريط نسبة سفلي، بحث فوري وترتيب حسب ذاكرة التخزين المؤقت أو الاسم (ترتيب أبجدي سليم: الحروف أولًا ثم الأسماء التي تبدأ برقم أو رمز).
- **حذف كل ذاكرة التخزين المؤقت** أو تحديد تطبيقات معيّنة (مربع اختيار / ضغط مطوّل / تحديد الكل / حذف المحدد) مع شريط عائم سفلي يعرض عدد المحدد وحجمه، وتظليل فوري للبطاقة عند التحديد.
- **شاشة تقدّم** أثناء الحذف تعرض التطبيق الجاري حذفه ثم تقريرًا نهائيًا بالحجم المحرّر والمدة.
- **مراقبة حيّة**: إضافة التطبيقات الجديدة تلقائيًا بشارة «جديد» وإشعار ولافتة «تحديد الجديدة»، وإزالة المحذوفة فورًا.
- **الوضع الآمن** (مفعّل افتراضيًا): يتجاوز 22 تطبيق نظام حساس (System UI، الإعدادات، الهاتف، البلوتوث، مزودو الوسائط، مثبّت الحزم، مدير الصلاحيات…).
- **قسم الإعدادات**: اختيار اللغة (العربية RTL / English LTR)، المراقبة الحية، الوضع الآمن، ومعلومات «حول التطبيق» مع حالة صلاحية الروت.
- **ثنائي اللغة بالكامل**: الواجهة، الحوارات، الرسائل، الإشعارات، وتقارير الحذف.
- **وضع داكن «Aurora Storage»**: خلفية ليلية بتوهج سماوي/بنفسجي، بطاقات زجاجية، أيقونات Vector، مع إبقاء الذهبي لذاكرة التخزين المؤقت فقط.

### التثبيت

1. نزّل `CacheManager.apk` من [قسم Releases](https://github.com/Pinocchio714/CacheManager/releases/latest).
2. افتح الملف وثبّته (فعّل «تثبيت من مصادر غير معروفة» إذا طُلب).
3. عند أول قراءة امنح صلاحية الروت من KernelSU (دائمًا / Grant).
4. اختياريًا: فعّل «المراقبة الحية» من الإعدادات واسمح بالإشعارات (أندرويد 13+).

### ماذا يحذف التطبيق؟

يحذف محتويات مجلدات ذاكرة التخزين المؤقت فقط لكل تطبيق:

```
/data/data/<pkg>/cache
/data/data/<pkg>/code_cache
/data/user_de/0/<pkg>/cache
/data/media/0/Android/data/<pkg>/cache
```

- لا يحذف بيانات التطبيقات ولا الملفات الشخصية ولا الإعدادات.
- جميع أسماء الحزم تُفحص بقائمة تحقق صارمة قبل تنفيذ أي أمر حذف، مع تحقق إضافي داخل محرك الحذف نفسه.
- الأحجام تُقاس فعليًا عبر `du -sk` من مجلدات ذاكرة التخزين المؤقت عند كل تحديث.
- أوامر الروت تُنفّذ عبر `/system/bin/su -M` (KernelSU).

### البناء من المصدر

المشروع لا يستخدم Gradle، بل `aapt2` + `javac` + `d8` + `apksigner` عبر سكربت `build.sh`.

```bash
# 1) وفّر android.jar (غير مضمّن في المستودع)
mkdir -p tools
cp /path/to/android.jar tools/android.jar   # أو صدّر ANDROID_JAR=/path/to/android.jar

# 2) ابنِ ووقّع
chmod +x build.sh
./build.sh
```

- الناتج: `CacheManager.apk` في جذر المشروع.
- يُنسخ أيضًا إلى `DIST` (افتراضيًا `/storage/emulated/0/Download/my-projects`)؛ يمكن تغييره عبر `DIST=... ./build.sh`.
- إذا لم يوجد `keystore/cachemanager.keystore` سيُنشئ السكربت مفتاح توقيع جديدًا تلقائيًا (مفتاحك الخاص غير مرفوع للمستودع).
- المتطلبات: Termux مع حزم `aapt2` و`openjdk-17` و`d8` (أو أدوات Android Build Tools) و`apksigner` و`zip`.

### الاختبارات

اختبارات JVM البسيطة لمنطق الترتيب لا تحتاج إلى أندرويد ولا Gradle:

```bash
./test.sh
# AppSortTest: 9 checks passed
```

### بنية المشروع

```
.
├── app/
│   ├── AndroidManifest.xml
│   ├── res/
│   │   ├── values/          # النصوص العربية (الافتراضية) والألوان والأنماط
│   │   ├── values-en/       # English strings
│   │   ├── drawable/        # أيقونات وخلفيات
│   │   └── mipmap-anydpi-v26/
│   └── src/com/app/cachemanager/
│       ├── MainActivity.java      # الواجهة الرئيسية + شاشة الإعدادات
│       ├── Loc.java               # تبديل اللغة واتجاه الواجهة
│       ├── Prefs.java             # التفضيلات (اللغة، الوضع الآمن، المراقبة…)
│       ├── Scanner.java           # قراءة التطبيقات وأحجام ذاكرة التخزين المؤقت
│       ├── CleanEngine.java       # تنفيذ الحذف والتحقق من الحزم
│       ├── RootShell.java         # تنفيذ أوامر الروت
│       ├── PackageTracker.java    # متابعة التطبيقات الجديدة/المحذوفة
│       ├── PackageNotifier.java   # الإشعارات المحلية
│       ├── WatchService.java      # خدمة المراقبة الأمامية
│       ├── PackageEventReceiver.java / BootReceiver.java
│       ├── AppAdapter.java / AppInfo.java / AppSort.java
│       ├── Fmt.java / StorageBar.java / Ui.java / IconLoader.java
│       ├── AuroraDrawable.java / GlassCardDrawable.java / RingGauge.java
│       └── LogoView.java / ShareBar.java
├── docs/README.md       # هذا الدليل الكامل
├── tests/               # اختبارات JVM (AppSortTest)
├── test.sh
├── build.sh
├── keystore/            # غير مرفوع (مفتاح التوقيع المحلي)
├── tools/               # android.jar غير مرفوع
└── README.txt           # دليل عربي مفصّل
```

### سجل التغييرات

- **1.6**: إصلاح تظليل البطاقة فورًا عند تحديد التطبيق من مربع الاختيار، وتحسين دقة شاشة التقدم بحيث يظهر اسم التطبيق أثناء حذفه ولا يزداد العدّاد إلا بعد اكتمال الحذف، وإضافة تحقق داخلي من أسماء الحزم في محرك الحذف، واستخراج منطق الترتيب إلى `AppSort` مع اختبارات JVM، وإزالة كود غير مستخدم وتقليل حجم APK، وتصميم صفحة README رئيسية مختصرة مع دليل كامل منفصل.
- **1.5**: لوحة رئيسية مدمجة تُظهر المعلومات الأساسية في مجال رؤية واحد (الشريط العلوي والبحث والترتيب في سطر واحد، بطاقة ذاكرة أفقية، عدّادات في صف واحد، وبداية قائمة التطبيقات ظاهرة دون تمرير)، وإصلاح الترتيب حسب الاسم ليكون أبجديًا سليمًا: الحروف أولًا (A‑Z ثم الحروف العربية) مع تجاهل التشكيل وعلامات الاتجاه، والأسماء التي تبدأ برقم أو رمز مثل «3 Button Navigation Bar» تأتي بعد الحروف.
- **1.4**: تصميم «Aurora Storage» الجديد: خلفية ليلية بتوهج شفقي وشبكة دقيقة، بطاقات زجاجية، حلقة قياس دائرية متحركة، شعار جديد، أزرار أيقونات، شريط عائم للتحديد، شريط نسبة لكل تطبيق، أيقونات Vector، وتباين أفضل مع دعم كامل لـ RTL/LTR.
- **1.3**: اعتماد المصطلح العربي «ذاكرة التخزين المؤقت» في كل الواجهة والتوثيق بدل «الكاش»، وتغيير اسم التطبيق إلى «مدير ذاكرة التخزين المؤقت»، وتكييف التخطيطات لعرض المصطلح كاملًا.
- **1.2**: توحيد إحصائيات التخزين مع إعدادات النظام (المساحة الإجمالية الاسمية، الوحدات العشرية، ونسبة المستخدم).
- **1.1**: إضافة شاشة الإعدادات واللغة الإنجليزية ومحدد اللغة.

### الترخيص

MIT — راجع ملف [LICENSE](../LICENSE).

> تنبيه: التطبيق يستخدم صلاحيات الروت ويحذف ملفات ذاكرة التخزين المؤقت فقط؛ استخدمه على مسؤوليتك.

[⬆️ العودة إلى الأعلى](#top) · [⬅️ الصفحة الرئيسية](../README.md)

---

## English

**Cache Manager** is a lightweight Android app written in plain Java (no AndroidX, no Kotlin) and built with a direct script (`aapt2` + `javac` + `d8` + `apksigner`) instead of Gradle. It provides a complete Arabic/English interface and clears app caches using root (KernelSU).

Package name: `com.app.cachemanager`  
Current version: `1.6` (versionCode 7)  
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

Simple plain-JVM checks for the label-ordering rules need neither Android nor Gradle:

```bash
./test.sh
# AppSortTest: 9 checks passed
```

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
│       ├── MainActivity.java      # Main screen + settings screen
│       ├── Loc.java               # Language switching and layout direction
│       ├── Prefs.java             # Preferences (language, safe mode, monitoring…)
│       ├── Scanner.java           # App list and cache sizes
│       ├── CleanEngine.java       # Deletion logic and package validation
│       ├── RootShell.java         # Root command execution
│       ├── PackageTracker.java    # New/removed app tracking
│       ├── PackageNotifier.java   # Local notifications
│       ├── WatchService.java      # Foreground watch service
│       ├── PackageEventReceiver.java / BootReceiver.java
│       ├── AppAdapter.java / AppInfo.java / AppSort.java
│       ├── Fmt.java / StorageBar.java / Ui.java / IconLoader.java
│       ├── AuroraDrawable.java / GlassCardDrawable.java / RingGauge.java
│       └── LogoView.java / ShareBar.java
├── docs/README.md       # This full guide
├── tests/               # JVM tests (AppSortTest)
├── test.sh
├── build.sh
├── keystore/            # Not uploaded (local signing key)
├── tools/               # android.jar not uploaded
└── README.txt           # Detailed Arabic guide
```

### Changelog

- **1.6**: Fixed immediate card highlighting when selecting via checkbox, improved progress accuracy (shows the app being cleaned and only increments after deletion completes), added internal package validation in the cleaner, extracted sorting into `AppSort` with plain-JVM tests, removed unused code and reduced APK size, and redesigned the main README as a concise landing page with a separate full guide.
- **1.5**: Compact main dashboard showing the essential info in one viewport (header, search and sort in one row; horizontal cache card; single-row counters; app list visible without scrolling), and fixed name sorting to be truly alphabetical: letters first (A–Z, then Arabic letters) ignoring diacritics and direction marks, with digit/symbol-prefixed names such as "3 Button Navigation Bar" placed after letters.
- **1.4**: New "Aurora Storage" design: midnight background with aurora glows and a fine dot grid, glass cards, an animated ring gauge, a new logo, icon buttons, a floating selection dock, a per-app share bar, vector icons, and improved contrast with full RTL/LTR support.
- **1.3**: The Arabic UI now uses the standard term «ذاكرة التخزين المؤقت» throughout instead of «الكاش», the app name is now «مدير ذاكرة التخزين المؤقت», and the layouts adapt to fit the full term. English strings are unchanged.
- **1.2**: Storage stats now match Android Settings (nominal total storage, decimal units, and used percentage).
- **1.1**: Added the settings screen, English language, and language chooser.

### License

MIT — see the [LICENSE](../LICENSE) file.

> Disclaimer: This app uses root permissions and deletes cache files only; use it at your own risk.

[⬆️ Back to top](#top) · [⬅️ Main page](../README.md)
