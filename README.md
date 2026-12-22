<div align="center">

# مدير ذاكرة التخزين المؤقت — Cache Manager

تطبيق أندرويد خفيف لعرض أحجام ذاكرة التخزين المؤقت للتطبيقات وحذفها دفعة واحدة عبر روت **KernelSU**، مكتوب بلغة Java فقط دون Gradle أو AndroidX.  
A lightweight root (KernelSU) Android app to inspect and clear per-app cache sizes in one batch, written in plain Java with no Gradle or AndroidX.

[![Version](https://img.shields.io/badge/version-1.7-FBBF24?style=flat-square)](https://github.com/Atlas-A1/CacheManager/releases/latest)
[![CI](https://github.com/Atlas-A1/CacheManager/actions/workflows/ci.yml/badge.svg)](https://github.com/Atlas-A1/CacheManager/actions/workflows/ci.yml)
[![Android](https://img.shields.io/badge/Android-8.0%2B-34D399?style=flat-square)](https://developer.android.com)
[![Root](https://img.shields.io/badge/Root-KernelSU-818CF8?style=flat-square)](https://kernelsu.org)
[![Java](https://img.shields.io/badge/Java-11-22D3EE?style=flat-square)](https://github.com/Atlas-A1/CacheManager)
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

### لمحة سريعة · At a glance

- **واجهة Aurora Storage**: وضع داكن أنيق، عربية RTL وإنجليزية LTR، لوحة مدمجة في مجال رؤية واحد، حلقة قياس متحركة وبطاقات زجاجية.
- **تحكم كامل**: حذف كل ذاكرة التخزين المؤقت أو تحديد تطبيقات معيّنة، بحث فوري وترتيب حسب الحجم أو الاسم.
- **أمان أعلى**: الوضع الآمن يتجاوز 22 حزمة نظام حساسة، وتحقق صارم من أسماء الحزم قبل أي حذف.
- **خفيف وبسيط**: Java خالص، بدون مكتبات خارجية، APK أقل من 100 KB فقط.
- **مراقبة حية**: اكتشاف التطبيقات الجديدة والمحذوفة مع إشعارات وشارة «جديد».
- **موثوق ومختبَر**: 104 فحص JVM عبر `./test.sh` وتشغيل تلقائي في GitHub Actions.

### التنزيل والتثبيت · Download & Install

1. نزّل `CacheManager.apk` من [أحدث إصدار](https://github.com/Atlas-A1/CacheManager/releases/latest).
2. ثبّت التطبيق وامنح صلاحية الروت من KernelSU عند أول تشغيل.
3. يتطلب أندرويد 8.0 (API 26) أو أحدث + روت KernelSU.

> **هل تريد التفاصيل الكاملة؟** المميزات، مسارات الحذف، البناء من المصدر، بنية المشروع وسجل التغييرات كلها في **الدليل العربي [docs/README_AR.md](docs/README_AR.md)** أو **الدليل الإنجليزي [docs/README_EN.md](docs/README_EN.md)**.

**الإصدار الحالي:** `1.7` (versionCode 8) · **اسم الحزمة:** `com.app.cachemanager` · **الترخيص:** MIT
