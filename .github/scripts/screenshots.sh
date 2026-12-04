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

# 3. Limiter on, 30 min limit, 12 min used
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
sleep 4
echo "a11y 4s after enable: $(adb shell settings get secure enabled_accessibility_services)"
echo "--- crash buffer ---"; adb logcat -d -b crash | tail -40 || true
echo "--- a11y log ---"; adb logcat -d | grep -E "AccessibilityManagerService|AccessibilityUserState|AccessibilityServiceConnection|scrollstop" | grep -v PrefCtrl | tail -40 || true
echo "--- dumpsys installed ---"; adb shell dumpsys accessibility | grep -iE "installed|scrollstop|crashed" | head -20 || true
echo "--- end diag ---"
launch; shot 3-on-light

# 3b. Scroll down, then the breathing pause preview
adb shell input swipe 540 1800 540 500 300; sleep 1; shot 6-scrolled-light
tap_id pauseTry; sleep 3; shot 7-pause-light
adb shell input keyevent KEYCODE_BACK; sleep 1
echo "a11y after light: $(adb shell settings get secure enabled_accessibility_services)"

# 4. Same in dark theme (no force-stop: that would also stop the accessibility service)
adb shell cmd uimode night yes
sleep 2
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; shot 4-on-dark
echo "a11y after dark: $(adb shell settings get secure enabled_accessibility_services)"
echo "--- logcat ---"
adb logcat -d | grep -iE "AndroidRuntime|FATAL|Accessibility|BlockerService|a11y" | grep -viE "ImeTracker|InputMethod" | tail -60 || true
echo "--- end logcat ---"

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
