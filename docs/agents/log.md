# Agent work log

Append-only. One entry per session or task, **newest at the bottom**. Never edit past entries; add a correction entry instead.

Entry template:

```markdown
## YYYY-MM-DD — <Task ID or "ad-hoc"> — <short title>
- **Branch / PR:** `<branch>` → `develop`, PR <link or "none">
- **Goal:** one line
- **Done:** bullets of what changed (files/areas)
- **Verified:** commands run + results (pass/fail), CI status
- **Decisions:** D-xx / ADR links, or "none"
- **Open / next:** follow-ups, blockers, what the next agent should do first
```

---

## 2026-10-13 — ad-hoc — Phase 1 brainstorm

- **Branch / PR:** `develop` (direct, owner-requested). A draft PR to `main` was opened and later closed (policy D-70).
- **Goal:** Execute Prompt A, Phase 1 of the owner's design guide.
- **Done:** `docs/00-phase1-brainstorm.md`: assumptions, verified vs. remembered facts, protocol/connectivity/security/imaging/reliability brainstorm, architecture comparison, MVP/v1/v2 scope, risks, 12 questions.
- **Verified:** Web research: RootEncoder 2.8.1 + RTSP-Server 1.4.3 (Apache-2.0); HaishinKit has no RTSP server; no maintained OSS iOS RTSP server; Android FGS camera rules; Play FGS declaration needs a video; Play 12-tester rule; 16 KB page rule (1 Feb 2027).
- **Decisions:** none (questions posed).
- **Open / next:** owner answers.

## 2026-10-13 — ad-hoc — Phase 2 design document set

- **Branch / PR:** `develop` (direct, owner-requested).
- **Goal:** The owner delegated all decisions; write docs 01–20 and the phased plan.
- **Done:** Docs 01–20, `docs/README.md` index, ADR-0001 (native), root README. Name changed to **TallyCam**.
- **Verified:** Docs reviewed for consistency (D-01..D-69); no code yet.
- **Decisions:** D-01..D-69 (doc 17); ADR-0001.
- **Open / next:** owner approval of the doc 16 roadmap; owner's phone model.

## 2026-10-13 — P0-T02 (early) — Agent handbook + PR policy

- **Branch / PR:** `develop` (direct, owner-requested).
- **Goal:** Give agents durable memory and rules; apply the owner's PR policy.
- **Done:** `AGENTS.md`, `CLAUDE.md`, `docs/agents/{README,context,status,log,best-practices,lessons,task-playbook}.md`. Docs 10/13/16/17 updated: PRs only into `develop`; the first PR to `main` is the tested v1.0.0 (D-70); handbook upkeep rule (D-71). Closed the early draft PR to `main` (vanowarna/camera-streaming-app#1).
- **Verified:** Cross-checked doc references and the decision IDs.
- **Decisions:** D-70, D-71.
- **Open / next:** wait for roadmap approval → P0-T01.

## 2026-10-13 — ad-hoc — Rename product to Afterlens

- **Branch / PR:** `develop` (direct, owner-requested).
- **Goal:** The owner reported that "TallyCam" already exists; pick a meaningful, unused name and update everything.
- **Done:** Name changed to **Afterlens** ("the after-life of a lens": old phones get a second life as cameras). App ID `io.github.vanowarna.afterlens`; iOS packages `Afterlens*`; CI env vars `AFTERLENS_*`; mDNS `Afterlens-<name>`. Updated every doc except the history in `00-phase1-brainstorm.md` (note added) and earlier log entries. "Tally pill" stays as a UI term (broadcast "tally light" = LIVE lamp).
- **Verified:** Web searches for Afterlens (apps, GitHub, brand) found nothing; also rejected: Ocellus (Sony camera-tracking product), ReLens (existing camera app), Kino/KinoEye (Kino app by Lux), Vigil (3xLOGIC VMS). `grep` confirms no stale TallyCam references outside the history files.
- **Decisions:** D-01 updated.
- **Open / next:** formal trademark search before v1.0 (USPTO/EUIPO/WIPO); the owner may want to reserve the GitHub org or handle and a domain.

## 2026-10-13 — P0 — Repo foundation + business plan

- **Branch / PR:** `phase/p0-foundation` → `develop` (one PR per phase, D-72)
- **Goal:** The owner approved doc 16 and asked for P0–P2, plus the selling plan in the docs.
- **Done:** Doc 21 (business and marketing: free GitHub/F-Droid, Play USD 4.99, App Store USD 5.99, launch plan) and updates to docs 01/13/14/17. P0-T01 community files (LICENSE, NOTICE, README, CONTRIBUTING, CoC 2.1, SECURITY, GOVERNANCE, SUPPORT, TRADEMARK, CHANGELOG). P0-T03 templates (PR, 3 issue forms, CODEOWNERS, FUNDING). P0-T04 `docs.yml` (markdownlint + offline lychee) and `pr-hygiene.yml` (Conventional title, DCO, actionlint). P0-T05 `codeql.yml` (actions), `dependency-review.yml`, Dependabot (github-actions). All actions are pinned to SHAs. Markdown formatting fixed repo-wide (`markdownlint-cli2 --fix`). AGENTS.md/CLAUDE.md/doc 10/16 updated for D-72.
- **Verified:** markdownlint-cli2 0 errors locally; actionlint clean locally. CI results are in the PR.
- **Decisions:** D-72 (PR per phase; agent merges authorized phases), D-73..D-79 (business).
- **Open / next:** P0-T06 is the owner's job (repo settings). Start P1.

## 2026-10-13 — P1 — Android skeleton + CI

- **Branch / PR:** `phase/p1-android-skeleton` → `develop` (branched from the P0 branch; rebased after the P0 merge)
- **Goal:** An empty but well-structured Android app that CI builds, tests and publishes as an APK.
- **Done:** Gradle 9.7.1 wrapper (SHA-256 pinned), AGP 9.3.2 built-in Kotlin 2.4.10, version catalog, Spotless/ktlint. Modules `app`, `core:model` (StreamConfig, presets, validation), `core:common` (redacting Logger), `core:designsystem` (doc 15 tokens, theme, TallyPill), `feature:live` (standby Live screen). Compose UI test (compiled now, run on the emulator in P2). `android-ci.yml`: format → unit tests → lint → debug APK + test APK → artifacts. `tools/dev/local-check.sh`. ADR-0003 records the build-tooling deviations (manual DI, detekt deferred, no toolchains or convention plugins).
- **Verified:** Locally: Spotless clean; 13 JVM unit tests pass (7 model, 6 logger/redaction). Android build: see CI on the PR.
- **Decisions:** D-80, ADR-0003. Lessons L-005..L-008.
- **Open / next:** Get the P1 CI green; merge P0 then P1; then start P2 with the RTSP-Server spike (findings so far: Basic auth only, binds 0.0.0.0, shared session state; see ADR-0002 in P2).

## 2026-10-13 — fix — Build outputs leaked into `develop`

- **What happened:** P0 fix commit 41c1ce2 included 209 `android/core/*/build/` files (fallout from the stash mix-up, L-005), and the P0 squash merge carried them into `develop`.
- **Fix:** The P1 branch deletes them and adds a root `.gitignore` for build outputs, caches and signing material; merging P1 cleans `develop`.
- **Prevent:** The root `.gitignore`; check `git diff --stat` for `/build/` before every push.

## 2026-10-13 — P2 — Streaming core with a synthetic source

- **Branch / PR:** `phase/p2-streaming-core` → `develop` (stacked on P1 until P1 merges)
- **Goal:** Prove the network half (encode → RTSP → client) end to end in CI and on a phone, without a camera.
- **Done:** ADR-0002 (RTSP-Server audit). `:core:stream` (pure Kotlin): `StreamEngine`, `StreamController` (single worker, doc 03 §5), `StreamState`, error codes, `Endpoints` (no loopback or cellular). `:core:server`: `RtspStreamEngine` (RootEncoder `StreamBase` subclass + RTSP-Server, video-only), `SyntheticVideoSource` (bars, moving bar, frame counter, clock). `:feature:diagnostics`: debug-only Start/Stop test pattern, state, addresses, clients. App: `AppContainer` (manual DI), INTERNET permission, debug intent `debug_start_test_pattern`. `tools/conformance/check-stream.sh` (reachability, codec, resolution, two simultaneous clients) and `emulator-smoke.sh`; `android-conformance.yml` (emulator API 34: smoke + instrumented UI test).
- **Verified:** Locally: 27 JVM unit tests pass (7 model, 6 logger, 11 controller, 3 endpoints); Spotless clean. `check-stream.sh` validated against a local MediaMTX + ffmpeg test stream (pass) and with a wrong expected resolution (fails as it should). Android build and emulator: see CI on the PR.
- **Decisions:** ADR-0002. The P2 design differs from doc 03 in that `StreamEngine` replaces `StreamServer` (docs 03, 11 and 16 updated). Lessons L-009, L-010.
- **Open / next:** Green CI → merge. Owner exit test: VLC on the phone's test pattern. P3 (camera) needs the owner's go.

## 2026-10-13 — P2 — CI fixes and merge

- **Branch / PR:** `phase/p2-streaming-core` → `develop`, vanowarna/camera-streaming-app#4
- **Done:** Three CI fixes. (1) compileSdk 37, required by RTSP-Server's AAR metadata (L-011). (2) Emulator disk space: free runner space and `disk-size: 4096M` (L-012). (3) Uninstall the app after the smoke test (L-013).
- **Verified (CI, emulator API 34):** RTSP/TCP reachable, H.264, 1280×720, two simultaneous clients got 74 and 72 frames in 10 s (~7 fps; software encoder on the emulator). Instrumented `LiveScreenTest` passes. android-ci green (Spotless, 27 unit tests, lint, APK).
- **Open / next:** Owner: P1/P2 exit tests on a real phone (install the APK, then VLC on the test pattern). P3 (camera) needs the owner's go.

## 2026-10-16 — P3 — Live camera → RTSP

- **Branch / PR:** `phase/p3-live-camera` → `develop`
- **Goal:** Stream the phone camera over RTSP with an on-screen preview, START/STOP, flip and quality presets.
- **Done:** `:core:model`: `CameraFacing`, `CameraCapabilities`, `DeviceCapabilities` (preset filtering and fallback), `StreamConfig.camera`. `:core:stream`: `StreamEngine.switchCamera()`, `EngineEvent.Fps`, controller `switchCamera()` command, `Live.fps`. `:core:server`: `CapabilityProbe` (Camera2 characteristics + MediaCodec limits, no camera opened), `RtspStreamEngine` with `Camera2Source`, rotation from the display, preview attach/detach, camera error → `CAM_UNAVAILABLE`. `:feature:live`: real Live screen (preview slot, tally, HUD uptime/fps/viewers/target bitrate, addresses, presets, flip, START/STOP, permission prompt with a settings path, error messages). App: CAMERA permission, `CameraSettings` (SharedPreferences), `CameraPreview` (SurfaceView), stop the camera stream in `onStop` (D-82), debug intent `debug_start_camera`. CI: emulator with emulated cameras; the smoke test now also checks the camera stream (`ANY_ORIENTATION=1`).
- **Verified:** Locally: Spotless clean; JVM tests pass (model incl. 7 new capability tests, controller incl. 4 new tests). Android build and emulator camera check: see CI on the PR.
- **Decisions:** D-81 (RootEncoder camera path, no `:core:camera` yet), D-82 (stop camera stream in background until P4).
- **Open / next:** Owner P3 exit test on the Redmi Note 11 Pro. Then P4.

## 2026-10-16 — P3 — CI fix and merge

- **Branch / PR:** `phase/p3-live-camera` → `develop`, vanowarna/camera-streaming-app#5 (squash-merged)
- **Done:** The emulator camera check failed only its frame-rate bar (27 frames in 10 s; the emulated camera does ~2.7 fps). The bar is now 1 fps ("frames flow"), see L-015.
- **Verified (CI, emulator API 34):** test pattern 1280×720 H.264 to two clients; camera 720×1280 (portrait) H.264 to two clients; `LiveScreenTest` passes; android-ci green.
- **Open / next:** Owner P3 exit test on the Redmi Note 11 Pro.

## 2026-10-16 — P4 — Background streaming

- **Branch / PR:** `phase/p4-background` → `develop`
- **Goal:** Keep streaming with the screen off or the app swiped away; Stop from the notification.
- **Done:** `StreamingService` (camera FGS, LOW-importance "Streaming" channel, Stop and Open actions, error notification, `onTaskRemoved` keeps streaming, `onTimeout` stops cleanly). `KeepAliveTracker` (pure, tested) decides when the service ends. `KeepAwakeLocks` (partial wake lock + Wi-Fi HIGH_PERF lock). START asks for notifications once (Android 13) and starts the service from the foreground. `SessionRecord` detects a stream the system killed and shows a "stopped by the phone" banner with the exit reason (Android 11+). "Background tips" screen: battery optimization, notifications, Xiaomi Autostart/No restrictions/lock in Recents, or generic steps. `tools/conformance/gap-check.sh` (records N minutes, reports gaps by arrival time). CI: the camera stream must survive the app going to the background (HOME).
- **Verified:** Locally: Spotless clean; JVM tests pass (4 new `KeepAliveTrackerTest`). `gap-check.sh` self-tested against a local MediaMTX stream: PASS on a clean stream, FAIL with a 4.1 s gap on an injected 4 s stall (after the L-014 fix). Android build and emulator: see CI on the PR.
- **Decisions:** D-83 (service follows the app-scoped controller; no binding). Lessons L-014, L-015.
- **Open / next:** Owner P4 exit test (60 min screen-off + gap-check). Then P5.
- **Merge note:** Two CI rounds failed on the emulator camera step (camera cut off during emulator boot, L-016); fixed by a settle wait. Squash-merged as vanowarna/camera-streaming-app#6.

## 2026-10-16 — P5 — Connect & security

- **Branch / PR:** `phase/p5-connect-security` → `develop`
- **Goal:** No stream without a password; easy, safe connection for viewers.
- **Done:** New pure-Kotlin `:core:security`: `DigestAuthenticator`, `Credentials` (generated passwords), `AuthThrottle`, `RtspRequestReader` (size limits). RTSP-Server forked into `:core:server/rtsp` (ADR-0004): Digest auth before anything but OPTIONS, login per TCP connection, throttle (403), viewer limit (503), refuse viewers over mobile data/VPN, path check (404), random per-viewer sessions, 15 s handshake timeout, GET_PARAMETER keep-alives. `CredentialStore` (password encrypted with an Android Keystore AES-GCM key). Connect sheet: QR code (ZXing) and link with the login per address, show/copy password (sensitive clipboard), new password, screenshots blocked (FLAG_SECURE). Addresses refresh on network changes (`NetworkWatcher`). Debug intent `debug_password` for CI. CI smoke: every stream uses the login; no password and a wrong password get 401, an unknown path gets 404. Tools mask passwords in their output.
- **Verified:** Locally: Spotless clean; JVM tests pass (new: 10 Digest incl. RFC 2617 and a captured ffmpeg exchange, 5 credentials/throttle, 6 request reader, 2 endpoint filter, 1 endpoint refresh). ffprobe's Digest header captured against a fake server matches our formula. Android build and emulator: see CI on the PR.
- **Decisions:** ADR-0004, D-84. Fuzz workflow deferred to P6.
- **Open / next:** Owner P5 exit test. Then P6 needs the owner's soak tests: stop and hand over.

## 2026-10-17 — P6 — MVP hardening and owner feedback

- **Branch / PR:** `phase/p6-mvp-hardening` → `develop`
- **Owner feedback (Redmi Note 11 Pro):** works; wants more quality choices in a scroll-wheel picker; 1–3 s delay and some jitter when moving; landscape rotation squeezed the preview, wants to pick landscape/portrait before streaming; asked to install from the repository; GitHub settings paused.
- **Done:** T07 video settings sheet with wheels (size, fps, bitrate, keyframe) built from camera and encoder capabilities, presets as shortcuts, settings saved. T08 stream orientation setting, screen locked to portrait. T09 stabilization switch; VLC caching tip (most of the delay is VLC's 1 s buffer). T10 `dev-latest` pre-release on every `develop` merge, shared debug key so builds update in place. T01 watchdog (`Recovering`, backoff, stall detection, stale-event guard) with fault injection and a CI recovery check. T02 thermal ladder. T03/T04 crash reporter, recent-log buffer, "Share report" in Diagnostics. T05 `tools/soak/soak.sh`.
- **Verified:** Locally: Spotless clean; JVM tests pass (new: 6 video choices, 8 watchdog/reconfigure, 3 thermal, 2 ring buffer). `soak.sh` self-tested against MediaMTX (clean run about 98 % on 30 s segments, 6 s stall caught). Android build and emulator: see CI on the PR.
- **Decisions:** none new; P6 additions recorded in doc 16. Lessons L-018.
- **Open / next:** Owner: 24 h soak on two phones and the router-unplug test; then tag `v0.1.0`.

## 2026-10-17 — P6 fix — Orientation follows the phone

- **Branch / PR:** `fix/p6-auto-orientation` → `develop`
- **Owner report:** the Landscape/Portrait setting squeezed the picture ("compresses the top view"). Wanted: no setting; the app and the stream follow how the phone is held at START, and the orientation locks while streaming. Diagnostics report showed viewers dropped with `SocketTimeoutException` while typing the password in VLC.
- **Cause:** RootEncoder's camera pipeline assumes the screen and the stream have the same orientation; the portrait-locked screen with a landscape stream broke that.
- **Done:** removed the orientation setting and the portrait lock. `StreamConfig.rotationDegrees` is taken from the screen at START (`StreamRotation`, tested) and reused by watchdog restarts. The screen locks (`SCREEN_ORIENTATION_LOCKED`) while a stream is active and follows the phone otherwise. New landscape layout: preview on the left at full height, controls in a scrolling panel on the right. Login window 15 s → 60 s. Also fixed: the debug camera intent never started the foreground service (a P4 edit silently did not apply), so CI's background step now asserts the service is in the foreground.
- **Verified:** Locally: Spotless clean; JVM tests pass (new `StreamRotationTest`). Android build and emulator: see CI on the PR.
- **Merge note:** CI green; squash-merged as vanowarna/camera-streaming-app#9.

## 2026-10-17 — P7 — Pro camera controls, H.265 and audio

- **Branch / PR:** `phase/p7-pro-controls` → `develop`
- **How:** three parallel agents (audio, H.265, pro controls) in separate worktrees, merged into the phase branch; conflicts in `AfterlensApp.kt`, `RtspStreamEngine.kt` and `Camera.kt` resolved by keeping both sides.
- **Done:**
  - **Audio (F-09):** off by default. Audio switch with a legal note; microphone permission asked when turned on or at START; AAC-LC 48 kHz mono 64 kb/s; the service claims the microphone type only when used; `MIC_UNAVAILABLE` error; "Audio on" in the HUD. `AudioPolicy` with tests.
  - **H.265:** offered only when an HEVC encoder takes the camera's sizes; codec chips in the settings sheet; presets, wheels and suggested bitrates follow the codec (H.265 about 60 % of H.264); codec saved. CI streams the test pattern in H.265 and checks ffprobe reports hevc (skipped only when the emulator has no HEVC encoder).
  - **Pro controls (F-08):** "Pro" button over the preview while a camera stream is live. Zoom, EV, AE lock, manual ISO/shutter (shutter limited to 1/fps), focus auto/manual, white balance presets and lock, torch, "Reset to auto". Hidden per control when the camera lacks it (LEGACY: no manual exposure or focus). Values clamped to the camera in use, saved, and reapplied after START, watchdog restarts, reconfigure and flip; at most one update every 34 ms (doc 05 D-19). One `CameraTuner` thread edits the capture request (stabilization moved onto it).
- **Verified:** Locally: Spotless clean; JVM tests pass (new: `AudioPolicyTest`, codec choices, 14 `CameraControlsTest`, 7 new `StreamControllerTest`). Android build and emulator: see CI on the PR.
- **Out of scope for v1:** Kelvin white balance, tap-to-focus, lens switching, exposure readouts.
- **Open / next:** Owner tests P7 on the Redmi (steps in the PR). Owner 24 h soak for `v0.1.0`. Then P8 extra outputs.
- **Merge note:** first CI run failed to compile `feature:live` (a trailing lambda bound to the new `optionsFor` parameter; L-020). Fixed, CI green, squash-merged as vanowarna/camera-streaming-app#10. Owner tested P7 and the orientation fix on the Redmi: "everything works fine" (2026-11-06).

## 2026-11-06 — P8 — Extra outputs

- **Branch / PR:** `phase/p8-extra-outputs` → `develop`
- **How:** three parallel agents (HTTP snapshot/MJPEG, mDNS + viewers + lockout, OSD), merged into the phase branch by the lead; conflicts in `RtspStreamEngine.kt`, `StreamEngine.kt` and `emulator-smoke.sh` resolved by keeping both sides. The HTTP agent hit a usage limit mid-task and was resumed.
- **Done:**
  - **HTTP (F-10, F-11, ADR-0005):** new pure-Kotlin `:core:http` server (own sockets, thread per client). `GET /snapshot.jpg` (JPEG q85, ≤ 720p, 5/s per address) and `GET /mjpeg` (`multipart/x-mixed-replace`, 10 fps, ≤ 4 viewers) on port 8080, HTTP Digest only (the `uri` must match the request), same login, connection filter and throttle as RTSP. Frames come from RootEncoder's GL `takePhoto` only while someone watches. Connect sheet shows both URLs and a Home Assistant hint.
  - **mDNS (F-12):** `_rtsp._tcp` (TXT `path=/live`) and `_http._tcp` as `Afterlens-<device name>` via `NsdManager`, with a multicast lock; re-announced when the phone's addresses change. Doc 04 corrected: a service name, not a `.local` host name.
  - **Viewers (F-15):** "Viewers N ›" in the HUD opens a sheet with IP, protocol, duration, data sent and Disconnect, for RTSP and HTTP viewers.
  - **Lockout (doc 07 §3):** 10 wrong logins from one address within 60 s → 5-minute block, shared by RTSP and HTTP, logged without the password.
  - **OSD (F-13):** optional date-time and name burned into the stream (GPU filter, any corner, updated every second), settings in the video sheet.
- **Verified:** Locally: Spotless clean; JVM tests pass (new: 22 HTTP server/parser, 6 mDNS names, 2 data size, 4 throttle, 12 OSD, 2 controller OSD, Digest URI, ports, URLs). HTTP server checked with real curl (Digest snapshot, 401, 20 MJPEG parts in 2 s). Android build and emulator (snapshot, MJPEG, mDNS log, lockout 403, OSD in the corner pixels): see CI on the PR.
- **Open / next:** owner tests P8 (Home Assistant, browser MJPEG, `dns-sd`/`avahi-browse`, viewers, OSD in portrait and landscape). [VERIFY] MJPEG at 10–15 fps does not cost encoder frames at 1080p30. Then P9 (final UI).
- **Merge note:** CI green on the first run (every new emulator check passed: snapshot 0.34 s, MJPEG 22 parts in 3 s, mDNS, lockout 403, OSD); squash-merged as vanowarna/camera-streaming-app#11.

## 2026-11-10 — P9 — Design approved

- **Owner:** asked for a completely new design plan, then for a more modern, "solid" redesign that does not look like a typical generated app. Approved v2 ("Monitor") with "great, make this one".
- **Design:** canvas <https://claude.ai/artifact/VnJ1BEiHyi9KvHamUXwzBT> (17 boards: foundations, components, flow, 14 screens). True-black monitor layout, Geist + Geist Mono, white primary actions, signal red only for LIVE, rectangular controls, problems as cards with one fix.
- **New items the design adds:** dim mode while live, Quick Settings tile, camera name, go live on open, editable ports and viewer limit, histogram in Pro, health checks in Diagnostics, data-use estimate, link on the live screen, Copy link in the notification, blocked addresses in Viewers.
- **Plan:** wave 1 in parallel: design system (tokens, fonts, components, icon, doc 15 v2) and non-UI features; wave 2: screens.

## 2026-11-10 — P9 — Final UI ("Monitor")

- **Branch / PR:** `phase/p9-final-ui` → `develop` (vanowarna/camera-streaming-app#12)
- **How:** wave 1 in parallel (design system; non-UI features), then wave 2 in parallel (Live screen + onboarding; sheets; Settings/About/Diagnostics/background help). Agents hit the usage limit twice and were resumed from their saved worktrees. Merges were clean; the PR was opened early so CI compiled each wave.
- **Done:**
  - **Design system:** Monitor tokens, Geist + Geist Mono (OFL, bundled), components (RecordButton, Tally, TallyLine, buttons, segmented controls, switch, lists, LinkField, Notice, sheets, SignalStrip, ChromeChip, DeckButton, Dial, Histogram, ReadoutTab), icon set, new adaptive and notification icons; doc 15 rewritten as the v2 brief.
  - **Features:** camera name (mDNS, OSD, title, notification), go live when the app opens, dim after 30 s while live (window brightness, burn-in shift), editable ports and viewer limit, notification "Live · name" with Copy link, Quick Settings tile (opens the app to start: Android 14+ forbids starting a camera service from a tile), health checks, data-use estimate, Pro histogram (1 Hz while open), blocked addresses.
  - **Screens:** Welcome and Permissions (first run only), Live standby/streaming/landscape/dimmed with problem cards, Connect, Video, Pro (dials), Viewers, Settings, About, Diagnostics, background help.
- **Verified:** Locally: Spotless clean; JVM tests pass (new: settings model, idle dimmer, health rules, blocked addresses, data use, send rate, network edit, sheet logic). CI: wave 1 green on the first run; the Settings slice needed the Compose preview dependency in `:app`.
- **Open / next:** owner tests P9 on the Redmi; then P10 (release v1.0).
- **Merge note:** CI green on the full phase (4 UI tests, all emulator checks); squash-merged as vanowarna/camera-streaming-app#12. Owner tested on the Redmi: "Its perfect" (2026-11-14). Owner's computer: Windows 11 + WSL2 Ubuntu.

## 2026-11-14 — P10 — Release v1.0 started

- **Branch:** `phase/p10-release` → `develop`
- **Plan:** two parallel agents: (1) release engineering: version from tag, release signing from secrets, R8 in CI, SBOM, `release-android.yml` with attestation, reproducible-build check, owner signing-key guide; (2) F-Droid/fastlane metadata, privacy policy, security review v1, v1.0 exit checklist, CHANGELOG/README.
- **Owner next:** create the release key in WSL2 and the four GitHub secrets, then the RC test.
- **Done:**
  - **Release engineering:** literal `versionCode`/`versionName` in `app/build.gradle.kts`, checked by buildSrc (`AfterlensVersion`, 15 tests); scheme `(MAJOR*10000+MINOR*100+PATCH)*100+S` (rc.N → N, final → 99), so 1.0.0 = 1000099 (doc 10 §11, amends D-44; F-Droid reads literals). Release signing from four env vars (all or none; never the debug key). R8 kept on with `-dontobfuscate`, conservative RootEncoder keep rules, `shrinkResources`. CycloneDX SBOM 3.5.1. `release-android.yml` (tag `v*`, `release` environment, secret and tag checks, apksigner, attestation, GitHub Release with CHANGELOG notes). `android-reproducible.yml` builds the unsigned release twice and compares. Owner guide `docs/release/signing-key.md`.
  - **Store and docs:** fastlane metadata (icon, feature graphic, 1000099 changelog), F-Droid template and guide, privacy policy, About credits ("Developer: vanowarna", © 2026 vanowarna, Report a problem, Privacy policy), v1.0 checklist, CHANGELOG 1.0.0 section, README install section, `dataExtractionRules` (no cloud backup or device transfer).
  - **Security review v1:** fixed S-1 (refuse global IPv6 viewers) and M2 (start extra needs a per-process token); the rest is listed for v1.1.
- **Decision (D-86):** the owner has one phone. The v1.0 device test is the full checklist and 24 h soak on the Redmi plus the CI emulator as the second device (replaces "≥ 3 phones" in doc 13 §7 / doc 20 for v1.0).
