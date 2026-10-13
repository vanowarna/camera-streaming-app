# 09 — iOS / iPadOS Design

| Field | Value |
|---|---|
| Purpose | Language, minimum OS, capture lifecycle, keep-awake strategy, RTSP serving, honest limitations |
| Status | Approved (implementation starts after Android v1) |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-35 | Swift 6, SwiftUI, **iOS/iPadOS 17.0 minimum**. The project is defined with **XcodeGen** (`project.yml`) so agents never hand-edit `.pbxproj`. |
| D-36 | **Our own RTSP/RTP server** in Swift on Network.framework (no maintained OSS option exists). It is written against the same conformance test suite as Android. |
| D-37 | Encoding with VideoToolbox (`VTCompressionSession`), audio with `AVAudioConverter` → AAC. |
| D-38 | Screen stays on (dimmed Keep-Awake mode). We will not try to bypass background camera rules. |
| D-39 | Build and unit-test on GitHub macOS runners. Real-device testing by community testers via TestFlight once the Apple Developer Program is funded. |

## 1. What iOS cannot do (honest list)

| Wish | Reality | Workaround |
|---|---|---|
| Stream with the screen off / app in background | Capture is interrupted when the app leaves the foreground (`AVCaptureSession.InterruptionReason.videoDeviceNotAvailableInBackground`) | Keep-Awake mode: idle timer off + black UI (OLED pixels off) + low brightness |
| Keep streaming during Split View / Stage Manager | Possible on **iPad** with `isMultitaskingCameraAccessSupported` (iPadOS 16+) [VERIFY entitlement needs] | Enable it on iPad; a v1-iOS stretch goal |
| Bind to port 554 | Not allowed (privileged) | 8554, as on Android |
| Silent background auto-start | Not allowed | User opens the app; optional Shortcuts automation "When charger connected → open Afterlens" [VERIFY] |
| Install without the App Store/TestFlight | Only for 7 days with a free Apple ID via Xcode (needs a Mac), or via the EU alternative distribution | TestFlight when funded |

## 2. Capture session lifecycle

```mermaid
stateDiagram-v2
  [*] --> Configuring
  Configuring --> Running: startRunning() on session queue
  Running --> Interrupted: wasInterrupted (phone call, background, another app)
  Interrupted --> Running: interruptionEnded
  Running --> Stopped: user Stop
  Running --> Failed: runtimeError (mediaServicesWereReset → rebuild)
  Failed --> Configuring: rebuild session
```

- All session work runs on a dedicated serial `sessionQueue`.
- Outputs: `AVCaptureVideoPreviewLayer` (UI) + `AVCaptureVideoDataOutput` (BGRA or 420f → VideoToolbox) + `AVCaptureAudioDataOutput` (optional).
- Rotation: `AVCaptureDevice.RotationCoordinator` (iOS 17) for preview and capture angles.
- Observers: `AVCaptureSession.wasInterruptedNotification`, `interruptionEndedNotification`, `runtimeErrorNotification`, `ProcessInfo.thermalStateDidChangeNotification`, `UIDevice.batteryStateDidChangeNotification`.

## 3. Keep-Awake mode (F-21)

- `UIApplication.shared.isIdleTimerDisabled = true` while Live.
- After 10 s idle: full-black SwiftUI overlay, `UIScreen.main.brightness` lowered to its minimum (restored on exit), status bar hidden, a small dim red dot moving every 60 s.
- Show a battery and temperature warning when not charging.

## 4. RTSP server (Swift) — scope

| Component | Spec |
|---|---|
| Listener | `NWListener` TCP 8554; one `NWConnection` per client |
| Parser | RTSP/1.0 request/response, strict limits (doc 07) |
| Methods | OPTIONS, DESCRIBE, SETUP, PLAY, TEARDOWN, GET_PARAMETER (keep-alive) |
| SDP | H.264 (`profile-level-id`, `sprop-parameter-sets`), H.265 (`sprop-vps/sps/pps`), AAC (`mpeg4-generic`) |
| RTP | RFC 6184 single NAL + FU-A; RFC 7798 FU; RFC 3640 AAC-hbr; RTCP sender reports every 5 s |
| Transport | TCP interleaved first; UDP via `NWConnection` UDP unicast second |
| Auth | Digest (shared spec with Android, doc 07) |
| Tests | Swift Testing / XCTest unit tests for the parser + packetizer; integration test on the macOS runner: run the server in a test host with a synthetic H.264 file → `ffprobe` (ffmpeg via Homebrew on the runner) |

Size estimate: 2–3k lines. This is the largest iOS risk; it is done before the camera work, and fully testable on the macOS runner without a device.

## 5. Package layout

```text
ios/
  project.yml                # XcodeGen
  Afterlens/                  # App target (SwiftUI)
  Packages/
    AfterlensCore/               # models, state machine, settings
    AfterlensCamera/             # AVFoundation
    AfterlensEncoder/            # VideoToolbox, AAC
    AfterlensServer/             # RTSP/RTP/Digest, HTTP (v1)
    AfterlensStream/             # controller wiring
  .swiftlint.yml
```

## 6. Info.plist keys

`NSCameraUsageDescription`, `NSMicrophoneUsageDescription`, `NSLocalNetworkUsageDescription`, `NSBonjourServices` = `["_rtsp._tcp", "_http._tcp"]`, `UIRequiresPersistentWiFi = YES`, `UIBackgroundModes`: none (honest).

## 7. Without a Mac: what you can and can't do

| Task | How |
|---|---|
| Compile, lint, unit tests, simulator UI tests | GitHub Actions `macos-15` runner [VERIFY current label] |
| Camera tests | Not possible on the simulator (no camera). Use the synthetic source in the simulator UI. |
| Sign + TestFlight | fastlane `match` or the App Store Connect API key in CI secrets, after joining the Apple Developer Program (USD 99/yr) |
| Real-device testing | Community TestFlight testers; later a used iPhone (an iPhone XS or newer runs iOS 17) |
| Debugging device issues | Testers send a diagnostics export (same format as Android) |
