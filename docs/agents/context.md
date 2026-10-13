# Project context (read first)

> Last updated: 2026-10-13. Keep this page to one screen of reading; link out for details.

## What we are building

**Afterlens**: a free, open-source (Apache-2.0) app that turns a phone into a network camera. It serves the camera as an **RTSP** stream (`rtsp://<ip>:8554/live`) for VLC, OBS, ffmpeg, Frigate, Home Assistant, Blue Iris and NVRs. **Android first** (keeps streaming with the screen off), **iOS second** (screen stays on, dimmed). Dark "RED cinema camera" UI with one red accent.

## Owner

@vanowarna. New to mobile development, has no Mac/iPhone, uses AI agents to implement, reviews PRs, and tests on Android phone(s) (model: see `status.md` → Owner info). Explain things plainly and give copy-paste test steps.

## Key decisions (full list in doc 17)

| Topic | Decision |
|---|---|
| Persona | 24/7 CCTV on spare phones first; webcam/OBS second |
| Stack | Native: Kotlin + Jetpack Compose + Hilt + coroutines (Android); Swift 6 + SwiftUI + XcodeGen (iOS) |
| Android levels | minSdk 26, targetSdk 36, compileSdk 37 (RTSP-Server needs it), JDK 17 |
| App ID | `io.github.vanowarna.afterlens` |
| Streaming (Android) | RootEncoder + RTSP-Server (Apache-2.0) **behind our interfaces** in `:core:server`/`:core:camera`/`:core:stream` |
| Streaming (iOS) | Our own Swift RTSP/RTP server (no OSS option exists) |
| Testability | `SyntheticSource` test pattern, so CI can test RTSP with ffprobe without a camera |
| Security | Digest auth on by default, generated password, never bind to cellular, no telemetry, no stealth |
| Audio | Optional, off by default |
| Distribution | Free on GitHub Releases + F-Droid; paid one-time on Google Play (USD 4.99) and App Store (USD 5.99), doc 21 |
| Git | `main` ← `develop` ← task branches; **PRs only into `develop`**; first PR to `main` = tested v1.0.0 |
| Commits | Conventional Commits + DCO sign-off |

## Repo map (target layout; parts appear as phases complete)

```text
android/   Gradle project: app, core/*, feature/*        (from P1)
ios/       XcodeGen project + Swift packages              (from P11)
docs/      design docs 00–20, adr/, agents/, reports/
tools/     conformance/ (ffprobe scripts), soak/, fuzz/   (from P2)
.github/   workflows, templates                           (from P0)
AGENTS.md  rules · CLAUDE.md → AGENTS.md
```

## Doc cheat-sheet

| # | Doc | Use it for |
|---|---|---|
| 02 | Feature spec | Acceptance criteria per feature (F-xx) |
| 03 | Architecture | Modules, data flow, threading, state machine |
| 04 | Connectivity guide | URLs, client recipes (test against them) |
| 05 | Camera controls | Camera2/AVFoundation mapping |
| 06 | Performance/thermal | Presets, thermal ladder, latency |
| 07 | Security | Threat model, auth, permissions |
| 08 / 09 | Android / iOS design | Platform specifics |
| 10 | Standards | Branching, linters, architecture rules |
| 11 | Testing | Test layers, conformance suite, logging |
| 12 | CI/CD | Reference workflow YAML |
| 16 | Roadmap/backlog | **Phases and tasks** |
| 17 | Risks/decisions | D-xx log, ADR index, open questions |
| 18 | Glossary | Terms and beginner how-tos |

## Vocabulary used everywhere

`StreamState`: Idle · Starting · Live · Degraded · Recovering · Stopping · Error. `StreamController` (the only state mutator), `VideoSource` (Camera2Source / SyntheticSource), `StreamServer` (RtspServerAdapter), `GlPipeline`, `HealthMonitor`, `NetworkMonitor`. Error codes like `CAM_IN_USE`, `ENC_STALL`, `NET_PORT_IN_USE` (doc 03 §9).
