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

1. The workflow is located in the repository root, and builds this Android subdirectory.
2. Open the **Actions** tab and run **Build MIRA TV Launcher APK**.
3. Download the MIRA-TV-Launcher artifact from the successful Actions run; unwrap the APK from the ZIP. GitHub Releases publishing is optional if the token has access.

## Build Locally in Android Studio

1. Open this folder in **Android Studio Ladybug (2024.2+)** with JDK 17 and Android SDK 35.
2. Sync Gradle (8.9 recommended).
3. Run `gradle testDebugUnitTest assembleDebug assembleRelease`.

## Documentation

- [Installation Guide](INSTALL_GUIDE.md)
- [ADB Setup & Remote Key Debugging Guide](ADB_GUIDE.md)
- [Feature Implementation Status Table](FEATURE_STATUS.md)


## Version 1.2.1
- Remote gesture state machine: ordinary, long and double presses; protected keys pass through; tester only logs while active. Global capture depends on Xiaomi policy.
- Live overlay state, favorites, inputs, volume, Arabic labels, configurable controls.
- Four app layouts, folder membership, reversible hiding, sorting and home section ordering.
- Shared/per-section/panoramic/rotating backgrounds (user images through system picker), font import, themes, sizing and blur when supported.
- Local JSON document backup/restore with validated settings.
- No root; hardware-only controls use system Settings or fail gracefully.

## Verification boundaries
CI builds and JVM unit tests are not a substitute for testing the actual Xiaomi remote, accessibility window, HDMI switching and protected video applications. Before choosing MIRA as the default Home, enable the service and trial the colored buttons while retaining Google TV. If any key is captured by firmware, choose another key; no guarantee is made for system-reserved keys.

The APK is signed with the CI debug certificate for sideload testing, not a production distribution certificate. Updating from a differently signed APK may require uninstalling that old MIRA APK (export settings first).
