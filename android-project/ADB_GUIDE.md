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

## تعيين MIRA TV كاللانشر الافتراضي الدائم (دون Root ودون تعطيل Google TV)
على تلفاز Xiaomi Google TV قد تخفي الواجهة شاشة اختيار اللانشر الافتراضي أو تعيد `launcherx` بعد إعادة التشغيل. استخدم أحد الأمرين الرسميين التاليين:

```bash
# عبر RoleManager (الأفضل على Android 10–14)
adb shell cmd role add-role-holder android.app.role.HOME com.mokhalad.miratvlauncher

# أو عبر مدير الحزم مباشرة
adb shell cmd package set-home-activity com.mokhalad.miratvlauncher/.MainActivity
```

للتحقق من اللانشر الافتراضي الحالي:
```bash
adb shell cmd role get-role-holders android.app.role.HOME
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

ولإرجاع لانشر Google TV الأصلي كافتراضي في أي وقت:
```bash
adb shell cmd role add-role-holder android.app.role.HOME com.google.android.apps.tv.launcherx
```

## إزالة التطبيق والعودة الكاملة للوضع الأصلي
```bash
adb uninstall com.mokhalad.miratvlauncher
```

