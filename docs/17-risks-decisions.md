# 17 — Risk Register, Open Questions & Decision Log

| Field | Value |
|---|---|
| Purpose | A single place to track risks, unresolved questions and every decision (with ADR links) |
| Status | Living document. Updated at the end of every phase (task R-02). |
| Version | 1.0.0 |

## Decisions

This document *is* the decision log. ADRs live in `docs/adr/`.

## 1. Phase 1 questions: resolved (owner delegated, 2026-10-13)

| Q | Resolution |
|---|---|
| 1 Primary use case | 24/7 CCTV on spare phones (D-02) |
| 2 Audio in v1 | Yes, off by default (D-07) |
| 3 minSdk | 26 (D-30) |
| 4 MJPEG + snapshot in v1 | Yes (F-10, F-11) |
| 5 Licence | Apache-2.0 (D-58) |
| 6 Name | **Afterlens** (renamed 2026-10-13: "TallyCam" already exists), with a trademark check before v1.0 (D-01) |
| 7 First public channel | GitHub Releases + F-Droid; Play/App Store when funded (D-55). Play account type: decide when funded (organization preferred). |
| 8 Contributions | DCO (D-59) |
| 9 Android RTSP server | RTSP-Server behind an interface; spike P2-T01 (D-10) |
| 10 UI toolkit | Compose / SwiftUI (D-31, D-35) |
| 11 Crash reporting | Local-only export (D-27) |
| 12 Test hardware / review time | **Open:** owner to record the device model(s) and weekly review hours here |

## 2. Decision index

| ID | Summary | Doc |
|---|---|---|
| D-01..04 | Name, persona, local-first, Android first | 01 |
| D-05..08 | Ports/paths, credentials, audio off, client limit | 02 |
| D-09..13 | Native, RootEncoder behind interfaces, synthetic source, UDF, engine in service | 03 |
| D-14..16 | `/live` path, TCP in examples, VPN-only remote | 04 |
| D-17..19 | Camera2, capability-driven UI, debounced manual controls | 05 |
| D-20..23 | HW encoders, H.264 default, thermal ladder, per-client queues | 06 |
| D-24..28 | Secure defaults, no telemetry, no stealth, local crash data, disclosure | 07 |
| D-29..34 | Kotlin/JDK17, SDK levels, Compose, Hilt, RootEncoder, no GMS | 08 |
| D-35..39 | Swift 6/iOS 17/XcodeGen, own server, VideoToolbox, screen-on, CI-only build | 09 |
| D-40..45 | Monorepo, branching model, Conventional Commits, merge strategy, SemVer, DCO | 10 |
| D-46..49 | Camera-less protocol tests, emulator scope, manual device matrix, local crash | 11 |
| D-50..54 | Actions, path filters, SHA pinning, protected release, release artifacts | 12 |
| D-55..57 | Channel order, single flavour, rollout | 13 |
| D-58..62 | Apache-2.0, DCO, BDFL, CoC, Sponsors | 14 |
| D-63..66 | Phase gating, one task per branch, task template, phase tags | 16 |
| D-67..69 | Accessibility target, Weblate, RTL | 19 |
| D-70 | PRs only to `develop`; first PR to `main` = tested v1.0.0 (owner, 2026-10-13) | 10, 16 |
| D-71 | Agent handbook in `docs/agents/` kept current by every task | 16, AGENTS.md |
| D-72 | One branch + one PR into `develop` per **phase** (one commit per task); the agent merges after green CI when the owner has authorized the phase | 10, 16, AGENTS.md |
| D-73..78 | Business model: free source, paid store builds, prices, iOS focus, Setup Pack, marketing, brand protection | 21 |
| D-79 | Store pricing per channel | 13 |
| D-80 | Build tooling for CI-only builds: AGP 9.3.2 / Gradle 9.7.1 / Kotlin 2.4.10, built-in Kotlin, no toolchains, manual DI (Hilt deferred), detekt and convention plugins deferred | ADR-0003 |
| D-81 | P3 camera path uses RootEncoder's own `Camera2Source` and GL pipeline inside `:core:server` instead of a separate `:core:camera` module and a custom `GlPipeline`; capabilities are probed in memory (no `capabilities.json` export yet, planned with the Diagnostics export in P6); camera settings use SharedPreferences, not DataStore. Revisit when P7 needs manual camera controls | 16 |
| D-82 | Until the P4 foreground service, a camera stream stops when the app leaves the screen (Android cuts background camera access anyway). Superseded by D-83 | 16 |
| D-83 | The stream controller stays app-scoped in `AppContainer`; `StreamingService` (camera FGS) only follows its state: it starts with each camera stream from the START tap, holds the wake/Wi-Fi locks and ends with the stream. No activity–service binding. The test pattern does not use the service | 08, 16 |
| D-84 | RTSP-Server forked into `:core:server` (`rtsp` package); security logic in the pure-Kotlin `:core:security`; viewers on mobile data or VPN refused after `accept()`; one login per TCP connection | ADR-0004 |
| D-85 | Release versions are literals in `app/build.gradle.kts`, bumped by a release commit; `versionCode = (MAJOR*10000 + MINOR*100 + PATCH) * 100 + S` (S = N for `-rc.N`, 99 for final), so 1.0.0 = 1000099. Amends D-44 (F-Droid reads the literals) | 10, 13 |
| D-86 | v1.0 device test with the owner's single phone: full checklist and 24 h soak on the Redmi Note 11 Pro, the CI emulator as the second device (replaces "≥ 3 phones" for v1.0) | 13, 20 |

## 3. ADRs

| ADR | Title | Status |
|---|---|---|
| [0001](adr/0001-native-architecture.md) | Native Kotlin + Swift instead of a cross-platform framework | Accepted |
| [0002](adr/0002-rtsp-server-choice.md) | RTSP server on Android: RTSP-Server as is for P2–P4, fork with Digest/binding/limits in P5 | Accepted (decision 3 superseded by ADR-0004) |
| [0003](adr/0003-build-tooling.md) | Build tooling for an agent-built, CI-verified project | Accepted |
| [0004](adr/0004-rtsp-server-fork.md) | Fork the RTSP server into `:core:server` with Digest auth, connection filter and limits | Accepted |
| [0005](adr/0005-http-server.md) | HTTP server for snapshot/MJPEG: our own small server in `:core:http`, Digest shared with RTSP | Accepted |
| 0006 | Screenshot testing tool | Planned (P9) |
| 0007 | Changelog / release tooling | Planned (P10) |

## 4. Risk register

| # | Risk | L | I | Mitigation | Owner | Status |
|---|---|---|---|---|---|---|
| R1 | Play rejects the camera FGS / stalkerware classification | M | H | D-26, demo video, F-Droid first | owner | Open |
| R2 | OEM battery killers stop the stream | H | H | P4-T04/T05, device matrix | agent | Open |
| R3 | RTSP-Server gaps / abandonment | M | M | Interface, spike P2-T01, fork option | agent | Open |
| R4 | No iOS RTSP server library | Certain | H | Own server (P12), same conformance suite | agent | Accepted |
| R5 | No iOS hardware for testing | Certain | M | TestFlight testers, buy a used device later | owner | Open |
| R6 | Thermal damage / battery swelling | M | H | Thermal ladder, guidance | agent | Open |
| R7 | Manual controls vary by device | H | M | Capability-driven UI | agent | Open |
| R8 | Privacy/legal misuse | M | M | Audio off, legal notes, no stealth | owner | Open |
| R9 | Trademark conflict for "Afterlens" | L | M | Search before v1.0 | owner | Open |
| R10 | Inconsistent agent output | M | M | AGENTS.md, CI gates, small tasks | owner | Open |
| R11 | Play 12-tester rule | Certain | L | Recruit during v1 beta; organization account | owner | Open |
| R12 | Policy / API churn (targetSdk, 16 KB) | H | L | R-03, Dependabot | agent | Open |
| R13 | Maintainer burnout | M | H | Phase gating, scope discipline | owner | Open |
| R14 | JitPack availability / F-Droid build of JitPack deps | M | M | Gradle dependency verification; vendor as submodule if needed | agent | Open |
| R15 | Emulator encoder differs from devices | H | L | Emulator only for correctness; device checklist | agent | Accepted |

## 5. Open questions

| # | Question | Needed by |
|---|---|---|
| OQ-1 | Owner's test phone(s): model, Android version | P1 exit |
| OQ-2 | ~~Does RTSP-Server support Digest + multi-client + keyframe on demand?~~ Answered in ADR-0002: multi-client and keyframes yes, Digest no (P5 fork) | Closed |
| OQ-3 | Does F-Droid accept JitPack artifacts for RootEncoder? | P10 |
| OQ-4 | Exact Android 15 boot rule wording for camera FGS | P4 |
| OQ-5 | Play acceptance of `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` for this use case | P15 |
