# جدول حالة خصائص MIRA TV Launcher

> **ملاحظة شفافة:** تم إنشاء مشروع Android Studio الكامل بملفات Kotlin وCompose for TV وGradle وGitHub Actions. نظراً لعدم توفر JDK/Android SDK في بيئة المتصفح الحالية، لم يتم تجميع ملف `.apk` داخل هذه البيئة؛ يمكن بناؤه مباشرة عبر GitHub Actions أو Android Studio.

| الميزة | التصنيف | التفاصيل التقنية |
|---|---|---|
| بنية المشروع الكاملة (Kotlin + Compose TV + Gradle 8.9) | منفذة وتحتاج إلى اختبار على الجهاز | جاهزة في `android-project/` مع `libs.versions.toml` و`R8` |
| الأوضاع الثلاثة (لانشر / لوحة عائمة / مدمج) | منفذة وتحتاج إلى اختبار على الجهاز | اختيار يدوي دون تعطيل Google TV |
| الشاشة الرئيسية والتنقل بالريموت (D-pad / OK / Back) | منفذة وتحتاج إلى اختبار على الجهاز | `MiraLauncherRoot.kt` مع إبراز التركيز |
| إدارة التطبيقات (Leanback + sideloaded + LRU Cache) | منفذة وتحتاج إلى اختبار على الجهاز | `AppRepository.kt` مع قائمة سياقية بالضغط المطول |
| البحث العربي والإنجليزي + الترتيب + المفضلة + الإخفاء | منفذة وتحتاج إلى اختبار على الجهاز | دعم RTL وLTR كامل |
| اللوحة الجانبية العائمة (`TYPE_ACCESSIBILITY_OVERLAY`) | منفذة وتحتاج إلى اختبار على الجهاز | `MiraAccessibilityService.kt` + `FloatingSidebarOverlay.kt` |
| تخصيص أزرار الريموت الأربعة + Remote Key Tester | منفذة وتحتاج إلى اختبار على الجهاز | التقاط `KeyCode/ScanCode/Action/Repeat/DeviceId/Source` |
| 12 ثيم MIRA + أوضاع Dark/Light/System | منفذة وتحتاج إلى اختبار على الجهاز | `MiraThemes.kt` + اختبار وحدة مكتوب |
| حفظ واستيراد وتصدير الإعدادات JSON | منفذة وتحتاج إلى اختبار على الجهاز | `SettingsRepository.kt` باستخدام `DataStore` + `kotlinx.serialization` |
| مركز معلومات الجهاز (`Build`, `RAM`, `StatFs`, `IPv4`, `Hz`) | منفذة وتحتاج إلى اختبار على الجهاز | بيانات حقيقية فقط من نظام Android |
| التحكم بمستوى الصوت وكتمه عبر `AudioManager` | منفذة وتحتاج إلى اختبار على الجهاز | مزامنة فعلية مع النظام |
| التحكم المباشر بسطوع/إضاءة خلفية/HDR/تباين الشاشة | مقيدة بالنظام | قيود Android 14 / Xiaomi بدون Root — متوفر كاختصار لإعدادات التلفاز الرسمية + تعتيم بصري اختياري موضّح |
| معادل صوت عام (Global Equalizer) فوق تطبيقات البث | مقيدة بالنظام | Android يمنع التطبيقات العادية من تعديل صوت DRM — متوفر كاختصار لإعدادات Dolby والصوت |
| التبديل المباشر لمنافذ HDMI دون صلاحية `TV_INPUT_HARDWARE` | مقيدة بالنظام | يحاول URI الرسمي أولاً ثم يفتح قائمة اختيار المصادر الأصلية عند المنع |
| مسح Cache جميع التطبيقات الأخرى تلقائياً | مقيدة بالنظام | محظور على Android 14 — يوفر فتح صفحة معلومات التطبيق للمسح الآمن |
| بناء ملف `app-debug.apk` داخل هذه البيئة | غير منفذة | البيئة لا تحتوي على JDK أو Android SDK؛ تم تضمين `.github/workflows/build-apk.yml` لبناء APK تلقائياً |
| اختبارات الوحدة (`RemoteKeyMapperTest`, `SettingsAndThemeTest`) | منفذة وتحتاج إلى اختبار على الجهاز | تعمل تلقائياً ضمن GitHub Actions (`gradle testDebugUnitTest`) |
