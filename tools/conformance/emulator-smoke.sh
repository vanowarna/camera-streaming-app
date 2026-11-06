#!/usr/bin/env bash
# Runs on a host with a booted emulator (CI: android-conformance.yml).
# Installs the debug APK and, through debug-only intents, streams (1) the synthetic test pattern,
# (1b) the test pattern with the on-screen text (F-13), (2) the test pattern in H.265 (skipped if the emulator has no HEVC encoder) and (3) the emulated
# back camera, first on screen and then with the app in the background; forwards the RTSP port
# and runs check-stream.sh on each. Also checks the login, the HTTP snapshot and MJPEG endpoints
# (F-10, F-11), the wrong-login lockout, the mDNS announcement and the on-screen text.
#
#   tools/conformance/emulator-smoke.sh [path/to/app-debug.apk]
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
APK="${1:-android/app/build/outputs/apk/debug/app-debug.apk}"
PKG="io.github.vanowarna.afterlens.debug"
ACTIVITY="io.github.vanowarna.afterlens.MainActivity"
PORT=8554
HTTP_PORT=8080
# Every stream needs a login (P5). Debug builds accept a known password through an intent extra.
PASSWORD="ci-$(date +%s)-pass"
URL="rtsp://afterlens:$PASSWORD@127.0.0.1:$PORT/live"
NO_LOGIN_URL="rtsp://127.0.0.1:$PORT/live"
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
adb forward "tcp:$HTTP_PORT" "tcp:$HTTP_PORT"

# Prints max - min luma of the top-left 160x48 pixels of one keyframe. In the plain test pattern
# that corner is a flat grey bar (range near 0); the on-screen text puts white letters on a dark
# box there (range over 100).
corner_luma_range() {
  local out ymin ymax
  out=$(timeout 40 ffmpeg -nostdin -v info -rtsp_transport tcp -skip_frame nokey -i "$URL" \
    -frames:v 1 -vf "crop=160:48:0:0,signalstats,metadata=print" -f null - 2>&1 || true)
  ymin=$(printf '%s\n' "$out" | grep -oE "lavfi.signalstats.YMIN=[0-9]+" | head -1 | cut -d= -f2)
  ymax=$(printf '%s\n' "$out" | grep -oE "lavfi.signalstats.YMAX=[0-9]+" | head -1 | cut -d= -f2)
  if [ -z "$ymin" ] || [ -z "$ymax" ]; then
    printf '%s\n' "$out" | tail -20 >&2
    echo "FAIL  could not measure the top-left corner of a frame" >&2
    return 1
  fi
  echo $((ymax - ymin))
}

echo "== Test pattern =="
adb shell am start -W -n "$PKG/$ACTIVITY" --es debug_password "$PASSWORD" \
  --ez debug_start_test_pattern true
# The test pattern is 720p (QualityPreset.LOW). The emulator uses a software encoder,
# so the frame-rate bar is low; real phones are checked against 15 fps by hand (doc 20).
"$HERE/check-stream.sh" "$URL" 1280 720 5
plain_range=$(corner_luma_range)
echo "Top-left luma range without on-screen text: $plain_range"

echo "== Login and path are enforced =="
# expect_refused <url> <description> <status code>
expect_refused() {
  if timeout 15 ffprobe -v error -rtsp_transport tcp "$1" > /dev/null 2> "$LOG_DIR/refused.err"; then
    echo "FAIL  $2: the stream played"; exit 1
  fi
  grep -q "$3" "$LOG_DIR/refused.err" || { cat "$LOG_DIR/refused.err"; echo "FAIL  $2: no $3"; exit 1; }
  echo "PASS  $2 is refused with $3"
  [ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "- ✅ $2 is refused with $3" >> "$GITHUB_STEP_SUMMARY"
  return 0
}
expect_refused "$NO_LOGIN_URL" "no password" 401
expect_refused "rtsp://afterlens:wrong-password@127.0.0.1:$PORT/live" "a wrong password" 401
expect_refused "rtsp://afterlens:$PASSWORD@127.0.0.1:$PORT/other" "an unknown path" 404

echo "== HTTP snapshot and MJPEG (F-10, F-11) =="
HTTP="http://127.0.0.1:$HTTP_PORT"
summary() { [ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "- ✅ $1" >> "$GITHUB_STEP_SUMMARY"; return 0; }
# The HTTP server starts with the stream, but the first frame can take a few seconds.
snap=""
for _ in $(seq 1 10); do
  snap=$(curl -s --digest -u "afterlens:$PASSWORD" -o "$LOG_DIR/snapshot.jpg" \
    -w "%{http_code} %{content_type} %{size_download} %{time_total}" "$HTTP/snapshot.jpg" || true)
  [ "${snap%% *}" = "200" ] && break
  sleep 2
done
read -r snap_code snap_type snap_size snap_time <<< "$snap"
[ "$snap_code" = "200" ] || { echo "FAIL  snapshot: HTTP '$snap'"; exit 1; }
[ "$snap_type" = "image/jpeg" ] || { echo "FAIL  snapshot content type '$snap_type'"; exit 1; }
[ "${snap_size%.*}" -gt 0 ] || { echo "FAIL  snapshot is empty"; exit 1; }
# Must start with the JPEG SOI marker FF D8.
[ "$(head -c 2 "$LOG_DIR/snapshot.jpg" | od -An -tx1 | tr -d ' \n')" = "ffd8" ] \
  || { echo "FAIL  snapshot is not a JPEG"; exit 1; }
# F-10 asks for < 500 ms on a phone; the emulator is slower, so this is only logged.
echo "PASS  snapshot: image/jpeg, $snap_size bytes in ${snap_time}s (target on phones: < 0.5 s)"
summary "snapshot: image/jpeg, $snap_size bytes in ${snap_time}s"
no_login=$(curl -s -o /dev/null -w "%{http_code}" "$HTTP/snapshot.jpg" || true)
[ "$no_login" = "401" ] || { echo "FAIL  snapshot without a login: HTTP $no_login"; exit 1; }
echo "PASS  snapshot without a login is refused with 401"
summary "snapshot without a login is refused with 401"
# curl exits 28 when --max-time ends the endless MJPEG response; that is expected.
curl -s --digest -u "afterlens:$PASSWORD" --max-time 3 -o "$LOG_DIR/mjpeg.bin" "$HTTP/mjpeg" || true
parts=$(grep -ac -- "--afterlensframe" "$LOG_DIR/mjpeg.bin" || true)
[ "${parts:-0}" -ge 2 ] || { echo "FAIL  MJPEG: $parts parts in 3 s"; exit 1; }
echo "PASS  MJPEG: $parts parts in 3 s"
summary "MJPEG: $parts parts in 3 s"

echo "== mDNS announcement (F-12) =="
# NsdManager answers asynchronously; the app logs each registered service.
mdns_line=""
for _ in $(seq 1 10); do
  mdns_line=$(adb logcat -d | grep -oE "Afterlens/Mdns: Registered Afterlens[^ ]* _rtsp\._tcp" \
    | tail -1 || true)
  [ -n "$mdns_line" ] && break
  sleep 1
done
[ -n "$mdns_line" ] || { adb logcat -d | grep "Afterlens/Mdns" | tail -5; echo "FAIL  no mDNS registration"; exit 1; }
echo "PASS  $mdns_line"
[ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "- ✅ mDNS: ${mdns_line#*: }" >> "$GITHUB_STEP_SUMMARY"

echo "== Lockout after 10 wrong logins (doc 07 §3) =="
# Every connection through `adb forward` comes from the same address inside the emulator, so the
# block would also refuse the later steps. It lives in the app's memory: the force-stop below ends
# it, and every later step starts a new app process. Keep this check right before that force-stop.
for _ in $(seq 1 10); do
  timeout 15 ffprobe -v error -rtsp_transport tcp \
    "rtsp://afterlens:wrong-password@127.0.0.1:$PORT/live" > /dev/null 2>&1 || true
done
expect_refused "$URL" "the right password after 10 wrong ones" 403
# Saved first: `grep -q` stopping early would break the pipe under pipefail.
adb logcat -d > "$LOG_DIR/lockout.txt" 2>/dev/null || true
grep -qE "Afterlens/AuthThrottle: Blocked .+ for 5 min after 10 wrong logins" "$LOG_DIR/lockout.txt" \
  || { echo "FAIL  no 'Blocked ... for 5 min' log line"; exit 1; }
echo "PASS  the block is logged (without the password)"
adb shell am force-stop "$PKG"
sleep 2

echo "== Test pattern with on-screen text (F-13) =="
adb logcat -c
adb shell am start -W -n "$PKG/$ACTIVITY" --es debug_password "$PASSWORD" \
  --ez debug_start_test_pattern true --ez debug_osd true
osd_on=""
for _ in $(seq 1 15); do
  adb logcat -d > "$LOG_DIR/osd.txt" 2>/dev/null || true
  grep -q "Afterlens/RtspEngine: OSD on" "$LOG_DIR/osd.txt" && { osd_on=yes; break; }
  sleep 2
done
if [ -z "$osd_on" ]; then
  grep -E "Afterlens/" "$LOG_DIR/osd.txt" | tail -20
  echo "FAIL  the app did not log 'OSD on'"; exit 1
fi
echo "PASS  the engine turned the on-screen text on"
# Same frame-rate bar as the plain test pattern: drawing the text must not cost frames.
"$HERE/check-stream.sh" "$URL" 1280 720 5
osd_range=$(corner_luma_range)
echo "Top-left luma range with on-screen text: $osd_range"
if [ "$osd_range" -lt $((plain_range + 60)) ]; then
  echo "FAIL  no on-screen text in the top-left corner (range $osd_range, plain $plain_range)"
  exit 1
fi
echo "PASS  the on-screen text is in the video"
[ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "- ✅ on-screen text is burned into the stream" >> "$GITHUB_STEP_SUMMARY"
adb shell am force-stop "$PKG"
sleep 2

echo "== Test pattern in H.265 =="
# H.265 is optional (doc 02 F-03). This step is skipped ONLY when the emulator has no HEVC
# encoder for the test pattern; any other problem fails the run. The app logs the size it streams
# (720p, or 512x288 when the software encoder is limited to small frames).
adb shell am start -W -n "$PKG/$ACTIVITY" --es debug_password "$PASSWORD" \
  --ez debug_start_test_pattern true --es debug_codec h265
h265_size=""
h265_skip=""
for _ in $(seq 1 15); do
  adb logcat -d > "$LOG_DIR/h265.txt" 2>/dev/null || true
  # Our own check (MainActivity) or RootEncoder finding no usable HEVC encoder.
  if grep -qE "Afterlens/MainActivity: No H.265 encoder|VideoEncoder: Valid encoder not found" \
      "$LOG_DIR/h265.txt"; then
    h265_skip=yes; break
  fi
  h265_size=$(grep -oE "Afterlens/RtspEngine: Streaming SYNTHETIC [0-9]+x[0-9]+@[0-9]+ H265" \
    "$LOG_DIR/h265.txt" | tail -1 | grep -oE "[0-9]+x[0-9]+" || true)
  [ -n "$h265_size" ] && break
  sleep 2
done
if [ -n "$h265_skip" ]; then
  grep -E "No H.265 encoder|Valid encoder not found" "$LOG_DIR/h265.txt" | tail -3
  echo "SKIP  H.265: this emulator has no HEVC encoder for the test pattern"
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    echo "- ⏭️ H.265 skipped: no HEVC encoder on the emulator" >> "$GITHUB_STEP_SUMMARY"
  fi
elif [ -z "$h265_size" ]; then
  grep -E "Afterlens/" "$LOG_DIR/h265.txt" | tail -20
  echo "FAIL  the H.265 test pattern did not start (see the app log above)"; exit 1
else
  # Software HEVC encoding on CI runners is slow: like the camera, this proves frames flow (1 fps).
  EXPECT_CODEC=hevc "$HERE/check-stream.sh" "$URL" "${h265_size%x*}" "${h265_size#*x}" 1
fi
adb shell am force-stop "$PKG"
sleep 2

echo "== Camera =="
adb shell am start -W -n "$PKG/$ACTIVITY" --es debug_password "$PASSWORD" \
  --ez debug_start_camera true
# The emulated camera plus the software encoder manage ~2-3 fps on CI runners, so this only proves
# that camera frames flow (1 fps). Real phones are checked against the preset frame rate by hand.
# Orientation follows the emulator screen (portrait gives 720x1280).
ANY_ORIENTATION=1 "$HERE/check-stream.sh" "$URL" 1280 720 1

echo "== Watchdog recovers a failed stream =="
# --activity-single-top delivers the intent to the running screen (onNewIntent); without it
# Android just brings the existing task to the front and drops the extras.
adb shell am start --activity-single-top -n "$PKG/$ACTIVITY" --ez debug_inject_failure true
sleep 2
adb logcat -d | grep -q "Afterlens/RtspEngine: Injecting a failure" \
  || { echo "FAIL  the failure was not injected"; exit 1; }
# Restart after 1 s backoff plus camera and encoder start-up (slow on the emulator).
sleep 6
ANY_ORIENTATION=1 "$HERE/check-stream.sh" "$URL" 1280 720 1
adb logcat -d | grep -q "Afterlens/StreamController: Recovered" \
  || { echo "FAIL  no 'Recovered' log line"; exit 1; }
echo "PASS  stream recovered after an injected failure"
[ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "- ✅ watchdog recovered an injected failure" >> "$GITHUB_STEP_SUMMARY"

echo "== Camera in the background (foreground service) =="
# Leave the app: the camera foreground service must keep the stream alive (P4).
adb shell input keyevent KEYCODE_HOME
sleep 5
adb shell dumpsys activity services "$PKG" > "$LOG_DIR/services.txt"
grep -q "StreamingService" "$LOG_DIR/services.txt" && grep -q "isForeground=true" "$LOG_DIR/services.txt" \
  || { cat "$LOG_DIR/services.txt"; echo "FAIL  the camera foreground service is not running"; exit 1; }
echo "PASS  camera foreground service is running"
ANY_ORIENTATION=1 "$HERE/check-stream.sh" "$URL" 1280 720 1
adb shell am force-stop "$PKG"
dump_logs > /dev/null
# Leave the emulator clean: the instrumented tests install their own (differently signed) build.
adb uninstall "$PKG" > /dev/null || true
