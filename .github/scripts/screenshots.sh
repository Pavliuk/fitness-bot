#!/usr/bin/env bash
# Runs inside the Android emulator job: installs the debug APK and captures the main screens.
set -euo pipefail
PKG=com.scrollstop.app
OUT=docs/screenshots
mkdir -p "$OUT"

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell cmd locale set-app-locales $PKG --locales uk || true
adb shell settings put system screen_off_timeout 1800000

launch() { adb shell am force-stop $PKG; adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; }
enable_service() {
  adb shell settings put secure enabled_accessibility_services $PKG/$PKG.BlockerService
  adb shell settings put secure accessibility_enabled 1
  sleep 2
}
shot()   { adb exec-out screencap -p > "$OUT/$1.png"; echo "saved $1"; }
tap_id() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null
  python3 - "$1" <<'PY'
import re, sys, subprocess
xml = open('/tmp/ui.xml').read()
m = re.search(r'resource-id="com\.scrollstop\.app:id/%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % sys.argv[1], xml)
x1, y1, x2, y2 = map(int, m.groups())
subprocess.check_call(["adb", "shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)])
PY
  sleep 2
}

# 1. First launch: limiter off, light theme
adb shell cmd uimode night no
launch; shot 1-off-light

# 2. Consent dialog
tap_id openSettings; shot 2-consent
adb shell input keyevent KEYCODE_BACK || true

# 3. Limiter on, 30 min limit, 12 min used.
# Note: no force-stop after enabling the service: Android turns off a force-stopped app's accessibility service.
TODAY=$(adb shell date +%F | tr -d '\r')
cat > /tmp/prefs.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <int name="limit_minutes" value="30" />
    <string name="usage_day">$TODAY</string>
    <long name="usage_ms" value="720000" />
    <boolean name="accessibility_consent" value="true" />
    <boolean name="block_instagram" value="true" />
    <boolean name="block_youtube" value="true" />
    <boolean name="block_tiktok" value="false" />
</map>
XML
adb shell am force-stop $PKG
adb push /tmp/prefs.xml /data/local/tmp/prefs.xml >/dev/null
adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/prefs.xml shared_prefs/scrollstop.xml'"
adb shell settings put secure enabled_accessibility_services $PKG/$PKG.BlockerService
adb shell settings put secure accessibility_enabled 1
sleep 2
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; shot 3-on-light

# 3b. Scroll down, then the breathing pause preview
adb shell input swipe 540 1800 540 500 300; sleep 1; shot 6-scrolled-light
tap_id pauseTry; sleep 3; shot 7-pause-light
adb shell input keyevent KEYCODE_BACK; sleep 1

# 4. Same in dark theme (no force-stop: that would also stop the accessibility service)
adb shell cmd uimode night yes
sleep 2
enable_service
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3
adb shell input swipe 540 600 540 2000 300; sleep 1; shot 4-on-dark

# 4b. Pause in dark
adb shell input swipe 540 1800 540 500 300; sleep 1
tap_id pauseTry; sleep 3; shot 8-pause-dark
adb shell input keyevent KEYCODE_BACK; sleep 1

# 5. Consent dialog, dark
adb shell settings delete secure enabled_accessibility_services
adb shell am start -W -n $PKG/.MainActivity >/dev/null
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3
tap_id openSettings; shot 5-consent-dark
adb shell input keyevent KEYCODE_BACK || true
adb shell cmd uimode night no

# 9. English pass (for the US store listing)
adb shell cmd locale set-app-locales $PKG --locales en-US || true
adb shell settings put secure enabled_accessibility_services $PKG/$PKG.BlockerService
adb shell settings put secure accessibility_enabled 1
sleep 2
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3
adb shell input swipe 540 600 540 2000 300; sleep 1; shot en-1-on-light
adb shell input swipe 540 1800 540 500 300; sleep 1; shot en-2-scrolled-light
tap_id pauseTry; sleep 3; shot en-3-pause-light
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell cmd uimode night yes; sleep 2
enable_service
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3
adb shell input swipe 540 600 540 2000 300; sleep 1; shot en-4-on-dark
adb shell settings delete secure enabled_accessibility_services
adb shell cmd uimode night no; sleep 2
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3
adb shell input swipe 540 600 540 2000 300; sleep 1
tap_id openSettings; shot en-5-consent
adb shell input keyevent KEYCODE_BACK || true
