# 01 — Product Requirements Document (PRD)

| Field | Value |
|---|---|
| Purpose | Defines what Afterlens is, who it is for, and what each release contains |
| Status | Approved (owner delegated decisions, 2026-10-13) |
| Version | 1.0.0 |
| Owner | @vanowarna |

## Decisions

| ID | Decision |
|---|---|
| D-01 | Product name **Afterlens**: the *after-life of a lens*. It gives the camera in an old or spare phone a second life as a network camera. App ID `io.github.vanowarna.afterlens`. Renamed from "TallyCam" on 2026-10-13 because that name already exists. A web search found no app, project or brand called Afterlens; a formal trademark check is still due before the first public release [VERIFY]. |
| D-02 | The primary persona is **24/7 CCTV on spare phones**. The webcam/OBS persona is secondary and is served by the same RTSP output. |
| D-03 | Local network first. Remote access only through the user's own VPN. No cloud service, no accounts, no telemetry. |
| D-04 | Android first (MVP → v1). iOS after Android v1. |

## 1. Vision

> Any phone becomes a reliable, secure, standards-based network camera in under a minute, with no account, no cloud and no cost.

## 2. Problem

Old phones have excellent cameras, hardware video encoders, Wi-Fi and a built-in battery (a UPS). Existing "IP camera" apps are often closed source, ad-funded or upload to clouds. Many are also insecure by default (no password) or get killed by Android after a few hours. Hobbyists running Frigate, Home Assistant or Blue Iris want a trustworthy, open RTSP source. Streamers want a clean feed into OBS.

## 3. Personas

| Persona | Description | Top needs |
|---|---|---|
| **P1 "Home-lab Hanna"** (primary) | Runs Home Assistant / Frigate on a mini PC. Has 2–3 old Android phones in a drawer. | Runs for weeks unattended, standard RTSP, survives reboots of the network, low heat, secure by default |
| **P2 "Streamer Sam"** | Uses OBS for streams, calls and teaching. | Low latency, manual exposure/WB/focus, 1080p60, easy URL, use as webcam |
| **P3 "Maker Max"** | Uses OpenCV / Python / robotics. | Predictable URL, ffmpeg compatibility, snapshot endpoint, stable timestamps |
| **P4 "Contributor Chris"** | Developer contributing to the open-source project. | Clean architecture, docs, CI that tells them what is wrong |

## 4. Core use cases

| ID | Use case | Persona | Release |
|---|---|---|---|
| UC-1 | Put a phone on a shelf, start Afterlens, add the RTSP URL to Frigate, turn the screen off, and it keeps running for weeks | P1 | MVP |
| UC-2 | Scan a QR code from a laptop or copy the URL, then open it in VLC | all | MVP |
| UC-3 | Add the phone as an OBS Media Source and use the OBS Virtual Camera in Zoom | P2 | MVP (docs) |
| UC-4 | Lock exposure/WB/focus manually for a stable production look | P2 | v1 |
| UC-5 | Pull `http://phone:8080/snapshot.jpg` from a script or Home Assistant | P1, P3 | v1 |
| UC-6 | View in any browser without plugins (MJPEG) | P1 | v1 |
| UC-7 | Watch remotely over Tailscale | P1 | MVP (docs) |
| UC-8 | See which clients are connected and disconnect one | P1 | v1 |
| UC-9 | Use an iPhone/iPad as an RTSP camera (screen dimmed, app open) | P1, P2 | v1-iOS |

## 5. Non-goals

- Cloud relay, accounts, push notifications through our servers.
- Recording in v1 (the NVR's job), AI detection (Frigate's job), a custom virtual webcam driver.
- Stealth / hidden recording. This is **explicitly excluded**: the app always shows it is live.
- Photo/video "camera app" features (filters, beauty, gallery).
- Light theme.

## 6. Success metrics (measured without telemetry)

| Metric | Target | How measured |
|---|---|---|
| Continuous uptime, screen off, on charger | ≥ 7 days on 3 reference phones | Soak test log (doc 11) |
| Glass-to-glass latency, LAN, 1080p30, RTSP over UDP | ≤ 500 ms (stretch goal 250 ms) | Stopwatch method (doc 06) |
| Time from install to first frame in VLC | ≤ 60 s | Usability test with 3 people |
| Crash-free sessions | ≥ 99.5% | Self-reported exports + GitHub issues |
| Client compatibility | VLC, ffmpeg, OBS, Frigate, Home Assistant, Blue Iris all play the default stream | Compatibility matrix in doc 04 |
| Community | 12 Play closed testers recruited before Play submission | Tester list |

## 7. Scope by release

| Area | MVP (v0.1, internal) | v1.0 (public Android) | v1-iOS | v2 |
|---|---|---|---|---|
| Output | RTSP H.264, TCP + UDP | + H.265 opt-in, MJPEG, snapshot, mDNS | RTSP H.264/H.265 | RTSPS, RTMP/SRT push, ONVIF subset, WebRTC study |
| Security | Digest auth, generated credentials, Wi-Fi-only binding | + lockout, client list | same | TLS |
| Camera | Back/front, 720p/1080p, 15–30 fps, rotation | Pro panel: ISO, shutter, focus, WB, zoom, lens, stabilization, 60 fps | Same as far as AVFoundation allows | Log/flat profile, night mode |
| Audio | — | AAC, off by default | same | — |
| Background | Foreground service, screen off | Watchdog, thermal ladder, OEM guide | Keep-Awake dim mode | — |
| UI | Functional dark UI | Final design system | Same design | Translations |
| Distribution | CI artifacts | GitHub Releases + F-Droid (free) | TestFlight (when funded) | Google Play (USD 4.99) + App Store (USD 5.99), one-time; see doc 21 |

## 8. Constraints

- Free CI only (a public repo gets free GitHub-hosted runners).
- Owner has no Mac, no iPhone and is new to mobile development, so every step must be verifiable from CI or an Android phone.
- No Google Play services dependency (F-Droid eligibility).
