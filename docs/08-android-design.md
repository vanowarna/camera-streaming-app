# 08 — Android Design

| Field | Value |
|---|---|
| Purpose | Language, SDK levels, modules, libraries, foreground service, permissions per version, OEM handling |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-29 | Kotlin 2.x, JDK 17 toolchain, Gradle Kotlin DSL, version catalog (`gradle/libs.versions.toml`). |
| D-30 | **minSdk 26, targetSdk 36, compileSdk 37** (compileSdk raised in P2: RTSP-Server 1.4.3 requires it; targetSdk, i.e. runtime behaviour, stays 36). |
| D-31 | UI: Jetpack Compose + Material 3 with a custom dark theme. Single Activity. Navigation Compose. |
| D-32 | DI: Hilt (**deferred by ADR-0003: manual DI until P5–P7**). Async: coroutines + Flow. Persistence: DataStore. |
| D-33 | Streaming: RootEncoder `library` + `RTSP-Server` from JitPack, versions pinned. |
| D-34 | No Google Play services, no Firebase, so one build works for F-Droid and Play. |

## 1. Tooling (beginner notes)

- **Gradle** builds the app. The wrapper (`./gradlew`) downloads the right Gradle version, so you never install Gradle yourself.
- **Android Studio** is optional for you. CI builds everything, and agents work from the command line. Install it later if you want to run the app in an emulator or debug on your phone.
- **AGP** (Android Gradle Plugin) version is pinned in the version catalog. Renovate updates it.

## 2. Libraries

| Purpose | Library | Licence |
|---|---|---|
| Encoder + RTSP packetizer + Camera2 source | `com.github.pedroSG94.RootEncoder:library` (2.8.x) | Apache-2.0 |
| RTSP server | `com.github.pedroSG94:RTSP-Server` (1.4.x) [VERIFY artifact coordinates] | Apache-2.0 |
| UI | Compose BOM, Material 3, Navigation Compose, Lifecycle | Apache-2.0 |
| DI | Hilt | Apache-2.0 |
| Settings | DataStore | Apache-2.0 |
| QR generation | `com.google.zxing:core` (no Play services) | Apache-2.0 |
| HTTP server (v1) | Own minimal server on coroutines sockets (snapshot/MJPEG only), or NanoHTTPD [ADR in Phase 8] | — / BSD-3 |
| mDNS (v1) | Android `NsdManager` | platform |
| Logging | Own `Logger` facade → Logcat + ring buffer | — |
| Tests | JUnit 4/5, kotlinx-coroutines-test, Turbine, MockK, Robolectric (selected), AndroidX Test, Compose UI test | Apache-2.0/MIT |
| Static analysis | ktlint (via Spotless), detekt, Android Lint | Apache-2.0 |

## 3. Project layout

```text
android/
  settings.gradle.kts
  build.gradle.kts
  gradle/libs.versions.toml
  build-logic/            # convention plugins (android-library, compose, hilt, test)
  app/
  core/{model,common,settings,camera,server,stream,designsystem}/
  feature/{onboarding,live,connect,pro,settings,diagnostics}/
  config/detekt/detekt.yml
```

## 4. Foreground service

```xml
<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CAMERA"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE"/>
<service
    android:name=".stream.StreamingService"
    android:exported="false"
    android:foregroundServiceType="camera|microphone"/>
```

- Start **only from the foreground** (a user tap in the Activity, or the notification action while the app is visible). `ServiceCompat.startForeground(this, id, notification, FOREGROUND_SERVICE_TYPE_CAMERA [| MICROPHONE if audio])`.
- Call `startForeground` within 5 s of `startForegroundService`.
- The notification channel "Streaming" has LOW importance (no sound) and is ongoing. Actions: Stop, Open. Content: "LIVE · 2 clients · 1080p25".
- `onTaskRemoved`: keep running (the user swiped the app away; streaming continues by design, and the notification shows it).
- `onTimeout(int, int)` (Android 15 FGS timeouts) does **not** apply to the camera type [VERIFY]; implement it defensively anyway (stop cleanly).

### Screen off

The camera keeps delivering frames to the encoder surface. The preview surface is removed from the GL pipeline on `onStop` and re-added on `onStart`. Locks: `PARTIAL_WAKE_LOCK` (tag `afterlens:stream`) and a `WifiLock` while Live; both are released in `finally`.

## 5. Permissions by Android version

| Android | Notes |
|---|---|
| 8–9 (26–28) | Background start limits exist; FGS needs `startForegroundService`. No thermal API → battery temperature only. |
| 10 (29) | Thermal status API; `WIFI_MODE_FULL_LOW_LATENCY`. |
| 11 (30) | FGS camera/mic must be declared by type to access them in the background; zoom ratio API. |
| 12 (31) | No FGS start from the background (exemptions only); `FOREGROUND_SERVICE` must be declared. |
| 13 (33) | `POST_NOTIFICATIONS` runtime permission; users can dismiss FGS notifications (shows in Task Manager). |
| 14 (34) | Per-type FGS permissions required; Play Console FGS declaration. |
| 15 (35) | No camera FGS from `BOOT_COMPLETED` [VERIFY]; edge-to-edge enforced (the UI must handle insets); 16 KB pages for native libs. |
| 16 (36) | Job quotas apply to jobs started from FGS (not used by us); predictive back. |

## 6. OEM battery-kill handling

1. Onboarding: request `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
2. Detect the manufacturer (`Build.MANUFACTURER`) and show tailored steps (Xiaomi: Autostart + "No restrictions"; Huawei: App launch → Manage manually; Samsung: "Never sleeping apps"; OnePlus/Oppo/Realme: Battery → Allow background activity) with a deep link where one exists [VERIFY intents per OEM], else the generic app settings.
3. Link to dontkillmyapp.com.
4. Detect unexpected death: on the next launch, compare the "was live" flag with a clean shutdown → show the "Stopped by system" card.

## 7. Encoder configuration

```kotlin
MediaFormat.createVideoFormat(mime, w, h).apply {
  setInteger(KEY_COLOR_FORMAT, COLOR_FormatSurface)
  setInteger(KEY_BIT_RATE, bitrate)
  setInteger(KEY_FRAME_RATE, fps)
  setFloat(KEY_I_FRAME_INTERVAL, keyframeSeconds)
  setInteger(KEY_BITRATE_MODE, BITRATE_MODE_VBR) // or CBR when supported well
  setInteger(KEY_MAX_B_FRAMES, 0)
  if (SDK_INT >= 30) setInteger(KEY_LATENCY, 1)
  setInteger(KEY_PRIORITY, 0)
  setInteger(KEY_PROFILE, AVCProfileHigh) // if supported
}
```

Keyframe on demand for new clients: `setParameters(Bundle().apply { putInt(PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) })`. Bitrate changes at runtime: `PARAMETER_KEY_VIDEO_BITRATE`.

## 8. Build variants

| Variant | Purpose |
|---|---|
| `debug` | Debug menu (synthetic source, fault injection, thermal simulation), `.debug` app ID suffix so it installs next to the release |
| `release` | Minified (R8), signed in CI |

## 9. Rollback-friendly integration of RootEncoder

All RootEncoder use goes through `:core:server` (`RtspServerAdapter`) and `:core:camera`/`:core:stream` adapters. If the library blocks a feature, we can (a) contribute upstream, (b) fork into `third_party/` with the licence kept, or (c) replace the server with our own (shared design with iOS, doc 09) without touching features.
