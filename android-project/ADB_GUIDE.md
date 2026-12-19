# دليل أوامر ADB — MIRA TV Launcher

## الاتصال بالتلفاز
```bash
adb connect 192.168.1.XX:5555
adb devices
```

## تثبيت / تحديث التطبيق
```bash
adb install -r app-debug.apk
```

## منح صلاحية إحصائيات الاستخدام (اختياري للمستخدمة مؤخراً وحجم التطبيقات الدقيق)
```bash
adb shell appops set com.mokhalad.miratvlauncher GET_USAGE_STATS allow
```

## فحص حالة خدمة Accessibility
```bash
adb shell settings get secure enabled_accessibility_services
```

## التقاط أحداث أزرار الريموت على جهاز MiTV_MZTU0
```bash
adb shell getevent -l
```

## فحص استهلاك الذاكرة RAM للتطبيق
```bash
adb shell dumpsys meminfo com.mokhalad.miratvlauncher
```

## تشغيل التطبيق مباشرة
```bash
adb shell am start -n com.mokhalad.miratvlauncher/.MainActivity
```

## إزالة التطبيق والعودة الكاملة للوضع الأصلي
```bash
adb uninstall com.mokhalad.miratvlauncher
```
