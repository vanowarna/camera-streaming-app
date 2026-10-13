# 05 — Camera Control Specification

| Field | Value |
|---|---|
| Purpose | Maps every user-facing camera control to Android Camera2 and iOS AVFoundation, with capability detection and fallbacks |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-17 | Android uses **Camera2** directly (via RootEncoder's Camera2 source, extended or replaced by our own `Camera2Source`). CameraX is not used, because manual sensor control and a custom GL pipeline need Camera2-level access. |
| D-18 | Every control is **capability-driven**: on startup we build a `CameraCapabilities` JSON per camera ID and the UI renders only what exists. |
| D-19 | Manual values are applied as **repeating request** parameters; changes are debounced to ≤ 30 Hz. |

## 1. Capability detection (Android)

For each `cameraId` in `CameraManager.cameraIdList` (and physical IDs of logical multi-cameras, API 28+):

| Capability | Source key |
|---|---|
| Hardware level | `INFO_SUPPORTED_HARDWARE_LEVEL` (LEGACY / LIMITED / FULL / LEVEL_3) |
| Manual sensor | `REQUEST_AVAILABLE_CAPABILITIES` contains `MANUAL_SENSOR` |
| Manual post-processing (WB gains, tonemap curve) | contains `MANUAL_POST_PROCESSING` |
| ISO range | `SENSOR_INFO_SENSITIVITY_RANGE` |
| Exposure time range | `SENSOR_INFO_EXPOSURE_TIME_RANGE` |
| EV range / step | `CONTROL_AE_COMPENSATION_RANGE`, `_STEP` |
| Min focus distance | `LENS_INFO_MINIMUM_FOCUS_DISTANCE` (0 = fixed focus) |
| AF modes | `CONTROL_AF_AVAILABLE_MODES` |
| AWB modes | `CONTROL_AWB_AVAILABLE_MODES` |
| Zoom | `CONTROL_ZOOM_RATIO_RANGE` (API 30+), else `SCALER_AVAILABLE_MAX_DIGITAL_ZOOM` |
| FPS ranges | `CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES` |
| Stream sizes | `SCALER_STREAM_CONFIGURATION_MAP.getOutputSizes(SurfaceTexture::class.java)` |
| High-speed sizes | `getHighSpeedVideoSizes()` (not used in v1) |
| OIS / EIS | `LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION`, `CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES` |
| Focal lengths (for lens labels) | `LENS_INFO_AVAILABLE_FOCAL_LENGTHS` + `SENSOR_INFO_PHYSICAL_SIZE` → 35 mm equivalent |
| Encoder support | `MediaCodecList` → `VideoCapabilities.areSizeAndRateSupported`, bitrate range, HEVC presence |

The result is serialized to `capabilities.json` (included in the diagnostics export; it is also the main tool for collecting the device matrix).

## 2. Control mapping

| Control | Android Camera2 | iOS AVFoundation | Range / UI | Fallback |
|---|---|---|---|---|
| Exposure mode | `CONTROL_AE_MODE` ON / OFF | `exposureMode` .continuousAutoExposure / .custom / .locked | Auto · Manual · Lock | No `MANUAL_SENSOR` → only Auto + EV + Lock |
| EV compensation | `CONTROL_AE_EXPOSURE_COMPENSATION` (steps) | `setExposureTargetBias` | ±2 EV typically, 1/3 steps | — |
| AE lock | `CONTROL_AE_LOCK` | `exposureMode = .locked` | toggle | — |
| ISO | `SENSOR_SENSITIVITY` (AE off) | `setExposureModeCustom(duration:iso:)` | device range, snap to 1/3 stops | hidden |
| Shutter | `SENSOR_EXPOSURE_TIME` ns (AE off); also set `SENSOR_FRAME_DURATION` | same call, `CMTime` | 1/8000 … 1/fps (never longer than the frame duration) | hidden |
| Anti-flicker | `CONTROL_AE_ANTIBANDING_MODE` 50/60/auto | automatic | Auto · 50 Hz · 60 Hz | — |
| Focus mode | `CONTROL_AF_MODE` CONTINUOUS_VIDEO / AUTO / OFF | `focusMode` .continuousAutoFocus / .autoFocus / .locked | AF-C · Tap · Manual · Lock | fixed-focus → hidden |
| Manual focus | `LENS_FOCUS_DISTANCE` diopters 0 … min distance | `setFocusModeLocked(lensPosition:)` 0 … 1 | slider (near ↔ ∞) | hidden |
| Tap to focus/expose | `CONTROL_AF_REGIONS` / `CONTROL_AE_REGIONS` + AF trigger | `focusPointOfInterest`, `exposurePointOfInterest` | tap on preview | AF only if regions max = 0 for AE |
| WB mode | `CONTROL_AWB_MODE` presets | `whiteBalanceMode` | Auto · Daylight · Cloudy · Tungsten · Fluorescent · Kelvin · Lock | Kelvin hidden without `MANUAL_POST_PROCESSING` |
| WB Kelvin | AWB OFF + `COLOR_CORRECTION_MODE` TRANSFORM_MATRIX + `COLOR_CORRECTION_GAINS` computed from CCT (Planckian approximation) [VERIFY quality per device] | `deviceWhiteBalanceGains(for: temperatureAndTint)` | 2500–8000 K | presets only |
| AWB lock | `CONTROL_AWB_LOCK` | `.locked` | toggle | — |
| Zoom | `CONTROL_ZOOM_RATIO` (30+) / `SCALER_CROP_REGION` | `videoZoomFactor` (+ `ramp`) | 1× … max (digital capped at 4× by default) | crop region |
| Lens | Logical camera with zoom ratio < 1 for ultra-wide (30+), or a separate camera ID | `AVCaptureDevice.DiscoverySession` (.builtInUltraWideCamera, .builtInTelephotoCamera, virtual devices) | chips "0.5× 1× 3×" | only exposed IDs |
| Stabilization | `LENS_OPTICAL_STABILIZATION_MODE`, `CONTROL_VIDEO_STABILIZATION_MODE` (ON / PREVIEW_STABILIZATION 33+) | `preferredVideoStabilizationMode` | Off · Standard | — |
| FPS | `CONTROL_AE_TARGET_FPS_RANGE` [fps,fps] fixed | `activeVideoMin/MaxFrameDuration` | 15/24/25/30/50/60 as supported | nearest supported |
| Torch | `FLASH_MODE` TORCH | `torchMode` | toggle | hidden |
| Noise reduction / edge | `NOISE_REDUCTION_MODE`, `EDGE_MODE` | not exposed | Pro → Image: Off / Fast / HQ | — |
| Tone (flat profile, v2) | `TONEMAP_MODE` CONTRAST_CURVE with a log-like curve | Apple Log `AVCaptureColorSpace.appleLog` on supported Pro models [VERIFY] | Standard · Flat | hidden |

## 3. Rules for manual exposure

- Shutter ≤ frame duration (1/fps). If the user picks 1/25 at 30 fps, fps is reduced, or the value is clamped with a hint ("Shutter limited by 30 fps").
- Show the 180° shutter rule hint: shutter = 1 / (2 × fps).
- With AE off, `SENSOR_FRAME_DURATION` must be set explicitly or some devices drop the fps.
- Show a live exposure meter (difference between current and AE-metered EV) where `SENSOR_EXPOSURE_TIME` / `SENSOR_SENSITIVITY` are reported in the capture results.

## 4. Readouts (HUD)

Read from the `TotalCaptureResult` every ~250 ms: `SENSOR_SENSITIVITY`, `SENSOR_EXPOSURE_TIME`, `LENS_FOCUS_DISTANCE`, `CONTROL_AF_STATE`, `CONTROL_AE_STATE`, `COLOR_CORRECTION_GAINS`. Shown as `ISO 400  1/50  f/1.8  5600K  AF●`.

## 5. Known device quirks to handle

| Quirk | Handling |
|---|---|
| LEGACY devices ignore most manual keys | Hide Pro sections; show "Limited camera (LEGACY)" in About → Device |
| Some OEMs expose only logical cameras (no ultra-wide ID) | Use the zoom ratio < 1 on the logical camera (API 30+) |
| Front cameras often lack manual focus | Capability-driven hiding |
| Exposure time capped below 1/fps on some Samsungs | Clamp to the reported range |
| Fixed fps ranges unsupported (only [15,30]) | Use the closest variable range and report it |

## 6. iOS specifics

Configure through `AVCaptureDevice.lockForConfiguration()`, always paired with `unlockForConfiguration()`. Select formats with `device.formats` matching size/fps/`isVideoHDRSupported`. Use `AVCaptureVideoDataOutput` → `VTCompressionSession` for encoding (doc 09).
