#!/usr/bin/env bash
# Runs on a host with a booted emulator (CI: android-conformance.yml).
# Installs the debug APK, starts the synthetic test-pattern stream through a debug-only intent,
# forwards the RTSP port and runs check-stream.sh against it.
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
  grep -E "Afterlens/|RtspServer|Client|VideoEncoder|MediaCodec" "$LOG_DIR/logcat.txt" | tail -80 || true
}
trap 'status=$?; [ $status -ne 0 ] && dump_logs; exit $status' EXIT

adb wait-for-device
adb install -r -g "$APK"
adb logcat -c
adb shell am start -W -n "$PKG/$ACTIVITY" --ez debug_start_test_pattern true
adb forward "tcp:$PORT" "tcp:$PORT"

# The test pattern is 720p (QualityPreset.LOW). The emulator uses a software encoder,
# so the frame-rate bar is low; real phones are checked against 15 fps by hand (doc 20).
"$HERE/check-stream.sh" "rtsp://127.0.0.1:$PORT/live" 1280 720 5

adb shell am force-stop "$PKG"
dump_logs > /dev/null
# Leave the emulator clean: the instrumented tests install their own (differently signed) build.
adb uninstall "$PKG" > /dev/null || true
