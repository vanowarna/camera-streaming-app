# Changelog

All notable changes to this project are documented here. The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

Nothing yet.

## [1.0.0] - unreleased

First stable Android release. Free on GitHub Releases; F-Droid listing coming.

### Added

- **RTSP camera stream** (`rtsp://<phone-ip>:8554/live`) for VLC, OBS, ffmpeg, Home Assistant,
  Frigate, Blue Iris and NVRs. H.264, or H.265 on phones that support it. TCP and UDP.
- **Password on by default:** a generated password with Digest login, a lockout after 10 wrong
  tries, and "New password". Viewers over mobile data or a VPN are refused.
- **Connect sheet:** QR code (without the password unless you turn it on) and copy buttons.
  Screenshots of it are blocked.
- **Browser view and snapshot:** MJPEG at `http://<phone-ip>:8080/mjpeg` and a JPEG at
  `/snapshot.jpg`, with the same login, for browsers and Home Assistant.
- **Background streaming:** keeps going with the screen off or the app swiped away, with a
  notification that has Stop and Copy link. Tips for Xiaomi and other phones that stop apps.
- **Pro controls:** zoom, exposure, ISO and shutter, focus, white balance, torch; video size,
  frame rate, bitrate, keyframe interval and stabilization.
- **Optional sound** from the microphone (AAC), off by default.
- **On-screen text:** date-time and camera name burned into the video.
- **Discovery:** the camera is announced on the local network (mDNS).
- **Viewers list** with Disconnect, and the addresses blocked by the lockout.
- **Reliability:** a watchdog restarts a failed or stalled stream; heat protection lowers the
  frame rate or stops before the phone gets too hot; health checks with one-tap fixes.
- **Monitor design:** dark UI with Geist fonts, a live screen with the link on screen, dial-based
  Pro controls, a dim screen while live, a first-run welcome, Settings, About, and a Quick
  Settings tile.
- **Diagnostics:** a crash and diagnostics report you can share yourself; passwords are removed.
- **Privacy:** no account, no cloud, no ads, no tracking, no internet connections. App data is
  never copied to a cloud backup or a new phone. A [privacy policy](docs/privacy-policy.md) and
  "Report a problem" are linked from About.
- **Store metadata** for F-Droid (`fastlane/`), a v1.0 security review and release checklist
  (`docs/release/`).

### Development history

How v1.0 was built, phase by phase:

- Design documentation set (docs 00–21), ADR-0001, agent handbook.
- Phase 0: licence, community files, GitHub templates, docs/hygiene/security workflows.
- Phases 1–2: Android app skeleton, CI, RTSP streaming core with a test pattern.
- Phase 3: live camera streaming with preview, flip, HUD and quality presets.
- Phase 4: background streaming (foreground service, Stop notification, battery and Xiaomi tips).
- Phase 5: Digest password on every stream, QR Connect sheet, forked RTSP server with limits.
- Phase 6: custom video settings with scroll wheels (size, fps, bitrate, keyframe), stream
  orientation taken from the phone at START and locked while streaming, landscape layout,
  stabilization option, watchdog that restarts failed or stalled streams, heat protection, crash
  and diagnostics report, soak-test tool, development builds on GitHub Releases.
- Phase 7: Pro camera controls (zoom, exposure, ISO/shutter, focus, white balance, torch), H.265
  option on phones that support it, optional microphone audio (AAC).
- Phase 8: HTTP snapshot and MJPEG for browsers and Home Assistant, mDNS discovery, viewers list
  with Disconnect, wrong-login lockout, date-time and name burned into the video.
- Phase 9: new "Monitor" design (Geist fonts, new icon, live screen with the link on screen,
  dial-based Pro controls, problem cards with one fix), first-run welcome, Settings (camera name,
  ports, viewer limit, go live on open, dim while live), About, health checks, Quick Settings tile,
  Copy link in the notification.
