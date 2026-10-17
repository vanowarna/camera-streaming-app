#!/usr/bin/env bash
# RTSP conformance checks (doc 11 §2) against any Afterlens stream: an emulator (via adb forward)
# or a real phone on your Wi-Fi.
#
#   tools/conformance/check-stream.sh rtsp://afterlens:PASSWORD@192.168.1.50:8554/live [width height min_fps]
#
# Checks: (1) the stream is reachable over RTSP/TCP, (2) codec and resolution, (3) two clients at
# the same time each receive frames at a minimum rate. Needs ffmpeg/ffprobe.
#
# Camera streams follow the phone's orientation: set ANY_ORIENTATION=1 to accept height x width too
# (a phone held upright streams 720x1280 for the 1280x720 preset).
# Set EXPECT_CODEC=h264 or EXPECT_CODEC=hevc to require that codec (default: either).
set -euo pipefail

URL="${1:?usage: check-stream.sh <rtsp-url> [width height min_fps]}"
WIDTH="${2:-1280}"
HEIGHT="${3:-720}"
MIN_FPS="${4:-5}"
SECONDS_PER_CLIENT=10
# Never print the password: rtsp://user:secret@host -> rtsp://user:***@host
SHOWN_URL=$(printf '%s' "$URL" | sed -E 's#//([^:/@]+):[^@/]+@#//\1:***@#')
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

pass() { echo "PASS  $*"; [ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "- ✅ $*" >> "$GITHUB_STEP_SUMMARY"; return 0; }
fail() { echo "FAIL  $*"; [ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "- ❌ $*" >> "$GITHUB_STEP_SUMMARY"; exit 1; }

# 1. Wait until the server answers (up to 60 s).
ready=""
for _ in $(seq 1 30); do
  if timeout 15 ffprobe -v error -rtsp_transport tcp -show_entries stream=codec_name,width,height \
      -of default=noprint_wrappers=1 "$URL" > "$WORK/probe.txt" 2> "$WORK/probe.err"; then
    ready=yes; break
  fi
  sleep 2
done
[ -n "$ready" ] || { cat "$WORK/probe.err"; fail "stream reachable over RTSP/TCP at $SHOWN_URL"; }
pass "stream reachable over RTSP/TCP"

# 2. Codec and resolution.
codec=$(grep '^codec_name=' "$WORK/probe.txt" | head -1 | cut -d= -f2)
width=$(grep '^width=' "$WORK/probe.txt" | head -1 | cut -d= -f2)
height=$(grep '^height=' "$WORK/probe.txt" | head -1 | cut -d= -f2)
[ "$codec" = "h264" ] || [ "$codec" = "hevc" ] || fail "video codec is H.264/H.265 (got '$codec')"
if [ -n "${EXPECT_CODEC:-}" ] && [ "$codec" != "$EXPECT_CODEC" ]; then
  fail "video codec is $EXPECT_CODEC (got '$codec')"
fi
pass "video codec $codec"
if [ "$width" = "$WIDTH" ] && [ "$height" = "$HEIGHT" ]; then
  :
elif [ "${ANY_ORIENTATION:-0}" = "1" ] && [ "$width" = "$HEIGHT" ] && [ "$height" = "$WIDTH" ]; then
  :
else
  fail "resolution ${WIDTH}x${HEIGHT} (got ${width}x${height})"
fi
pass "resolution ${width}x${height}"

# 3. Two simultaneous clients, each decoding for SECONDS_PER_CLIENT seconds.
count_frames() {
  timeout $((SECONDS_PER_CLIENT + 30)) ffmpeg -nostdin -v error -rtsp_transport tcp -i "$URL" \
    -t "$SECONDS_PER_CLIENT" -an -f null - -progress "pipe:1" 2>/dev/null \
    | grep '^frame=' | tail -1 | cut -d= -f2
}
count_frames > "$WORK/c1.txt" &
p1=$!
count_frames > "$WORK/c2.txt" &
p2=$!
wait $p1 || true
wait $p2 || true
f1=$(cat "$WORK/c1.txt"); f2=$(cat "$WORK/c2.txt")
min_frames=$((MIN_FPS * SECONDS_PER_CLIENT))
for f in "${f1:-0}" "${f2:-0}"; do
  [ "$f" -ge "$min_frames" ] || fail "two clients each get >= $min_frames frames in ${SECONDS_PER_CLIENT}s (got $f1 and $f2)"
done
pass "two simultaneous clients received $f1 and $f2 frames in ${SECONDS_PER_CLIENT}s"

echo "All conformance checks passed."
