#!/usr/bin/env bash
# Long stability test of an Afterlens stream (P6-T05, P6 exit test): records for HOURS, one
# segment per hour, and writes one CSV row per hour plus a summary. Needs ffmpeg/ffprobe.
#
#   tools/soak/soak.sh 'rtsp://afterlens:PASSWORD@192.168.1.50:8554/live' 24 15
#                       ^ stream URL (quote it)                           ^ hours ^ stream fps
#
# Leave it running on a computer on the same Wi-Fi (disable that computer's sleep). If the
# stream drops, the script reconnects and counts the time without video. Results go to
# soak-<date>/ : metrics.csv and summary.txt. Nothing is recorded to disk.
#
# PASS = at least 99.9 % of the expected frames arrived and no gap was longer than 10 s.
set -euo pipefail

URL="${1:?usage: soak.sh <rtsp-url> [hours] [fps]}"
HOURS="${2:-24}"
FPS="${3:-15}"
SEGMENT_SECONDS="${SEGMENT_SECONDS:-3600}"  # override for a quick try, e.g. 60
MAX_GAP="${MAX_GAP:-10}"
OUT="${OUT:-soak-$(date +%Y%m%d-%H%M%S)}"
mkdir -p "$OUT"
CSV="$OUT/metrics.csv"
echo "segment,start_utc,seconds,frames,expected,delivery_pct,worst_gap_s,gaps_over_2s,reconnects" > "$CSV"
SHOWN_URL=$(printf '%s' "$URL" | sed -E 's#//([^:/@]+):[^@/]+@#//\1:***@#')
echo "Soak test of $SHOWN_URL: $HOURS segment(s) of ${SEGMENT_SECONDS}s at $FPS fps -> $OUT/"

# Records <seconds> of the stream to a temporary file (the method gap-check.sh validated: ffmpeg
# stamps frames with their arrival time), then appends each frame's arrival time in seconds
# since the epoch. ffmpeg's -t is reliable; ffprobe's -read_intervals is not with wall-clock
# timestamps (lessons L-018).
probe() {  # probe <seconds> >> file
  local part="$OUT/part.ts" t0
  t0=$(date +%s.%N)
  timeout $(( $1 + 30 )) ffmpeg -nostdin -v error -rtsp_transport tcp -timeout 10000000 \
    -use_wallclock_as_timestamps 1 -i "$URL" -t "$1" -map 0:v:0 -c copy -f mpegts "$part" \
    2>/dev/null || true
  [ -s "$part" ] || return 0
  ffprobe -v error -select_streams v:0 -show_entries packet=pts_time -of csv=p=0 "$part" \
    | cut -d, -f1 | grep -E '^[0-9.]+$' | awk -v t0="$t0" 'NR == 1 { first = $1 } { printf "%.3f\n", t0 + $1 - first }'
  rm -f "$part"
}

total_frames=0; total_expected=0; overall_worst=0
for seg in $(seq 1 "$HOURS"); do
  seg_start=$(date +%s); seg_end=$(( seg_start + SEGMENT_SECONDS )); reconnects=0
  : > "$OUT/arrivals.txt"
  while now=$(date +%s); [ "$now" -lt "$seg_end" ]; do
    probe $(( seg_end - now )) >> "$OUT/arrivals.txt"
    if [ "$(date +%s)" -lt $(( seg_end - 2 )) ]; then
      reconnects=$(( reconnects + 1 )); echo "  segment $seg: stream dropped, reconnecting"; sleep 2
    fi
  done
  # Wall-clock edges count as gaps too (no video at the start or end of the hour).
  stats=$(sort -n "$OUT/arrivals.txt" | awk -v s="$seg_start" -v e="$seg_end" '
    { if (n == 0) { worst = $1 - s } else { d = $1 - prev; if (d > worst) worst = d; if (d > 2) gaps++ }
      prev = $1; n++ }
    END { if (n == 0) { worst = e - s } else if (e - prev > worst) { worst = e - prev }
          printf "%d %.1f %d", n, worst, gaps + 0 }')
  read -r frames worst gaps <<< "$stats"
  expected=$(( SEGMENT_SECONDS * FPS ))
  pct=$(awk -v f="$frames" -v x="$expected" 'BEGIN { p = 100 * f / x; if (p > 100) p = 100; printf "%.3f", p }')
  echo "$seg,$(date -u -d "@$seg_start" +%FT%TZ),$SEGMENT_SECONDS,$frames,$expected,$pct,$worst,$gaps,$reconnects" >> "$CSV"
  echo "  segment $seg/$HOURS: $pct % of frames, worst gap ${worst}s, $reconnects reconnect(s)"
  total_frames=$(( total_frames + frames )); total_expected=$(( total_expected + expected ))
  overall_worst=$(awk -v a="$overall_worst" -v b="$worst" 'BEGIN { print (b > a) ? b : a }')
done
rm -f "$OUT/arrivals.txt"

delivery=$(awk -v f="$total_frames" -v x="$total_expected" 'BEGIN { p = 100 * f / x; if (p > 100) p = 100; printf "%.3f", p }')
verdict=$(awk -v d="$delivery" -v w="$overall_worst" -v m="$MAX_GAP" 'BEGIN { print (d >= 99.9 && w <= m) ? "PASS" : "FAIL" }')
{
  echo "Afterlens soak test: $verdict"
  echo "Stream: $SHOWN_URL at $FPS fps, $HOURS x ${SEGMENT_SECONDS}s"
  echo "Frame delivery: $delivery % ($total_frames of $total_expected expected frames)"
  echo "Worst gap: ${overall_worst}s (limit ${MAX_GAP}s)"
  echo "Per segment: $CSV"
} | tee "$OUT/summary.txt"
[ "$verdict" = "PASS" ]
