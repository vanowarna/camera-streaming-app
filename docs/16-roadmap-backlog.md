# 16 — Roadmap & Agent Task Backlog

| Field | Value |
|---|---|
| Purpose | The execution plan: phases → tasks small enough for one AI-agent session each, in order, each independently testable |
| Status | **Awaiting owner approval.** Work starts with Phase 0 after approval. |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-63 | Work proceeds **one phase at a time**. A phase starts only after the previous phase's **Exit test** passes and the owner says "go". |
| D-64 | ~~One task = one branch = one PR~~ → superseded by **D-72: one phase = one branch `phase/p<N>-<slug>` = one PR into `develop`**, one commit per task (task ID in the message). The branch names listed per task below are now only labels. |
| D-65 | Every task has: goal, inputs, steps, files, acceptance criteria (AC), verification, rollback. Later phases get the same level of detail when they become "Next". |
| D-66 | At the end of each phase, `develop` is tagged `v0.<phase>.0-dev` as a restore point, and a short phase report is added to `docs/reports/phase-N.md`. |
| D-70 | **PRs target `develop` only.** No PR to `main` until development is finished and tested for real (v1.0.0 after the P10 exit test). MVP and other pre-releases are tagged on `develop`. |
| D-71 | Agents keep `docs/agents/` current: `status.md` (where we are), `log.md` (append-only work log), `lessons.md` (gotchas). Every task PR updates them. |

## How a phase runs

```mermaid
flowchart LR
  A[Owner: go Phase N] --> B[Agent: task branch from develop]
  B --> C[Implement + local checks]
  C --> D[Draft PR → CI]
  D -->|red| C
  D -->|green| E[Owner reviews, merges]
  E -->|more tasks| B
  E -->|all tasks merged| F[Exit test by owner]
  F -->|pass| G[Tag v0.N.0-dev + phase report]
  F -->|fail| B
```

**Rollback, in general:** each task is a single squash commit on `develop`, so `git revert <sha>` undoes it cleanly. Phase tags allow `git switch -c fix/... v0.N.0-dev` to restore a known-good state.

---

## Phase overview

| Phase | Name | Testable outcome (Exit test) | Release |
|---|---|---|---|
| **P0** | Repo foundation | A PR shows green docs/hygiene/CodeQL checks; branch protection blocks a direct push | — |
| **P1** | Android skeleton + CI | You download the APK from Actions, install it, and see the dark Afterlens screen | — |
| **P2** | Streaming core without a camera | CI: ffprobe reads a test pattern over RTSP. Your phone: VLC on your computer plays the test pattern from the phone | — |
| **P3** | Live camera → RTSP (app open) | VLC shows your phone camera; preview on the phone | — |
| **P4** | Background streaming (screen off) | 60 min screen-off stream without gaps; Stop from the notification | — |
| **P5** | Connect & security | No password → refused; QR scan works; generated credentials | — |
| **P6** | MVP hardening | 24 h soak on 2 phones; watchdog recovery; basic thermal | **v0.1.0 MVP** (pre-release) |
| P7 | Pro camera controls + H.265 + audio | Manual ISO/shutter/focus/WB visibly change the stream | — |
| P8 | Extra outputs | Snapshot in Home Assistant, MJPEG in the browser, mDNS name resolves, timestamp OSD | — |
| P9 | Final UI + overlays | Screens match the Claude Design output; overlays only in the preview | — |
| P10 | Release engineering + v1 | Signed GitHub Release with SBOM + attestation; F-Droid MR opened | **v1.0.0** |
| P11 | iOS skeleton + CI | iOS app builds + unit tests on a macOS runner | — |
| P12 | iOS RTSP server (synthetic) | ffprobe on the macOS runner reads the Swift server | — |
| P13 | iOS camera + Keep-Awake | Requires a tester with an iPhone (TestFlight → funding) | — |
| P14 | iOS parity + TestFlight | Beta testers stream to VLC | v1-iOS beta |
| P15 | v2 (RTSPS, push, ONVIF, recording, stores) | Planned via ADRs | v2 |

---

## P0 — Repo foundation

**Goal:** an industrial-grade empty repo: community files, CI for docs/hygiene/security, protected branches.

| ID | Task | Branch |
|---|---|---|
| P0-T01 | Community files | `docs/p0-t01-community-files` |
| P0-T02 | Agent rules (AGENTS.md / CLAUDE.md / `docs/agents/`). **Done early (2026-10-13), directly on `develop` at the owner's request.** | — |
| P0-T03 | GitHub templates (issues, PR, CODEOWNERS, FUNDING) | `chore/p0-t03-github-templates` |
| P0-T04 | Docs + hygiene workflows | `ci/p0-t04-docs-hygiene` |
| P0-T05 | Security workflows + Dependabot | `ci/p0-t05-security` |
| P0-T06 | Repo settings (owner, manual, guided) | — |

### P0-T01 Community files

- **Inputs:** doc 14.
- **Steps:** add `LICENSE` (Apache-2.0 text), `NOTICE`, `README.md` (rewrite), `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md` (Contributor Covenant 2.1), `SECURITY.md`, `GOVERNANCE.md`, `SUPPORT.md`, `TRADEMARK.md`, `CHANGELOG.md` (Keep a Changelog format).
- **AC:** GitHub recognizes the licence (sidebar shows "Apache-2.0"), and the community profile (Insights → Community standards) is 100%.
- **Verify:** open the repo page, Insights → Community standards.
- **Rollback:** revert the commit.

### P0-T02 Agent rules

- **Inputs:** doc 10 §10.
- **Steps:** create `AGENTS.md` (full rules) and `CLAUDE.md` (pointer + quick commands).
- **AC:** the rules cover branching, one-task-per-PR, checks before push, ADR triggers, forbidden actions.
- **Verify:** read it; ask a new agent session "what are the rules?", and it answers correctly.

### P0-T03 GitHub templates

- **Steps:** `.github/pull_request_template.md`, `.github/ISSUE_TEMPLATE/{bug_report,feature_request,device_report}.yml` + `config.yml`, `CODEOWNERS`, `FUNDING.yml`.
- **AC:** "New issue" shows 3 forms + a security link; a new PR is prefilled.

### P0-T04 Docs + hygiene workflows

- **Steps:** `docs.yml`, `pr-hygiene.yml` from doc 12 (with SHA-pinned actions); `.markdownlint-cli2.yaml` (relax line length); fix lint findings in `docs/`.
- **AC:** both workflows green on the PR; a PR titled "update stuff" fails the title check.
- **Verify:** the PR checks tab.

### P0-T05 Security workflows

- **Steps:** `codeql.yml` (language `actions`), `dependency-review.yml`, `.github/dependabot.yml` (github-actions weekly; gradle added in P1).
- **AC:** CodeQL appears in Security → Code scanning; Dependabot is enabled.

### P0-T06 Repo settings (you do this, with a click-by-click guide from the agent)

1. Settings → General: default branch **develop** (so PRs target it by default); allow squash merge; allow merge commits (for releases); auto-delete head branches.
2. Settings → Rules → Rulesets: create "develop" and "main" rulesets per doc 10 §3 (required checks: `docs`, `pr-hygiene`, `codeql`, `dependency-review`).
3. Settings → Code security: **Dependency graph** on, Dependabot alerts + security updates, secret scanning + push protection, private vulnerability reporting. Then Settings → Secrets and variables → Actions → **Variables** → New repository variable `DEPENDENCY_REVIEW_ENABLED` = `true` (this switches on the `dependency-review` check). Also enable **Code scanning** (Settings → Code security → Code scanning → set up → **Advanced**, keep our `codeql.yml`) and add the variable `CODE_SCANNING_ENABLED` = `true` (this switches on the `codeql` check).
4. Settings → Actions → General: workflow permissions "Read repository contents".
5. Settings → Environments: create `release` with yourself as the required reviewer (used in P10).

**P0 Exit test (you):** open any small PR → all checks run and are green → try `git push origin develop` directly → it is rejected. Then tag `v0.0.0-dev`.

---

## P1 — Android skeleton + CI

**Goal:** an empty but properly structured Android app built and tested by CI, installable on your phone.

| ID | Task | Branch |
|---|---|---|
| P1-T01 | Gradle project, version catalog, convention plugins, modules (empty) | `feature/p1-t01-gradle-skeleton` |
| P1-T02 | Static analysis: Spotless/ktlint, detekt, Android Lint config | `chore/p1-t02-static-analysis` |
| P1-T03 | Design-system module: colour/type tokens from doc 15, dark theme, fonts | `feature/p1-t03-design-tokens` |
| P1-T04 | App shell: single activity, navigation, empty Live screen with "STANDBY" tally pill | `feature/p1-t04-app-shell` |
| P1-T05 | `android-ci.yml` + Dependabot gradle + CodeQL java-kotlin | `ci/p1-t05-android-ci` |
| P1-T06 | Unit-test scaffold + first tests (`:core:model` validation) and a Compose UI test | `test/p1-t06-test-scaffold` |

### P1-T01 Gradle skeleton

- **Inputs:** doc 03 §2, doc 08 §1–3.
- **Steps:** create `android/` with the Gradle wrapper (pinned), `settings.gradle.kts` including all modules, `build-logic` convention plugins, `libs.versions.toml`, the app ID `io.github.vanowarna.afterlens`, minSdk 26 / target 36, JDK 17 toolchain, `.gitignore` (local.properties, *.jks, build/).
- **AC:** `./gradlew assembleDebug` succeeds locally in the agent environment; every module has a placeholder class.
- **Verify:** `cd android && ./gradlew assembleDebug projects`.
- **Rollback:** revert; nothing else depends on it yet.

### P1-T02 to P1-T06

Same pattern. ACs:

- T02: `./gradlew spotlessCheck detekt lintDebug` passes; a deliberately misformatted file fails locally.
- T03: the theme uses only tokens; a preview screenshot (Compose Preview rendered via a Paparazzi/Roborazzi test [ADR]) is attached to the PR.
- T04: the app launches to a black screen with "AFTERLENS" and a grey STANDBY pill; edge-to-edge correct.
- T05: CI green; the artifact `afterlens-debug-apk` is downloadable.
- T06: `./gradlew testDebugUnitTest` runs ≥ 5 tests; the Compose test runs in the emulator job (added in P2) or Robolectric.

**P1 as built (2026-10-13, ADR-0003):** T02 is Spotless/ktlint + Android Lint (detekt deferred); no convention plugins yet; modules: `app`, `core:model`, `core:common`, `core:designsystem`, `feature:live`; the Compose UI test is compiled in P1 and run on the emulator from P2.

**P1 Exit test (you):** Actions → latest `android-ci` run on develop → download `afterlens-debug-apk` → unzip → install on your phone (doc 18 §4) → the app opens to the Afterlens standby screen. Tag `v0.1.0-dev`.

---

## P2 — Streaming core without a camera

**Goal:** prove the network half end-to-end in CI and on your phone, with no camera involved.

| ID | Task | Branch |
|---|---|---|
| P2-T01 | **Spike:** audit RTSP-Server (multi-client, auth, UDP/TCP, keyframe on demand, threading, licence). Write ADR-0002 "RTSP server choice". | `docs/p2-t01-rtsp-server-spike` |
| P2-T02 | `:core:model` StreamConfig/StreamState + `:core:server` `StreamServer` interface | `feature/p2-t02-server-api` |
| P2-T03 | `RtspServerAdapter` over RTSP-Server; unit tests with mocks | `feature/p2-t03-rtsp-adapter` |
| P2-T04 | `SyntheticSource`: GL test pattern (colour bars + moving bar + frame counter) → MediaCodec H.264 | `feature/p2-t04-synthetic-source` |
| P2-T05 | `StreamController` state machine (Idle/Starting/Live/Stopping/Error) with tests (Turbine) | `feature/p2-t05-stream-controller` |
| P2-T06 | Debug screen: "Start test pattern stream" + URL display | `feature/p2-t06-debug-stream-ui` |
| P2-T07 | `tools/conformance/` scripts + `android-conformance.yml` (JVM integration with a pre-encoded clip + emulator ffprobe via `adb forward`) | `ci/p2-t07-conformance` |

**Key ACs:** ffprobe in CI reports `h264`, 1280×720, ~25 fps from the emulator; 2 parallel clients both receive frames; a server restart frees the port.
**Rollback note:** if the T01 spike rejects RTSP-Server, T03 becomes "own RTSP server in Kotlin" (+2–3 tasks), with no impact on the other tasks thanks to the interface.

**P2 as built (2026-10-13):** `StreamEngine` (pure-Kotlin `:core:stream`) replaces the planned `StreamServer` interface, because RootEncoder bundles source, encoder and server in one pipeline. The JVM integration test was dropped: RTSP-Server is an Android library, so the conformance checks run on the emulator (`android-conformance.yml`) and against real phones (`tools/conformance/check-stream.sh`). The test pattern is debug-only.

**P2 Exit test (you):** install the debug APK → tap **Diagnostics** → **Start test pattern** → on your computer: `vlc rtsp://<phone-ip>:8554/live` (the address is shown on screen) shows moving colour bars with a running frame counter. Optional: `tools/conformance/check-stream.sh rtsp://<phone-ip>:8554/live` on a computer with ffmpeg. Tag `v0.2.0-dev`.

---

## P3 — Live camera → RTSP (app in foreground)

| ID | Task |
|---|---|
| P3-T01 | Onboarding + camera permission flow (F-01) |
| P3-T02 | `:core:camera` `VideoSource` + `Camera2Source` (open/close, back/front, size/fps selection) + capability probe → `capabilities.json` |
| P3-T03 | `GlPipeline`: camera OES texture → encoder surface + preview surface; rotation |
| P3-T04 | Live screen: preview, START/STOP, flip camera, HUD (fps, bitrate, uptime) |
| P3-T05 | Quality presets (F-07) filtered by capabilities; settings stored in DataStore |

**P3 as built (D-81, D-82):** the camera runs through RootEncoder's `Camera2Source` and GL pipeline in `:core:server`; there is no separate `:core:camera` module yet. Capabilities are probed in memory; the `capabilities.json` export moves to P6 (Diagnostics export). Settings use SharedPreferences. The preview shows while streaming.

**P3 Exit test (you):** open the app, START → VLC on your computer shows the camera with < 1 s delay; flip the camera works; change the preset → ffprobe shows the new resolution. Tag `v0.3.0-dev`.

---

## P4 — Background streaming (screen off)

| ID | Task |
|---|---|
| P4-T01 | `StreamingService` (camera FGS), notification channel, Stop/Open actions; the controller moves into the service |
| P4-T02 | Activity ↔ service binding; preview attach/detach on start/stop |
| P4-T03 | Wake lock + Wi-Fi lock management with tests |
| P4-T04 | Battery-optimization onboarding step + OEM guidance screen |
| P4-T05 | "Stopped by system" detection on next launch |

**P4 as built (D-83):** the stream controller stays in `AppContainer`; `StreamingService` starts with each camera stream (from the START tap, so Android allows the camera in the background), follows the controller's state, holds the wake and Wi-Fi locks, and ends when the stream ends. No binding is needed. The "Background tips" screen covers battery optimization, notifications and Xiaomi Autostart.

**P4 Exit test (you):** START → press the power button → wait 60 min → `tools/conformance/gap-check.sh` (records 60 min with ffmpeg) reports no gaps > 2 s → STOP from the notification. Try swiping the app away: the stream continues. Tag `v0.4.0-dev`.

---

## P5 — Connect & security

| ID | Task |
|---|---|
| P5-T01 | Credential generation + Keystore-encrypted storage (F-04, doc 07 §3) |
| P5-T02 | Digest auth in the RTSP server (adapter or patch upstream) + tests (401 paths) |
| P5-T03 | Interface filter (no cellular, VPN opt-in) + IP listing + network change callbacks |
| P5-T04 | Connect sheet: URLs, copy, QR (ZXing), credentials reveal/regenerate, `FLAG_SECURE` |
| P5-T05 | Parser limits + idle/session timeouts + max clients; fuzz workflow (`fuzz.yml`) |
| P5-T06 | Log redaction + test |

**P5 as built (ADR-0004, D-84):** the server fork lives in `:core:server` (`rtsp` package) and the security logic in `:core:security`. Viewers over mobile data or a VPN are refused after `accept()` rather than by binding. The fuzz workflow moves to P6; unit tests cover the request limits.

**P5 Exit test (you):** VLC without a password → asks for credentials / fails; with the URL from the QR + password → plays; turn Wi-Fi off and on → the new IP is shown. Tag `v0.5.0-dev`.

---

## P6 — MVP hardening → v0.1.0

| ID | Task |
|---|---|
| P6-T01 | Watchdog + reconnection (camera error, encoder stall) with fault injection in the debug menu |
| P6-T02 | Thermal/battery monitor + basic ladder (T1 notify, T2 reduce, T4 stop) |
| P6-T03 | Diagnostics: log viewer, export zip, self-test |
| P6-T04 | Crash handler + "share report" flow |
| P6-T05 | Soak-test tooling: `tools/soak/` (ffmpeg recorder + metrics CSV + summary script) |
| P6-T06 | Docs refresh (04 recipes tested), CHANGELOG, tag pre-release `v0.1.0` **on `develop`** (debug-signed APK until P10; no PR to `main`) |

Owner feedback after P5 (2026-10-17), added to P6:

| ID | Task |
|---|---|
| P6-T07 | Custom video settings: scroll wheels for size, fps, bitrate and keyframe, presets as shortcuts |
| P6-T08 | Stream orientation chosen before START (landscape/portrait), independent of how the phone is held; app screen locked to portrait |
| P6-T09 | Lower delay and steadier picture: VLC caching tip in the Connect sheet, optional stabilization |
| P6-T10 | Development builds published to GitHub Releases (`dev-latest`) with a shared debug key, so testers install from the repository |

**P6 as built:** the watchdog is part of `StreamController` (`Recovering` state, backoff 1/2/5/10/30 s, encoder stall after 15 s without frames, restarts forever until STOP). Fault injection is a debug intent (`debug_inject_failure`) used by CI. Thermal: Android 10+ `addThermalStatusListener`; SEVERE lowers to 15 fps and half bitrate, CRITICAL stops. Diagnostics export is a shared text report (not a zip). The `v0.1.0` tag waits for the owner's soak test.

**P6 Exit test (you):** 24 h soak on 2 different phones on chargers with the screen off; summary shows ≥ 99.9% frame delivery and no crash. Pull the Wi-Fi router plug for 1 minute → the stream resumes on its own. **MVP done.**

---

## P7–P15 (outline; detailed task lists are written when each phase becomes "Next")

| Phase | Tasks (summary) | Exit test |
|---|---|---|
| P7 Pro controls | Capability-driven Pro panel; EV/AE lock; ISO/shutter; focus modes + manual; WB presets/Kelvin/lock; zoom + lens; stabilization; 50/60 fps; H.265 option; audio (AAC, mic permission, legal note) | Each control visibly affects the VLC image; unsupported controls are hidden on a LEGACY device |
| P8 Extra outputs | HTTP server ADR; snapshot; MJPEG; mDNS NSD; timestamp/name OSD in GL; clients list + disconnect; auth lockout | Home Assistant Generic Camera shows the stream and snapshot; `avahi-browse` finds the camera |
| P9 Final UI | Run Prompt B in Claude Design; implement screens one by one; overlays (grid, level, histogram, zebras, peaking) as preview-only shaders; AboutLibraries; accessibility pass | Side-by-side screenshots vs. the design; TalkBack walkthrough |
| P10 Release v1.0 | Signing key generation (guided), `release-android.yml`, SBOM, attestation, reproducible-build check, F-Droid metadata, privacy policy page, security review checklist, 3-device test, then **the first PR `release/1.0.0` → `main`** | `v1.0.0` on GitHub Releases; F-Droid MR open |
| P11 iOS skeleton | XcodeGen project, SwiftUI shell + tokens, SwiftLint, `ios-ci.yml` | CI green on macOS |
| P12 iOS server | Swift RTSP/RTP/Digest server + synthetic H.264 source; ffprobe integration test on the runner | ffprobe green in CI |
| P13 iOS camera | AVFoundation capture, VideoToolbox, Keep-Awake mode, thermal | Tester video of VLC playing an iPhone stream |
| P14 iOS release | Apple account (funded), signing, fastlane, TestFlight | External testers install it |
| P15 v2 | ADRs then tasks: RTSPS, RTMP/SRT push, ONVIF subset, local recording, motion webhook, HTTP control API, translations (Weblate), Play + App Store submission | Per ADR |

**P7 as built (2026-10-17):** Pro panel with zoom, EV, AE lock, ISO/shutter, focus auto/manual, WB presets and lock, torch, reset; H.265 option; microphone audio (AAC, off by default, legal note). Deferred to later phases: Kelvin WB, tap-to-focus, lens switching, 50/60 fps beyond what the wheels already offer, exposure readouts.

**P8 as built (2026-11-06):** HTTP server (ADR-0005) with snapshot and MJPEG on port 8080, Digest only; mDNS service `Afterlens-<name>` (no `.local` host name: `NsdManager` cannot set it); viewers sheet for RTSP and HTTP with Disconnect; lockout 10 failures / 60 s → 5 min; OSD with time and name. Deferred: "legacy clients" Basic auth, changing the OSD while live from the UI, MJPEG fps setting in the UI.

**P9 as built (2026-11-10):** "Monitor" design (canvas <https://claude.ai/artifact/VnJ1BEiHyi9KvHamUXwzBT>, doc 15 v2) on every screen, plus the items the design added: dim mode, Quick Settings tile, camera name, go live on open, editable ports and viewer limit, Pro histogram, health checks, data-use estimate, Copy link in the notification. Deferred: preview overlays (zebras, peaking, level), live preview before START, in-app licence texts beyond the About summary, TalkBack walkthrough on a device.

## Recurring tasks

| ID | Cadence | Task |
|---|---|---|
| R-01 | Weekly | Merge green Dependabot PRs |
| R-02 | Each phase end | Update doc 17 (decision log, risks), phase report |
| R-03 | Yearly (by Play deadline) | Raise targetSdk; re-test FGS behaviour |
| R-04 | Each release | Re-verify all [VERIFY] items touched by the release |
