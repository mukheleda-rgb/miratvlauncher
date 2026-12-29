#!/usr/bin/env bash
set -euo pipefail
cd "${GITHUB_WORKSPACE:?}"
adb wait-for-device
adb shell getprop ro.build.version.sdk
# Test upgrading the exact APK delivered to users, with no uninstall or data clear.
upgrade_first_install=""
if grep -q 'versionCode = 28$' android-project/app/build.gradle.kts; then
  echo "8762a8bea418bebf56b0917d983910b037045fe453669be13ea60dd8c3bd6259  previous-apk/MIRA-TV-Launcher.apk" | sha256sum -c -
  adb install previous-apk/MIRA-TV-Launcher.apk
  adb shell dumpsys package com.mokhalad.miratvlauncher | grep 'versionCode=27 '
  adb shell am start -W -n com.mokhalad.miratvlauncher/.MainActivity
  sleep 4
  upgrade_first_install="$(adb shell dumpsys package com.mokhalad.miratvlauncher | awk '/firstInstallTime=/ && !seen++ {print}' | tr -d '\r' | xargs)"
  test -n "$upgrade_first_install"
fi
for spec in "MIRA-TV-Launcher.apk:com.mokhalad.miratvlauncher" "MIRA-TV-Launcher-Compat.apk:com.mokhalad.miratvlauncher.compat"; do
  apk="${spec%%:*}"
  pkg="${spec#*:}"
  echo "== Installing $apk ($pkg) =="
  adb install -r "$apk"
  if [ "$pkg" = "com.mokhalad.miratvlauncher" ] && [ -n "$upgrade_first_install" ]; then
    adb shell dumpsys package "$pkg" | grep 'versionCode=28 '
    updated_first_install="$(adb shell dumpsys package "$pkg" | awk '/firstInstallTime=/ && !seen++ {print}' | tr -d '\r' | xargs)"
    test "$upgrade_first_install" = "$updated_first_install"
    echo "DIRECT UPGRADE PASSED: delivered 1.8.0 code27 -> 1.8.1 code28; install identity retained"
  fi
  adb shell pm path "$pkg" | grep '^package:'
  adb logcat -c
  adb shell am force-stop "$pkg"
  adb shell am start -W -n "$pkg/com.mokhalad.miratvlauncher.MainActivity"
  sleep 7
  if ! adb shell pidof "$pkg" | grep -q '[0-9]'; then
    adb logcat -d -s AndroidRuntime
    exit 1
  fi
  # Only a crash of the app under test fails this check. Fresh Google APIs
  # emulators can log unrelated background-app crashes during boot.
  crash_log="$(adb logcat -d -s AndroidRuntime)"
  if grep -Fq "Process: $pkg," <<< "$crash_log"; then
    adb logcat -d -s AndroidRuntime
    exit 1
  fi
  echo "INSTALL AND LAUNCH PASSED: $pkg"
  if [ "$pkg" = "com.mokhalad.miratvlauncher" ]; then
    python3 android-project/ci/wallpaper-menu-smoke.py
    python3 android-project/ci/screensaver-menu-smoke.py
    python3 android-project/ci/stream-receiver-smoke.py
  fi
  adb shell am force-stop "$pkg"
done

python3 android-project/ci/home-alignment-smoke.py
