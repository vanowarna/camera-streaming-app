#!/usr/bin/env bash
# Records an Afterlens stream for a while and reports gaps in the video (P4 exit test, doc 16).
#
#   tools/conformance/gap-check.sh rtsp://192.168.1.50:8554/live [minutes] [max_gap_seconds]
#
# Defaults: 60 minutes, 2-second gaps. Needs ffmpeg/ffprobe. Leave the phone's screen off while
# it runs. PASS means the recording lasted the whole time and no two video frames were further
# apart than max_gap_seconds.
set -euo pipefail

URL="${1:?usage: gap-check.sh <rtsp-url> [minutes] [max_gap_seconds]}"
MINUTES="${2:-60}"
MAX_GAP="${3:-2}"
OUT="${OUT:-gap-check-$(date +%Y%m%d-%H%M%S).ts}"
SECONDS_WANTED=$((MINUTES * 60))

SHOWN_URL=$(printf "%s" "$URL" | sed -E "s#//([^:/@]+):[^@/]+@#//\\1:***@#")
echo "Recording $SHOWN_URL for $MINUTES min into $OUT (Ctrl+C to abort)..."
# -timeout: give up if no data arrives for 10 s (that is a failure, not a gap).
# -use_wallclock_as_timestamps: stamp each frame with its ARRIVAL time, so a stall in delivery
# shows up as a gap even when the stream's own timestamps are continuous.
start=$(date +%s)
ffmpeg -nostdin -v error -rtsp_transport tcp -timeout 10000000 -use_wallclock_as_timestamps 1 \
  -i "$URL" \
  -t "$SECONDS_WANTED" -c copy -an -f mpegts "$OUT" || true
elapsed=$(( $(date +%s) - start ))

recorded=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$OUT" 2>/dev/null || echo 0)
echo "Wall-clock time: ${elapsed}s, recorded video: ${recorded%.*}s of ${SECONDS_WANTED}s"

# Largest distance between consecutive video packet timestamps.
report=$(ffprobe -v error -select_streams v:0 -show_entries packet=pts_time -of csv=p=0 "$OUT" \
  | awk -v max="$MAX_GAP" '
      $1 == "" || $1 == "N/A" { next }
      NR > 1 && ($1 - prev) > max { gaps++; printf "  gap of %.1fs at %.1fs\n", $1 - prev, prev }
      NR > 1 && ($1 - prev) > worst { worst = $1 - prev }
      { prev = $1; n++ }
      END { printf "frames=%d worst_gap=%.2f gaps=%d\n", n, worst, gaps + 0 }')
echo "$report"

gaps=$(echo "$report" | tail -1 | sed -E 's/.*gaps=([0-9]+).*/\1/')
# Allow 5 s of slack for connection setup.
if [ "${recorded%.*}" -lt $((SECONDS_WANTED - 5)) ]; then
  echo "FAIL  the stream ended early (after ${recorded%.*}s)"; exit 1
fi
if [ "$gaps" -gt 0 ]; then
  echo "FAIL  $gaps gap(s) longer than ${MAX_GAP}s"; exit 1
fi
echo "PASS  ${MINUTES} min without gaps longer than ${MAX_GAP}s"
