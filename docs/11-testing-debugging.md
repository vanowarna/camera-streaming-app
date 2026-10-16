# 11 — Testing & Debugging Strategy

| Field | Value |
|---|---|
| Purpose | How we prove the app works: test layers, CI conformance, device matrix, soak tests, fuzzing, logging, diagnostics |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-46 | **The protocol layer is tested without a camera**: the synthetic source → real encoder or a pre-encoded clip → real server → ffprobe/ffmpeg. |
| D-47 | Emulator tests in CI cover the service lifecycle, the UI and the server on a real Android runtime (the emulator camera is fake, so it is used only for smoke tests). |
| D-48 | Real-device testing is manual with written checklists (doc 20) until community testers exist. Firebase Test Lab is optional (free quota) [VERIFY quotas]. |
| D-49 | Crash reporting is local only (D-27). |

## 1. Test pyramid

| Layer | Examples | Runs in | Target |
|---|---|---|---|
| Unit (JVM) | RTSP request parser, SDP builder, RTP packetizer (FU-A boundaries), Digest auth, interface filter, thermal ladder state machine, config validation, password generator | `./gradlew testDebugUnitTest`, every PR, < 3 min | ≥ 80% line coverage for `:core:server`, `:core:stream` logic |
| Integration (emulator, as built in P2) | Debug APK on an emulator → synthetic test pattern → `adb forward` → `tools/conformance/check-stream.sh` (ffprobe/ffmpeg). RTSP-Server is an Android library, so there is no pure-JVM server test. | PR, nightly (`android-conformance.yml`) | All protocol ACs from doc 02 |
| Instrumented (emulator) | Service starts as FGS, notification exists, Stop works, MediaCodec encodes a synthetic GL pattern, RTSP from the emulator reachable via `adb forward` → ffprobe on the host | PR (path-filtered) / nightly | Green |
| UI (Compose) | Onboarding flow, Connect sheet shows URL and copies it, permission-denied state | Emulator | Key screens |
| Device (manual) | Camera, screen-off soak, OEM kill, thermal | Owner + testers | Checklist per release |
| Soak | 24 h / 7 d stream with an ffmpeg recorder + a metrics log | Owner's phones + a PC | Doc 06 pass criteria |
| Fuzz | RTSP + HTTP parsers | Nightly (Jazzer [VERIFY] or a property-based Kotest fuzz) | 0 crashes |

## 2. Protocol conformance suite (`tools/conformance/`)

Shell + Python scripts usable both in CI and by humans against a real phone:

```bash
tools/conformance/run.sh rtsp://cam:PASS@192.168.1.50:8554/live
```

Checks:

1. `ffprobe -rtsp_transport tcp` → codec, width, height, avg fps within ±5%.
2. The same with `udp`.
3. No credentials → 401; wrong password → 401.
4. 4 parallel `ffmpeg -t 30 -f null -` clients → all receive ≥ 95% of the expected frames.
5. Frame-gap analysis: `ffprobe -show_frames` → no gap > 2× the frame duration (except on reconnect).
6. A client connecting mid-stream gets the first decodable frame in < 1.5 s (keyframe on demand).
7. (v1) `curl --digest` snapshot → valid JPEG (`file` check); MJPEG multipart boundary parse.

The output is JUnit XML so GitHub shows the results in the PR.

## 3. Emulator limits

The Android emulator has a virtual camera (a scene/webcam), MediaCodec (software implementations behind the same API, sometimes `c2.android.avc.encoder`) and networking via `adb forward`. **Not representative:** performance, thermal behaviour, OEM killers, real camera capabilities. Use it for correctness, never for performance.

## 4. Real-device matrix (initial)

| Tier | Device class | Why |
|---|---|---|
| A | Owner's phone: **Redmi Note 11 Pro, Android 13 (MIUI)** | Daily testing; also covers the Xiaomi slot of tier B |
| B | One Samsung (One UI), one Xiaomi/Redmi (HyperOS/MIUI), one Pixel | Most common OEM behaviours |
| C | One old device on Android 8–9 | minSdk coverage, LEGACY camera |
| D (iOS) | iPhone XS/11 class and a recent Pro model; one iPad | Via TestFlight testers |

Collect `capabilities.json` from every tester device into `tools/devices/` (anonymized) to build a capability database.

## 5. Logging design

- A `Logger` interface with levels V/D/I/W/E, a tag per module, and structured key=value fields.
- Sinks: Logcat (debug), a ring buffer (2,000 entries, for the in-app viewer), a rotating file (2 × 1 MB).
- **Redaction:** a filter removes `password=`, `Authorization:` header values and inline URL credentials. A unit test covers it.
- Every state transition is logged at INFO with a monotonic time and the reason.
- Error codes (doc 03 §9) are always included.

## 6. Diagnostics export (F-19)

A zip containing `logs.txt`, `capabilities.json`, `settings.json` (secrets removed), `device.json` (model, OS, SoC, thermal history), `stats.csv` (1-minute samples: fps, bitrate, clients, battery %, temperature, thermal status). It is shared via `Intent.ACTION_SEND`; nothing is uploaded automatically.

## 7. Crash handling

A `Thread.setDefaultUncaughtExceptionHandler` writes `crash-<timestamp>.txt` (stack trace, state snapshot, no secrets). On the next start: "Afterlens crashed last time — share report?" → share sheet with a prefilled GitHub issue template link.

## 8. Profiling playbook

| Question | Tool |
|---|---|
| CPU / threads | Android Studio Profiler, Perfetto system trace (`adb shell perfetto`) |
| GPU / frame pacing | Perfetto + GPU counters, `dumpsys gfxinfo` |
| Encoder behaviour | `adb shell dumpsys media.codec` [VERIFY], logcat `MediaCodec` |
| Power | `adb shell dumpsys batterystats`, Battery Historian |
| Thermal | `adb shell dumpsys thermalservice` |
| Network | Wireshark with the RTSP/RTP dissectors (decode UDP ports as RTP) |
| Memory leaks | LeakCanary (debug only) |

## 9. Debugging guide for the owner (beginner)

1. Install a debug APK from the CI artifacts (doc 18 explains how).
2. Enable Developer options + USB debugging; install `platform-tools` (adb) on your computer.
3. `adb logcat -s Afterlens:*` shows the app logs live.
4. Run the conformance script against your phone.
5. Attach the diagnostics export to GitHub issues.
