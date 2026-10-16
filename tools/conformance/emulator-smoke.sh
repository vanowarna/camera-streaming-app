#!/usr/bin/env bash
# Runs on a host with a booted emulator (CI: android-conformance.yml).
# Installs the debug APK and, through debug-only intents, streams (1) the synthetic test pattern
# and (2) the emulated back camera, first on screen and then with the app in the background;
# forwards the RTSP port and runs check-stream.sh on each.
#
#   tools/conformance/emulator-smoke.sh [path/to/app-debug.apk]
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
APK="${1:-android/app/build/outputs/apk/debug/app-debug.apk}"
PKG="io.github.vanowarna.afterlens.debug"
ACTIVITY="io.github.vanowarna.afterlens.MainActivity"
PORT=8554
LOG_DIR="${LOG_DIR:-build/conformance}"
mkdir -p "$LOG_DIR"

dump_logs() {
  adb logcat -d > "$LOG_DIR/logcat.txt" 2>/dev/null || true
  echo "Logcat saved to $LOG_DIR/logcat.txt"
  # Only our app, crashes and service decisions; system apps are noisy on the emulator.
  grep -E "Afterlens/|AndroidRuntime|FATAL|vanowarna|ForegroundService|CameraService" \
    "$LOG_DIR/logcat.txt" | tail -150 || true
}
trap 'status=$?; [ $status -ne 0 ] && dump_logs; exit $status' EXIT

adb wait-for-device
# `-g` grants the camera and notification permissions. Keep the screen on so the launches below
# happen in the foreground (Android only allows a camera service started from the foreground).
adb install -r -g "$APK"
# Fresh emulators keep starting system services (and sometimes using the camera) for a while
# after boot_completed; let them settle before testing.
for _ in $(seq 1 30); do
  [ "$(adb shell getprop init.svc.bootanim | tr -d '\r')" = "stopped" ] && break
  sleep 2
done
sleep 20
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard || true
adb logcat -c
adb forward "tcp:$PORT" "tcp:$PORT"

echo "== Test pattern =="
adb shell am start -W -n "$PKG/$ACTIVITY" --ez debug_start_test_pattern true
# The test pattern is 720p (QualityPreset.LOW). The emulator uses a software encoder,
# so the frame-rate bar is low; real phones are checked against 15 fps by hand (doc 20).
"$HERE/check-stream.sh" "rtsp://127.0.0.1:$PORT/live" 1280 720 5
adb shell am force-stop "$PKG"
sleep 2

echo "== Camera =="
adb shell am start -W -n "$PKG/$ACTIVITY" --ez debug_start_camera true
# The emulated camera plus the software encoder manage ~2-3 fps on CI runners, so this only proves
# that camera frames flow (1 fps). Real phones are checked against the preset frame rate by hand.
# Orientation follows the emulator screen (portrait gives 720x1280).
ANY_ORIENTATION=1 "$HERE/check-stream.sh" "rtsp://127.0.0.1:$PORT/live" 1280 720 1

echo "== Camera in the background (foreground service) =="
# Leave the app: the camera foreground service must keep the stream alive (P4).
adb shell input keyevent KEYCODE_HOME
sleep 5
adb shell dumpsys activity services "$PKG" | grep -E "StreamingService|isForeground" || true
ANY_ORIENTATION=1 "$HERE/check-stream.sh" "rtsp://127.0.0.1:$PORT/live" 1280 720 1
adb shell am force-stop "$PKG"
dump_logs > /dev/null
# Leave the emulator clean: the instrumented tests install their own (differently signed) build.
adb uninstall "$PKG" > /dev/null || true
