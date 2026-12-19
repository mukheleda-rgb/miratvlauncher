# MIRA TV Launcher — by MOKHALAD

**Package ID:** `com.mokhalad.miratvlauncher`  
**Stack:** Native Kotlin · Jetpack Compose for TV (`androidx.tv:tv-material:1.0.0`) · Android AccessibilityService · WindowManager · DataStore Preferences · Coroutines / StateFlow · MVVM  
**Target Device:** Xiaomi Google TV (`MiTV_MZTU0`, device `river`, Android 14, Firmware `V816.0.26.6.2.6.URTMIXM`)  
**Min SDK:** 26 (Android 8.0) · **Target SDK:** 34 (Android 14)

## Key Architectural Principles

1. **No Root, No Hidden APIs, Safe Coexistence**: Never disables Google TV launcher, Xiaomi updaters, or Google Play Services.
2. **Privacy-First AccessibilityService**: `canRetrieveWindowContent="false"`. It never reads screen content, passwords, or personal activity logs.
3. **Three Independent Modes**:
   - Full Launcher Mode (`HOME` intent selectable by user)
   - Floating Control Panel Only (keeps Google TV default launcher)
   - Combined Mode
4. **Honest Android 14 Compatibility**: Hardware backlight, contrast/HDR, global equalizer over DRM apps, and clearing other apps' cache are explicitly labeled as system-managed shortcuts instead of fake sliders.
5. **Memory Optimized**: LRU icon/banner caches + bounded Coil cache (15% RAM / 32 MB disk) + R8/ProGuard shrinking.

## Build via GitHub Actions (No Local Android Studio Required)

1. Push the contents of this folder to a GitHub repository.
2. Open the **Actions** tab and run **Build MIRA TV Launcher APK**.
3. Download the compiled `MIRA-TV-Launcher-debug-apk` or `MIRA-TV-Launcher-release-apk` artifact.

## Build Locally in Android Studio

1. Open this folder in **Android Studio Ladybug (2024.2+)** with JDK 17 and Android SDK 34.
2. Sync Gradle.
3. Run `./gradlew testDebugUnitTest assembleDebug`.

## Documentation

- [Installation Guide](INSTALL_GUIDE.md)
- [ADB Setup & Remote Key Debugging Guide](ADB_GUIDE.md)
- [Feature Implementation Status Table](FEATURE_STATUS.md)
