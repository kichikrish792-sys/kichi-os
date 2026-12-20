#!/usr/bin/env bash
set -eu
trap 'adb logcat -d -b crash | tail -80' ERR
adb install Kichi-OS.apk
adb shell am start -W -n com.kichi.os/.MainActivity
check_ui(){
  sleep 2
  adb shell uiautomator dump /sdcard/screen.xml
  adb exec-out cat /sdcard/screen.xml > "$RUNNER_TEMP/ui.xml"
  grep -Fq "$1" "$RUNNER_TEMP/ui.xml"
  echo "Found $1"
}
check_ui 'Search apps or web'
adb shell input keycombination 113 40
adb shell input text zee5
check_ui 'ZEE5'
adb shell am force-stop com.kichi.os
