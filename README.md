# Afterlens

[![Latest release](https://img.shields.io/github/v/release/vanowarna/camera-streaming-app?sort=semver&label=release)](https://github.com/vanowarna/camera-streaming-app/releases/latest)
[![Licence](https://img.shields.io/badge/licence-Apache--2.0-blue)](LICENSE)

**Give your old phone's lens an afterlife.** Afterlens is a free, open-source app that turns a phone into a network camera: an RTSP/IP camera for your NVR, a CCTV camera for Home Assistant or Frigate, or a webcam for OBS.

> **Status: v1.0 is being tested.** The Android app streams the camera over RTSP with a password, keeps going with the screen off, and restarts itself after failures. Follow progress in the [roadmap](docs/16-roadmap-backlog.md) and the [status board](docs/agents/status.md).

## What it does

- Stream the phone camera as a standard **RTSP** stream: `rtsp://<phone-ip>:8554/live` (H.264 or H.265)
- Browser view (MJPEG) and a snapshot link for Home Assistant
- Keep streaming with the **screen off** (Android)
- **Secure by default:** password on, generated credentials, never exposed on mobile data
- **No cloud, no account, no tracking.** Video stays on your network (or your own VPN)
- Pro manual controls: zoom, exposure, ISO, shutter, focus, white balance, bitrate, codec
- Optional sound, date-time and camera name in the video, discovery on the local network
- Works with VLC, OBS, ffmpeg, Frigate, Home Assistant, Blue Iris, ZoneMinder and other NVRs

Android first, then iPhone/iPad.

**Good to know:** viewers must be on the same Wi-Fi as the phone (or reach it through your own VPN on the router). For long use, keep the phone plugged in.

## Get it

| Channel | Price | Status |
|---|---|---|
| [GitHub Releases](https://github.com/vanowarna/camera-streaming-app/releases/latest) (APK) | Free | Available (v1.0 once released) |
| F-Droid | Free | Coming soon (submitted after v1.0) |
| Google Play | One-time purchase (supports development) | Planned |
| App Store | One-time purchase (supports development) | Planned |

### Install on Android 8 or newer

1. On your phone, open the [latest release](https://github.com/vanowarna/camera-streaming-app/releases/latest).
2. Under **Assets**, tap the `.apk` file to download it.
3. Open the download. If Android asks, allow "Install unknown apps" for your browser, then tap **Install**.
4. Open Afterlens, allow the camera, and tap the red button. Open the link it shows in VLC on your computer.

Want to check the download? The release also has a `SHA256SUMS` file: run `sha256sum -c SHA256SUMS` in the download folder.

**Development build:** the [dev-latest](https://github.com/vanowarna/camera-streaming-app/releases/tag/dev-latest) pre-release is a debug build of the newest `develop` code, updated after every merge. It installs next to the release app as "Afterlens Debug".

The code and the free builds are identical to the paid store builds. Buying in a store pays for development and gives you automatic store updates. See [doc 21](docs/21-business-marketing-plan.md).

## Documentation

- [Documentation index](docs/README.md): product, architecture, security, CI/CD, release
- [How to connect clients](docs/04-streaming-connectivity-guide.md): VLC, OBS, Frigate, Home Assistant, …
- [Privacy policy](docs/privacy-policy.md): no data collected; video stays on your network
- [Contributing](CONTRIBUTING.md) · [Security policy](SECURITY.md) · [Code of Conduct](CODE_OF_CONDUCT.md)
- Found a problem? [Open an issue](https://github.com/vanowarna/camera-streaming-app/issues) (never post your stream password)

## Building (developers)

The Android project lives in the `android/` folder (from Phase 1). CI builds every change. Debug APKs are attached to each `android-ci` run in GitHub Actions.

```bash
cd android
./gradlew :app:assembleDebug
```

## Licence

[Apache-2.0](LICENSE). "Afterlens" and its logo are the project's brand; see [TRADEMARK.md](TRADEMARK.md).
