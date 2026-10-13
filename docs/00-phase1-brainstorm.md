# 00 — Phase 1: Deep Brainstorm

| Field | Value |
|---|---|
| Status | Superseded: questions resolved with the defaults (see doc 17 §1). Working title changed to **TallyCam**. |
| Version | 0.1.0 |
| Date | 2026-10-13 |
| Next step | Done. Phase 2 documents 01–20 written. |

Working title: **LensCast** (this is a placeholder; see Section 3.9 for naming risk).

> **Name update (2026-10-13):** the product is now **Afterlens**. "TallyCam" was dropped because the name already exists. This document is kept as the historical record.

**How to read tags:** `[V]` = I checked a current source during this session (sources are listed at the end). `[M]` = from my own knowledge, not re-checked today. `[VERIFY]` = must be confirmed before anyone relies on it.

---

## 1. The product in my own words

LensCast is a free, open-source app that turns a phone, including an old spare one, into a network camera. It shows a live preview, encodes video (and optionally audio) using the phone's hardware encoder, and serves it on the local network as a standard **RTSP** stream. VLC, OBS, ffmpeg, Frigate, Blue Iris, Home Assistant and NVRs can all play RTSP. On Android it keeps streaming with the screen off, so a phone on a shelf works as a CCTV camera. It also has a "Pro" mode with manual camera controls and a dark, precise, cinema-camera look. Android comes first. iOS follows with the same controls, but on iOS the screen must stay on (dimmed).

### Assumptions (correct me if any are wrong)

| # | Assumption |
|---|---|
| A1 | The main v1 use is **local network** viewing. Remote viewing goes through the user's own VPN, never a cloud we run. |
| A2 | Zero running costs: no servers, no accounts, no analytics backend. |
| A3 | You are the sole maintainer at first. AI agents write most of the code, and you review and merge. |
| A4 | "Webcam" means "usable as a camera in OBS / Zoom on a computer". A route that needs only documentation (OBS + Virtual Camera) is acceptable for v1. |
| A5 | You have at least one Android phone to test on. You have no iPhone or Mac. |
| A6 | English first, built so translation is possible later. |
| A7 | The repo is public on GitHub from day one, which gives free CI including macOS runners. |
| A8 | Video quality and stability matter more than the number of features. |

---

## 2. What I verified vs. what I believe

| Topic | Finding | Tag |
|---|---|---|
| **RootEncoder** (pedroSG94) | Apache-2.0. Latest version 2.8.1. Supports RTMP, RTSP, SRT and UDP, with WHIP in beta. H.264 and H.265. Camera2 source built in; CameraX source in the `extra-sources` module. | [V] |
| **RTSP-Server** (pedroSG94) | Apache-2.0 plugin that turns RootEncoder into an RTSP *server* (players connect to the phone). README shows v1.4.3, paired with RootEncoder 2.8.1. Its README does not document multi-client, auth or TLS features. | [V] for licence and version. Features [VERIFY] by reading the code. |
| Manual controls in RootEncoder's Camera2 source | It exposes zoom, exposure compensation, focus, white balance and torch. Full manual ISO and shutter speed probably need our own `CaptureRequest` handling. | [M] [VERIFY] |
| **Android camera foreground service (FGS)** | Android 14+ requires the `FOREGROUND_SERVICE_CAMERA` permission and `foregroundServiceType="camera"`. Since Android 12, an app generally cannot start an FGS from the background, and an FGS started from the background cannot access the camera or mic. | [V] |
| Android 15 boot restriction | `BOOT_COMPLETED` receivers cannot start a camera-type FGS. **True auto-start of the camera at boot is not possible** on modern Android. | [M] [VERIFY] |
| **Play Console FGS declaration** | Each FGS type needs: a description, the user impact if it is interrupted, a **video** showing how the user triggers it, and a use case picked from a list. | [V] |
| **Play closed-testing rule** | New *personal* developer accounts must run a closed test with ≥12 testers opted in for 14 continuous days before production. Organization accounts are reportedly exempt. | [V] (Google help page) |
| 16 KB page-size rule | Applies to apps with native `.so` libraries that target API 35+. Google's page says updates are blocked from 1 Feb 2027. Pure Kotlin is unaffected; we will check RootEncoder or SRT native libs if we use them. | [V] |
| **HaishinKit** (iOS) | Publishes RTMP, SRT and WHIP/WHEP. It is **not an RTSP server**. | [V] |
| iOS RTSP server libraries | **No maintained open-source Swift RTSP server exists.** Only closed-source apps (iRTSP, OctoStream, Lantern) do this. RootEncoder-iOS is an unstable publisher (client), not a server. We would have to write a small RTSP/RTP server ourselves. | [V] |
| GitHub Actions on public repos | Standard runners, **including macOS**, are free on public repos. Concurrency limits apply (about 5 macOS jobs on Free). | [V] (third-party sources) [VERIFY] on GitHub docs |
| MediaMTX | MIT-licensed desktop/server media router (RTSP/RTMP/SRT/WebRTC/HLS). Useful as a test peer in CI and as an optional "relay box" for advanced users. | [M] |
| ONVIF Profile S | A SOAP/XML web service plus WS-Discovery multicast. Large surface; NVRs often use it for discovery and stream URIs. | [M] |
| iOS multitasking camera access | iPad apps (iPadOS 16+) can keep the camera in Split View / Stage Manager via `isMultitaskingCameraAccessSupported`. iPhone background camera needs the "voice/video calling" use case. Not suitable for an RTSP server in the background. | [M] [VERIFY] |
| iOS local network permission | Since iOS 14, Bonjour and LAN serving trigger a "Local Network" prompt and need `NSLocalNetworkUsageDescription`. | [M] |
| Apple Developer Program | USD 99/year. Needed for TestFlight, App Store and installing on a real device for more than 7 days. | [M] [VERIFY] |
| Google Play registration | One-time USD 25. | [M] [VERIFY] |
| Name "LensCast" | No existing app found under this exact name in a quick search. The name overlaps with *Google Lens* and *Google Cast*, which are both Google marks. | [V] (quick search only; not a legal search) |

---

## 3. Broad brainstorm, with my v1 recommendations

### 3.1 Output protocols

| Protocol | What it gives users | Effort | Recommendation |
|---|---|---|---|
| **RTSP server (H.264, TCP + UDP)** | Universal: VLC, ffmpeg, OBS, Frigate, Blue Iris, Home Assistant, Synology/QNAP NVRs | Low on Android (RTSP-Server) | **MVP** |
| RTSP Digest authentication | Credentials are not sent in clear text | Low | **MVP** (default on) |
| H.265/HEVC | About 30–40% less bandwidth at the same quality. Some clients and browsers can't play it. | Low | **v1**, opt-in |
| Snapshot endpoint (`/snapshot.jpg` over HTTP) | Home Assistant, NVR thumbnails, scripts | Low | **v1** |
| MJPEG over HTTP | Opens in any browser with no plugin. High bandwidth. | Medium (separate JPEG encoder path) | **v1** (low resolution) |
| RTMP / SRT **push** (to YouTube, a MediaMTX box or OBS) | Live-streaming and NAT-friendly remote use | Very low (RootEncoder has it) | **v2** (keeps v1 minimal) |
| RTSPS (RTSP over TLS) | Encrypted on untrusted LANs | Medium. Self-signed certificates confuse clients. | **v2**. For v1, document "use a VPN". |
| WebRTC (WHEP) | Sub-second playback in a browser | High (ICE/DTLS/SRTP) | **v2+** |
| ONVIF Profile S (discovery + GetStreamUri + basic device info) | Automatic NVR discovery | High (SOAP, WS-Security) | **v2**, minimal subset |
| Virtual webcam (UVC / companion app) | Native "webcam" on PC | Very high for a custom driver | **Never build a driver.** v1: docs for OBS Virtual Camera. Also mention Android 14+ built-in USB webcam mode on supported phones. |

### 3.2 Connectivity

- **Same Wi-Fi (default).** Show `rtsp://<ip>:8554/live` plus a QR code. The app listens only on Wi-Fi, Ethernet and hotspot interfaces, **never on cellular**.
- **Phone as hotspot / USB tethering.** Works automatically if we list every local IPv4 address. Useful in the field. Document it in v1.
- **mDNS / Bonjour (`_rtsp._tcp`).** Lets "LensCast-Kitchen.local" resolve on desktops. Android NSD and iOS Bonjour both support it. **v1.**
- **QR pairing.** v1 shows a QR code of the URL **without** the password, plus a separate "include credentials" toggle that is off by default.
- **Remote access.** Recommend **Tailscale/WireGuard** in docs. Strongly discourage port-forwarding. Never use UPnP auto-open. **Reject a cloud relay** because of cost, privacy and liability. This needs no code; it is a doc-04 chapter.
- **Multiple clients.** One encoder fans out to N clients (no re-encode). Default limit 4 (configurable 1–10); the real limit is Wi-Fi uplink bandwidth. Show each client's IP, protocol and duration.

### 3.3 Security and privacy

- **Secure by default.** On first start, generate a random username and password. Digest auth is on. RTSP clients are rate-limited and locked out after repeated failures. No anonymous mode unless the user turns it on with an explicit warning.
- **No telemetry. No Google Play services and no Firebase,** which is also required for F-Droid. Crash reports stay on the device and the user can export them through a share sheet (ACRA in local mode or a hand-rolled handler).
- **Threat model.** (a) A LAN eavesdropper: RTSP video is not encrypted, so mitigate with a VPN now and RTSPS in v2. (b) Password brute force. (c) Malformed RTSP requests: fuzz the parser in CI. (d) **Abuse as stalkerware.** The persistent notification can never be hidden, there is an in-app LIVE indicator, there is no "stealth" mode, and the Android OS camera indicator stays visible. This also matters for Play policy approval.
- **Legal.** Audio recording laws vary (some places need all-party consent), so **audio is off by default**. CCTV pointed at public or neighbours' spaces is regulated (for example under GDPR). Add an in-app note and a docs page. This is not legal advice.

### 3.4 Camera and imaging

| Feature | MVP | v1 | v2 |
|---|---|---|---|
| Back/front camera, resolution presets (720p/1080p; 4K if the encoder allows), 15/24/25/30 fps | ✅ | 50/60 fps where supported | |
| Bitrate and keyframe interval | auto preset | manual | adaptive bitrate (ABR) |
| Lens switching (ultra-wide/tele via physical camera IDs) | | ✅ | |
| Manual: exposure compensation, AE/AF/AWB lock, tap to focus, zoom | | ✅ | |
| Full manual: ISO, shutter, manual focus distance, WB in Kelvin | | ✅ (Android, where `MANUAL_SENSOR` is supported) | |
| Stabilization (OIS/EIS on/off) | | ✅ | |
| Orientation lock (stream rotation independent of UI) | ✅ | | |
| Timestamp / name **burned into the stream** (a CCTV requirement) | | ✅ | |
| Audio (AAC, mic select) | | ✅ (off by default) | |
| Preview overlays: grid, level | | ✅ | |
| Histogram, zebras, focus peaking (GPU shaders, preview only) | | ✅ | false colour |
| "Flat" / log-like tone curve | | | ✅ (Android `TONEMAP_MODE_CONTRAST_CURVE`, iOS Apple Log on supported models [VERIFY]) |
| Night/low-light mode (long exposure, low fps) | | | ✅ |

### 3.5 Reliability (this is what separates a CCTV tool from a toy)

- **Android:** camera-type FGS, `PARTIAL_WAKE_LOCK`, and a `WifiLock` in low-latency mode (API 29+; high-perf mode on older versions). Guide the user to exempt the app from battery optimization, with OEM-specific instructions for Xiaomi, Huawei, Samsung, OnePlus and others (link to dontkillmyapp.com).
- **Screen off:** detach the preview surface and keep encoding. Reattach when the UI comes back.
- **Watchdog:** if the camera errors or disconnects (another app grabs it, or CameraService restarts), retry with back-off, show the state in the notification, and recover the server without changing the URL.
- **Thermal ladder:** Android `PowerManager.addThermalStatusListener` and `getThermalHeadroom` (API 29/30+), iOS `ProcessInfo.thermalState`. Steps: reduce fps → reduce bitrate → reduce resolution → stop with a clear message. Never let the OS kill us silently.
- **Auto-start:** "start streaming when the app opens" is possible. "Start at boot" is **not possible for camera on Android 15** [VERIFY]. The honest workaround is a boot notification ("Tap to resume camera") plus documentation of kiosk / device-owner setups for advanced users.
- **Battery and charging (electrical).** A phone that stays at 100% while hot will age and can swell. Recommend the OS's "limit charging to 80%" or "battery protection" (Pixel, Samsung and others; apps cannot control charging). Use a good 5V charger and cable, avoid closed hot enclosures, and keep a minimum airflow. The app shows battery temperature and warns above about 40 °C.
- **Wi-Fi (RF).** Prefer 5 GHz. 1080p30 H.264 at 4–6 Mbps is fine on a decent link. Several cameras on 2.4 GHz will congest it. Use a DHCP reservation so the IP doesn't change.

### 3.6 Optional features

| Idea | Verdict |
|---|---|
| Local recording (segmented MP4 to device storage) | v2 (storage permissions, retention policy, more support burden) |
| Snapshot endpoint | v1 (cheap and highly useful) |
| Motion events (frame diff → webhook/MQTT) | v2 (Frigate already does it better server-side) |
| Digital PTZ (crop/zoom region controlled via HTTP API) | v2 |
| Desktop companion app | No. OBS + docs cover it. |
| Accessibility (TalkBack/VoiceOver labels, 48dp targets, don't rely on red alone) | v1 baseline |
| Localization | Infrastructure in v1, translations via Weblate (free for FOSS) in v2 |
| Remote control API (HTTP JSON: zoom, torch, switch lens) | v2, authenticated |

### 3.7 Platform reality: iOS

- **Screen on is required.** iOS suspends camera capture when the app goes to the background. The best option is a "Keep Awake" mode: `isIdleTimerDisabled = true`, a pure black overlay (OLED pixels off), and minimum UI. On OLED iPhones this saves most of the display power.
- **RTSP server.** We write a small one in Swift: `Network.framework` listener, RTSP 1.0 request handling (OPTIONS/DESCRIBE/SETUP/PLAY/TEARDOWN), SDP, RTP H.264 packetization (RFC 6184) and H.265 (RFC 7798), interleaved TCP first and UDP second, and Digest auth. This is about 2–3k lines of well-defined, testable code. Encoding uses `VTCompressionSession`. This is the biggest iOS risk and the reason iOS is second.
- **Alternative to reduce risk:** iOS v1 could ship **SRT/RTMP push only** (HaishinKit, BSD-3) to a MediaMTX box, and add the native RTSP server later. This is a fallback, not my recommendation.

### 3.8 Open-source licence

All key dependencies are permissive: RootEncoder and RTSP-Server (Apache-2.0), ZXing (Apache-2.0), AndroidX (Apache-2.0). That leaves both main choices open:

| Licence | For | Against |
|---|---|---|
| **Apache-2.0** (my default) | Same as the dependencies. Has a patent grant. No App Store conflict. Easy for companies to contribute. | Someone can make a closed, paid fork. |
| GPL-3.0-or-later | Forks must stay open. | Long-standing conflict between the GPL and App Store terms (VLC was pulled in 2011). You would need a DCO plus an App Store exception, or a CLA. More friction. |

### 3.9 Name and trademark

"LensCast" is risky because **Google Lens** and **Google Cast** are both Google marks, and "Cast" suggests Chromecast support we won't have. Candidates (all [VERIFY] on USPTO, EUIPO, WIPO, Play, App Store, F-Droid and GitHub):

1. **Tally Cam** / **OpenTally**. A "tally light" is the red LIVE lamp on broadcast cameras, which matches the red accent exactly.
2. **Sightline**
3. **Kinoport**
4. **Rigview**
5. **Monocle Cam**

### 3.10 Funding and governance

GitHub Sponsors (no fee for personal accounts) and/or Open Collective. Use a DCO sign-off (simpler than a CLA). Publish the roadmap in GitHub Projects. Note that the 12-tester Play rule doubles as an early community-building task.

---

## 4. Architecture options

| Option | Camera pipeline performance | Agent-friendliness | iOS without a Mac | Verdict |
|---|---|---|---|---|
| **Native Kotlin + native Swift** | Best: direct Camera2/MediaCodec and AVFoundation/VideoToolbox, zero bridging | Very high: huge training corpus, clear docs, idiomatic code | CI on macOS runners is fine | ✅ **Recommended** |
| Kotlin Multiplatform (shared logic, native camera) | Same as native for camera; shares the RTSP server / config logic | Medium: KMP on iOS adds Gradle↔Xcode build complexity | Possible but harder to debug from CI logs | Consider **only** for a shared RTSP core later (ADR in v2) |
| Flutter | Camera plugin is weak for manual controls and encoders; you end up writing native code anyway | High for UI, low for the pipeline | OK | ❌ |
| React Native | Same problem as Flutter, plus a JS bridge in the hot path | Medium | OK | ❌ |

**Recommendation: native on both platforms.** The app is 80% camera, encoder and network work, and that code is native whichever framework you pick. Shared UI saves little because the app has about 8 screens. Native also gives the best results for agents and for beginners reading errors.

### Android stack (proposed)

- Kotlin, Jetpack Compose (Material 3, custom dark theme), coroutines/Flow, DataStore, Hilt.
- **minSdk 26** (Android 8.0), **targetSdk 36**. API 26 covers almost all active devices while still letting old spare phones work. Thermal APIs (29+) degrade gracefully on older versions.
- RootEncoder + RTSP-Server, wrapped behind our own interfaces (`CameraSource`, `VideoEncoder`, `StreamServer`) so we can replace or fork either one.
- Modules: `:app`, `:core:model`, `:core:camera`, `:core:stream`, `:core:server`, `:core:settings`, `:feature:live`, `:feature:connect`, `:feature:pro`, `:feature:settings`.

### Key testability decision

The stream pipeline accepts a **synthetic video source** (pre-encoded H.264/H.265 test clip or a generated pattern). This lets CI start the real RTSP server on the JVM or emulator, connect **ffprobe/ffmpeg**, and check the codec, resolution, fps and auth, all without a camera. This one decision makes most of the protocol layer testable in GitHub Actions.

```mermaid
flowchart LR
  CAM[Camera2 / AVFoundation] --> GL[GPU surface: rotate, overlays-for-stream e.g. timestamp]
  SYN[Synthetic source - CI only] --> ENC
  GL --> ENC[HW encoder MediaCodec / VideoToolbox]
  GL --> PREV[Preview + preview-only overlays]
  ENC --> SRV[RTSP server: auth, sessions, RTP packetizer]
  SRV --> C1[Client 1]
  SRV --> C2[Client N]
  MIC[Mic optional] --> AENC[AAC encoder] --> SRV
```

---

## 5. Scope: MVP vs v1 vs v2 ("minimal app" mindset)

| Release | Contents | Exit criteria |
|---|---|---|
| **MVP (Android, internal)** | Preview; H.264 RTSP server; Digest auth with generated credentials; URL + QR; FGS with screen off; 720p/1080p presets; back/front camera; persistent notification with Stop | 24 h stream on 2 phones without a crash; VLC, ffplay and OBS play it; CI green |
| **v1 (Android, public: GitHub Releases + F-Droid)** | Pro panel (manual controls, lens, stabilization); H.265 opt-in; audio opt-in; snapshot + MJPEG; mDNS; timestamp OSD; overlays (grid, level, histogram, zebras, peaking); thermal ladder; watchdog; diagnostics export; final UI design; client list | Security review done; 3 device brands tested; docs 04 complete |
| **v1-iOS** | Feature parity where possible; Swift RTSP server; Keep-Awake mode | TestFlight beta with community testers |
| **v2** | RTSPS, RTMP/SRT push, ABR, ONVIF subset, local recording, motion webhook, HTTP control API, translations, log profile, WebRTC investigation; Google Play and App Store | Funding available |

---

## 6. Risks

| # | Risk | Likelihood / Impact | Mitigation |
|---|---|---|---|
| R1 | Play rejects the camera FGS or flags the app as stalkerware | M / H | Non-hideable notification, visible LIVE UI, clear store copy, demo video; F-Droid and GitHub as primary channels |
| R2 | OEM battery killers (Xiaomi, Huawei, Samsung) stop the stream | H / H | Onboarding exemption flow, watchdog, test matrix per brand, link to dontkillmyapp |
| R3 | RTSP-Server has gaps (multi-client, auth, UDP edge cases) or stops being maintained | M / M | Wrap it behind an interface, read the source before committing (spike task), Apache-2.0 allows forking, conformance tests in CI |
| R4 | No maintained iOS RTSP server | Certain / H | Own server with RFC-based tests, reusing the Android conformance suite; fallback to SRT push |
| R5 | Owner can't test on iOS without hardware | Certain / M | Community TestFlight testers; buy a used iPhone later; Apple fee only when funded |
| R6 | Thermal damage or battery swelling on 24/7 phones | M / H (safety) | Thermal ladder, temperature warnings, charging guidance, docs |
| R7 | Camera manual controls vary wildly by device | H / M | Capability detection; hide controls that aren't supported; per-device notes; never crash on unsupported keys |
| R8 | Legal: privacy/CCTV/audio misuse | M / M | Audio off by default, legal-notice page, no stealth mode |
| R9 | Trademark conflict with the name | M / M | Rename before the first public release (Section 3.9) |
| R10 | AI agents produce inconsistent architecture | M / M | AGENTS.md rules, small tasks, lint/detekt/architecture tests, ADRs, required PR checks |
| R11 | Play 12-tester / 14-day requirement delays launch | Certain / L | Start recruiting testers during v1 beta; F-Droid first |
| R12 | Store policy or API changes (16 KB pages, targetSdk deadlines) | H / L | Renovate/Dependabot, a yearly targetSdk bump task, native-lib alignment check in CI |
| R13 | Single maintainer burnout | M / H | Ruthless scope, good docs, label issues "good first issue", no support promises |

---

## 7. Questions for you (reply "defaults are fine" or change any)

**Product and scope**

1. **Primary use case** to optimize for first: (a) 24/7 CCTV with old phones, (b) live-production webcam/OBS source, (c) both equally. *Default: (a), because it drives the reliability work, and (b) mostly falls out of it.*
2. **Audio in v1?** *Default: yes, opt-in and off by default.*
3. **Lowest Android version (minSdk)?** *Default: 26 (Android 8.0) to support old spare phones. Choosing 29 simplifies thermal and Wi-Fi handling but excludes ~2017-era phones.*
4. **Include MJPEG/browser viewing and the snapshot endpoint in v1?** *Default: yes, both.*

**Distribution and legal**
5. **Licence:** Apache-2.0 or GPL-3.0-or-later? *Default: Apache-2.0.*
6. **Name:** keep "LensCast" (trademark risk), pick from Section 3.9, or propose your own? *Default: rename. My pick is "Tally Cam", pending a trademark check.*
7. **First public channel:** GitHub Releases + F-Droid only, with Play when funded? *Default: yes. Also: will your Play account be personal or organization? Personal triggers the 12-tester rule.*
8. **Contributions:** DCO sign-off or a CLA? *Default: DCO.*

**Engineering**
9. **Use RootEncoder's RTSP-Server for Android MVP, or write our own RTSP server from the start** (which could later be shared with iOS via KMP)? *Default: RTSP-Server for the MVP behind an interface, plus a spike task to audit it. Revisit in v2 with an ADR.*
10. **UI toolkit:** Jetpack Compose on Android and SwiftUI on iOS? *Default: yes.*
11. **Crash reporting:** local-only export, or an opt-in self-hosted service (for example GlitchTip)? *Default: local-only export.*

**Owner context**
12. **Test hardware and time:** which Android phone(s) do you own (brand/model/Android version), and how many hours a week can you review agent PRs? *No default; this sets the device matrix and the task size in doc 16.*

---

## Sources

- RootEncoder: <https://github.com/pedroSG94/RootEncoder>
- RTSP-Server: <https://github.com/pedroSG94/RTSP-Server>
- Android FGS changes: <https://developer.android.com/develop/background-work/services/fgs/changes>
- Launching an FGS: <https://developer.android.com/develop/background-work/services/fgs/launch>
- Play FGS requirements: <https://support.google.com/googleplay/android-developer/answer/13392821>
- Play testing requirements for new personal accounts: <https://support.google.com/googleplay/android-developer/answer/14151465>
- 16 KB page sizes: <https://developer.android.com/guide/practices/page-sizes>
- HaishinKit: <https://swiftpackageregistry.com/HaishinKit/HaishinKit.swift>
- iOS RTSP landscape: <https://github.com/yfcyfc123234/RootEncoder-iOS>, <https://apps.apple.com/app/id6474928937>
- GitHub Actions free tier (third-party): <https://merginit.com/blog/20062026-free-cicd-comparison>
