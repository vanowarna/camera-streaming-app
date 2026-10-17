# Afterlens

**Give your old phone's lens an afterlife.** Afterlens is a free, open-source app that turns a phone into a network camera: an RTSP/IP camera for your NVR, a CCTV camera for Home Assistant or Frigate, or a webcam for OBS.

> **Status: in development.** The Android app already streams the camera over RTSP with a password, keeps going with the screen off, and restarts itself after failures. There is no stable release yet. Follow progress in the [roadmap](docs/16-roadmap-backlog.md) and the [status board](docs/agents/status.md).

## What it will do

- Stream the phone camera as a standard **RTSP** stream: `rtsp://<phone-ip>:8554/live`
- Keep streaming with the **screen off** (Android)
- **Secure by default:** password on, generated credentials, never exposed on mobile data
- **No cloud, no account, no tracking.** Video stays on your network (or your own VPN)
- Pro manual controls: exposure, ISO, shutter, focus, white balance, lens, bitrate, codec
- Works with VLC, OBS, ffmpeg, Frigate, Home Assistant, Blue Iris, ZoneMinder and other NVRs

Android first, then iPhone/iPad.

## Get it

| Channel | Price | Status |
|---|---|---|
| GitHub Releases: [development build](https://github.com/vanowarna/camera-streaming-app/releases/tag/dev-latest) (APK) | Free | Available for testing; stable v0.1.0 after the MVP soak test |
| F-Droid | Free | Planned (v1.0) |
| Google Play | One-time purchase (supports development) | Planned |
| App Store | One-time purchase (supports development) | Planned |

**Try the development build on Android 8+:** open the [Development build](https://github.com/vanowarna/camera-streaming-app/releases/tag/dev-latest) page on your phone, tap the `.apk` file, and allow "Install unknown apps" for your browser if asked. It is a debug build of the latest `develop` code, updated after every merge; new builds install over old ones.

The code and the free builds are identical to the paid store builds. Buying in a store pays for development and gives you automatic store updates. See [doc 21](docs/21-business-marketing-plan.md).

## Documentation

- [Documentation index](docs/README.md): product, architecture, security, CI/CD, release
- [How to connect clients](docs/04-streaming-connectivity-guide.md): VLC, OBS, Frigate, Home Assistant, …
- [Contributing](CONTRIBUTING.md) · [Security policy](SECURITY.md) · [Code of Conduct](CODE_OF_CONDUCT.md)

## Building (developers)

The Android project lives in the `android/` folder (from Phase 1). CI builds every change. Debug APKs are attached to each `android-ci` run in GitHub Actions.

```bash
cd android
./gradlew :app:assembleDebug
```

## Licence

[Apache-2.0](LICENSE). "Afterlens" and its logo are the project's brand; see [TRADEMARK.md](TRADEMARK.md).
