export type StatusKey = 'device_test' | 'restricted' | 'not_built';

export interface FeatureRow {
  moduleAr: string;
  moduleEn: string;
  status: StatusKey;
  detailAr: string;
  detailEn: string;
}

export const FEATURE_MATRIX: FeatureRow[] = [
  {
    moduleAr: 'بنية المشروع الكاملة (Kotlin + Compose for TV + Gradle 8.9)',
    moduleEn: 'Full Android Studio Project (Kotlin + Compose for TV + Gradle 8.9)',
    status: 'device_test',
    detailAr: 'ملفات build.gradle.kts وlibs.versions.toml وR8/ProGuard مكتملة في مجلد android-project/.',
    detailEn: 'Complete build.gradle.kts, libs.versions.toml, and R8/ProGuard rules ready in android-project/.',
  },
  {
    moduleAr: 'الأوضاع الثلاثة (لانشر كامل / لوحة عائمة / مدمج)',
    moduleEn: 'Three Operation Modes (Full Launcher / Overlay Only / Combined)',
    status: 'device_test',
    detailAr: 'اختيار يدوي من الإعدادات دون تعطيل لانشر Google TV الأصلي أبداً.',
    detailEn: 'User-selectable modes without disabling the stock Google TV launcher.',
  },
  {
    moduleAr: 'الشاشة الرئيسية والتنقل بالريموت (D-pad / OK / Back)',
    moduleEn: 'TV Home Screen & Full D-pad Remote Navigation',
    status: 'device_test',
    detailAr: 'تصميم 1080p/4K في MiraLauncherRoot.kt مع مؤشر تركيز واضح للريموت.',
    detailEn: '1080p/4K Compose TV layout in MiraLauncherRoot.kt with clear focus borders.',
  },
  {
    moduleAr: 'إدارة التطبيقات (Leanback + sideloaded + LRU Cache)',
    moduleEn: 'App Manager (Leanback + Sideloaded + LRU Cache)',
    status: 'device_test',
    detailAr: 'اكتشاف تلقائي للأيقونات والشعارات، بحث عربي وإنجليزي، ترتيب يدوي، مفضلة، إخفاء، وقائمة سياقية.',
    detailEn: 'Auto-discovery, bilingual search, manual ordering, favorites, hiding, and long-press context menu.',
  },
  {
    moduleAr: 'اللوحة الجانبية العائمة (TYPE_ACCESSIBILITY_OVERLAY)',
    moduleEn: 'Floating Sidebar Overlay (TYPE_ACCESSIBILITY_OVERLAY)',
    status: 'device_test',
    detailAr: 'تعمل فوق تطبيقات الفيديو دون إيقاف التشغيل عمداً، مع احترام الخصوصية (canRetrieveWindowContent=false).',
    detailEn: 'Draws over streaming apps without forcing playback pause; canRetrieveWindowContent=false.',
  },
  {
    moduleAr: 'تخصيص أزرار الريموت الملونة الأربعة + Remote Key Tester',
    moduleEn: '4-Color Xiaomi Remote Mapper + Remote Key Tester',
    status: 'device_test',
    detailAr: 'يلتقط KeyCode وScanCode وAction وRepeatCount وDeviceId والمصدر لمعايرة ريموت Xiaomi MiTV_MZTU0.',
    detailEn: 'Captures raw KeyCode, ScanCode, Action, RepeatCount, DeviceId, and input source for calibration.',
  },
  {
    moduleAr: 'ثيمات MIRA (12 ثيماً) + Dark / Light / System',
    moduleEn: '12 MIRA Themes + Dark / Light / System Modes',
    status: 'device_test',
    detailAr: 'ثيم Ocean Blue افتراضي مع جميع الثيمات الـ12 في MiraThemes.kt.',
    detailEn: 'Ocean Blue default plus all 12 curated palettes in MiraThemes.kt.',
  },
  {
    moduleAr: 'حفظ الإعدادات + تصدير/استيراد JSON',
    moduleEn: 'DataStore Persistence + JSON Export/Import',
    status: 'device_test',
    detailAr: 'باستخدام DataStore Preferences وkotlinx.serialization الآمن مع R8.',
    detailEn: 'Backed by DataStore Preferences and R8-safe kotlinx.serialization.',
  },
  {
    moduleAr: 'مركز معلومات الجهاز وإدارة التخزين الآمنة',
    moduleEn: 'Real Device Info Center & Safe Storage Analyzer',
    status: 'device_test',
    detailAr: 'يقرأ Build وRAM وStatFs وIPv4 ودقة الشاشة ومعدل التحديث ومدة التشغيل فعلياً.',
    detailEn: 'Reads genuine Build, RAM, StatFs, IPv4, resolution, refresh rate, and uptime values.',
  },
  {
    moduleAr: 'التحكم بمستوى الصوت وكتمه عبر AudioManager',
    moduleEn: 'Live Volume & Mute Sync via AudioManager',
    status: 'device_test',
    detailAr: 'مزامنة مباشرة مع مستوى وسائط التلفاز عبر واجهات Android الرسمية.',
    detailEn: 'Direct media stream control synced with official Android AudioManager APIs.',
  },
  {
    moduleAr: 'سطوع الشاشة / الإضاءة الخلفية / HDR / التباين',
    moduleEn: 'Hardware Backlight / Brightness / HDR / Contrast',
    status: 'restricted',
    detailAr: 'مقيدة بالنظام دون Root على Xiaomi Android 14؛ يوفر التطبيق اختصاراً لإعدادات التلفاز الأصلية + تعتيم بصري اختياري موضّح.',
    detailEn: 'Restricted on non-root Xiaomi Android 14; opens official TV settings + optional labeled visual dimmer.',
  },
  {
    moduleAr: 'معادل صوت عام (Global Equalizer) فوق تطبيقات البث',
    moduleEn: 'Global Equalizer Over Streaming Apps',
    status: 'restricted',
    detailAr: 'Android يمنع التطبيقات العادية من معالجة صوت تطبيقات DRM الأخرى؛ يوفر اختصاراً لإعدادات Dolby والصوت.',
    detailEn: 'Android blocks third-party equalizers on DRM audio; provides official sound/Dolby shortcut.',
  },
  {
    moduleAr: 'التبديل المباشر لمصادر HDMI دون صلاحية نظام',
    moduleEn: 'Direct HDMI Switching Without System Signature',
    status: 'restricted',
    detailAr: 'يجرّب TvContract URI الرسمي أولاً ثم يفتح محدد المصادر الأصلي عند رفض الصلاحية.',
    detailEn: 'Tries official TvContract URI first, then opens system input chooser when blocked.',
  },
  {
    moduleAr: 'مسح Cache جميع التطبيقات الأخرى تلقائياً',
    moduleEn: 'Auto-Clearing Other Apps Cache',
    status: 'restricted',
    detailAr: 'محظور في Android 14؛ يفتح صفحة معلومات التطبيق لمسح الكاش بأمان.',
    detailEn: 'Blocked by Android 14; opens official App Info page for safe manual cache clearing.',
  },
  {
    moduleAr: 'اختبارات الوحدة (RemoteKeyMapperTest, SettingsAndThemeTest)',
    moduleEn: 'Unit Tests (RemoteKeyMapperTest, SettingsAndThemeTest)',
    status: 'device_test',
    detailAr: 'مكتوبة ومربوطة بـ GitHub Actions (`gradle testDebugUnitTest`).',
    detailEn: 'Written and wired into GitHub Actions (`gradle testDebugUnitTest`).',
  },
  {
    moduleAr: 'تجميع ملف APK داخل هذه البيئة السحابية',
    moduleEn: 'Compiling APK Binary Inside This Browser Container',
    status: 'not_built',
    detailAr: 'البيئة الحالية لا تحتوي على JDK أو Android SDK. تم تضمين ملف .github/workflows/build-apk.yml لبناء Debug وRelease APK تلقائياً عند الرفع إلى GitHub.',
    detailEn: 'This container lacks JDK/Android SDK. Use the included .github/workflows/build-apk.yml or Android Studio to compile APKs.',
  },
];

export const TARGET_DEVICE_SPECS = [
  { labelAr: 'اسم التطبيق', labelEn: 'Application Name', value: 'MIRA TV Launcher' },
  { labelAr: 'العلامة التجارية', labelEn: 'Signature', value: 'by MOKHALAD' },
  { labelAr: 'اسم الحزمة', labelEn: 'Package ID', value: 'com.mokhalad.miratvlauncher' },
  { labelAr: 'الجهاز المستهدف', labelEn: 'Target Hardware', value: 'Xiaomi Google TV (MiTV_MZTU0 / river)' },
  { labelAr: 'النظام المدعوم', labelEn: 'Android Range', value: 'Android 8.0 – Android 14 (API 26–34)' },
  { labelAr: 'نسخة النظام', labelEn: 'Firmware', value: 'V816.0.26.6.2.6.URTMIXM' },
];

export const MIRA_THEMES_PREVIEW = [
  { id: 'OCEAN_BLUE', nameAr: 'الأزرق المحيطي', nameEn: 'Ocean Blue', color: '#38BDF8', bg: '#060C16' },
  { id: 'MIDNIGHT_MINT', nameAr: 'نعناع منتصف الليل', nameEn: 'Midnight Mint', color: '#2DD4BF', bg: '#061111' },
  { id: 'ROYAL_PURPLE', nameAr: 'البنفسجي الملكي', nameEn: 'Royal Purple', color: '#A78BFA', bg: '#0D0818' },
  { id: 'SUNSET', nameAr: 'الغروب', nameEn: 'Sunset', color: '#FB7185', bg: '#140A0B' },
  { id: 'EMERALD', nameAr: 'الزمردي', nameEn: 'Emerald', color: '#34D399', bg: '#06110C' },
  { id: 'ROSE', nameAr: 'الوردي', nameEn: 'Rose', color: '#F472B6', bg: '#14090F' },
  { id: 'GRAPHITE', nameAr: 'الجرافيت', nameEn: 'Graphite', color: '#CBD5E1', bg: '#0B0D10' },
  { id: 'AMBER', nameAr: 'الكهرماني', nameEn: 'Amber', color: '#FBBF24', bg: '#120E06' },
  { id: 'ARCTIC', nameAr: 'القطبي', nameEn: 'Arctic', color: '#7DD3FC', bg: '#071018' },
  { id: 'NEON', nameAr: 'النيون', nameEn: 'Neon', color: '#22D3EE', bg: '#05060C' },
  { id: 'GOLDEN_LUXURY', nameAr: 'الذهبي الفاخر', nameEn: 'Golden Luxury', color: '#EAB308', bg: '#0D0B07' },
  { id: 'AMOLED_BLACK', nameAr: 'الأسود AMOLED', nameEn: 'AMOLED Black', color: '#FFFFFF', bg: '#000000' },
];
