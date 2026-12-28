#!/usr/bin/env bash
set -euo pipefail
cd "${GITHUB_WORKSPACE:?}"
adb wait-for-device
adb shell getprop ro.build.version.sdk
for spec in "MIRA-TV-Launcher.apk:com.mokhalad.miratvlauncher" "MIRA-TV-Launcher-Compat.apk:com.mokhalad.miratvlauncher.compat"; do
  apk="${spec%%:*}"
  pkg="${spec#*:}"
  echo "== Installing $apk ($pkg) =="
  adb install -r "$apk"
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
  fi
  adb shell am force-stop "$pkg"
done

python3 android-project/ci/home-alignment-smoke.py
