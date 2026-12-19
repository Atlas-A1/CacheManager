# مدير الكاش — Cache Manager

تطبيق أندرويد خفيف (بدون AndroidX أو Kotlin) لعرض أحجام كاش التطبيقات وحذفها دفعة واحدة باستخدام صلاحية الروت (KernelSU)، بواجهة عربية وإنجليزية كاملة.

A lightweight Android app (no AndroidX/Kotlin) that lists per-app cache sizes and clears them in one batch using root (KernelSU), with full Arabic and English UI.

---

## المميزات | Features

- **عرض إجمالي الكاش** ونسبته من مساحة التخزين مع شريط تخزين (كاش / مستخدم / متاح).
- **عدّادات فورية**: كل التطبيقات، تطبيقات النظام، تطبيقات المستخدم، التطبيقات المعطّلة.
- **قائمة بكل التطبيقات** مع الأيقونة، اسم الحزمة، حجم الكاش، النسبة، بحث فوري وترتيب.
- **حذف كل الكاش** أو تحديد تطبيقات معيّنة (مربع اختيار / ضغط مطوّل / تحديد الكل / حذف المحدد).
- **شاشة تقدّم** أثناء الحذف وتقرير نهائي بالحجم المحرّر والمدة.
- **مراقبة حيّة**: إضافة التطبيقات الجديدة تلقائيًا بشارة «جديد» وإشعار ولافتة «تحديد الجديدة»، وإزالة المحذوفة فورًا.
- **الوضع الآمن** (مفعّل افتراضيًا): يتجاوز 22 تطبيق نظام حساس (System UI، الإعدادات، الهاتف، البلوتوث، مزودو الوسائط، مثبّت الحزم، مدير الصلاحيات…).
- **قسم الإعدادات**: اختيار اللغة (العربية RTL / English LTR)، المراقبة الحية، الوضع الآمن، ومعلومات «حول التطبيق» مع حالة صلاحية الروت.
- **ثنائي اللغة بالكامل**: الواجهة، الحوارات، الرسائل، الإشعارات، وتقارير الحذف.
- **وضع داكن** مخصص.

---

## المتطلبات | Requirements

- أندرويد 8.0 (API 26) أو أحدث — targetSdk 34.
- صلاحية روت عبر **KernelSU** (الوضع الأساسي، ولا يوجد وضع بدون روت).
- أندرويد 13+: إذن الإشعارات مطلوب لتفعيل «المراقبة الحية».

---

## التثبيت | Installation

1. نزّل `CacheManager.apk` من قسم **Releases** في هذا المستودع.
2. افتح الملف وثبّته (فعّل «تثبيت من مصادر غير معروفة» إذا طُلب).
3. عند أول قراءة امنح صلاحية الروت من KernelSU (دائمًا / Grant).
4. اختياريًا: فعّل «المراقبة الحية» من الإعدادات واسمح بالإشعارات.

اسم الحزمة: `com.app.cachemanager`  
الإصدار الحالي: `1.1` (versionCode 2)

---

## ماذا يحذف التطبيق؟ | What gets deleted?

يحذف محتويات مجلدات الكاش فقط لكل تطبيق:

```
/data/data/<pkg>/cache
/data/data/<pkg>/code_cache
/data/user_de/0/<pkg>/cache
/data/media/0/Android/data/<pkg>/cache
```

- لا يحذف بيانات التطبيقات ولا الملفات الشخصية ولا الإعدادات.
- جميع أسماء الحزم تُفحص بقائمة تحقق صارمة قبل تنفيذ أي أمر حذف.
- الأحجام تُقاس فعليًا عبر `du -sk` من مجلدات الكاش عند كل تحديث.
- أوامر الروت تُنفّذ عبر `/system/bin/su -M` (KernelSU).

---

## البناء من المصدر | Building from source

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

---

## بنية المشروع | Project structure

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
│       ├── Scanner.java           # قراءة التطبيقات وأحجام الكاش
│       ├── CleanEngine.java       # تنفيذ الحذف والتحقق من الحزم
│       ├── RootShell.java         # تنفيذ أوامر الروت
│       ├── PackageTracker.java    # متابعة التطبيقات الجديدة/المحذوفة
│       ├── PackageNotifier.java   # الإشعارات المحلية
│       ├── WatchService.java      # خدمة المراقبة الأمامية
│       ├── PackageEventReceiver.java / BootReceiver.java
│       ├── AppAdapter.java / AppInfo.java / DiskStats.java
│       ├── Fmt.java / StorageBar.java / Ui.java / IconLoader.java
├── build.sh
├── keystore/            # غير مرفوع (مفتاح التوقيع المحلي)
├── tools/               # android.jar غير مرفوع
└── README.txt           # دليل عربي مفصّل
```

---

## الترخيص | License

MIT — راجع ملف [LICENSE](LICENSE).

> تنبيه: التطبيق يستخدم صلاحيات الروت ويحذف ملفات الكاش فقط؛ استخدمه على مسؤوليتك.
