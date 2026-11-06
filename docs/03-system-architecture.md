# 03 — System Architecture

| Field | Value |
|---|---|
| Purpose | Components, data flow, threading, module boundaries and state machines |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-09 | **Native** Kotlin (Android) and Swift (iOS). No cross-platform UI framework. |
| D-10 | Android uses **RootEncoder + RTSP-Server** (Apache-2.0) **behind our own interfaces**. No feature module may import RootEncoder classes directly. |
| D-11 | A **SyntheticVideoSource** exists in production code (debug-only menu) and in tests, so the full encoder → server path runs in CI without a camera. |
| D-12 | Unidirectional data flow: UI → `Intent`s → `StreamController` → `StateFlow<StreamState>` → UI. |
| D-13 | The streaming engine lives in the **foreground service**, not the Activity. The Activity binds to it. |

## 1. Context

```mermaid
flowchart LR
  user((User)) --> app[Afterlens app]
  app -- RTSP/RTP --> vlc[VLC / ffmpeg / OBS]
  app -- RTSP/RTP --> nvr[Frigate / Blue Iris / HA / ZoneMinder]
  app -- HTTP snapshot / MJPEG --> browser[Browser / scripts]
  app -- mDNS --> lan[(Local network)]
  vpn[Tailscale / WireGuard] -. remote .-> app
```

## 2. Android components

```mermaid
flowchart TB
  subgraph UI[":feature:* (Compose)"]
    Live[LiveScreen] --- Connect[ConnectSheet] --- Pro[ProPanel] --- Settings[SettingsScreen]
  end
  UI -->|bind + intents| Svc
  subgraph Svc["StreamingService (foreground, :core:stream)"]
    Ctl[StreamController\nstate machine]
    Ctl --> Src[VideoSource\nCamera2Source | SyntheticSource]
    Ctl --> Pipe[GlPipeline\nrotate, OSD]
    Ctl --> Enc[VideoEncoder\nMediaCodec H.264/H.265]
    Ctl --> AEnc[AudioEncoder AAC]
    Ctl --> Srv[StreamServer\nRtspServer adapter]
    Ctl --> Http[HttpServer\nsnapshot/MJPEG v1]
    Ctl --> Mon[HealthMonitor\nthermal, battery, watchdog]
    Ctl --> Net[NetworkMonitor\ninterfaces, IP, mDNS]
  end
  Src --> Pipe --> Enc --> Srv
  Pipe --> Preview[Preview Surface]
  Pipe --> Jpeg[JPEG snapshotter] --> Http
  Settings --> Store[(DataStore\n:core:settings)]
  Ctl --> Store
```

### Module map (Android)

| Module | Responsibility | May depend on |
|---|---|---|
| `:app` | Application class, DI graph (Hilt), navigation, manifest | all |
| `:core:model` | Pure Kotlin data types: `StreamConfig`, `StreamState`, `CameraCapabilities`, `ClientInfo` | nothing |
| `:core:common` | Logging (`Logger` interface), dispatchers, result types | `:core:model` |
| `:core:settings` | DataStore-backed repository, credential generation, secure storage | `:core:model`, `:core:common` |
| `:core:camera` | `VideoSource` interface, `Camera2Source`, capability probing, manual controls | `:core:model`, `:core:common` |
| `:core:stream` (**pure Kotlin/JVM**, as built in P2) | `StreamEngine` interface, `StreamController` state machine, `StreamState`/`StreamError`, `Endpoints` (address rules) | `:core:model`, `:core:common` |
| `:core:server` (Android, as built in P2) | `RtspStreamEngine` (implements `StreamEngine` with RootEncoder + RTSP-Server, ADR-0002), `SyntheticVideoSource`, `GlJpegSource` (P8) | `:core:stream`, `:core:http` |
| `:core:http` (**pure Kotlin/JVM**, P8) | `HttpServer` (snapshot/MJPEG, ADR-0005), `HttpRequestReader`, `JpegSource` interface | `:core:security`, `:core:common` |
| `:core:service` (P4) | `StreamingService` (foreground service), `HealthMonitor`, `NetworkMonitor` | `:core:stream`, `:core:server` |
| `:core:designsystem` | Theme tokens, typography, components | — |
| `:feature:onboarding`, `:feature:live`, `:feature:connect`, `:feature:pro`, `:feature:settings`, `:feature:diagnostics` | Screens + ViewModels | core modules except `:core:stream` internals (only via `StreamControllerApi`) |

Rules are enforced by Gradle (`api` vs `implementation`) and an architecture test (Konsist [VERIFY]).

## 3. Data flow: camera → network

1. **Camera2Source** opens the camera device and creates a capture session with two outputs: the encoder input path (GL SurfaceTexture) and an optional ImageReader for snapshots (v1).
2. **GlPipeline** (OpenGL ES on a dedicated `HandlerThread`) receives camera frames as an external OES texture. It applies rotation/crop, draws the OSD (v1), then renders to (a) the **MediaCodec input Surface** and (b) the **preview Surface** when attached.
3. **VideoEncoder** (MediaCodec, async callback mode, CBR/VBR from the config) outputs H.264/H.265 access units plus SPS/PPS(/VPS).
4. **StreamServer** packetizes them into RTP (RFC 6184 / 7798) and fans out to each client session (UDP or TCP-interleaved). A slow client gets frames dropped *for that client only* (bounded queue, skip to the next IDR).
5. **AudioEncoder** (v1): `AudioRecord` → MediaCodec AAC → server (RFC 3640).

Zero-copy: frames stay as GPU surfaces from the camera to the encoder. No YUV readback except for snapshot/MJPEG.

## 4. Threading model

| Thread / scope | Work | Blocking allowed? |
|---|---|---|
| Main | UI, service lifecycle callbacks | No |
| `camera-thread` (HandlerThread) | Camera2 callbacks | No long work |
| `gl-thread` (HandlerThread) | EGL context, draw calls | GPU only |
| MediaCodec callback thread | Encoder output → server queue | No (enqueue only) |
| `server-io` (coroutine `Dispatchers.IO` limited parallelism) | Socket accept/read/write per client | Yes (I/O) |
| `controller` (single-thread coroutine dispatcher) | State machine, all state mutations | No |

Rule: **only the controller dispatcher mutates `StreamState`**. Everything else posts events to it.

## 5. Stream state machine

```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Starting: Start
  Starting --> Live: camera+encoder+server ready
  Starting --> Error: failure
  Live --> Degraded: thermal step / client slow / IP change
  Degraded --> Live: condition cleared
  Live --> Recovering: camera error / encoder stall
  Degraded --> Recovering: camera error / encoder stall
  Recovering --> Live: restart ok
  Recovering --> Error: retries exhausted
  Live --> Stopping: Stop / thermal critical
  Degraded --> Stopping: Stop
  Error --> Idle: user dismiss
  Stopping --> Idle
```

`StreamState` is a sealed class carrying `config`, `clients`, `stats` (fps, bitrate, uptime), `health` (thermal, battery) and `error`.

## 6. Service and UI binding

```mermaid
sequenceDiagram
  participant UI as LiveScreen
  participant S as StreamingService
  participant C as StreamController
  UI->>S: startForegroundService(START) (app in foreground)
  S->>S: startForeground(type=camera[|microphone])
  S->>C: start(config)
  C-->>UI: StateFlow Starting → Live
  UI->>S: attachPreview(surface)
  Note over UI: screen off / app hidden
  UI->>S: detachPreview()
  Note over S,C: encoding continues
```

## 7. Configuration and persistence

`StreamConfig` (immutable) = video (source, size, fps, codec, bitrate, keyframe), audio, server (ports, auth, interfaces, maxClients), overlays, behaviour. It is stored in Proto/Preferences DataStore. Secrets (the password) are stored encrypted using an Android Keystore-backed key [VERIFY the library choice: Jetpack Security is deprecated; use the Keystore directly].

## 8. iOS architecture (summary; details in doc 09)

Same layering in Swift packages: `AfterlensCore` (models), `AfterlensCamera` (AVFoundation), `AfterlensEncoder` (VideoToolbox), `AfterlensServer` (our own RTSP/RTP on Network.framework), `AfterlensStream` (controller), `AfterlensUI` (SwiftUI). The `StreamState` names and the state machine are **identical** to Android so that docs, tests and agents share vocabulary.

## 9. Error handling

All errors map to `StreamError` (code, user message key, recoverable flag). Codes are documented in doc 11 and shown in diagnostics, e.g. `CAM_IN_USE`, `CAM_DISCONNECTED`, `ENC_UNSUPPORTED_CONFIG`, `ENC_STALL`, `NET_PORT_IN_USE`, `NET_NO_INTERFACE`, `THERMAL_CRITICAL`.
