# 06 — Performance, Thermal & Power Budget

| Field | Value |
|---|---|
| Purpose | Quality profiles, expected resource use, the thermal policy, Wi-Fi guidance, latency targets and measurement |
| Status | Approved. Numbers marked *est.* are engineering estimates to be replaced with measurements in Phase 6. |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-20 | Use hardware encoders only (MediaCodec / VideoToolbox). No software encoding fallback in v1. |
| D-21 | Default codec H.264 High profile if supported, else Main; CBR-like VBR (`BITRATE_MODE_VBR` with a capped rate) unless the device handles CBR well [VERIFY per device]. |
| D-22 | Thermal ladder: degrade fps → bitrate → resolution → stop, never silently. |
| D-23 | Per-client queue limit 1 s of video; slow clients drop to the next IDR. |

## 1. Profiles

| Preset | Res | FPS | H.264 | H.265 | Wi-Fi need (×1.3 headroom) | CPU *est.* | Power *est.* (screen off) |
|---|---|---|---|---|---|---|---|
| Low | 720p | 15 | 1.5 Mbps | 1.0 Mbps | 2 Mbps | 5–10% | 1.0–1.5 W |
| Standard | 1080p | 25 | 4 Mbps | 2.5 Mbps | 5.2 Mbps | 8–15% | 1.5–2.5 W |
| High | 1080p | 30 | 6 Mbps | 4 Mbps | 7.8 Mbps per client | 10–18% | 2–3 W |
| Ultra | 2160p | 30 | 16 Mbps | 10 Mbps | 21 Mbps | 15–25% | 3–4.5 W |

Multi-client cost is mostly Wi-Fi uplink: `bitrate × clients`. 4 clients on High ≈ 31 Mbps, so use 5 GHz.

Battery-only runtime *est.*: a 4,000 mAh (≈ 15 Wh) battery at 2 W ≈ 6–7 h. **24/7 use needs a charger.**

## 2. Electrical and thermal background (plain language)

- **Heat sources:** the camera sensor + ISP (constant), the encoder (scales with resolution × fps), the Wi-Fi radio (scales with bitrate and distance), the screen (zero when off), and **charging** (often the largest single source when the battery is low).
- **Why phones throttle:** the SoC lowers clock speeds at skin/board temperature limits. Video encoders are dedicated blocks and fairly efficient, but sustained heat still triggers OEM thermal daemons, which may kill camera sessions.
- **Battery health:** lithium cells age fastest when **hot and full**. A phone at 100% and 40 °C for months can swell. Use the OS "limit to 80%" / "protect battery" feature (Pixel: Adaptive/80% limit; Samsung: Protect battery) [VERIFY per OEM]. Apps cannot control charging.
- **Hardware advice:** a good 5 V/2–3 A charger (fast charging generates more heat; slow is better for 24/7), a short quality cable, open air (no sealed boxes in sunlight), and the phone placed vertically for airflow. Outdoors needs a ventilated shaded enclosure.

## 3. Thermal policy

Inputs: Android `PowerManager.currentThermalStatus` + listener (API 29+), `getThermalHeadroom(10)` (API 30+), battery temperature from `ACTION_BATTERY_CHANGED` (`EXTRA_TEMPERATURE`, tenths of °C). iOS: `ProcessInfo.thermalState` + notification.

| Level | Trigger (any) | Action | UI |
|---|---|---|---|
| T0 Normal | status NONE/LIGHT, battery < 40 °C | — | — |
| T1 Warm | MODERATE, or battery ≥ 40 °C, or headroom ≥ 0.85 | Notify only | amber temperature chip |
| T2 Hot | SEVERE, or battery ≥ 43 °C | fps → 15, bitrate × 0.6 | red chip + notification "Reduced quality to cool down" |
| T3 Critical | CRITICAL or above, or battery ≥ 46 °C | resolution → 720p, fps 10 | red banner |
| T4 Shutdown | EMERGENCY/SHUTDOWN, or battery ≥ 48 °C | stop streaming, keep the server answering `503` | full-screen error, notification |

Hysteresis: step back up only after 5 minutes below the lower threshold minus 2 °C. Users can make the thresholds lower but never higher than the defaults (a safety rule).

iOS mapping: `.fair` = T1, `.serious` = T2, `.critical` = T3/T4.

## 4. Wi-Fi / RF guidance

- Android: hold `WifiManager.WifiLock` with `WIFI_MODE_FULL_LOW_LATENCY` (API 29+) or `WIFI_MODE_FULL_HIGH_PERF`, which stops power-save from adding 100–300 ms jitter. A `PARTIAL_WAKE_LOCK` is held by the service while live.
- Show RSSI and link speed in diagnostics (`WifiInfo`). Warn when RSSI < −70 dBm or link speed < 3× bitrate.
- Prefer 5 GHz (less interference, more airtime). 2.4 GHz is fine for 1–2 cameras on the Low/Standard preset.
- Mesh networks: keep cameras near a node; "band steering" can cause brief drops, which the watchdog handles.

## 5. Latency budget (LAN, 1080p30, RTSP over UDP)

| Stage | Budget |
|---|---|
| Sensor exposure + ISP | 33–50 ms |
| GL pipeline | 5 ms |
| Encoder (no B-frames, low-latency key where supported) | 15–40 ms |
| Packetization + Wi-Fi | 5–30 ms |
| Client jitter buffer + decode + display | 100–300 ms (client-controlled) |
| **Total target** | **≤ 500 ms** (≈ 250 ms with ffplay `nobuffer`) |

Encoder settings: no B-frames (`MediaFormat.KEY_MAX_B_FRAMES = 0`), `KEY_LATENCY = 1` where supported (API 30+), `KEY_PRIORITY = 0` (realtime). On iOS: `kVTCompressionPropertyKey_RealTime = true`, `AllowFrameReordering = false`.

### How to measure latency

1. Open a millisecond stopwatch on a computer monitor (for example an online stopwatch, or `ffplay -f lavfi -i testsrc=rate=60` with a timer).
2. Point the phone at it and open the stream next to the stopwatch on the same monitor.
3. Take a photo of the monitor with another phone; latency = stopwatch value − value in the stream. Repeat 5× and use the median.

## 6. Performance acceptance tests (Phase 6)

| Test | Pass |
|---|---|
| 1080p30, 1 client, 60 min, screen off | fps ≥ 29.5 average, no gap > 500 ms |
| 1080p30, 4 clients, 30 min | per-client fps ≥ 29, CPU < 25% |
| Memory | No growth > 10 MB/hour (leak check) |
| Cold start to Live | < 3 s |
| Thermal ladder | Simulated statuses produce the exact actions in the table |
