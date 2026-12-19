# دليل التثبيت — MIRA TV Launcher (Xiaomi Google TV MiTV_MZTU0)

## 1. تفعيل خيارات المطور على التلفاز
1. افتح **الإعدادات ← النظام ← لمحة (About)**.
2. اضغط **7 مرات** متتالية على **رقم بناء نظام التشغيل (Android TV OS Build)**.
3. ارجع إلى **النظام ← خيارات المطور** وفعّل **تصحيح أخطاء USB** و**التصحيح اللاسلكي (Wireless Debugging)**.

## 2. تثبيت ملف APK
بعد بناء `app-debug.apk` عبر **Android Studio** أو **GitHub Actions**:
```bash
adb connect <TV_IP>:5555
adb install -r app-debug.apk
```

## 3. تفعيل خدمة اللوحة العائمة وتخصيص الريموت (AccessibilityService)
1. افتح **الإعدادات ← إمكانية الوصول (Accessibility)**.
2. اختر **MIRA TV Floating Control & Remote Mapper**.
3. فعّل الخدمة ووافق على الإشعار (ملاحظة: `canRetrieveWindowContent` معطل لخصوصيتك).

## 4. معايرة أزرار الريموت الملونة الأربعة (Xiaomi)
1. افتح **MIRA TV Launcher ← Remote**.
2. اضغط على الأزرار (الأحمر، الأخضر، الأصفر، الأزرق) للتحقق من وصول الأحداث إلى `AccessibilityService` ومعرفة قيم `KeyCode` و`ScanCode` الفعلية لجهاز `MiTV_MZTU0`.
3. اضغط **Save as RED/GREEN/YELLOW/BLUE** لحفظ المعايرة.

## 5. العودة الآمنة إلى Google TV الأصلي
من داخل التطبيق: **Settings ← Return to Google TV** أو **Choose Default Home**.
لا يقوم التطبيق أبداً بتعطيل لانشر Google TV الأصلي.
