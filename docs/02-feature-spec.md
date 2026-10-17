# 02 — Feature Specification

| Field | Value |
|---|---|
| Purpose | Behaviour, edge cases, platform differences and acceptance criteria (AC) for every feature |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-05 | Default endpoints: RTSP `rtsp://<ip>:8554/live`, HTTP `http://<ip>:8080/` (v1). Ports can be changed between 1024 and 65535. |
| D-06 | Credentials are generated on first launch (user `cam`, a 12-character random password), and authentication is always on unless the user explicitly disables it. |
| D-07 | Audio is off by default. |
| D-08 | One encoder session is shared by all clients. Up to 4 clients by default (configurable 1–10). |

Priority: **P0** = MVP, **P1** = v1, **P2** = v2.

---

## F-01 Onboarding and permissions — P0

**Behaviour:** The first launch shows 3 short screens: what Afterlens does, then permissions (camera required; notifications required on Android 13+; mic only if audio is enabled later), then (Android) a battery-optimization exemption request with OEM-specific hints.
**Edge cases:** Permission permanently denied → show an explanation with a "Open settings" button. A notification denial on 13+ is allowed but warned against (the foreground service still runs, but the notification is hidden in the drawer [VERIFY]).
**Platform:** iOS asks for camera and Local Network access (prompt triggered by the first Bonjour advert or connection), with no battery step.
**AC:** (1) The app never shows a system prompt without the rationale screen first. (2) Denying the camera leads to a blocking state with a settings link. (3) Onboarding is shown only once (stored flag).

## F-02 Live viewfinder — P0

**Behaviour:** Full-bleed preview. Top HUD: LIVE state, number of clients, fps, bitrate, uptime, battery %, temperature. Bottom strip: Start/Stop, camera flip, Connect sheet, Pro (v1), Settings.
**Edge cases:** Rotating the device changes only the UI layout; stream orientation follows the setting (Auto / Landscape / Portrait / locked). Another app takes the camera → "Camera in use" state, with automatic retry.
**AC:** Preview appears in < 1.5 s after permission on a mid-range phone. HUD values update at 1 Hz. Readouts use monospaced digits.

## F-03 RTSP server — P0

**Behaviour:** Serves H.264 (v1: H.265 option) over RTSP 1.0. Supports RTP over UDP and interleaved TCP. SDP includes SPS/PPS (`sprop-parameter-sets`). The server stays up while streaming; the URL never changes during a session.
**Edge cases:** Port in use → pick the next free one and tell the user. A client connects before the first keyframe → it gets SPS/PPS + IDR immediately (keyframe on demand). The IP changes (DHCP) → update the URL/QR and post a notification.
**AC:** `ffprobe -rtsp_transport tcp <url>` reports the expected codec, resolution and fps. The same works with `udp`. VLC plays within 2 s. 4 simultaneous clients work at 1080p30 4 Mbps on 5 GHz Wi-Fi.

## F-04 Authentication — P0

**Behaviour:** RTSP Digest (RFC 2617, MD5 for client compatibility); Basic is rejected unless "legacy clients" is enabled. Credentials are shown in the Connect sheet with copy/reveal. "Regenerate" creates a new password and disconnects all clients.
**Edge cases:** 10 failed attempts from one IP within 60 s → 5-minute lockout for that IP (v1). Auth disabled → a persistent red warning chip.
**AC:** A request without credentials gets `401` with a `WWW-Authenticate: Digest` header. Wrong credentials get 401. Correct credentials play.

## F-05 Foreground streaming, screen off (Android) — P0

**Behaviour:** Streaming runs in a `camera` (+ `microphone` if audio is on) foreground service. A persistent notification shows the state, URL and a **Stop** action. Screen off or app swiped away → streaming continues. The preview surface is detached while hidden.
**Edge cases:** The user removes the notification channel → it is recreated on the next start. The service is killed by the OEM → the watchdog cannot restart the camera from the background (OS rule), so the next app open shows "Stream was stopped by the system" with OEM guidance.
**AC:** 60 min with the screen off: no frame gaps > 2 s in ffmpeg (`-vf showinfo` timestamps). The Stop action ends the service in < 1 s.

## F-06 Connect sheet — P0

**Behaviour:** Lists each active output URL for every local IPv4 address (Wi-Fi, hotspot, USB tether, Ethernet), with copy buttons. QR code of the selected URL. "Include credentials in QR" toggle, off by default. Shows the port, username and password (hidden by default).
**AC:** The URL is copied to the clipboard with a toast. Scanning the QR with a phone camera opens the URL text. Cellular interfaces are never listed.

## F-07 Quality presets — P0

| Preset | Resolution | FPS | H.264 bitrate | Keyframe |
|---|---|---|---|---|
| Low | 1280×720 | 15 | 1.5 Mbps | 2 s |
| Standard (default) | 1920×1080 | 25 | 4 Mbps | 2 s |
| High | 1920×1080 | 30 | 6 Mbps | 1 s |
| Ultra (v1, if supported) | 3840×2160 | 30 | 16 Mbps | 1 s |

Unsupported presets are hidden based on encoder/camera capability queries.

**H.265 (P7):** the video settings offer "H.264 · H.265" only when the phone has an HEVC encoder that takes at least one camera size. With H.265, presets and suggested bitrates use about 60 % of the H.264 value (rounded up to a bitrate choice), and sizes/frame rates are those the HEVC encoder accepts. Switching codec keeps the size and fps if allowed, else the nearest smaller ones. The SDP carries VPS/SPS/PPS (`sprop-vps`, `sprop-sps`, `sprop-pps`). Some older players and NVRs cannot play H.265, so H.264 stays the default.

## F-08 Pro camera controls — P1

Exposure compensation, AE lock, ISO, shutter, focus (AF-C / tap / manual distance / AF lock), WB (auto / presets / Kelvin / lock), zoom, lens selection, stabilization, FPS, bitrate, codec. Details are in doc 05.
**AC:** Each control is hidden or disabled when the capability is absent. Manual values survive a stream restart. "Reset to auto" restores everything.

## F-09 Audio — P1

AAC-LC 48 kHz mono 64 kbps (stereo optional). Off by default. Turning it on asks for the mic permission and shows the legal note. **AC:** ffprobe shows an audio stream only when enabled.

## F-10 Snapshot endpoint — P1

`GET /snapshot.jpg` returns the latest frame as JPEG (quality 85), with the same credentials (HTTP Digest/Basic). Rate-limited to 5 per second per client. **AC:** `curl --digest -u cam:pw` returns `image/jpeg` in < 500 ms.

## F-11 MJPEG stream — P1

`GET /mjpeg` returns `multipart/x-mixed-replace` at a configurable 5–15 fps and ≤ 720p. **AC:** Plays in Chrome/Firefox/Safari `<img>`, and is stopped when no client is connected (no wasted CPU).

## F-12 mDNS discovery — P1

Advertises `_rtsp._tcp` and `_http._tcp` named "Afterlens-<device name>". **AC:** `avahi-browse -rt _rtsp._tcp` and `dns-sd -B _rtsp._tcp` list it.

## F-13 Timestamp / name OSD in the stream — P1

Optional text burned into the video (date-time, camera name), position selectable, rendered on the GPU. **AC:** The text appears in the stream and updates every second; there is no fps loss at 1080p30.

## F-14 Preview overlays — P1

Grid (thirds), level, histogram, zebras (threshold adjustable), focus peaking. Shown on the **preview only**. **AC:** Overlays are not visible in the RTSP output, and preview fps stays ≥ 24.

## F-15 Clients list — P1

IP, protocol/transport, connected duration, bytes sent, a Disconnect button. **AC:** Disconnecting a client closes its socket within 1 s.

## F-16 Thermal and battery management — P1

Thermal ladder (doc 06). Warning at a battery temperature of 40 °C, step down at 43 °C, stop at 46 °C (configurable within safe bounds). **AC:** A simulated thermal status (debug menu) drives each step.

## F-17 Watchdog and reconnection — P0 (basic) / P1 (full)

Detects a camera error, encoder stall (no output for 3 s) or server crash → restarts the failed component with backoff (1, 2, 4… 30 s). **AC:** Fault injection in the debug build recovers within 10 s without URL change.

## F-18 Settings — P0 (basic) / P1

Security, network (ports, interfaces), quality, orientation, "Start streaming when app opens", "Keep screen on", language (P2), diagnostics.

## F-19 Diagnostics — P1

Live log view (ring buffer of 2,000 lines), "Export diagnostics" (zip: logs, device capabilities JSON, settings with secrets removed) via the share sheet, a connection self-test (connects to its own RTSP server and runs a probe).

## F-20 About / licences / support — P1

Version, git commit, licence (Apache-2.0), third-party notices, links to the repo, Sponsors, the privacy policy.

## F-21 iOS Keep-Awake mode — P1 (iOS)

Disables the idle timer; after 10 s without a touch, shows a pure-black screen with a tiny dim LIVE dot that moves every 60 s (burn-in protection). Tap to wake.

## F-22 Boot behaviour (Android) — P1

Android 15+ does not allow starting a camera foreground service from `BOOT_COMPLETED` [VERIFY]. Instead, after a reboot Afterlens posts a "Tap to resume streaming" notification (if the user enabled it). Kiosk/device-owner setups are documented in doc 04.

## Platform difference summary

| Feature | Android | iOS |
|---|---|---|
| Screen-off streaming | ✅ | ❌ (Keep-Awake dim mode instead) |
| Manual ISO/shutter | Devices with `MANUAL_SENSOR` | ✅ (`setExposureModeCustom`) |
| Manual focus distance | `LENS_INFO_MINIMUM_FOCUS_DISTANCE` > 0 | ✅ (`lensPosition`) |
| WB Kelvin | Via `COLOR_CORRECTION_GAINS`/transform (approximation) | ✅ (temperature/tint → gains) |
| Background after app switch | ✅ | ❌ (iPad Split View only [VERIFY]) |
